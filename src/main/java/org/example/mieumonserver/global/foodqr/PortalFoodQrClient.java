package org.example.mieumonserver.global.foodqr;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

/**
 * 식약처 푸드QR 포털(portal.foodqr.kr) 자체 OpenAPI 연동. {@code foodqr.vendor=portal}일 때만
 * 빈으로 등록된다.
 *
 * <p><b>기획서와 다른 점</b>: 기획서 v1 §11.3이 후보로 적어둔 data.go.kr(15143798)이 아니라,
 * 실제 발급받은 서비스키는 푸드QR 포털(foodqr.kr/openapi/service) 전용이다 — data.go.kr에
 * 호출하면 {@code SERVICE_KEY_IS_NOT_REGISTERED_ERROR}가 난다. 베이스 URL·파라미터명이 서로
 * 다르므로 혼동하지 않는다.
 *
 * <p><b>응답 파싱 주의</b>: {@code items.item}이 결과 0건이면 빈 문자열 {@code ""}, 1건이면
 * 객체, 다건이면 배열로 온다(포털 API의 XML→JSON 변환 특성) — Gemini 클라이언트처럼 고정된
 * record로 역직렬화할 수 없어 {@link JsonNode}로 받아 직접 정규화한다.
 */
@Component
@ConditionalOnProperty(name = "foodqr.vendor", havingValue = "portal")
public class PortalFoodQrClient implements FoodQrClient {

    private static final int PAGE_SIZE = 100;

    private final RestClient restClient;
    private final String accessKey;

    public PortalFoodQrClient(
            RestClient.Builder restClientBuilder,
            @Value("${foodqr.portal.base-url}") String baseUrl,
            @Value("${foodqr.portal.access-key}") String accessKey) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
        this.accessKey = accessKey;
    }

    @Override
    public Optional<FoodQrProduct> findByBarcode(String barcode) {
        String normalizedBarcode = normalize(barcode);

        List<JsonNode> listItems = items(call("/qr1001/F001", normalizedBarcode));
        if (listItems.isEmpty()) {
            return Optional.empty();
        }
        JsonNode listItem = listItems.get(0);

        List<JsonNode> ingredientItems = items(call("/qr1007/F007", normalizedBarcode));
        List<JsonNode> nutritionItems = items(call("/qr1008/F008", normalizedBarcode));
        List<JsonNode> allergyItems = items(call("/qr1009/F009", normalizedBarcode));

        String rawIngredientText =
                ingredientItems.isEmpty() ? null : stripHtml(ingredientItems.get(0).path("prvwCn").asString(null));

        List<String> allergens =
                allergyItems.stream().map(item -> item.path("algCsgMtrNm").asString(null)).toList();

        List<FoodQrNutrient> nutrients = nutritionItems.stream()
                .map(item -> new FoodQrNutrient(
                        item.path("nirwmtNm").asString(null),
                        decimal(item, "cta"),
                        item.path("igrdUcd").asString(null)))
                .toList();

        BigDecimal totalContent = nutritionItems.isEmpty() ? null : decimal(nutritionItems.get(0), "ntrtnIndctTct");
        String totalContentUnit =
                nutritionItems.isEmpty() ? null : nutritionItems.get(0).path("ntrtnIndctTcd").asString(null);

        // imrptNo(품목보고번호)는 기본정보(F001)가 아니라 영양성분(F008) 응답에만 들어 있다 —
        // 실제 응답으로 확인했다. 영양정보가 없는 제품도 있으므로 없으면 바코드로 폴백한다.
        String externalId = nutritionItems.isEmpty() ? null : nutritionItems.get(0).path("imrptNo").asString(null);
        if (externalId == null || externalId.isBlank()) {
            externalId = normalizedBarcode;
        }

        return Optional.of(new FoodQrProduct(
                listItem.path("prdctNm").asString(null),
                listItem.path("bzentyNm").asString(null),
                listItem.path("foodTypeCdNm").asString(null),
                externalId,
                rawIngredientText,
                allergens,
                nutrients,
                totalContent,
                totalContentUnit));
    }

    private JsonNode call(String servicePath, String barcode) {
        JsonNode root;
        try {
            root = restClient
                    .get()
                    .uri(uriBuilder -> uriBuilder
                            .path(servicePath)
                            .queryParam("accessKey", accessKey)
                            .queryParam("_type", "json")
                            .queryParam("numOfRows", PAGE_SIZE)
                            .queryParam("brcdNo", barcode)
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException e) {
            throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "푸드QR 조회에 실패했습니다.", e);
        }
        if (root == null) {
            throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "푸드QR 응답이 비어 있습니다.");
        }

        JsonNode header = root.path("response").path("header");
        if (!"0000".equals(header.path("resultCode").asString(""))) {
            String resultMsg = header.path("resultMsg").asString("알 수 없는 오류");
            throw new BusinessException(ErrorCode.INTERNAL_SERVER_ERROR, "푸드QR 조회에 실패했습니다: " + resultMsg);
        }
        return root.path("response").path("body");
    }

    /**
     * items.item은 결과 0건이면 빈 문자열, 1건이면 객체, 다건이면 배열로 온다 — 세 형태를
     * 전부 리스트로 정규화한다.
     */
    private List<JsonNode> items(JsonNode body) {
        JsonNode item = body.path("items").path("item");
        if (item.isMissingNode() || item.isNull() || item.isString()) {
            return List.of();
        }
        if (item.isArray()) {
            List<JsonNode> result = new ArrayList<>();
            item.forEach(result::add);
            return result;
        }
        return List.of(item);
    }

    /**
     * 숫자 필드를 안전하게 뽑는다. {@code decimalValue()}를 숫자가 아닌 노드(예: 문자열로
     * 내려온 값)에 그대로 쓰면 코어션 예외를 던져 {@link #call}의 {@code catch}로도 못 잡고
     * 요청 전체가 500이 된다 — 포털 API의 XML→JSON 변환이 필드 타입까지 들쭉날쭉할 수 있어
     * 숫자로 못 읽으면 예외 대신 이 필드만 판정 불가(null)로 건너뛴다.
     */
    private BigDecimal decimal(JsonNode item, String field) {
        JsonNode value = item.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        if (value.isNumber()) {
            return value.decimalValue();
        }
        String text = value.asString(null);
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String stripHtml(String html) {
        return html == null ? null : html.replaceAll("<[^>]+>", "").trim();
    }

    private String normalize(String barcode) {
        String digits = barcode.replaceAll("\\D", "");
        return digits.length() >= 14 ? digits : "0".repeat(14 - digits.length()) + digits;
    }
}
