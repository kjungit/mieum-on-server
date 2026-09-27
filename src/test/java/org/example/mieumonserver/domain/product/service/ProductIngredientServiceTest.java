package org.example.mieumonserver.domain.product.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientType;
import org.example.mieumonserver.domain.ingredient.repository.IngredientAliasRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
import org.example.mieumonserver.domain.ingredient.service.IngredientService;
import org.example.mieumonserver.domain.product.dto.request.ProductIngredientAddRequest;
import org.example.mieumonserver.domain.product.dto.response.ProductIngredientResponse;
import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.entity.ProductIngredient;
import org.example.mieumonserver.domain.product.entity.ProductSource;
import org.example.mieumonserver.domain.product.repository.ProductIngredientRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ProductIngredientServiceTest {

    @Mock
    private ProductService productService;

    @Mock
    private ProductIngredientRepository productIngredientRepository;

    @Mock
    private IngredientRepository ingredientRepository;

    @Mock
    private IngredientAliasRepository ingredientAliasRepository;

    private ProductIngredientService productIngredientService;

    @BeforeEach
    void setUp() {
        productIngredientService =
                new ProductIngredientService(productService, productIngredientRepository, new IngredientService(ingredientRepository, ingredientAliasRepository));
    }

    @Test
    void 원재료를_연결할_수_있다() {
        Product product = productOf(1L);
        Ingredient ingredient = ingredientOf(100L, "우유");
        when(productService.getProduct(1L)).thenReturn(product);
        when(ingredientRepository.findById(100L)).thenReturn(Optional.of(ingredient));
        when(productIngredientRepository.existsByProductAndIngredientId(product, 100L)).thenReturn(false);
        when(productIngredientRepository.save(any(ProductIngredient.class))).thenAnswer(invocation -> {
            ProductIngredient saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 10L);
            return saved;
        });

        ProductIngredientResponse response =
                productIngredientService.add(1L, new ProductIngredientAddRequest(100L, 0));

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.ingredientName()).isEqualTo("우유");
    }

    @Test
    void 이미_연결된_원재료는_다시_추가할_수_없다() {
        Product product = productOf(1L);
        Ingredient ingredient = ingredientOf(100L, "우유");
        when(productService.getProduct(1L)).thenReturn(product);
        when(ingredientRepository.findById(100L)).thenReturn(Optional.of(ingredient));
        when(productIngredientRepository.existsByProductAndIngredientId(product, 100L)).thenReturn(true);

        assertThatThrownBy(() -> productIngredientService.add(1L, new ProductIngredientAddRequest(100L, 0)))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
    }

    @Test
    void 존재하지_않는_성분은_연결할_수_없다() {
        Product product = productOf(1L);
        when(productService.getProduct(1L)).thenReturn(product);
        when(ingredientRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productIngredientService.add(1L, new ProductIngredientAddRequest(999L, 0)))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ENTITY_NOT_FOUND);
    }

    @Test
    void 연결된_원재료_목록을_조회한다() {
        Product product = productOf(1L);
        ProductIngredient productIngredient = ProductIngredient.builder()
                .product(product)
                .ingredientId(100L)
                .displayOrder(0)
                .build();
        when(productService.getProduct(1L)).thenReturn(product);
        when(productIngredientRepository.findAllByProduct(product)).thenReturn(List.of(productIngredient));
        when(ingredientRepository.findAllById(List.of(100L))).thenReturn(List.of(ingredientOf(100L, "우유")));

        List<ProductIngredientResponse> responses = productIngredientService.list(1L);

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).ingredientName()).isEqualTo("우유");
    }

    @Test
    void 존재하지_않는_연결을_삭제하면_실패한다() {
        Product product = productOf(1L);
        when(productService.getProduct(1L)).thenReturn(product);
        when(productIngredientRepository.findByIdAndProduct(999L, product)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productIngredientService.remove(1L, 999L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ENTITY_NOT_FOUND);
    }

    private Product productOf(Long id) {
        Product product = Product.builder()
                .name("제품")
                .manufacturer("제조사")
                .source(ProductSource.SELF)
                .build();
        ReflectionTestUtils.setField(product, "id", id);
        return product;
    }

    private Ingredient ingredientOf(Long id, String name) {
        Ingredient ingredient =
                Ingredient.builder().name(name).type(IngredientType.ALLERGEN).build();
        ReflectionTestUtils.setField(ingredient, "id", id);
        return ingredient;
    }
}
