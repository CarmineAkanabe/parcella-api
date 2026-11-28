package com.carmineabk.parcella;

import com.carmineabk.parcella.config.PricingProperties;
import com.carmineabk.parcella.domain.enums.PackageSize;
import com.carmineabk.parcella.service.PricingService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PricingServiceTest {

    private static final Map<PackageSize, Long> MODIFIERS =
            Map.of(PackageSize.SMALL, 0L, PackageSize.MEDIUM, 300L, PackageSize.LARGE, 800L);

    private final PricingService pricing =
            new PricingService(new PricingProperties(500L, new BigDecimal("100"), MODIFIERS));

    @Test
    void zeroDistanceSmallCostsBaseFeeOnly() {
        assertThat(pricing.quote(0, PackageSize.SMALL).total()).isEqualTo(500);
    }

    @Test
    void oneKilometerSmall() {
        PricingService.Quote q = pricing.quote(1000, PackageSize.SMALL);
        assertThat(q.distanceFee()).isEqualTo(100);
        assertThat(q.total()).isEqualTo(600);
    }

    @Test
    void sizeModifierIsAdded() {
        assertThat(pricing.quote(5000, PackageSize.LARGE).total()).isEqualTo(500 + 500 + 800);
        assertThat(pricing.quote(5000, PackageSize.MEDIUM).sizeModifier()).isEqualTo(300);
    }

    @Test
    void distanceFeeRoundsHalfUp() {
        assertThat(pricing.quote(1234, PackageSize.SMALL).distanceFee()).isEqualTo(123); // 123.4
        assertThat(pricing.quote(1235, PackageSize.SMALL).distanceFee()).isEqualTo(124); // 123.5
    }

    @Test
    void negativeDistanceIsRejected() {
        assertThatThrownBy(() -> pricing.quote(-1, PackageSize.SMALL))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void configMissingASizeFailsFast() {
        assertThatThrownBy(() -> new PricingProperties(500L, new BigDecimal("100"),
                Map.of(PackageSize.SMALL, 0L, PackageSize.MEDIUM, 300L)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("LARGE");
    }
}