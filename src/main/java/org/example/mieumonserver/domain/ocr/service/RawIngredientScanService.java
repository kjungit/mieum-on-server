package org.example.mieumonserver.domain.ocr.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.example.mieumonserver.domain.child.service.ChildService;
import org.example.mieumonserver.domain.ingredient.service.IngredientService;
import org.example.mieumonserver.domain.ingredient.util.IngredientNameMatcher;
import org.example.mieumonserver.domain.ocr.dto.response.RawIngredientScanItemResponse;
import org.example.mieumonserver.domain.ocr.dto.response.RawIngredientScanResponse;
import org.example.mieumonserver.domain.ocr.dto.response.RawIngredientScanSummaryResponse;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScan;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScanItem;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanItemRepository;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanRepository;
import org.example.mieumonserver.domain.ocr.repository.ScanItemCount;
import org.example.mieumonserver.domain.ocr.util.IngredientTextParser;
import org.example.mieumonserver.global.common.SliceResponse;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.example.mieumonserver.global.ocr.OcrClient;
import org.example.mieumonserver.global.storage.ImageFormat;
import org.example.mieumonserver.global.storage.ImageStorage;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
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
    private final RawIngredientScanWriter rawIngredientScanWriter;
    private final IngredientService ingredientService;

    public RawIngredientScanService(
            ChildService childService,
            ImageStorage imageStorage,
            OcrClient ocrClient,
            RawIngredientScanRepository rawIngredientScanRepository,
            RawIngredientScanItemRepository rawIngredientScanItemRepository,
            RawIngredientScanWriter rawIngredientScanWriter,
            IngredientService ingredientService) {
        this.childService = childService;
        this.imageStorage = imageStorage;
        this.ocrClient = ocrClient;
        this.rawIngredientScanRepository = rawIngredientScanRepository;
        this.rawIngredientScanItemRepository = rawIngredientScanItemRepository;
        this.rawIngredientScanWriter = rawIngredientScanWriter;
        this.ingredientService = ingredientService;
    }

    /**
     * OCR·업로드는 외부 호출이라 수 초가 걸릴 수 있어, 그동안 DB 커넥션을 잡고 있지 않도록 트랜잭션
     * 밖에서 한다. DB 저장만 {@link RawIngredientScanWriter}의 트랜잭션으로 묶는다.
     *
     * <p>OCR을 업로드보다 먼저 하는 이유: OCR이 실패하면 저장할 스캔이 없으니 파일도 남기지 않는다.
     * 업로드 뒤 DB 저장이 실패하면 올린 파일을 지운다 — 어떤 스캔 행도 가리키지 않는 파일이 남는다.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public RawIngredientScanResponse create(Long userId, Long childId, MultipartFile image) {
        validateImage(image);
        if (childId != null) {
            childService.getChild(userId, childId);
        }

        String rawText = ocrClient.extractText(image);
        List<String> rawTexts = IngredientTextParser.parse(rawText);
        Map<String, Long> ingredientIdByText = ingredientService.ingredientIdLookup();

        String imageUrl = imageStorage.upload(image);
        RawIngredientScan scan = RawIngredientScan.builder()
                .userId(userId)
                .childId(childId)
                .imageUrl(imageUrl)
                .ocrRawText(rawText)
                .build();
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

        RawIngredientScan saved;
        try {
            saved = rawIngredientScanWriter.save(scan, items);
        } catch (RuntimeException e) {
            imageStorage.delete(imageUrl);
            throw e;
        }
        return toResponse(saved, items);
    }

    public RawIngredientScanResponse getScan(Long userId, Long scanId) {
        RawIngredientScan scan = getOwnedScan(userId, scanId);
        List<RawIngredientScanItem> items = rawIngredientScanItemRepository.findAllByRawIngredientScanOrderByDisplayOrderAsc(scan);
        return toResponse(scan, items);
    }

    /** 최근 스캔부터 준다(이전에는 순서가 정해져 있지 않았다 — 페이지를 나누려면 순서가 고정돼야 한다). */
    public SliceResponse<RawIngredientScanSummaryResponse> getMyScans(Long userId, int page, int size) {
        Slice<RawIngredientScan> slice = rawIngredientScanRepository.findByUserId(
                userId, SliceResponse.pageable(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id")));
        List<RawIngredientScan> scans = slice.getContent();
        if (scans.isEmpty()) {
            return SliceResponse.of(List.of(), slice.hasNext());
        }
        Map<Long, ScanItemCount> countsByScanId = rawIngredientScanItemRepository.countByScans(scans).stream()
                .collect(Collectors.toMap(ScanItemCount::getScanId, Function.identity()));
        return SliceResponse.from(slice, scan -> {
            // 항목이 하나도 분리되지 않은 스캔은 집계 결과에 행이 없다 — 0건으로 본다.
            ScanItemCount count = countsByScanId.get(scan.getId());
            int total = count != null ? (int) count.getTotalCount() : 0;
            int matched = count != null ? (int) count.getMatchedCount() : 0;
            return new RawIngredientScanSummaryResponse(
                    scan.getId(), scan.getImageUrl(), matched, total - matched, scan.getCreatedAt());
        });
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
        Map<Long, String> ingredientNames = ingredientService.getNamesByIds(matchedIngredientIds);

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

    private void validateImage(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT_VALUE, "이미지가 필요합니다.");
        }
        String contentType = image.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new BusinessException(ErrorCode.INVALID_INPUT_VALUE, "이미지 파일만 업로드할 수 있습니다.");
        }
        // Content-Type은 클라이언트가 정한 값이다. 실제 바이트가 이미지가 아니면 OCR 비용을 쓰기 전에 거른다.
        if (ImageFormat.detect(readHeader(image)) == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT_VALUE, "지원하지 않는 이미지 형식입니다. (JPEG, PNG, WebP, HEIC)");
        }
    }

    private static byte[] readHeader(MultipartFile image) {
        try (var in = image.getInputStream()) {
            return in.readNBytes(ImageFormat.HEADER_LENGTH);
        } catch (java.io.IOException e) {
            throw new BusinessException(ErrorCode.INVALID_INPUT_VALUE, "이미지를 읽을 수 없습니다.");
        }
    }
}
