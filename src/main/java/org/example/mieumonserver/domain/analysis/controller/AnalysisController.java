package org.example.mieumonserver.domain.analysis.controller;

import java.util.List;
import org.example.mieumonserver.domain.analysis.dto.response.AiExplanationResponse;
import org.example.mieumonserver.domain.analysis.dto.response.AnalysisResponse;
import org.example.mieumonserver.domain.analysis.dto.response.ScanAnalysisResponse;
import org.example.mieumonserver.domain.analysis.service.AiExplanationService;
import org.example.mieumonserver.domain.analysis.service.AnalysisService;
import org.example.mieumonserver.domain.product.dto.response.ProductSummaryResponse;
import org.example.mieumonserver.global.common.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {

    private final AnalysisService analysisService;
    private final AiExplanationService aiExplanationService;

    public AnalysisController(AnalysisService analysisService, AiExplanationService aiExplanationService) {
        this.analysisService = analysisService;
        this.aiExplanationService = aiExplanationService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<AnalysisResponse>> analyze(
            @AuthenticationPrincipal Long userId,
            @RequestParam Long childId,
            @RequestParam Long productId) {
        return ResponseEntity.ok(ApiResponse.ok(analysisService.analyze(userId, childId, productId)));
    }

    /** 원재료 촬영 결과 분석. 스캔을 찍을 때 고른 아이와 다른 아이 기준으로도 분석할 수 있다. */
    @GetMapping("/scans/{scanId}")
    public ResponseEntity<ApiResponse<ScanAnalysisResponse>> analyzeScan(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long scanId,
            @RequestParam Long childId) {
        return ResponseEntity.ok(ApiResponse.ok(analysisService.analyzeScan(userId, childId, scanId)));
    }

    @GetMapping("/explanation")
    public ResponseEntity<ApiResponse<AiExplanationResponse>> explain(
            @AuthenticationPrincipal Long userId,
            @RequestParam Long childId,
            @RequestParam Long productId) {
        return ResponseEntity.ok(ApiResponse.ok(aiExplanationService.explain(userId, childId, productId)));
    }

    @GetMapping("/compare")
    public ResponseEntity<ApiResponse<List<AnalysisResponse>>> compare(
            @AuthenticationPrincipal Long userId,
            @RequestParam Long childId,
            @RequestParam List<Long> productIds) {
        return ResponseEntity.ok(ApiResponse.ok(analysisService.compare(userId, childId, productIds)));
    }

    @GetMapping("/alternatives")
    public ResponseEntity<ApiResponse<List<ProductSummaryResponse>>> alternatives(
            @AuthenticationPrincipal Long userId,
            @RequestParam Long childId,
            @RequestParam Long productId) {
        return ResponseEntity.ok(ApiResponse.ok(analysisService.recommendAlternatives(userId, childId, productId)));
    }
}
