package org.example.mieumonserver.domain.activity.controller;

import java.util.List;
import org.example.mieumonserver.domain.activity.dto.response.FavoriteResponse;
import org.example.mieumonserver.domain.activity.service.FavoriteService;
import org.example.mieumonserver.global.common.ApiResponse;
import org.example.mieumonserver.global.common.SliceResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/favorites")
public class FavoriteController {

    private final FavoriteService favoriteService;

    public FavoriteController(FavoriteService favoriteService) {
        this.favoriteService = favoriteService;
    }

    @PostMapping("/{productId}")
    public ResponseEntity<ApiResponse<FavoriteResponse>> add(
            @AuthenticationPrincipal Long userId, @PathVariable Long productId) {
        FavoriteResponse response = favoriteService.add(userId, productId);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<Void> remove(@AuthenticationPrincipal Long userId, @PathVariable Long productId) {
        favoriteService.remove(userId, productId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<ApiResponse<SliceResponse<FavoriteResponse>>> list(
            @AuthenticationPrincipal Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + SliceResponse.DEFAULT_SIZE) int size) {
        return ResponseEntity.ok(ApiResponse.ok(favoriteService.list(userId, page, size)));
    }

    @GetMapping("/product-ids")
    public ResponseEntity<ApiResponse<List<Long>>> listProductIds(@AuthenticationPrincipal Long userId) {
        return ResponseEntity.ok(ApiResponse.ok(favoriteService.listProductIds(userId)));
    }
}
