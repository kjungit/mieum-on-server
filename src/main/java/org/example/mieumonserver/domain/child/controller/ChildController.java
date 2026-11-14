package org.example.mieumonserver.domain.child.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.example.mieumonserver.domain.child.dto.request.AllergyRegisterRequest;
import org.example.mieumonserver.domain.child.dto.request.ChildRegisterRequest;
import org.example.mieumonserver.domain.child.dto.request.ChildUpdateRequest;
import org.example.mieumonserver.domain.child.dto.response.ChildAllergyResponse;
import org.example.mieumonserver.domain.child.dto.response.ChildCautionIngredientResponse;
import org.example.mieumonserver.domain.child.dto.response.ChildResponse;
import org.example.mieumonserver.domain.child.service.ChildAllergyService;
import org.example.mieumonserver.domain.child.service.ChildCautionIngredientService;
import org.example.mieumonserver.domain.child.service.ChildService;
import org.example.mieumonserver.global.common.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/children")
public class ChildController {

    private final ChildService childService;
    private final ChildAllergyService childAllergyService;
    private final ChildCautionIngredientService childCautionIngredientService;

    public ChildController(
            ChildService childService,
            ChildAllergyService childAllergyService,
            ChildCautionIngredientService childCautionIngredientService) {
        this.childService = childService;
        this.childAllergyService = childAllergyService;
        this.childCautionIngredientService = childCautionIngredientService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ChildResponse>> register(
            @AuthenticationPrincipal Long userId, @Valid @RequestBody ChildRegisterRequest request) {
        ChildResponse response = childService.register(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ChildResponse>>> getMyChildren(@AuthenticationPrincipal Long userId) {
        return ResponseEntity.ok(ApiResponse.ok(childService.getMyChildren(userId)));
    }

    @GetMapping("/{childId}")
    public ResponseEntity<ApiResponse<ChildResponse>> getChild(
            @AuthenticationPrincipal Long userId, @PathVariable Long childId) {
        return ResponseEntity.ok(ApiResponse.ok(childService.getChild(userId, childId)));
    }

    @PutMapping("/{childId}")
    public ResponseEntity<ApiResponse<ChildResponse>> update(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long childId,
            @Valid @RequestBody ChildUpdateRequest request) {
        ChildResponse response = childService.update(userId, childId, request);
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @DeleteMapping("/{childId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Long userId, @PathVariable Long childId) {
        childService.delete(userId, childId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{childId}/allergies/{ingredientId}")
    public ResponseEntity<ApiResponse<ChildAllergyResponse>> upsertAllergy(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long childId,
            @PathVariable Long ingredientId,
            @Valid @RequestBody AllergyRegisterRequest request) {
        ChildAllergyResponse response = childAllergyService.upsert(userId, childId, ingredientId, request);
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @GetMapping("/{childId}/allergies")
    public ResponseEntity<ApiResponse<List<ChildAllergyResponse>>> getAllergies(
            @AuthenticationPrincipal Long userId, @PathVariable Long childId) {
        return ResponseEntity.ok(ApiResponse.ok(childAllergyService.getAllergies(userId, childId)));
    }

    @PostMapping("/{childId}/caution-ingredients/{ingredientId}")
    public ResponseEntity<ApiResponse<ChildCautionIngredientResponse>> addCautionIngredient(
            @AuthenticationPrincipal Long userId, @PathVariable Long childId, @PathVariable Long ingredientId) {
        ChildCautionIngredientResponse response = childCautionIngredientService.add(userId, childId, ingredientId);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @DeleteMapping("/{childId}/caution-ingredients/{ingredientId}")
    public ResponseEntity<Void> removeCautionIngredient(
            @AuthenticationPrincipal Long userId, @PathVariable Long childId, @PathVariable Long ingredientId) {
        childCautionIngredientService.remove(userId, childId, ingredientId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{childId}/caution-ingredients")
    public ResponseEntity<ApiResponse<List<ChildCautionIngredientResponse>>> getCautionIngredients(
            @AuthenticationPrincipal Long userId, @PathVariable Long childId) {
        return ResponseEntity.ok(ApiResponse.ok(childCautionIngredientService.list(userId, childId)));
    }
}
