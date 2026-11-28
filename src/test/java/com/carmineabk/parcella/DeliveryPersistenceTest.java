package com.carmineabk.parcella;

import com.carmineabk.parcella.domain.entity.Customer;
import com.carmineabk.parcella.domain.entity.Delivery;
import com.carmineabk.parcella.domain.entity.Driver;
import com.carmineabk.parcella.domain.entity.Location;
import com.carmineabk.parcella.domain.enums.AvailabilityStatus;
import com.carmineabk.parcella.domain.enums.DeliveryStatus;
import com.carmineabk.parcella.domain.enums.PackageSize;
import com.carmineabk.parcella.domain.enums.VerificationStatus;
import com.carmineabk.parcella.repository.DeliveryRepository;
import com.carmineabk.parcella.repository.LocationRepository;
import com.carmineabk.parcella.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.ActiveProfiles;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class DeliveryPersistenceTest {

    private static final GeometryFactory GF = new GeometryFactory(new PrecisionModel(), 4326);

    @Autowired DeliveryRepository deliveries;
    @Autowired UserRepository users;
    @Autowired LocationRepository locations;

    @Test
    void savesAndReloadsDeliveryWithParties() {
        Customer sender = users.save(customer());
        Customer receiver = users.save(customer());
        Driver driver = users.save(driver());

        Delivery saved = deliveries.save(delivery(sender, receiver, driver));

        Delivery loaded = deliveries.findWithPartiesById(saved.getId()).orElseThrow();
        assertThat(loaded.getSender().getId()).isEqualTo(sender.getId());
        assertThat(loaded.getReceiver().getId()).isEqualTo(receiver.getId());
        assertThat(loaded.getDriver().getId()).isEqualTo(driver.getId());
        assertThat(loaded.getPickupLocation().getAddress()).isEqualTo("Pickup street");
        assertThat(loaded.getDestinationLocation().getAddress()).isEqualTo("Destination street");
        assertThat(loaded.getStatus()).isEqualTo(DeliveryStatus.REQUESTED);
        assertThat(loaded.getCreatedAt()).isNotNull();
        assertThat(loaded.getVersion()).isZero();
    }

    @Test
    void databaseRejectsSenderEqualToReceiver() {
        Customer same = users.save(customer());
        Driver driver = users.save(driver());

        assertThatThrownBy(() -> deliveries.saveAndFlush(delivery(same, same, driver)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void unpaidDeliveryIsVisibleToSenderButNotToReceiver() {
        Customer sender = users.save(customer());
        Customer receiver = users.save(customer());
        Driver driver = users.save(driver());
        deliveries.save(delivery(sender, receiver, driver)); // status REQUESTED

        List<DeliveryStatus> everything = List.of(DeliveryStatus.values());
        List<DeliveryStatus> withoutUnpaid = Arrays.stream(DeliveryStatus.values())
                .filter(s -> s != DeliveryStatus.REQUESTED)
                .toList();

        assertThat(deliveries.findBySenderIdAndStatusIn(sender.getId(), everything, Pageable.ofSize(10)))
                .hasSize(1);
        assertThat(deliveries.findByReceiverIdAndStatusIn(receiver.getId(), withoutUnpaid, Pageable.ofSize(10)))
                .isEmpty();
        assertThat(deliveries.findByDriverIdAndStatusIn(driver.getId(), withoutUnpaid, Pageable.ofSize(10)))
                .isEmpty();
    }

    // ---- builders ----

    private Customer customer() {
        Customer c = new Customer();
        c.setFullName("Test Customer");
        c.setEmail("c-" + UUID.randomUUID() + "@test.local");
        c.setPasswordHash("x");
        c.setPaymentPhoneNumber("237677777777");
        c.setPreferredContactNumber("237677777777");
        // c.setRegisteredLocation(location("Home"));
        c.setRegisteredLocation(locations.save(location("Home")));
        return c;
    }

    private Driver driver() {
        Driver d = new Driver();
        d.setFullName("Test Driver");
        d.setEmail("d-" + UUID.randomUUID() + "@test.local");
        d.setPasswordHash("x");
        d.setPaymentPhoneNumber("237677777777");
        d.setPreferredContactNumber("237677777777");
        d.setRegisteredLocation(locations.save(location("Base")));
        d.setVerificationStatus(VerificationStatus.APPROVED);
        d.setAvailabilityStatus(AvailabilityStatus.AVAILABLE);
        return d;
    }

    private Location location(String address) {
        Location l = new Location();
        l.setAddress(address);
        l.setPoint(GF.createPoint(new Coordinate(9.7679, 4.0511))); // x = longitude, y = latitude
        return l;
    }

    private Delivery delivery(Customer sender, Customer receiver, Driver driver) {
        Delivery d = new Delivery();
        d.setSender(sender);
        d.setReceiver(receiver);
        d.setDriver(driver);
        d.setPickupLocation(location("Pickup street"));
        d.setDestinationLocation(location("Destination street"));
        d.setPackageDescription("Documents");
        d.setPackageSize(PackageSize.SMALL);
        d.setDeliveryFee(1500);
        d.setStatus(DeliveryStatus.REQUESTED);
        d.setPickupCode("123456");
        d.setDeliveryCode("654321");
        return d;
    }
}