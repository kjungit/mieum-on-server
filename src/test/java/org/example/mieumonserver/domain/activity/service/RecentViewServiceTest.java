package org.example.mieumonserver.domain.activity.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.activity.dto.response.RecentViewResponse;
import org.example.mieumonserver.domain.activity.entity.RecentView;
import org.example.mieumonserver.domain.activity.repository.RecentViewRepository;
import org.example.mieumonserver.domain.product.dto.response.ProductSummaryResponse;
import org.example.mieumonserver.domain.product.service.ProductService;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class RecentViewServiceTest {

    private static final Long USER_ID = 10L;
    private static final Long PRODUCT_ID = 1L;

    @Mock
    private RecentViewRepository recentViewRepository;

    @Mock
    private ProductService productService;

    private RecentViewService recentViewService;

    @BeforeEach
    void setUp() {
        recentViewService = new RecentViewService(recentViewRepository, productService);
    }

    @Test
    void 처음_보는_제품이면_새로_생성한다() {
        when(productService.getSummaries(List.of(PRODUCT_ID))).thenReturn(List.of(productSummary()));
        when(recentViewRepository.findByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(Optional.empty());
        when(recentViewRepository.save(any(RecentView.class))).thenAnswer(invocation -> {
            RecentView saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 100L);
            return saved;
        });

        RecentViewResponse response = recentViewService.upsert(USER_ID, PRODUCT_ID);

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.product().id()).isEqualTo(PRODUCT_ID);
    }

    @Test
    void 이미_본_제품이면_조회시각만_갱신하고_새로_저장하지_않는다() {
        RecentView existing = RecentView.builder().userId(USER_ID).productId(PRODUCT_ID).build();
        ReflectionTestUtils.setField(existing, "id", 100L);
        LocalDateTime originalViewedAt = existing.getViewedAt();
        when(productService.getSummaries(List.of(PRODUCT_ID))).thenReturn(List.of(productSummary()));
        when(recentViewRepository.findByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(Optional.of(existing));

        RecentViewResponse response = recentViewService.upsert(USER_ID, PRODUCT_ID);

        assertThat(response.id()).isEqualTo(100L);
        assertThat(existing.getViewedAt()).isAfterOrEqualTo(originalViewedAt);
        verify(recentViewRepository, never()).save(any());
    }

    @Test
    void 존재하지_않는_제품은_최근_본_제품에_기록할_수_없다() {
        when(productService.getSummaries(List.of(PRODUCT_ID))).thenReturn(List.of());

        assertThatThrownBy(() -> recentViewService.upsert(USER_ID, PRODUCT_ID))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ENTITY_NOT_FOUND);
    }

    @Test
    void 최근_본_제품_목록을_조회한다() {
        RecentView recentView =
                RecentView.builder().userId(USER_ID).productId(PRODUCT_ID).build();
        ReflectionTestUtils.setField(recentView, "id", 100L);
        when(recentViewRepository.findTop20ByUserIdOrderByViewedAtDesc(USER_ID)).thenReturn(List.of(recentView));
        when(productService.getSummaries(List.of(PRODUCT_ID))).thenReturn(List.of(productSummary()));

        List<RecentViewResponse> responses = recentViewService.list(USER_ID);

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).product().name()).isEqualTo("아기 과자");
    }

    private ProductSummaryResponse productSummary() {
        return new ProductSummaryResponse(PRODUCT_ID, null, "아기 과자", "제조사", null, null, null, null);
    }
}
