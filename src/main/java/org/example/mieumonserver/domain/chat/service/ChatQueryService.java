package org.example.mieumonserver.domain.chat.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.example.mieumonserver.domain.analysis.dto.response.AgeAnalysisResponse;
import org.example.mieumonserver.domain.analysis.dto.response.AllergyFindingResponse;
import org.example.mieumonserver.domain.analysis.dto.response.AnalysisResponse;
import org.example.mieumonserver.domain.analysis.dto.response.EvidenceResponse;
import org.example.mieumonserver.domain.analysis.service.AnalysisService;
import org.example.mieumonserver.domain.analysis.util.AnalysisHasher;
import org.example.mieumonserver.domain.analysis.util.AnalysisSubject;
import org.example.mieumonserver.domain.chat.dto.request.ChatAskRequest;
import org.example.mieumonserver.domain.chat.dto.response.ChatAnswerResponse;
import org.example.mieumonserver.domain.chat.entity.ChatAnswerCache;
import org.example.mieumonserver.domain.chat.entity.ChatIntent;
import org.example.mieumonserver.domain.chat.entity.KnowledgeChunk;
import org.example.mieumonserver.domain.chat.repository.ChatAnswerCacheRepository;
import org.example.mieumonserver.domain.chat.repository.KnowledgeChunkRepository;
import org.example.mieumonserver.domain.chat.repository.KnowledgeChunkSearchRepository;
import org.example.mieumonserver.domain.chat.repository.KnowledgeChunkSearchRepository.SearchResult;
import org.example.mieumonserver.domain.chat.util.ChatAnswerHasher;
import org.example.mieumonserver.domain.chat.util.ChatIntentClassifier;
import org.example.mieumonserver.global.ai.ChatCompletionClient;
import org.example.mieumonserver.global.ai.ChatPrompt;
import org.example.mieumonserver.global.ai.EmbeddingClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 챗봇 질의 오케스트레이션. "이 제품 우리 아이 먹여도 돼?" 류는 RAG로 다시 추론하지 않고
 * {@link AnalysisService#analyze}(이미 있고 테스트된 규칙 엔진 결과)를 그대로 근거로 쓴다 — RAG는
 * 지식 검색·설명 보강에만 쓴다는 원칙(설계안 Context 참고).
 */
@Service
@Transactional(readOnly = true)
public class ChatQueryService {

    private static final int TOP_K = 5;
    private static final String NEEDS_CONTEXT_MESSAGE = "어떤 프로필과 제품 기준인지 알려주시면 더 정확히 답해드릴 수 있어요.";

    private final AnalysisService analysisService;
    private final EmbeddingClient embeddingClient;
    private final ChatCompletionClient chatCompletionClient;
    private final KnowledgeChunkSearchRepository knowledgeChunkSearchRepository;
    private final KnowledgeChunkRepository knowledgeChunkRepository;
    private final ChatAnswerCacheRepository chatAnswerCacheRepository;
    private final ChatAnswerCacheWriter chatAnswerCacheWriter;

    public ChatQueryService(
            AnalysisService analysisService,
            EmbeddingClient embeddingClient,
            ChatCompletionClient chatCompletionClient,
            KnowledgeChunkSearchRepository knowledgeChunkSearchRepository,
            KnowledgeChunkRepository knowledgeChunkRepository,
            ChatAnswerCacheRepository chatAnswerCacheRepository,
            ChatAnswerCacheWriter chatAnswerCacheWriter) {
        this.analysisService = analysisService;
        this.embeddingClient = embeddingClient;
        this.chatCompletionClient = chatCompletionClient;
        this.knowledgeChunkSearchRepository = knowledgeChunkSearchRepository;
        this.knowledgeChunkRepository = knowledgeChunkRepository;
        this.chatAnswerCacheRepository = chatAnswerCacheRepository;
        this.chatAnswerCacheWriter = chatAnswerCacheWriter;
    }

    /**
     * 캐시 미스 시 OpenAI를 두 번(임베딩+답변) 순차 호출한다 — 수 초가 걸릴 수 있는 이 외부
     * 호출 동안 DB 커넥션을 물고 있으면 안 된다(KnowledgeIndexingService.reindexAll()과 같은
     * 이유). NOT_SUPPORTED로 클래스 레벨 readOnly 트랜잭션을 걷어내면, analysisService.analyze()
     * 호출과 캐시 조회/저장은 각자(analyze()는 자기 트랜잭션, 캐시 저장은 ChatAnswerCacheWriter의
     * REQUIRES_NEW)로 알아서 트랜잭션을 열고 닫는다.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public ChatAnswerResponse ask(Long userId, ChatAskRequest request) {
        ChatIntent intent = ChatIntentClassifier.classify(request.message(), request.childId(), request.productId());
        if (intent == ChatIntent.NEEDS_CONTEXT) {
            return new ChatAnswerResponse(NEEDS_CONTEXT_MESSAGE, intent, List.of(), false);
        }

        String normalizedQuestion = ChatAnswerHasher.normalize(request.message());

        AnalysisResponse analysis = null;
        String analysisHash = null;
        if (intent == ChatIntent.PERSONALIZED) {
            // analyze()가 내부적으로 ChildService.getChild(userId, childId)를 호출해 소유권까지 검증한다
            // (다른 유저의 아이면 기존 컨벤션대로 404) — 여기서 별도 검증을 다시 하지 않는다.
            analysis = analysisService.analyze(userId, request.childId(), request.productId());
            analysisHash = AnalysisHasher.hash(request.productId(), analysis);
        }

        String questionHash = ChatAnswerHasher.hash(intent, normalizedQuestion, analysisHash);
        AnalysisResponse resolvedAnalysis = analysis;
        return chatAnswerCacheRepository
                .findByQuestionHash(questionHash)
                .map(cached -> toCachedResponse(cached, intent))
                .orElseGet(
                        () -> generateAndCache(userId, request, intent, normalizedQuestion, questionHash, resolvedAnalysis));
    }

    private ChatAnswerResponse generateAndCache(
            Long userId,
            ChatAskRequest request,
            ChatIntent intent,
            String normalizedQuestion,
            String questionHash,
            AnalysisResponse analysis) {
        float[] queryEmbedding = embeddingClient.embed(normalizedQuestion);
        List<SearchResult> topChunks = knowledgeChunkSearchRepository.search(queryEmbedding, TOP_K);

        ChatPrompt prompt = buildPrompt(request.message(), intent, analysis, topChunks);
        String answerText = chatCompletionClient.answer(prompt);

        String citedChunkIds = topChunks.stream().map(chunk -> String.valueOf(chunk.id())).reduce((a, b) -> a + "," + b).orElse("");
        chatAnswerCacheWriter.saveIfAbsent(ChatAnswerCache.builder()
                .questionHash(questionHash)
                .intent(intent)
                .userId(userId)
                .childId(request.childId())
                .productId(request.productId())
                .answerText(answerText)
                .citedChunkIds(citedChunkIds)
                .build());

        List<EvidenceResponse> citedEvidences = topChunks.stream()
                .map(chunk -> new EvidenceResponse(chunk.id(), chunk.title(), chunk.sourceOrg(), chunk.sourceUrl(), null))
                .toList();
        return new ChatAnswerResponse(answerText, intent, citedEvidences, false);
    }

    /**
     * 캐시 히트(외부 호출 없는 빠른 경로)에서 인용 청크를 ID당 findById로 하나씩 조회하면
     * TOP_K(5)번 SELECT가 나간다 — findAllById 한 번으로 모아서 조회한다.
     */
    private ChatAnswerResponse toCachedResponse(ChatAnswerCache cached, ChatIntent intent) {
        List<Long> chunkIds = parseCitedChunkIds(cached.getCitedChunkIds());
        Map<Long, KnowledgeChunk> chunksById = knowledgeChunkRepository.findAllById(chunkIds).stream()
                .collect(Collectors.toMap(KnowledgeChunk::getId, chunk -> chunk));
        List<EvidenceResponse> citedEvidences = chunkIds.stream()
                .map(chunksById::get)
                .filter(Objects::nonNull)
                .map(chunk -> new EvidenceResponse(chunk.getId(), chunk.getTitle(), chunk.getSourceOrg(), chunk.getSourceUrl(), null))
                .toList();
        return new ChatAnswerResponse(cached.getAnswerText(), intent, citedEvidences, true);
    }

    private List<Long> parseCitedChunkIds(String citedChunkIds) {
        if (citedChunkIds == null || citedChunkIds.isBlank()) {
            return List.of();
        }
        return Arrays.stream(citedChunkIds.split(",")).map(Long::valueOf).toList();
    }

    private ChatPrompt buildPrompt(String question, ChatIntent intent, AnalysisResponse analysis, List<SearchResult> chunks) {
        List<ChatPrompt.KnowledgeSnippet> snippets = chunks.stream()
                .map(chunk -> new ChatPrompt.KnowledgeSnippet(chunk.title(), chunk.content(), chunk.sourceOrg(), chunk.sourceUrl()))
                .toList();

        if (analysis == null) {
            return new ChatPrompt(null, question, false, null, false, List.of(), List.of(), List.of(), snippets);
        }
        return new ChatPrompt(
                AnalysisSubject.describe(analysis.childName(), analysis.profileRelation(), analysis.age().childAgeMonths()),
                question,
                true,
                analysis.overallGrade().name(),
                analysis.needsReview(),
                analysis.allergyWarnings().stream().map(AllergyFindingResponse::ingredientName).toList(),
                buildAgeWarnings(analysis.age()),
                cautionWarnings(analysis),
                snippets);
    }

    /** {@code AiExplanationService}와 같은 방식 — 보호자 지정 주의 성분은 표시를 붙여 함께 넘긴다. */
    private List<String> cautionWarnings(AnalysisResponse analysis) {
        List<String> warnings = new ArrayList<>();
        analysis.cautionFindings().forEach(finding -> warnings.add(finding.ingredientName()));
        analysis.parentCautionFindings()
                .forEach(finding -> warnings.add(finding.ingredientName() + "(사용자가 직접 지정한 주의 성분)"));
        return warnings;
    }

    private List<String> buildAgeWarnings(AgeAnalysisResponse age) {
        List<String> warnings = new ArrayList<>();
        if (age.manufacturerWarning()) {
            warnings.add("제조사 권장 연령(" + age.manufacturerRecommendedAgeMonth() + "개월 이상) 미만");
        }
        age.ingredientFindings().forEach(finding -> warnings.add(finding.ingredientName()));
        return warnings;
    }
}
