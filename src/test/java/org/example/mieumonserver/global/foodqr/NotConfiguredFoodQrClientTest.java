package org.example.mieumonserver.global.foodqr;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.example.mieumonserver.global.exception.BusinessException;
import org.example.mieumonserver.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;

class NotConfiguredFoodQrClientTest {

    @Test
    void 호출하면_설정되지_않았다는_예외를_던진다() {
        NotConfiguredFoodQrClient client = new NotConfiguredFoodQrClient();

        assertThatThrownBy(() -> client.findByBarcode("8801234567890"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.EXTERNAL_API_UNAVAILABLE);
    }
}
