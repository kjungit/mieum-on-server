package org.example.mieumonserver.domain.ocr.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.example.mieumonserver.domain.child.service.ChildService;
import org.example.mieumonserver.domain.ingredient.service.IngredientService;
import org.example.mieumonserver.domain.ocr.dto.response.RawIngredientScanResponse;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScan;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScanItem;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanItemRepository;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanRepository;
import org.example.mieumonserver.domain.ocr.repository.ScanItemCount;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.example.mieumonserver.global.ocr.OcrClient;
import org.example.mieumonserver.global.storage.ImageStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.SliceImpl;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class RawIngredientScanServiceTest {

    // 실제 JPEG 시그니처 — 서비스가 바이트로 이미지 형식을 확인한다(ImageFormat).
    private static final byte[] JPEG_BYTES = new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1};

    private static final Long USER_ID = 10L;

    @Mock
    private ChildService childService;

    @Mock
    private ImageStorage imageStorage;

    @Mock
    private OcrClient ocrClient;

    @Mock
    private RawIngredientScanRepository rawIngredientScanRepository;

    @Mock
    private RawIngredientScanItemRepository rawIngredientScanItemRepository;

    @Mock
    private IngredientService ingredientService;

    private RawIngredientScanService rawIngredientScanService;

    @BeforeEach
    void setUp() {
        rawIngredientScanService = new RawIngredientScanService(
                childService,
                imageStorage,
                ocrClient,
                rawIngredientScanRepository,
                rawIngredientScanItemRepository,
                new RawIngredientScanWriter(rawIngredientScanRepository, rawIngredientScanItemRepository),
                ingredientService);
    }

    @Test
    void 매칭과_미매칭이_섞인_스캔을_생성한다() {
        MockMultipartFile image = new MockMultipartFile("image", "raw.jpg", "image/jpeg", JPEG_BYTES);
        when(imageStorage.upload(image)).thenReturn("/uploads/raw.jpg");
        when(ocrClient.extractText(image)).thenReturn("정제수, 우유, XX농축액");
        when(ingredientService.ingredientIdLookup()).thenReturn(Map.of("우유", 1L));
        when(rawIngredientScanRepository.save(any(RawIngredientScan.class))).thenAnswer(invocation -> {
            RawIngredientScan saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 100L);
            return saved;
        });
        when(ingredientService.getNamesByIds(List.of(1L))).thenReturn(Map.of(1L, "우유"));

        RawIngredientScanResponse response = rawIngredientScanService.create(USER_ID, null, image);

        assertThat(response.items()).hasSize(3);
        assertThat(response.items().get(0).ingredientId()).isNull();
        assertThat(response.items().get(1).ingredientId()).isEqualTo(1L);
        assertThat(response.items().get(1).ingredientName()).isEqualTo("우유");
        assertThat(response.items().get(2).ingredientId()).isNull();
        verify(childService, never()).getChild(any(), any());
    }

    @Test
    void childId가_있으면_소유권을_검증한다() {
        MockMultipartFile image = new MockMultipartFile("image", "raw.jpg", "image/jpeg", JPEG_BYTES);
        when(imageStorage.upload(image)).thenReturn("/uploads/raw.jpg");
        when(ocrClient.extractText(image)).thenReturn("");
        when(ingredientService.ingredientIdLookup()).thenReturn(Map.of());
        when(rawIngredientScanRepository.save(any(RawIngredientScan.class))).thenAnswer(invocation -> {
            RawIngredientScan saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 100L);
            return saved;
        });

        rawIngredientScanService.create(USER_ID, 5L, image);

        verify(childService).getChild(USER_ID, 5L);
    }

    @Test
    void OCR이_실패하면_이미지를_업로드하지_않는다() {
        MockMultipartFile image = new MockMultipartFile("image", "raw.jpg", "image/jpeg", JPEG_BYTES);
        when(ocrClient.extractText(image))
                .thenThrow(new BusinessException(ErrorCode.EXTERNAL_API_ERROR, "OCR 실패"));

        assertThatThrownBy(() -> rawIngredientScanService.create(USER_ID, null, image))
                .isInstanceOf(BusinessException.class);
        verify(imageStorage, never()).upload(any());
    }

    @Test
    void 업로드_후_DB_저장이_실패하면_올린_이미지를_지운다() {
        MockMultipartFile image = new MockMultipartFile("image", "raw.jpg", "image/jpeg", JPEG_BYTES);
        when(ocrClient.extractText(image)).thenReturn("우유");
        when(ingredientService.ingredientIdLookup()).thenReturn(Map.of());
        when(imageStorage.upload(image)).thenReturn("/uploads/raw.jpg");
        when(rawIngredientScanRepository.save(any(RawIngredientScan.class)))
                .thenThrow(new DataIntegrityViolationException("저장 실패"));

        assertThatThrownBy(() -> rawIngredientScanService.create(USER_ID, null, image))
                .isInstanceOf(DataIntegrityViolationException.class);
        verify(imageStorage).delete("/uploads/raw.jpg");
    }

    @Test
    void 빈_이미지는_생성에_실패한다() {
        MockMultipartFile empty = new MockMultipartFile("image", "raw.jpg", "image/jpeg", new byte[0]);

        assertThatThrownBy(() -> rawIngredientScanService.create(USER_ID, null, empty))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT_VALUE);
    }

    @Test
    void 이미지가_아닌_파일은_생성에_실패한다() {
        MockMultipartFile notImage = new MockMultipartFile("image", "raw.txt", "text/plain", "data".getBytes());

        assertThatThrownBy(() -> rawIngredientScanService.create(USER_ID, null, notImage))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT_VALUE);
    }

    @Test
    void 본인_소유가_아닌_스캔_조회는_실패한다() {
        RawIngredientScan scan = scanOf(1L, 999L);
        when(rawIngredientScanRepository.findById(1L)).thenReturn(Optional.of(scan));

        assertThatThrownBy(() -> rawIngredientScanService.getScan(USER_ID, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ENTITY_NOT_FOUND);
    }

    @Test
    void 내_스캔_목록에서_매칭_미매칭_개수를_센다() {
        RawIngredientScan scan = scanOf(1L, USER_ID);
        RawIngredientScan emptyScan = scanOf(2L, USER_ID);
        when(rawIngredientScanRepository.findByUserId(eq(USER_ID), any(Pageable.class)))
                .thenAnswer(invocation -> new SliceImpl<>(List.of(scan, emptyScan), invocation.getArgument(1), false));
        when(rawIngredientScanItemRepository.countByScans(List.of(scan, emptyScan)))
                .thenReturn(List.of(countOf(1L, 2, 1)));

        var summaries = rawIngredientScanService.getMyScans(USER_ID, 0, 20).items();

        assertThat(summaries).hasSize(2);
        assertThat(summaries.get(0).matchedCount()).isEqualTo(1);
        assertThat(summaries.get(0).unmatchedCount()).isEqualTo(1);
        // 분리된 항목이 없는 스캔은 집계 결과에 행이 없어도 0건으로 나와야 한다.
        assertThat(summaries.get(1).matchedCount()).isZero();
        assertThat(summaries.get(1).unmatchedCount()).isZero();
    }

    @Test
    void 스캔이_없으면_집계_쿼리를_날리지_않는다() {
        when(rawIngredientScanRepository.findByUserId(eq(USER_ID), any(Pageable.class)))
                .thenAnswer(invocation -> new SliceImpl<>(List.of(), invocation.getArgument(1), false));

        assertThat(rawIngredientScanService.getMyScans(USER_ID, 0, 20).items()).isEmpty();
        verify(rawIngredientScanItemRepository, never()).countByScans(any());
    }

    private ScanItemCount countOf(Long scanId, long total, long matched) {
        return new ScanItemCount() {
            @Override
            public Long getScanId() {
                return scanId;
            }

            @Override
            public long getTotalCount() {
                return total;
            }

            @Override
            public long getMatchedCount() {
                return matched;
            }
        };
    }

    private RawIngredientScan scanOf(Long id, Long userId) {
        RawIngredientScan scan = RawIngredientScan.builder()
                .userId(userId)
                .childId(null)
                .imageUrl("/uploads/raw.jpg")
                .ocrRawText("우유")
                .build();
        ReflectionTestUtils.setField(scan, "id", id);
        return scan;
    }

    @Test
    void Content_Type이_이미지여도_실제_바이트가_이미지가_아니면_거부한다() {
        MockMultipartFile html = new MockMultipartFile("image", "raw.jpg", "image/jpeg", "<html>x</html>".getBytes());

        assertThatThrownBy(() -> rawIngredientScanService.create(USER_ID, null, html))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT_VALUE);
        verify(ocrClient, never()).extractText(any());
    }
}
