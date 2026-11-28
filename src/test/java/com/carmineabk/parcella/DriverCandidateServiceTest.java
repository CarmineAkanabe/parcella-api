package com.carmineabk.parcella;

import com.carmineabk.parcella.domain.enums.PackageSize;
import com.carmineabk.parcella.service.DriverCandidateService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DriverCandidateServiceTest {

    @Test
    void aVehicleMustBeAtLeastAsBigAsThePackage() {
        assertThat(DriverCandidateService.vehicleSizesFor(PackageSize.SMALL))
                .containsExactly("SMALL", "MEDIUM", "LARGE");
        assertThat(DriverCandidateService.vehicleSizesFor(PackageSize.MEDIUM))
                .containsExactly("MEDIUM", "LARGE");
        assertThat(DriverCandidateService.vehicleSizesFor(PackageSize.LARGE))
                .containsExactly("LARGE");
    }
}