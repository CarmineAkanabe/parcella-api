package com.carmineabk.parcella.repository;

import java.math.BigDecimal;
import java.util.UUID;

/** Interface projection: Spring Data fills it from the aliased columns of the native query. */
public interface DriverCandidate {
    UUID getDriverId();
    String getFullName();
    String getAvatarImage();
    BigDecimal getAverageRating();
    BigDecimal getTrustScore();
    String getVehicleType();
    Double getDistanceMeters();
}