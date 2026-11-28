package com.carmineabk.parcella;

import com.carmineabk.parcella.service.DeliveryCodeGenerator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DeliveryCodeGeneratorTest {

    private final DeliveryCodeGenerator generator = new DeliveryCodeGenerator();

    @Test
    void codesAreSixDigitsAndDifferent() {
        for (int i = 0; i < 2_000; i++) {
            DeliveryCodeGenerator.Codes codes = generator.generate();
            assertThat(codes.pickup()).matches("\\d{6}");
            assertThat(codes.delivery()).matches("\\d{6}");
            assertThat(codes.pickup()).isNotEqualTo(codes.delivery());
        }
    }
}