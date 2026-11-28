package com.carmineabk.parcella.web.v1.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record DriverSummaryResponse(UUID id, String fullName, String avatarUrl,
                                    BigDecimal averageRating, BigDecimal trustScore) {
}