package org.example.mieumonserver.domain.product.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.example.mieumonserver.domain.product.dto.request.NutritionUpsertRequest;
import org.example.mieumonserver.domain.product.dto.request.ProductCreateRequest;
import org.example.mieumonserver.domain.product.dto.request.ProductIngredientAddRequest;
import org.example.mieumonserver.domain.product.dto.request.ProductUpdateRequest;
import org.example.mieumonserver.domain.product.dto.response.NutritionResponse;
import org.example.mieumonserver.domain.product.dto.response.ProductCategoryResponse;
import org.example.mieumonserver.domain.product.dto.response.ProductDetailResponse;
import org.example.mieumonserver.domain.product.dto.response.ProductIngredientResponse;
import org.example.mieumonserver.domain.product.dto.response.ProductSummaryResponse;
import org.example.mieumonserver.domain.product.service.NutritionService;
import org.example.mieumonserver.domain.product.service.ProductIngredientService;
import org.example.mieumonserver.domain.product.service.ProductService;
import org.example.mieumonserver.global.common.ApiResponse;
import org.example.mieumonserver.global.common.SliceResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;
    private final ProductIngredientService productIngredientService;
    private final NutritionService nutritionService;

    public ProductController(
            ProductService productService,
            ProductIngredientService productIngredientService,
            NutritionService nutritionService) {
        this.productService = productService;
        this.productIngredientService = productIngredientService;
        this.nutritionService = nutritionService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ProductSummaryResponse>> create(@Valid @RequestBody ProductCreateRequest request) {
        ProductSummaryResponse response = productService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<SliceResponse<ProductSummaryResponse>>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String barcode,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + SliceResponse.DEFAULT_SIZE) int size) {
        return ResponseEntity.ok(ApiResponse.ok(productService.list(keyword, barcode, category, page, size)));
    }

    /**
     * {@code /{productId}}보다 먼저 선언했지만, 매핑 우선순위는 선언 순서가 아니라 패턴의
     * 구체성으로 정해진다 — 리터럴 경로가 경로 변수보다 먼저 매칭된다.
     */
    @GetMapping("/categories")
    public ResponseEntity<ApiResponse<List<ProductCategoryResponse>>> listCategories() {
        return ResponseEntity.ok(ApiResponse.ok(productService.listCategories()));
    }

    @GetMapping("/{productId}")
    public ResponseEntity<ApiResponse<ProductDetailResponse>> getDetail(@PathVariable Long productId) {
        return ResponseEntity.ok(ApiResponse.ok(productService.getDetail(productId)));
    }

    @PutMapping("/{productId}")
    public ResponseEntity<ApiResponse<ProductSummaryResponse>> update(
            @PathVariable Long productId, @Valid @RequestBody ProductUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(productService.update(productId, request)));
    }

    @PostMapping("/{productId}/ingredients")
    public ResponseEntity<ApiResponse<ProductIngredientResponse>> addIngredient(
            @PathVariable Long productId, @Valid @RequestBody ProductIngredientAddRequest request) {
        ProductIngredientResponse response = productIngredientService.add(productId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @GetMapping("/{productId}/ingredients")
    public ResponseEntity<ApiResponse<List<ProductIngredientResponse>>> listIngredients(
            @PathVariable Long productId) {
        return ResponseEntity.ok(ApiResponse.ok(productIngredientService.list(productId)));
    }

    @DeleteMapping("/{productId}/ingredients/{productIngredientId}")
    public ResponseEntity<Void> removeIngredient(
            @PathVariable Long productId, @PathVariable Long productIngredientId) {
        productIngredientService.remove(productId, productIngredientId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{productId}/nutrition")
    public ResponseEntity<ApiResponse<NutritionResponse>> upsertNutrition(
            @PathVariable Long productId, @Valid @RequestBody NutritionUpsertRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(nutritionService.upsert(productId, request)));
    }
}
