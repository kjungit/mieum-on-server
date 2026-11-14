package org.example.mieumonserver.global.foodqr;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.ResourceAccessException;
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
 * 객체, 다건이면 배열로 온다(포털 API의 XML→JSON 변환 특성) — OpenAI 클라이언트처럼 고정된
 * record로 역직렬화할 수 없어 {@link JsonNode}로 받아 직접 정규화한다.
 */
@Component
@ConditionalOnProperty(name = "foodqr.vendor", havingValue = "portal")
public class PortalFoodQrClient implements FoodQrClient {

    private static final int PAGE_SIZE = 100;
    private static final String LIST_PATH = "/qr1001/F001";
    // 전체가 2,500건 안팎(2026-10)이라 실제로는 25페이지쯤에서 끝난다. totalCount가 이상하게 오더라도
    // 무한히 돌지 않게 막는 안전장치다.
    private static final int MAX_CATALOG_PAGES = 1000;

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

        List<JsonNode> listItems = items(callByBarcode(LIST_PATH, normalizedBarcode));
        if (listItems.isEmpty()) {
            return Optional.empty();
        }
        JsonNode listItem = listItems.get(0);

        List<JsonNode> ingredientItems = items(callByBarcode("/qr1007/F007", normalizedBarcode));
        List<JsonNode> nutritionItems = items(callByBarcode("/qr1008/F008", normalizedBarcode));
        List<JsonNode> allergyItems = items(callByBarcode("/qr1009/F009", normalizedBarcode));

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
                totalContentUnit,
                date(listItem, "lastMdfcnDt")));
    }

    @Override
    public List<FoodQrCatalogItem> listCatalog() {
        List<FoodQrCatalogItem> catalog = new ArrayList<>();
        for (int pageNo = 1; pageNo <= MAX_CATALOG_PAGES; pageNo++) {
            JsonNode body = callPage(pageNo);
            List<JsonNode> pageItems = items(body);
            pageItems.stream()
                    .map(item -> new FoodQrCatalogItem(
                            item.path("brcdNo").asString(null),
                            item.path("prdctNm").asString(null),
                            item.path("bzentyNm").asString(null),
                            item.path("foodTypeCdNm").asString(null),
                            date(item, "lastMdfcnDt")))
                    .forEach(catalog::add);
            if (pageItems.size() < PAGE_SIZE || catalog.size() >= body.path("totalCount").asInt(0)) {
                break;
            }
        }
        return catalog;
    }

    private JsonNode callByBarcode(String servicePath, String barcode) {
        return call(servicePath, "brcdNo", barcode);
    }

    private JsonNode callPage(int pageNo) {
        return call(LIST_PATH, "pageNo", pageNo);
    }

    private String redactAccessKey(String message) {
        return message == null ? null : message.replace(accessKey, "***");
    }

    private JsonNode call(String servicePath, String paramName, Object paramValue) {
        JsonNode root;
        try {
            root = restClient
                    .get()
                    .uri(uriBuilder -> uriBuilder
                            .path(servicePath)
                            .queryParam("accessKey", accessKey)
                            .queryParam("_type", "json")
                            .queryParam("numOfRows", PAGE_SIZE)
                            .queryParam(paramName, paramValue)
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
        } catch (ResourceAccessException e) {
            // 연결 실패·타임아웃 메시지에는 accessKey가 든 전체 URL이 들어 있다 — 키를 지운 예외로 바꿔 던져 로그에 남지 않게 한다.
            throw BusinessException.externalApiFailure(
                    "푸드QR 조회에 실패했습니다.", new ResourceAccessException(redactAccessKey(e.getMessage())));
        } catch (RestClientException e) {
            throw BusinessException.externalApiFailure("푸드QR 조회에 실패했습니다.", e);
        }
        if (root == null) {
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR, "푸드QR 응답이 비어 있습니다.");
        }

        JsonNode header = root.path("response").path("header");
        if (!"0000".equals(header.path("resultCode").asString(""))) {
            String resultMsg = header.path("resultMsg").asString("알 수 없는 오류");
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR, "푸드QR 조회에 실패했습니다: " + resultMsg);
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

    /** {@code lastMdfcnDt}는 20251217 같은 숫자로 온다. 읽지 못하면 null — 동기화가 "바뀌었을 수 있음"으로 본다. */
    private LocalDate date(JsonNode item, String field) {
        String text = item.path(field).asString(null);
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim(), DateTimeFormatter.BASIC_ISO_DATE);
        } catch (DateTimeParseException e) {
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
