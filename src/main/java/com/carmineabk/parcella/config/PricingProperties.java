package com.carmineabk.parcella.config;

import com.carmineabk.parcella.domain.enums.PackageSize;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.util.Map;

@ConfigurationProperties(prefix = "parcella.pricing")
public record PricingProperties(Long baseFee, BigDecimal ratePerKm, Map<PackageSize, Long> sizeModifiers) {

    public PricingProperties {
        if (baseFee == null || baseFee < 0) {
            throw new IllegalArgumentException("parcella.pricing.base-fee must be set and >= 0");
        }
        if (ratePerKm == null || ratePerKm.signum() < 0) {
            throw new IllegalArgumentException("parcella.pricing.rate-per-km must be set and >= 0");
        }
        if (sizeModifiers == null) {
            throw new IllegalArgumentException("parcella.pricing.size-modifiers must be set");
        }
        for (PackageSize size : PackageSize.values()) {
            Long modifier = sizeModifiers.get(size);
            if (modifier == null || modifier < 0) {
                throw new IllegalArgumentException(
                        "parcella.pricing.size-modifiers." + size + " must be set and >= 0");
            }
        }
        sizeModifiers = Map.copyOf(sizeModifiers);
    }
}