package org.example.mieumonserver.global.foodqr;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "foodqr.vendor", havingValue = "none", matchIfMissing = true)
public class NotConfiguredFoodQrClient implements FoodQrClient {

    @Override
    public Optional<FoodQrProduct> findByBarcode(String barcode) {
        throw notConfigured();
    }

    @Override
    public List<FoodQrCatalogItem> listCatalog() {
        throw notConfigured();
    }

    private BusinessException notConfigured() {
        return new BusinessException(ErrorCode.EXTERNAL_API_UNAVAILABLE, "푸드QR 연동이 아직 설정되지 않았습니다.");
    }
}
