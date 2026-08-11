package org.example.mieumonserver.domain.ocr.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.domain.child.service.ChildService;
import org.example.mieumonserver.domain.ingredient.entity.Ingredient;
import org.example.mieumonserver.domain.ingredient.entity.IngredientType;
import org.example.mieumonserver.domain.ingredient.repository.IngredientAliasRepository;
import org.example.mieumonserver.domain.ingredient.repository.IngredientRepository;
import org.example.mieumonserver.domain.ocr.dto.response.RawIngredientScanResponse;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScan;
import org.example.mieumonserver.domain.ocr.entity.RawIngredientScanItem;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanItemRepository;
import org.example.mieumonserver.domain.ocr.repository.RawIngredientScanRepository;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.example.mieumonserver.global.ocr.OcrClient;
import org.example.mieumonserver.global.storage.ImageStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class RawIngredientScanServiceTest {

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
    private IngredientRepository ingredientRepository;

    @Mock
    private IngredientAliasRepository ingredientAliasRepository;

    private RawIngredientScanService rawIngredientScanService;

    @BeforeEach
    void setUp() {
        rawIngredientScanService = new RawIngredientScanService(
                childService,
                imageStorage,
                ocrClient,
                rawIngredientScanRepository,
                rawIngredientScanItemRepository,
                ingredientRepository,
                ingredientAliasRepository);
    }

    @Test
    void 매칭과_미매칭이_섞인_스캔을_생성한다() {
        MockMultipartFile image = new MockMultipartFile("image", "raw.jpg", "image/jpeg", "data".getBytes());
        when(imageStorage.upload(image)).thenReturn("/uploads/raw.jpg");
        when(ocrClient.extractText(image)).thenReturn("정제수, 우유, XX농축액");
        Ingredient milk = ingredientOf(1L, "우유");
        when(ingredientRepository.findAll()).thenReturn(List.of(milk));
        when(ingredientAliasRepository.findAll()).thenReturn(List.of());
        when(rawIngredientScanRepository.save(any(RawIngredientScan.class))).thenAnswer(invocation -> {
            RawIngredientScan saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 100L);
            return saved;
        });
        when(ingredientRepository.findAllById(List.of(1L))).thenReturn(List.of(milk));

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
        MockMultipartFile image = new MockMultipartFile("image", "raw.jpg", "image/jpeg", "data".getBytes());
        when(imageStorage.upload(image)).thenReturn("/uploads/raw.jpg");
        when(ocrClient.extractText(image)).thenReturn("");
        when(ingredientRepository.findAll()).thenReturn(List.of());
        when(ingredientAliasRepository.findAll()).thenReturn(List.of());
        when(rawIngredientScanRepository.save(any(RawIngredientScan.class))).thenAnswer(invocation -> {
            RawIngredientScan saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 100L);
            return saved;
        });

        rawIngredientScanService.create(USER_ID, 5L, image);

        verify(childService).getChild(USER_ID, 5L);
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
        RawIngredientScanItem matched = RawIngredientScanItem.builder()
                .rawIngredientScan(scan)
                .rawText("우유")
                .ingredientId(1L)
                .displayOrder(0)
                .build();
        RawIngredientScanItem unmatched = RawIngredientScanItem.builder()
                .rawIngredientScan(scan)
                .rawText("XX농축액")
                .ingredientId(null)
                .displayOrder(1)
                .build();
        when(rawIngredientScanRepository.findAllByUserId(USER_ID)).thenReturn(List.of(scan));
        when(rawIngredientScanItemRepository.findAllByRawIngredientScan(scan)).thenReturn(List.of(matched, unmatched));

        var summaries = rawIngredientScanService.getMyScans(USER_ID);

        assertThat(summaries).hasSize(1);
        assertThat(summaries.get(0).matchedCount()).isEqualTo(1);
        assertThat(summaries.get(0).unmatchedCount()).isEqualTo(1);
    }

    private Ingredient ingredientOf(Long id, String name) {
        Ingredient ingredient =
                Ingredient.builder().name(name).type(IngredientType.ALLERGEN).build();
        ReflectionTestUtils.setField(ingredient, "id", id);
        return ingredient;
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
}
