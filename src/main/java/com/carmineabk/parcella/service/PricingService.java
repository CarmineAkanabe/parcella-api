package com.carmineabk.parcella.service;

import com.carmineabk.parcella.config.PricingProperties;
import com.carmineabk.parcella.domain.enums.PackageSize;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class PricingService {

    private static final BigDecimal METERS_PER_KM = BigDecimal.valueOf(1000);

    private final PricingProperties properties;

    public PricingService(PricingProperties properties) {
        this.properties = properties;
    }

    public Quote quote(long distanceMeters, PackageSize size) {
        if (distanceMeters < 0) {
            throw new IllegalArgumentException("distanceMeters must be >= 0");
        }
        long distanceFee = properties.ratePerKm()
                .multiply(BigDecimal.valueOf(distanceMeters))
                .divide(METERS_PER_KM, 0, RoundingMode.HALF_UP)
                .longValueExact();
        long sizeModifier = properties.sizeModifiers().get(size);
        long baseFee = properties.baseFee();
        long total = Math.addExact(Math.addExact(baseFee, distanceFee), sizeModifier);
        return new Quote(distanceMeters, baseFee, distanceFee, sizeModifier, total);
    }

    public record Quote(long distanceMeters, long baseFee, long distanceFee, long sizeModifier, long total) {
    }
}