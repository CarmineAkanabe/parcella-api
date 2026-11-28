package com.carmineabk.parcella.web.v1.dto.response;

import com.carmineabk.parcella.domain.entity.Driver;
import com.carmineabk.parcella.domain.entity.Location;
import com.carmineabk.parcella.domain.entity.User;
import com.carmineabk.parcella.domain.enums.AvailabilityStatus;
import com.carmineabk.parcella.domain.enums.VerificationStatus;
import com.carmineabk.parcella.web.v1.mapper.AvatarUrls;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID id, String role, String fullName, String email,
        String paymentPhoneNumber, String preferredContactNumber,
        LocationResponse registeredLocation, Instant createdAt, DriverInfo driver,
        String avatarUrl) {

    public record DriverInfo(
        VerificationStatus verificationStatus,
        AvailabilityStatus availabilityStatus,
        BigDecimal averageRating,
        BigDecimal trustScore,
        String verificationNote,
        boolean licenseUploaded) {}

    public static UserResponse from(User u) {
        Location loc = u.getRegisteredLocation();
        LocationResponse locationResponse = loc == null ? null
                : new LocationResponse(loc.getPoint().getY(), loc.getPoint().getX(), loc.getAddress());
        DriverInfo driverInfo = null;
        if (u instanceof Driver d) {
           driverInfo = new DriverInfo(d.getVerificationStatus(), d.getAvailabilityStatus(),
                d.getAverageRating(), d.getTrustScore(), d.getVerificationNote(), d.getLicenseImage() != null && !d.getLicenseImage().isBlank());
        }
        return new UserResponse(u.getId(), u.getRole().name(), u.getFullName(), u.getEmail(),
                u.getPaymentPhoneNumber(), u.getPreferredContactNumber(),
                locationResponse, u.getCreatedAt(), driverInfo, AvatarUrls.of(u.getId(), u.getAvatarImage()));
    }
}