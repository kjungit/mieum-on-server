package org.example.mieumonserver.domain.ingredient.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.example.mieumonserver.domain.ingredient.dto.request.IngredientAliasCreateRequest;
import org.example.mieumonserver.domain.ingredient.dto.request.IngredientCreateRequest;
import org.example.mieumonserver.domain.ingredient.dto.request.IngredientUpdateRequest;
import org.example.mieumonserver.domain.ingredient.dto.response.IngredientAliasResponse;
import org.example.mieumonserver.domain.ingredient.dto.response.IngredientDetailResponse;
import org.example.mieumonserver.domain.ingredient.dto.response.IngredientSummaryResponse;
import org.example.mieumonserver.domain.ingredient.service.IngredientAliasService;
import org.example.mieumonserver.domain.ingredient.service.IngredientService;
import org.example.mieumonserver.global.common.ApiResponse;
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
@RequestMapping("/api/ingredients")
public class IngredientController {

    private final IngredientService ingredientService;
    private final IngredientAliasService ingredientAliasService;

    public IngredientController(IngredientService ingredientService, IngredientAliasService ingredientAliasService) {
        this.ingredientService = ingredientService;
        this.ingredientAliasService = ingredientAliasService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<IngredientSummaryResponse>> create(
            @Valid @RequestBody IngredientCreateRequest request) {
        IngredientSummaryResponse response = ingredientService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<IngredientSummaryResponse>>> list(
            @RequestParam(required = false) String name) {
        return ResponseEntity.ok(ApiResponse.ok(ingredientService.list(name)));
    }

    @GetMapping("/{ingredientId}")
    public ResponseEntity<ApiResponse<IngredientDetailResponse>> getDetail(@PathVariable Long ingredientId) {
        return ResponseEntity.ok(ApiResponse.ok(ingredientService.getDetail(ingredientId)));
    }

    @PutMapping("/{ingredientId}")
    public ResponseEntity<ApiResponse<IngredientDetailResponse>> update(
            @PathVariable Long ingredientId, @Valid @RequestBody IngredientUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(ingredientService.update(ingredientId, request)));
    }

    @PostMapping("/{ingredientId}/aliases")
    public ResponseEntity<ApiResponse<IngredientAliasResponse>> addAlias(
            @PathVariable Long ingredientId, @Valid @RequestBody IngredientAliasCreateRequest request) {
        IngredientAliasResponse response = ingredientAliasService.add(ingredientId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @GetMapping("/{ingredientId}/aliases")
    public ResponseEntity<ApiResponse<List<IngredientAliasResponse>>> listAliases(@PathVariable Long ingredientId) {
        return ResponseEntity.ok(ApiResponse.ok(ingredientAliasService.list(ingredientId)));
    }

    @DeleteMapping("/{ingredientId}/aliases/{aliasId}")
    public ResponseEntity<Void> removeAlias(@PathVariable Long ingredientId, @PathVariable Long aliasId) {
        ingredientAliasService.remove(ingredientId, aliasId);
        return ResponseEntity.noContent().build();
    }
}
