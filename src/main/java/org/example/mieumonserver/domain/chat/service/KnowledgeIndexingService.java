package org.example.mieumonserver.domain.chat.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.example.mieumonserver.domain.chat.entity.KnowledgeChunk;
import org.example.mieumonserver.domain.chat.entity.KnowledgeSourceType;
import org.example.mieumonserver.domain.chat.repository.KnowledgeChunkRepository;
import org.example.mieumonserver.domain.chat.repository.KnowledgeChunkSearchRepository;
import org.example.mieumonserver.domain.ingredient.entity.AnalysisEvidence;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientAlias;
import org.example.mieumonserver.domain.ingredient.entity.IngredientRule;
import org.example.mieumonserver.domain.ingredient.repository.AnalysisEvidenceRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientAliasRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRuleRepository;
import org.example.mieumonserver.global.ai.EmbeddingClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 성분/규칙/근거 데이터를 knowledge_chunks로 평평하게 복사하고 임베딩을 채워 넣는 전체 재색인.
 * ingredient 도메인의 Repository를 직접 주입하는 것은 domain/analysis/service/AnalysisService가
 * 이미 쓰는 패턴과 동일하다 — 도메인 간 FK는 걸지 않되(Long sourceId만 저장), 다른 도메인의
 * Repository를 읽기 전용으로 조합하는 것 자체는 이 코드베이스에서 허용된 조합 지점이다.
 *
 * <p>MVP 범위: 수동 트리거(전체 재색인)만 지원한다. 성분/규칙/근거가 바뀔 때마다 자동으로
 * 재색인하는 훅은 이번 스코프 밖이다 — 설계안 "이번 플랜에 포함하지 않는 것" 참고.
 */
@Service
@Transactional(readOnly = true)
public class KnowledgeIndexingService {

    private final IngredientRepository ingredientRepository;
    private final IngredientAliasRepository ingredientAliasRepository;
    private final IngredientRuleRepository ingredientRuleRepository;
    private final AnalysisEvidenceRepository analysisEvidenceRepository;
    private final KnowledgeChunkRepository knowledgeChunkRepository;
    private final KnowledgeChunkSearchRepository knowledgeChunkSearchRepository;
    private final EmbeddingClient embeddingClient;

    public KnowledgeIndexingService(
            IngredientRepository ingredientRepository,
            IngredientAliasRepository ingredientAliasRepository,
            IngredientRuleRepository ingredientRuleRepository,
            AnalysisEvidenceRepository analysisEvidenceRepository,
            KnowledgeChunkRepository knowledgeChunkRepository,
            KnowledgeChunkSearchRepository knowledgeChunkSearchRepository,
            EmbeddingClient embeddingClient) {
        this.ingredientRepository = ingredientRepository;
        this.ingredientAliasRepository = ingredientAliasRepository;
        this.ingredientRuleRepository = ingredientRuleRepository;
        this.analysisEvidenceRepository = analysisEvidenceRepository;
        this.knowledgeChunkRepository = knowledgeChunkRepository;
        this.knowledgeChunkSearchRepository = knowledgeChunkSearchRepository;
        this.embeddingClient = embeddingClient;
    }

