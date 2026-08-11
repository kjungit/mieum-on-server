package org.example.mieumonserver.domain.activity.dto.response;

import java.time.LocalDateTime;
import org.example.mieumonserver.domain.product.dto.response.ProductSummaryResponse;

public record RecentViewResponse(Long id, ProductSummaryResponse product, LocalDateTime viewedAt) {}
