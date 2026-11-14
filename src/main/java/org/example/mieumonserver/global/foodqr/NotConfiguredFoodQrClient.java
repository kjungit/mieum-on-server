package org.example.mieumonserver.global.foodqr;

import java.util.List;
import java.util.Optional;
import org.example.mieumonserver.global.exception.BusinessException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "foodqr.vendor", havingValue = "none", matchIfMissing = true)
public class NotConfiguredFoodQrClient implements FoodQrClient {

    @Override
    public Optional<FoodQrProduct> findByBarcode(String barcode) {
        throw BusinessException.notConfigured("푸드QR");
    }

    @Override
    public List<FoodQrCatalogItem> listCatalog() {
        throw BusinessException.notConfigured("푸드QR");
    }
}
