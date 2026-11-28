package com.carmineabk.parcella.web.v1.dto.response;

import com.carmineabk.parcella.domain.enums.DeliveryStatus;
import com.carmineabk.parcella.domain.enums.PackageSize;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DeliveryResponse(
        UUID id,
        DeliveryStatus status,
        String paymentStatus,          // always null until slice 5
        String packageDescription,
        PackageSize packageSize,
        long deliveryFee,
        PartyResponse sender,
        PartyResponse receiver,
        DriverSummaryResponse driver,
        LocationResponse pickup,
        LocationResponse destination,
        String pickupCode,             // sender only
        String deliveryCode,           // receiver only
        List<String> allowedActions,   // always empty until slices 5 and 6
        Instant createdAt,
        Instant completedAt) {
}