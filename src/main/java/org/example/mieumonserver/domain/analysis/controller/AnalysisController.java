package org.example.mieumonserver.domain.analysis.controller;

import org.example.mieumonserver.domain.analysis.dto.response.AnalysisResponse;
import org.example.mieumonserver.domain.analysis.service.AnalysisService;
import org.example.mieumonserver.global.common.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {

    private final AnalysisService analysisService;

    public AnalysisController(AnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<AnalysisResponse>> analyze(
            @AuthenticationPrincipal Long userId,
            @RequestParam Long childId,
            @RequestParam Long productId) {
        return ResponseEntity.ok(ApiResponse.ok(analysisService.analyze(userId, childId, productId)));
    }
}
