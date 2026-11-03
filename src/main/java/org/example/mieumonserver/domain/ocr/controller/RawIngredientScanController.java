package org.example.mieumonserver.domain.ocr.controller;

import org.example.mieumonserver.domain.ocr.dto.response.RawIngredientScanResponse;
import org.example.mieumonserver.domain.ocr.dto.response.RawIngredientScanSummaryResponse;
import org.example.mieumonserver.domain.ocr.service.RawIngredientScanService;
import org.example.mieumonserver.global.common.ApiResponse;
import org.example.mieumonserver.global.common.SliceResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/ocr/scans")
public class RawIngredientScanController {

    private final RawIngredientScanService rawIngredientScanService;

    public RawIngredientScanController(RawIngredientScanService rawIngredientScanService) {
        this.rawIngredientScanService = rawIngredientScanService;
    }

    @PostMapping(consumes = "multipart/form-data")
    public ResponseEntity<ApiResponse<RawIngredientScanResponse>> create(
            @AuthenticationPrincipal Long userId,
            @RequestPart("image") MultipartFile image,
            @RequestParam(required = false) Long childId) {
        RawIngredientScanResponse response = rawIngredientScanService.create(userId, childId, image);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<SliceResponse<RawIngredientScanSummaryResponse>>> getMyScans(
            @AuthenticationPrincipal Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + SliceResponse.DEFAULT_SIZE) int size) {
        return ResponseEntity.ok(ApiResponse.ok(rawIngredientScanService.getMyScans(userId, page, size)));
    }

    @GetMapping("/{scanId}")
    public ResponseEntity<ApiResponse<RawIngredientScanResponse>> getScan(
            @AuthenticationPrincipal Long userId, @PathVariable Long scanId) {
        return ResponseEntity.ok(ApiResponse.ok(rawIngredientScanService.getScan(userId, scanId)));
    }
}
