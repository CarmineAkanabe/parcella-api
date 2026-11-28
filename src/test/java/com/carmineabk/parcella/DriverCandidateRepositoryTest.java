package com.carmineabk.parcella;

import com.carmineabk.parcella.domain.entity.Driver;
import com.carmineabk.parcella.domain.entity.Location;
import com.carmineabk.parcella.domain.entity.Vehicle;
import com.carmineabk.parcella.domain.enums.AvailabilityStatus;
import com.carmineabk.parcella.domain.enums.CandidateSort;
import com.carmineabk.parcella.domain.enums.PackageSize;
import com.carmineabk.parcella.domain.enums.VehicleType;
import com.carmineabk.parcella.domain.enums.VerificationStatus;
import com.carmineabk.parcella.repository.DriverCandidate;
import com.carmineabk.parcella.repository.DriverCandidateRepository;
import com.carmineabk.parcella.repository.LocationRepository;
import com.carmineabk.parcella.repository.UserRepository;
import com.carmineabk.parcella.repository.VehicleRepository;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DriverCandidateRepositoryTest {

    private static final GeometryFactory GF = new GeometryFactory(new PrecisionModel(), 4326);
    private static final double LAT = 60.0;
    private static final double LNG = 10.0;
    private static final List<PackageSize> ALL = List.of(PackageSize.values());
    private static final int BIG_PAGE = 1000;

    @Autowired DriverCandidateRepository candidates;
    @Autowired UserRepository users;
    @Autowired LocationRepository locations;
    @Autowired VehicleRepository vehicles;

    // 0.01 degree of latitude is about 1.11 km, so these sit at about 1.1, 2.2 and 3.3 km from the pickup.
    private Driver d1, d2, d3;

    private void seedThreeDrivers() {
        d1 = driver(60.01, 10.0, VerificationStatus.APPROVED, AvailabilityStatus.AVAILABLE, "4.0", "80");
        vehicle(d1, PackageSize.MEDIUM, true);
        d2 = driver(60.02, 10.0, VerificationStatus.APPROVED, AvailabilityStatus.AVAILABLE, "5.0", "60");
        vehicle(d2, PackageSize.LARGE, true);
        d3 = driver(60.03, 10.0, VerificationStatus.APPROVED, AvailabilityStatus.AVAILABLE, "3.0", "90");
        vehicle(d3, PackageSize.SMALL, true);
    }

    private Page<DriverCandidate> page(CandidateSort sort, List<PackageSize> sizes, double radius, int pageIndex, int size) {
        List<String> names = sizes.stream().map(Enum::name).toList();
        PageRequest pageable = PageRequest.of(pageIndex, size);
        return switch (sort) {
            case DISTANCE -> candidates.findByDistance(LAT, LNG, names, radius, pageable);
            case RATING -> candidates.findByRating(LAT, LNG, names, radius, pageable);
            case TRUST -> candidates.findByTrust(LAT, LNG, names, radius, pageable);
        };
    }

    private List<UUID> ids(Page<DriverCandidate> page) {
        return page.getContent().stream().map(DriverCandidate::getDriverId).toList();
    }

    private List<UUID> mineOnly(Page<DriverCandidate> page) {
        List<UUID> mine = List.of(d1.getId(), d2.getId(), d3.getId());
        return ids(page).stream().filter(mine::contains).toList();
    }

    @Test
    void returnsEligibleDriversWithDistanceAndVehicleType() {
        seedThreeDrivers();

        Page<DriverCandidate> result = page(CandidateSort.DISTANCE, ALL, 10_000, 0, BIG_PAGE);

        assertThat(mineOnly(result)).containsExactly(d1.getId(), d2.getId(), d3.getId());
        DriverCandidate first = result.getContent().stream()
                .filter(r -> r.getDriverId().equals(d1.getId())).findFirst().orElseThrow();
        assertThat(first.getDistanceMeters()).isBetween(1_000.0, 1_250.0);
        assertThat(first.getVehicleType()).isEqualTo("CAR");
        assertThat(first.getFullName()).isNotBlank();
        assertThat(first.getAverageRating()).isEqualByComparingTo("4.0");
    }

    @Test
    void excludesPendingOfflineBusyNoActiveVehicleAndOutOfRadius() {
        seedThreeDrivers();
        Driver pending = driver(60.01, 10.0, VerificationStatus.PENDING, AvailabilityStatus.AVAILABLE, "4", "80");
        vehicle(pending, PackageSize.LARGE, true);
        Driver offline = driver(60.01, 10.0, VerificationStatus.APPROVED, AvailabilityStatus.OFFLINE, "4", "80");
        vehicle(offline, PackageSize.LARGE, true);
        Driver busy = driver(60.01, 10.0, VerificationStatus.APPROVED, AvailabilityStatus.BUSY, "4", "80");
        vehicle(busy, PackageSize.LARGE, true);
        Driver inactiveVehicle = driver(60.01, 10.0, VerificationStatus.APPROVED, AvailabilityStatus.AVAILABLE, "4", "80");
        vehicle(inactiveVehicle, PackageSize.LARGE, false);
        Driver far = driver(60.5, 10.0, VerificationStatus.APPROVED, AvailabilityStatus.AVAILABLE, "4", "80"); // about 55 km
        vehicle(far, PackageSize.LARGE, true);

        List<UUID> ids = ids(page(CandidateSort.DISTANCE, ALL, 10_000, 0, BIG_PAGE));

        assertThat(ids).contains(d1.getId(), d2.getId(), d3.getId());
        assertThat(ids).doesNotContain(pending.getId(), offline.getId(), busy.getId(),
                inactiveVehicle.getId(), far.getId());
    }

    @Test
    void vehicleSizeListFiltersDrivers() {
        seedThreeDrivers();

        assertThat(mineOnly(page(CandidateSort.DISTANCE, List.of(PackageSize.LARGE), 10_000, 0, BIG_PAGE)))
                .containsExactly(d2.getId());
        assertThat(mineOnly(page(CandidateSort.DISTANCE, List.of(PackageSize.MEDIUM, PackageSize.LARGE), 10_000, 0, BIG_PAGE)))
                .containsExactly(d1.getId(), d2.getId());
    }

    @Test
    void radiusIsRespected() {
        seedThreeDrivers();

        assertThat(mineOnly(page(CandidateSort.DISTANCE, ALL, 2_000, 0, BIG_PAGE)))
                .containsExactly(d1.getId()); // d2 is about 2.2 km away
    }

    @Test
    void sortsByRatingTrustAndDistance() {
        seedThreeDrivers();

        assertThat(mineOnly(page(CandidateSort.DISTANCE, ALL, 10_000, 0, BIG_PAGE)))
                .containsExactly(d1.getId(), d2.getId(), d3.getId());
        assertThat(mineOnly(page(CandidateSort.RATING, ALL, 10_000, 0, BIG_PAGE)))
                .containsExactly(d2.getId(), d1.getId(), d3.getId()); // 5.0, 4.0, 3.0
        assertThat(mineOnly(page(CandidateSort.TRUST, ALL, 10_000, 0, BIG_PAGE)))
                .containsExactly(d3.getId(), d1.getId(), d2.getId()); // 90, 80, 60
    }

    @Test
    void pagingSlicesTheSameOrderingAndTotalsMatch() {
        seedThreeDrivers();
        Driver d4 = driver(60.04, 10.0, VerificationStatus.APPROVED, AvailabilityStatus.AVAILABLE, "2.0", "50");
        vehicle(d4, PackageSize.LARGE, true);

        Page<DriverCandidate> full = page(CandidateSort.DISTANCE, ALL, 10_000, 0, BIG_PAGE);
        Page<DriverCandidate> first = page(CandidateSort.DISTANCE, ALL, 10_000, 0, 2);
        Page<DriverCandidate> second = page(CandidateSort.DISTANCE, ALL, 10_000, 1, 2);

        List<UUID> fullIds = ids(full);
        assertThat(ids(first)).isEqualTo(fullIds.subList(0, 2));
        assertThat(ids(second)).isEqualTo(fullIds.subList(2, Math.min(4, fullIds.size())));
        assertThat(first.getTotalElements()).isEqualTo(fullIds.size());
    }

    // ---- builders ----

    private Driver driver(double lat, double lng, VerificationStatus verification,
                          AvailabilityStatus availability, String rating, String trust) {
        Driver d = new Driver();
        d.setFullName("Driver " + UUID.randomUUID());
        d.setEmail("d-" + UUID.randomUUID() + "@test.local");
        d.setPasswordHash("x");
        d.setPaymentPhoneNumber("237677777777");
        d.setPreferredContactNumber("237677777777");
        d.setRegisteredLocation(locations.saveAndFlush(location(lat, lng)));
        d.setVerificationStatus(verification);
        d.setAvailabilityStatus(availability);
        d.setAverageRating(new BigDecimal(rating));
        d.setTrustScore(new BigDecimal(trust));
        return users.saveAndFlush(d);
    }

    private void vehicle(Driver driver, PackageSize size, boolean active) {
        Vehicle v = new Vehicle();
        v.setDriver(driver);
        v.setType(VehicleType.CAR);
        v.setPlateNumber("T" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase());
        v.setMaxPackageSize(size);
        v.setActive(active);
        vehicles.saveAndFlush(v);
    }

    private Location location(double lat, double lng) {
        Location l = new Location();
        l.setAddress("Test");
        l.setPoint(GF.createPoint(new Coordinate(lng, lat))); // x = longitude, y = latitude
        return l;
    }
}