package org.example.mieumonserver.domain.activity.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.activity.dto.response.FavoriteResponse;
import org.example.mieumonserver.domain.activity.entity.Favorite;
import org.example.mieumonserver.domain.activity.repository.FavoriteRepository;
import org.example.mieumonserver.domain.product.dto.response.ProductSummaryResponse;
import org.example.mieumonserver.domain.product.service.ProductService;
import org.example.mieumonserver.global.common.SliceResponse;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.SliceImpl;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class FavoriteServiceTest {

    private static final Long USER_ID = 10L;
    private static final Long PRODUCT_ID = 1L;

    @Mock
    private FavoriteRepository favoriteRepository;

    @Mock
    private ProductService productService;

    private FavoriteService favoriteService;

    @BeforeEach
    void setUp() {
        favoriteService = new FavoriteService(favoriteRepository, productService);
    }

    @Test
    void 즐겨찾기를_추가할_수_있다() {
        when(productService.getSummaries(List.of(PRODUCT_ID))).thenReturn(List.of(productSummary()));
        when(favoriteRepository.existsByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(false);
        when(favoriteRepository.save(any(Favorite.class))).thenAnswer(invocation -> {
            Favorite saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 100L);
            return saved;
        });

        FavoriteResponse response = favoriteService.add(USER_ID, PRODUCT_ID);

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.product().id()).isEqualTo(PRODUCT_ID);
    }

    @Test
    void 이미_즐겨찾기한_제품은_다시_추가할_수_없다() {
        when(productService.getSummaries(List.of(PRODUCT_ID))).thenReturn(List.of(productSummary()));
        when(favoriteRepository.existsByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(true);

        assertThatThrownBy(() -> favoriteService.add(USER_ID, PRODUCT_ID))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
    }

    @Test
    void 존재하지_않는_제품은_즐겨찾기에_추가할_수_없다() {
        when(productService.getSummaries(List.of(PRODUCT_ID))).thenReturn(List.of());

        assertThatThrownBy(() -> favoriteService.add(USER_ID, PRODUCT_ID))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ENTITY_NOT_FOUND);
    }

    @Test
    void 즐겨찾기를_삭제할_수_있다() {
        Favorite favorite = Favorite.builder().userId(USER_ID).productId(PRODUCT_ID).build();
        when(favoriteRepository.findByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(Optional.of(favorite));

        favoriteService.remove(USER_ID, PRODUCT_ID);
    }

    @Test
    void 존재하지_않는_즐겨찾기_삭제는_실패한다() {
        when(favoriteRepository.findByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> favoriteService.remove(USER_ID, PRODUCT_ID))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ENTITY_NOT_FOUND);
    }

    @Test
    void 즐겨찾기_목록을_제품_정보와_함께_조회한다() {
        Favorite favorite = Favorite.builder().userId(USER_ID).productId(PRODUCT_ID).build();
        ReflectionTestUtils.setField(favorite, "id", 100L);
        when(favoriteRepository.findByUserId(eq(USER_ID), any(Pageable.class)))
                .thenAnswer(invocation -> new SliceImpl<>(List.of(favorite), invocation.getArgument(1), true));
        when(productService.getSummaries(List.of(PRODUCT_ID))).thenReturn(List.of(productSummary()));

        SliceResponse<FavoriteResponse> responses = favoriteService.list(USER_ID, 0, 20);

        assertThat(responses.items()).hasSize(1);
        assertThat(responses.items().get(0).product().name()).isEqualTo("아기 과자");
        assertThat(responses.hasNext()).isTrue();
    }

    @Test
    void 즐겨찾기는_최근에_추가한_것부터_준다() {
        when(favoriteRepository.findByUserId(eq(USER_ID), any(Pageable.class)))
                .thenAnswer(invocation -> new SliceImpl<>(List.of(), invocation.getArgument(1), false));

        favoriteService.list(USER_ID, 2, 10);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(favoriteRepository).findByUserId(eq(USER_ID), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(10);
        assertThat(pageable.getValue().getSort().getOrderFor("createdAt").isDescending()).isTrue();
    }

    @Test
    void 즐겨찾기한_제품_ID는_페이지_없이_전부_준다() {
        when(favoriteRepository.findProductIdsByUserId(USER_ID)).thenReturn(List.of(1L, 2L));

        assertThat(favoriteService.listProductIds(USER_ID)).containsExactly(1L, 2L);
    }

    private ProductSummaryResponse productSummary() {
        return new ProductSummaryResponse(PRODUCT_ID, null, "아기 과자", "제조사", null, null, null, null);
    }
}
