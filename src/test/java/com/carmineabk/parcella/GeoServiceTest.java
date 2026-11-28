package com.carmineabk.parcella;

import com.carmineabk.parcella.service.GeoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class GeoServiceTest {

    @Autowired GeoService geo;

    @Test
    void samePointIsZero() {
        assertThat(geo.distanceMeters(3.8480, 11.5021, 3.8480, 11.5021)).isZero();
    }

    @Test
    void longitudeAndLatitudeAreNotSwapped() {
        // One degree of longitude at 60 degrees north is about 55.7 km.
        // If the arguments were swapped, PostGIS would measure one degree of latitude (about 111 km).
        long meters = geo.distanceMeters(60.0, 10.0, 60.0, 11.0);
        assertThat(meters).isBetween(55_000L, 56_500L);
    }

    @Test
    void oneDegreeOfLatitudeIsAbout111Km() {
        long meters = geo.distanceMeters(4.0, 11.5, 5.0, 11.5);
        assertThat(meters).isBetween(110_000L, 112_000L);
    }

    @Test
    void distanceIsSymmetric() {
        long ab = geo.distanceMeters(3.8480, 11.5021, 3.8667, 11.5174);
        long ba = geo.distanceMeters(3.8667, 11.5174, 3.8480, 11.5021);
        assertThat(ab).isEqualTo(ba).isPositive();
    }
}