package org.example.mieumonserver.domain.ocr.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.example.mieumonserver.domain.child.service.ChildService;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.repository.IngredientAliasRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
import org.example.mieumonserver.domain.ingredient.util.IngredientNameMatcher;
import org.example.mieumonserver.domain.ocr.dto.response.RawIngredientScanItemResponse;
import org.example.mieumonserver.domain.ocr.dto.response.RawIngredientScanResponse;
import org.example.mieumonserver.domain.ocr.dto.response.RawIngredientScanSummaryResponse;
import org.example.mieumonserver.domain.ocr.entity.MatchStatus;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScan;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScanItem;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanItemRepository;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanRepository;
import org.example.mieumonserver.domain.ocr.util.IngredientTextParser;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.example.mieumonserver.global.ocr.OcrClient;
import org.example.mieumonserver.global.storage.ImageStorage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional(readOnly = true)
public class RawIngredientScanService {

    private final ChildService childService;
    private final ImageStorage imageStorage;
    private final OcrClient ocrClient;
    private final RawIngredientScanRepository rawIngredientScanRepository;
    private final RawIngredientScanItemRepository rawIngredientScanItemRepository;
    private final IngredientRepository ingredientRepository;
    private final IngredientAliasRepository ingredientAliasRepository;

    public RawIngredientScanService(
            ChildService childService,
            ImageStorage imageStorage,
            OcrClient ocrClient,
            RawIngredientScanRepository rawIngredientScanRepository,
            RawIngredientScanItemRepository rawIngredientScanItemRepository,
            IngredientRepository ingredientRepository,
            IngredientAliasRepository ingredientAliasRepository) {
        this.childService = childService;
        this.imageStorage = imageStorage;
        this.ocrClient = ocrClient;
        this.rawIngredientScanRepository = rawIngredientScanRepository;
        this.rawIngredientScanItemRepository = rawIngredientScanItemRepository;
        this.ingredientRepository = ingredientRepository;
        this.ingredientAliasRepository = ingredientAliasRepository;
    }

    @Transactional
    public RawIngredientScanResponse create(Long userId, Long childId, MultipartFile image) {
        validateImage(image);
        if (childId != null) {
            childService.getChild(userId, childId);
        }

        String imageUrl = imageStorage.upload(image);
        String rawText = ocrClient.extractText(image);
        List<String> rawTexts = IngredientTextParser.parse(rawText);
        Map<String, Long> ingredientIdByText = buildIngredientIdLookup();

        RawIngredientScan scan = rawIngredientScanRepository.save(RawIngredientScan.builder()
                .userId(userId)
                .childId(childId)
                .imageUrl(imageUrl)
                .ocrRawText(rawText)
                .build());

        List<RawIngredientScanItem> items = new ArrayList<>();
        for (int i = 0; i < rawTexts.size(); i++) {
            String text = rawTexts.get(i);
            items.add(RawIngredientScanItem.builder()
                    .rawIngredientScan(scan)
                    .rawText(text)
                    .ingredientId(IngredientNameMatcher.find(ingredientIdByText, text))
                    .displayOrder(i)
                    .build());
        }
        rawIngredientScanItemRepository.saveAll(items);

        return toResponse(scan, items);
    }

    public RawIngredientScanResponse getScan(Long userId, Long scanId) {
        RawIngredientScan scan = getOwnedScan(userId, scanId);
        List<RawIngredientScanItem> items = rawIngredientScanItemRepository.findAllByRawIngredientScan(scan);
        return toResponse(scan, items);
    }

    public List<RawIngredientScanSummaryResponse> getMyScans(Long userId) {
        return rawIngredientScanRepository.findAllByUserId(userId).stream()
                .map(scan -> {
                    List<RawIngredientScanItem> items = rawIngredientScanItemRepository.findAllByRawIngredientScan(scan);
                    int matched = (int) items.stream()
                            .filter(item -> item.getMatchStatus() == MatchStatus.MATCHED)
                            .count();
                    return new RawIngredientScanSummaryResponse(
                            scan.getId(), scan.getImageUrl(), matched, items.size() - matched, scan.getCreatedAt());
                })
                .toList();
    }

    private RawIngredientScan getOwnedScan(Long userId, Long scanId) {
        RawIngredientScan scan = rawIngredientScanRepository
                .findById(scanId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "스캔을 찾을 수 없습니다."));
        if (!scan.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.ENTITY_NOT_FOUND, "스캔을 찾을 수 없습니다.");
        }
        return scan;
    }

    private RawIngredientScanResponse toResponse(RawIngredientScan scan, List<RawIngredientScanItem> items) {
        List<Long> matchedIngredientIds =
                items.stream().map(RawIngredientScanItem::getIngredientId).filter(Objects::nonNull).toList();
        Map<Long, String> ingredientNames = ingredientRepository.findAllById(matchedIngredientIds).stream()
                .collect(Collectors.toMap(Ingredient::getId, Ingredient::getName));

        List<RawIngredientScanItemResponse> itemResponses = items.stream()
                .map(item -> new RawIngredientScanItemResponse(
                        item.getId(),
                        item.getRawText(),
                        item.getIngredientId(),
                        item.getIngredientId() != null ? ingredientNames.get(item.getIngredientId()) : null,
                        item.getMatchStatus(),
                        item.getDisplayOrder()))
                .toList();

        return new RawIngredientScanResponse(
                scan.getId(), scan.getChildId(), scan.getImageUrl(), scan.getOcrRawText(), itemResponses, scan.getCreatedAt());
    }

    /**
     * 이름/별칭 → 성분 ID 맵. MVP 규모를 가정한 단순 조회(findAll 2회) — 성분 마스터 데이터가
     * 커지면 인덱스 조회로 바꿔야 할 지점이다.
     */
    private Map<String, Long> buildIngredientIdLookup() {
        Map<String, Long> lookup = new HashMap<>();
        ingredientRepository.findAll().forEach(ingredient -> lookup.put(ingredient.getName().trim(), ingredient.getId()));
        ingredientAliasRepository
                .findAll()
                .forEach(alias -> lookup.put(alias.getAliasName().trim(), alias.getIngredient().getId()));
        return lookup;
    }

    private void validateImage(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT_VALUE, "이미지가 필요합니다.");
        }
        String contentType = image.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new BusinessException(ErrorCode.INVALID_INPUT_VALUE, "이미지 파일만 업로드할 수 있습니다.");
        }
    }
}
