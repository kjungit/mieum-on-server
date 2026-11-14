package org.example.mieumonserver.domain.chat.service;

import org.example.mieumonserver.domain.child.entity.ProfileRelation;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.analysis.dto.response.AgeAnalysisResponse;
import org.example.mieumonserver.domain.analysis.dto.response.AnalysisResponse;
import org.example.mieumonserver.domain.analysis.service.AnalysisService;
import org.example.mieumonserver.domain.chat.dto.request.ChatAskRequest;
import org.example.mieumonserver.domain.chat.dto.response.ChatAnswerResponse;
import org.example.mieumonserver.domain.chat.entity.ChatAnswerCache;
import org.example.mieumonserver.domain.chat.entity.ChatIntent;
import org.example.mieumonserver.domain.chat.entity.KnowledgeChunk;
import org.example.mieumonserver.domain.chat.entity.KnowledgeSourceType;
import org.example.mieumonserver.domain.chat.repository.ChatAnswerCacheRepository;
import org.example.mieumonserver.domain.chat.repository.KnowledgeChunkRepository;
import org.example.mieumonserver.domain.chat.repository.KnowledgeChunkSearchRepository;
import org.example.mieumonserver.domain.chat.repository.KnowledgeChunkSearchRepository.SearchResult;
import org.example.mieumonserver.domain.ingredient.entity.Severity;
import org.example.mieumonserver.global.ai.ChatCompletionClient;
import org.example.mieumonserver.global.ai.EmbeddingClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ChatQueryServiceTest {

    private static final Long USER_ID = 10L;
    private static final Long CHILD_ID = 1L;
    private static final Long PRODUCT_ID = 100L;

    @Mock
    private AnalysisService analysisService;

    @Mock
    private EmbeddingClient embeddingClient;

    @Mock
    private ChatCompletionClient chatCompletionClient;

    @Mock
    private KnowledgeChunkSearchRepository knowledgeChunkSearchRepository;

    @Mock
    private KnowledgeChunkRepository knowledgeChunkRepository;

    @Mock
    private ChatAnswerCacheRepository chatAnswerCacheRepository;

    @Mock
    private ChatAnswerCacheWriter chatAnswerCacheWriter;

    private ChatQueryService chatQueryService;

    @BeforeEach
    void setUp() {
        chatQueryService = new ChatQueryService(
                analysisService,
                embeddingClient,
                chatCompletionClient,
                knowledgeChunkSearchRepository,
                knowledgeChunkRepository,
                chatAnswerCacheRepository,
                chatAnswerCacheWriter);
    }

    @Test
    void 개인화_키워드가_있어도_아이_제품_정보가_없으면_LLM을_호출하지_않는다() {
        ChatAskRequest request = new ChatAskRequest("우리 아이 먹여도 돼?", null, null);

        ChatAnswerResponse response = chatQueryService.ask(USER_ID, request);

        assertThat(response.intent()).isEqualTo(ChatIntent.NEEDS_CONTEXT);
        assertThat(response.cached()).isFalse();
        verify(chatCompletionClient, never()).answer(any());
        verify(embeddingClient, never()).embed(anyString());
        verify(chatAnswerCacheRepository, never()).findByQuestionHash(anyString());
    }

    @Test
    void 지식_질문은_캐시가_없으면_검색_후_LLM을_호출하고_캐시에_저장한다() {
        when(chatAnswerCacheRepository.findByQuestionHash(anyString())).thenReturn(Optional.empty());
        when(embeddingClient.embed(anyString())).thenReturn(new float[] {0.1f, 0.2f});
        when(knowledgeChunkSearchRepository.search(any(), eq(5)))
                .thenReturn(List.of(new SearchResult(1L, KnowledgeSourceType.EVIDENCE, 1L, "제목", "내용", "출처", "http://x")));
        when(chatCompletionClient.answer(any())).thenReturn("MSG는 감칠맛을 내는 첨가물이에요.");

        ChatAnswerResponse response = chatQueryService.ask(USER_ID, new ChatAskRequest("MSG가 뭐야?", null, null));

        assertThat(response.intent()).isEqualTo(ChatIntent.KNOWLEDGE);
        assertThat(response.answer()).isEqualTo("MSG는 감칠맛을 내는 첨가물이에요.");
        assertThat(response.cached()).isFalse();
        assertThat(response.citedEvidences()).hasSize(1);
        verify(analysisService, never()).analyze(any(), any(), any());
        verify(chatAnswerCacheWriter).saveIfAbsent(any(ChatAnswerCache.class));
    }

    @Test
    void 지식_질문은_캐시가_있으면_LLM을_호출하지_않는다() {
        ChatAnswerCache cached = ChatAnswerCache.builder()
                .questionHash("hash")
                .intent(ChatIntent.KNOWLEDGE)
                .userId(USER_ID)
                .answerText("캐시된 답변")
                .citedChunkIds("")
                .build();
        when(chatAnswerCacheRepository.findByQuestionHash(anyString())).thenReturn(Optional.of(cached));

        ChatAnswerResponse response = chatQueryService.ask(USER_ID, new ChatAskRequest("MSG가 뭐야?", null, null));

        assertThat(response.answer()).isEqualTo("캐시된 답변");
        assertThat(response.cached()).isTrue();
        verify(chatCompletionClient, never()).answer(any());
        verify(embeddingClient, never()).embed(anyString());
    }

    /**
     * 캐시 히트 경로에서 인용 청크를 ID마다 findById로 조회하면 TOP_K(5)번까지 SELECT가
     * 나갈 수 있다 — findAllById로 한 번에 모아 조회해야 한다.
     */
    @Test
    void 캐시_히트_시_인용_청크를_findAllById로_한번에_조회한다() {
        ChatAnswerCache cached = ChatAnswerCache.builder()
                .questionHash("hash")
                .intent(ChatIntent.KNOWLEDGE)
                .userId(USER_ID)
                .answerText("캐시된 답변")
                .citedChunkIds("1,2")
                .build();
        when(chatAnswerCacheRepository.findByQuestionHash(anyString())).thenReturn(Optional.of(cached));
        KnowledgeChunk chunk1 = KnowledgeChunk.builder()
                .sourceType(KnowledgeSourceType.EVIDENCE)
                .sourceId(1L)
                .title("제목1")
                .content("내용1")
                .build();
        ReflectionTestUtils.setField(chunk1, "id", 1L);
        KnowledgeChunk chunk2 = KnowledgeChunk.builder()
                .sourceType(KnowledgeSourceType.EVIDENCE)
                .sourceId(2L)
                .title("제목2")
                .content("내용2")
                .build();
        ReflectionTestUtils.setField(chunk2, "id", 2L);
        when(knowledgeChunkRepository.findAllById(List.of(1L, 2L))).thenReturn(List.of(chunk1, chunk2));

        ChatAnswerResponse response = chatQueryService.ask(USER_ID, new ChatAskRequest("MSG가 뭐야?", null, null));

        assertThat(response.citedEvidences()).hasSize(2);
        verify(knowledgeChunkRepository).findAllById(List.of(1L, 2L));
        verify(knowledgeChunkRepository, never()).findById(any());
    }

    @Test
    void 개인화_질문은_기존_분석_엔진을_재사용한다() {
        AnalysisResponse analysis = new AnalysisResponse(
                "제품", "아이", ProfileRelation.CHILD, Severity.GREEN, false, new AgeAnalysisResponse(12, null, false, List.of()), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), null, "disclaimer");
        when(analysisService.analyze(USER_ID, CHILD_ID, PRODUCT_ID)).thenReturn(analysis);
        when(chatAnswerCacheRepository.findByQuestionHash(anyString())).thenReturn(Optional.empty());
        when(embeddingClient.embed(anyString())).thenReturn(new float[] {0.1f});
        when(knowledgeChunkSearchRepository.search(any(), eq(5))).thenReturn(List.of());
        when(chatCompletionClient.answer(any())).thenReturn("이 제품은 우리 아이에게 안전해 보여요.");

        ChatAnswerResponse response =
                chatQueryService.ask(USER_ID, new ChatAskRequest("이 제품 우리 아이 먹여도 돼?", CHILD_ID, PRODUCT_ID));

        assertThat(response.intent()).isEqualTo(ChatIntent.PERSONALIZED);
        verify(analysisService).analyze(USER_ID, CHILD_ID, PRODUCT_ID);
    }
}
