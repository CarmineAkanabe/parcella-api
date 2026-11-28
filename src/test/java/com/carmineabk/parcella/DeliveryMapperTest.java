package com.carmineabk.parcella;

import com.carmineabk.parcella.domain.entity.Customer;
import com.carmineabk.parcella.domain.entity.Delivery;
import com.carmineabk.parcella.domain.entity.Driver;
import com.carmineabk.parcella.domain.entity.Location;
import com.carmineabk.parcella.domain.enums.DeliveryStatus;
import com.carmineabk.parcella.domain.enums.PackageSize;
import com.carmineabk.parcella.web.v1.dto.response.DeliveryResponse;
import com.carmineabk.parcella.web.v1.mapper.DeliveryMapperImpl;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DeliveryMapperTest {

    private static final GeometryFactory GF = new GeometryFactory(new PrecisionModel(), 4326);

    private final DeliveryMapperImpl mapper = new DeliveryMapperImpl();

    private final UUID senderId = UUID.randomUUID();
    private final UUID receiverId = UUID.randomUUID();
    private final UUID driverId = UUID.randomUUID();
    private final Delivery delivery = delivery();

    @Test
    void senderSeesOnlyThePickupCode() {
        DeliveryResponse r = mapper.toResponse(delivery, senderId);

        assertThat(r.pickupCode()).isEqualTo("123456");
        assertThat(r.deliveryCode()).isNull();
    }

    @Test
    void receiverSeesOnlyTheDeliveryCode() {
        DeliveryResponse r = mapper.toResponse(delivery, receiverId);

        assertThat(r.pickupCode()).isNull();
        assertThat(r.deliveryCode()).isEqualTo("654321");
    }

    @Test
    void driverAndStrangersSeeNoCodes() {
        for (UUID viewer : new UUID[]{driverId, UUID.randomUUID(), null}) {
            DeliveryResponse r = mapper.toResponse(delivery, viewer);
            assertThat(r.pickupCode()).isNull();
            assertThat(r.deliveryCode()).isNull();
        }
    }

    @Test
    void mapsPartiesLocationsAndSliceFourDefaults() {
        DeliveryResponse r = mapper.toResponse(delivery, senderId);

        assertThat(r.status()).isEqualTo(DeliveryStatus.REQUESTED);
        assertThat(r.deliveryFee()).isEqualTo(1500);
        assertThat(r.packageSize()).isEqualTo(PackageSize.MEDIUM);
        assertThat(r.paymentStatus()).isNull();
        assertThat(r.allowedActions()).isEmpty();
        assertThat(r.completedAt()).isNull();

        assertThat(r.sender().id()).isEqualTo(senderId);
        assertThat(r.sender().fullName()).isEqualTo("Sender");
        assertThat(r.receiver().id()).isEqualTo(receiverId);

        assertThat(r.driver().id()).isEqualTo(driverId);
        assertThat(r.driver().averageRating()).isEqualByComparingTo("4.5");
        assertThat(r.driver().avatarUrl()).startsWith("/users/" + driverId + "/avatar?v=");

        // lat and lng must not be swapped
        assertThat(r.pickup().lat()).isEqualTo(4.05);
        assertThat(r.pickup().lng()).isEqualTo(9.70);
        assertThat(r.pickup().address()).isEqualTo("Pickup street");
        assertThat(r.destination().lat()).isEqualTo(3.85);
        assertThat(r.destination().lng()).isEqualTo(11.50);
    }

    // ---- builders ----

    private Delivery delivery() {
        Customer sender = customer(senderId, "Sender");
        Customer receiver = customer(receiverId, "Receiver");

        Driver driver = new Driver();
        ReflectionTestUtils.setField(driver, "id", driverId);
        driver.setFullName("Driver");
        driver.setAverageRating(new BigDecimal("4.5"));
        driver.setTrustScore(new BigDecimal("88"));
        driver.setAvatarImage("avatars/" + driverId + "/" + UUID.randomUUID() + ".png");

        Delivery d = new Delivery();
        ReflectionTestUtils.setField(d, "id", UUID.randomUUID());
        d.setSender(sender);
        d.setReceiver(receiver);
        d.setDriver(driver);
        d.setPickupLocation(location(4.05, 9.70, "Pickup street"));
        d.setDestinationLocation(location(3.85, 11.50, "Destination street"));
        d.setPackageDescription("Documents");
        d.setPackageSize(PackageSize.MEDIUM);
        d.setDeliveryFee(1500);
        d.setStatus(DeliveryStatus.REQUESTED);
        d.setPickupCode("123456");
        d.setDeliveryCode("654321");
        return d;
    }

    private Customer customer(UUID id, String name) {
        Customer c = new Customer();
        ReflectionTestUtils.setField(c, "id", id);
        c.setFullName(name);
        return c;
    }

    private Location location(double lat, double lng, String address) {
        Location l = new Location();
        l.setAddress(address);
        l.setPoint(GF.createPoint(new Coordinate(lng, lat)));
        return l;
    }
}