    /**
     * 임베딩 호출(청크당 1회, Gemini로 나가는 네트워크 요청)이 끝날 때까지 DB 트랜잭션을 잡고
     * 있으면 안 된다 — 코퍼스가 커질수록 커넥션을 수 분씩 물고 있게 되어 커넥션 풀 고갈로 이어진다.
     * {@code NOT_SUPPORTED}로 클래스 레벨 트랜잭션을 걷어내면, 아래 {@code deleteAllInBatch}/
     * {@code saveAll}은 Spring Data 리포지토리가 각자 자기 트랜잭션으로 실행하고, {@code updateEmbedding}은
     * 트랜잭션 없이(JdbcTemplate은 문장 단위 auto-commit) 실행된다.
     *
     * <p><b>임베딩은 기존 코퍼스를 지우기 전에 전부 계산한다.</b> 예전에는 삭제·저장부터 하고
     * 그 뒤에 청크당 임베딩을 순차 호출했는데, 중간(N번째)에 Gemini가 실패/레이트리밋되면 기존
     * 코퍼스는 이미 지워진 채 1..N-1만 임베딩이 채워지고 나머지는 영구히 비어 있는 반쪽짜리
     * 상태로 남았다 — 재시도가 성공할 때까지 그 사이 챗봇 검색이 최신 성분/규칙/근거를 조용히
     * 누락시킨다. 임베딩 계산(외부 네트워크, 실패 가능성이 가장 큰 단계)을 먼저 전부 끝내고
     * 나서야 기존 데이터를 지우고 새 데이터+임베딩을 반영하면, 이 단계에서 실패해도 기존 코퍼스는
     * 그대로 남는다.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int reindexAll() {
        List<KnowledgeChunk> chunks = buildChunks();
        List<float[]> embeddings =
                chunks.stream().map(chunk -> embeddingClient.embed(chunk.getContent())).toList();

        knowledgeChunkRepository.deleteAllInBatch();
        List<KnowledgeChunk> saved = knowledgeChunkRepository.saveAll(chunks);
        for (int i = 0; i < saved.size(); i++) {
            knowledgeChunkSearchRepository.updateEmbedding(saved.get(i).getId(), embeddings.get(i));
        }
        return saved.size();
    }

    private List<KnowledgeChunk> buildChunks() {
        List<Ingredient> ingredients = ingredientRepository.findAll();
        Map<Long, List<String>> aliasNamesByIngredientId = ingredientAliasRepository.findAll().stream()
                .collect(Collectors.groupingBy(
                        alias -> alias.getIngredient().getId(),
                        Collectors.mapping(IngredientAlias::getAliasName, Collectors.toList())));
        List<IngredientRule> rules = ingredientRuleRepository.findAll();
        Map<Long, List<AnalysisEvidence>> evidencesByRuleId = analysisEvidenceRepository.findAll().stream()
                .collect(Collectors.groupingBy(evidence -> evidence.getIngredientRule().getId()));

        List<KnowledgeChunk> chunks = new ArrayList<>();
        for (Ingredient ingredient : ingredients) {
            chunks.add(ingredientChunk(ingredient, aliasNamesByIngredientId.getOrDefault(ingredient.getId(), List.of())));
        }
        for (IngredientRule rule : rules) {
            chunks.add(ruleChunk(rule));
        }
        for (List<AnalysisEvidence> evidences : evidencesByRuleId.values()) {
            for (AnalysisEvidence evidence : evidences) {
                chunks.add(evidenceChunk(evidence));
            }
        }
        return chunks;
    }

    private KnowledgeChunk ingredientChunk(Ingredient ingredient, List<String> aliasNames) {
        String content = "성분명: " + ingredient.getName()
                + (aliasNames.isEmpty() ? "" : " (동의어: " + String.join(", ", aliasNames) + ")")
                + "\n분류: " + ingredient.getType()
                + (ingredient.getDescription() == null ? "" : "\n설명: " + ingredient.getDescription());
        return KnowledgeChunk.builder()
                .sourceType(KnowledgeSourceType.INGREDIENT)
                .sourceId(ingredient.getId())
                .title(ingredient.getName())
                .content(content)
                .build();
    }

    private KnowledgeChunk ruleChunk(IngredientRule rule) {
        String content = "성분 '" + rule.getIngredient().getName() + "'의 " + rule.getRuleType() + " 규칙"
                + " (심각도: " + rule.getSeverity() + ")"
                + (rule.getMinAgeMonth() == null ? "" : ", 최소 월령: " + rule.getMinAgeMonth() + "개월")
                + (rule.getThresholdValue() == null ? "" : ", 임계값: " + rule.getThresholdValue())
                + (rule.getDescription() == null ? "" : "\n" + rule.getDescription());
        return KnowledgeChunk.builder()
                .sourceType(KnowledgeSourceType.INGREDIENT_RULE)
                .sourceId(rule.getId())
                .title(rule.getIngredient().getName() + " · " + rule.getRuleType())
                .content(content)
                .build();
    }

    private KnowledgeChunk evidenceChunk(AnalysisEvidence evidence) {
        String content = evidence.getTitle()
                + " (" + evidence.getSourceOrg() + ")"
                + (evidence.getDescription() == null ? "" : "\n" + evidence.getDescription());
        return KnowledgeChunk.builder()
                .sourceType(KnowledgeSourceType.EVIDENCE)
                .sourceId(evidence.getId())
                .title(evidence.getTitle())
                .sourceOrg(evidence.getSourceOrg())
                .sourceUrl(evidence.getSourceUrl())
                .content(content)
                .build();
    }
}
