package org.example.mieumonserver.domain.product.service;

import java.util.List;
import org.example.mieumonserver.domain.product.entity.Nutrition;
import org.example.mieumonserver.domain.product.entity.Product;
import org.example.mieumonserver.domain.product.entity.ProductIngredient;
import org.example.mieumonserver.domain.product.repository.NutritionRepository;
import org.example.mieumonserver.domain.product.repository.ProductIngredientRepository;
import org.example.mieumonserver.domain.product.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 푸드QR로 가져온 제품·원재료·영양정보를 한 트랜잭션으로 저장한다. 외부 API 호출은
 * {@link FoodQrImportService}가 트랜잭션 밖에서 끝낸 뒤 이 저장만 트랜잭션으로 묶는다.
 *
 * <p>같은 바코드를 동시에 저장하려는 쪽이 지면 {@code DataIntegrityViolationException}이 이 트랜잭션을
 * 롤백시키고 그대로 올라간다 — 잡는 건 호출자다. 여기서 잡으면 트랜잭션이 이미 rollback-only라 커밋
 * 시점에 {@code UnexpectedRollbackException}이 난다.
 */
@Service
public class FoodQrProductWriter {

    private final ProductRepository productRepository;
    private final ProductIngredientRepository productIngredientRepository;
    private final NutritionRepository nutritionRepository;

    public FoodQrProductWriter(
            ProductRepository productRepository,
            ProductIngredientRepository productIngredientRepository,
            NutritionRepository nutritionRepository) {
        this.productRepository = productRepository;
        this.productIngredientRepository = productIngredientRepository;
        this.nutritionRepository = nutritionRepository;
    }

    /** {@code nutrition}은 영양정보가 없으면 null이다. */
    @Transactional
    public Product save(Product product, List<ProductIngredient> ingredients, Nutrition nutrition) {
        Product saved = productRepository.save(product);
        productIngredientRepository.saveAll(ingredients);
        if (nutrition != null) {
            nutritionRepository.save(nutrition);
        }
        return saved;
    }
}
