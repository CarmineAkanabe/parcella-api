package com.carmineabk.parcella.web.v1.dto.response;

import com.carmineabk.parcella.domain.enums.VehicleType;

import java.math.BigDecimal;
import java.util.UUID;

public record DriverCandidateResponse(
        UUID driverId,
        String fullName,
        String avatarUrl,
        BigDecimal averageRating,
        BigDecimal trustScore,
        long distanceMeters,
        VehicleType vehicleType) {
}