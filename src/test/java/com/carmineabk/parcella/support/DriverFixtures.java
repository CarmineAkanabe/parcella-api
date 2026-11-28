package com.carmineabk.parcella.support;

import com.carmineabk.parcella.domain.entity.Driver;
import com.carmineabk.parcella.domain.entity.Location;
import com.carmineabk.parcella.domain.entity.Vehicle;
import com.carmineabk.parcella.domain.enums.AvailabilityStatus;
import com.carmineabk.parcella.domain.enums.PackageSize;
import com.carmineabk.parcella.domain.enums.VehicleType;
import com.carmineabk.parcella.domain.enums.VerificationStatus;
import com.carmineabk.parcella.repository.LocationRepository;
import com.carmineabk.parcella.repository.UserRepository;
import com.carmineabk.parcella.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/** Builds real drivers and vehicles straight in the database (approval needs an admin and a license upload). */
@Component
@RequiredArgsConstructor
public class DriverFixtures {

    private static final GeometryFactory GF = new GeometryFactory(new PrecisionModel(), 4326);

    private final UserRepository users;
    private final LocationRepository locations;
    private final VehicleRepository vehicles;

    public Driver availableDriver(double lat, double lng, String rating, String trust, PackageSize vehicleSize) {
        Driver d = driver(lat, lng, VerificationStatus.APPROVED, AvailabilityStatus.AVAILABLE, rating, trust);
        vehicle(d, vehicleSize, true);
        return d;
    }

    public Driver driver(double lat, double lng, VerificationStatus verification,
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

    public void vehicle(Driver driver, PackageSize size, boolean active) {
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