package org.example.mieumonserver.domain.activity.controller;

import java.util.List;
import org.example.mieumonserver.domain.activity.dto.response.RecentViewResponse;
import org.example.mieumonserver.domain.activity.service.RecentViewService;
import org.example.mieumonserver.global.common.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recent-views")
public class RecentViewController {

    private final RecentViewService recentViewService;

    public RecentViewController(RecentViewService recentViewService) {
        this.recentViewService = recentViewService;
    }

    @PutMapping("/{productId}")
    public ResponseEntity<ApiResponse<RecentViewResponse>> upsert(
            @AuthenticationPrincipal Long userId, @PathVariable Long productId) {
        return ResponseEntity.ok(ApiResponse.ok(recentViewService.upsert(userId, productId)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<RecentViewResponse>>> list(@AuthenticationPrincipal Long userId) {
        return ResponseEntity.ok(ApiResponse.ok(recentViewService.list(userId)));
    }
}
