package com.carmineabk.parcella;

import com.carmineabk.parcella.domain.entity.Customer;
import com.carmineabk.parcella.domain.entity.Delivery;
import com.carmineabk.parcella.domain.entity.Driver;
import com.carmineabk.parcella.domain.entity.Location;
import com.carmineabk.parcella.domain.enums.DeliveryStatus;
import com.carmineabk.parcella.domain.enums.PackageSize;
import com.carmineabk.parcella.repository.CustomerRepository;
import com.carmineabk.parcella.repository.DeliveryRepository;
import com.carmineabk.parcella.repository.DriverRepository;
import com.carmineabk.parcella.support.AuthTestHelper;
import com.carmineabk.parcella.support.AuthTestHelper.Session;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DeliveryReadFlowTest {

    private static final String DELIVERIES = "/api/v1/deliveries";
    private static final GeometryFactory GF = new GeometryFactory(new PrecisionModel(), 4326);

    @Autowired MockMvc mvc;
    @Autowired DeliveryRepository deliveries;
    @Autowired CustomerRepository customers;
    @Autowired DriverRepository drivers;

    private Session sender, receiver, outsider, driver;
    private Customer senderEntity, receiverEntity;
    private Driver driverEntity;

    @BeforeEach
    void setUp() throws Exception {
        sender = AuthTestHelper.register(mvc, "CUSTOMER");
        receiver = AuthTestHelper.register(mvc, "CUSTOMER");
        outsider = AuthTestHelper.register(mvc, "CUSTOMER");
        driver = AuthTestHelper.register(mvc, "DRIVER"); // a real login; approval is irrelevant for reading
        senderEntity = customers.findById(UUID.fromString(sender.id())).orElseThrow();
        receiverEntity = customers.findById(UUID.fromString(receiver.id())).orElseThrow();
        driverEntity = drivers.findById(UUID.fromString(driver.id())).orElseThrow();
    }

    private ResultActions as(Session s, String url, String... params) throws Exception {
        var request = get(url).header(AUTHORIZATION, "Bearer " + s.token());
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return mvc.perform(request);
    }

    private Delivery delivery(DeliveryStatus status, int secondsAgo) {
        Delivery d = new Delivery();
        d.setSender(senderEntity);
        d.setReceiver(receiverEntity);
        d.setDriver(driverEntity);
        d.setPickupLocation(location("Pickup"));
        d.setDestinationLocation(location("Destination"));
        d.setPackageDescription("Documents");
        d.setPackageSize(PackageSize.SMALL);
        d.setDeliveryFee(1500);
        d.setStatus(status);
        d.setPickupCode("123456");
        d.setDeliveryCode("654321");
        d.setCreatedAt(Instant.now().minusSeconds(secondsAgo));
        return deliveries.saveAndFlush(d);
    }

    private Location location(String address) {
        Location l = new Location();
        l.setAddress(address);
        l.setPoint(GF.createPoint(new Coordinate(10.0, 60.0)));
        return l;
    }

    private List<String> ids(String json) {
        return JsonPath.read(json, "$.items[*].id");
    }

    // ---- lists ----

    @Test
    void senderSeesEverythingNewestFirst() throws Exception {
        Delivery oldest = delivery(DeliveryStatus.DELIVERED, 300);
        Delivery middle = delivery(DeliveryStatus.ACCEPTED, 200);
        Delivery newest = delivery(DeliveryStatus.REQUESTED, 100);

        String json = as(sender, DELIVERIES).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(3))
                .andReturn().getResponse().getContentAsString();

        assertThat(ids(json)).containsExactly(newest.getId().toString(), middle.getId().toString(),
                oldest.getId().toString());
    }

    @Test
    void receiverAndDriverNeverSeeUnpaidDeliveries() throws Exception {
        delivery(DeliveryStatus.REQUESTED, 100);
        Delivery paid = delivery(DeliveryStatus.ACCEPTED, 200);

        for (String[] who : new String[][]{{"receiver", "R"}, {"driver", "D"}}) {
            Session s = who[1].equals("R") ? receiver : driver;
            String json = as(s, DELIVERIES, "as", who[1].equals("R") ? "receiver" : "driver")
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            assertThat(ids(json)).containsExactly(paid.getId().toString());
        }
    }

    @Test
    void roleDefaultsAndCaseInsensitiveAs() throws Exception {
        Delivery paid = delivery(DeliveryStatus.ACCEPTED, 100);

        // a driver with no "as" gets the driver view; a customer with "SENDER" works too
        assertThat(ids(as(driver, DELIVERIES).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString())).containsExactly(paid.getId().toString());
        as(sender, DELIVERIES, "as", "SENDER").andExpect(status().isOk()).andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void statusFilterAndEmptyIntersection() throws Exception {
        delivery(DeliveryStatus.REQUESTED, 100);
        Delivery accepted = delivery(DeliveryStatus.ACCEPTED, 200);

        assertThat(ids(as(sender, DELIVERIES, "status", "ACCEPTED").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString())).containsExactly(accepted.getId().toString());

        // the receiver may not see REQUESTED, so asking for it is an ordinary empty page
        as(receiver, DELIVERIES, "as", "receiver", "status", "REQUESTED")
                .andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void wrongRoleForTheViewIs403AndBadValuesAre422() throws Exception {
        as(sender, DELIVERIES, "as", "driver").andExpect(status().isForbidden());
        as(driver, DELIVERIES, "as", "sender").andExpect(status().isForbidden());
        as(sender, DELIVERIES, "as", "banana").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.as").exists());
        as(sender, DELIVERIES, "status", "FLYING").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.status").exists());
        as(sender, DELIVERIES, "page", "-1").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.page").exists());
    }

    @Test
    void pagingAndSizeClamp() throws Exception {
        delivery(DeliveryStatus.ACCEPTED, 100);
        delivery(DeliveryStatus.ACCEPTED, 200);
        delivery(DeliveryStatus.ACCEPTED, 300);

        as(sender, DELIVERIES, "size", "2").andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
        as(sender, DELIVERIES, "size", "500").andExpect(jsonPath("$.size").value(100));
    }

    @Test
    void adminSeesEverythingIncludingUnpaid() throws Exception {
        Delivery unpaid = delivery(DeliveryStatus.REQUESTED, 100);

        String json = mvc.perform(get(DELIVERIES).with(AuthTestHelper.admin()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(ids(json)).contains(unpaid.getId().toString());
    }

    // ---- single delivery ----

    @Test
    void eachPartySeesOnlyTheirOwnCode() throws Exception {
        Delivery paid = delivery(DeliveryStatus.ACCEPTED, 100);
        String url = DELIVERIES + "/" + paid.getId();

        as(sender, url).andExpect(status().isOk())
                .andExpect(jsonPath("$.pickupCode").value("123456"))
                .andExpect(jsonPath("$.deliveryCode").doesNotExist());
        as(receiver, url).andExpect(status().isOk())
                .andExpect(jsonPath("$.pickupCode").doesNotExist())
                .andExpect(jsonPath("$.deliveryCode").value("654321"));
        as(driver, url).andExpect(status().isOk())
                .andExpect(jsonPath("$.pickupCode").doesNotExist())
                .andExpect(jsonPath("$.deliveryCode").doesNotExist())
                .andExpect(jsonPath("$.driver.id").value(driver.id()));
        mvc.perform(get(url).with(AuthTestHelper.admin())).andExpect(status().isOk())
                .andExpect(jsonPath("$.pickupCode").doesNotExist())
                .andExpect(jsonPath("$.deliveryCode").doesNotExist());
    }

    @Test
    void unpaidDeliveryIsInvisibleToReceiverDriverAndStrangers() throws Exception {
        Delivery unpaid = delivery(DeliveryStatus.REQUESTED, 100);
        String url = DELIVERIES + "/" + unpaid.getId();

        as(sender, url).andExpect(status().isOk());
        as(receiver, url).andExpect(status().isNotFound());
        as(driver, url).andExpect(status().isNotFound());
        as(outsider, url).andExpect(status().isNotFound());
    }

    @Test
    void strangersAndUnknownIdsGet404() throws Exception {
        Delivery paid = delivery(DeliveryStatus.ACCEPTED, 100);

        as(outsider, DELIVERIES + "/" + paid.getId()).andExpect(status().isNotFound());
        as(sender, DELIVERIES + "/" + UUID.randomUUID()).andExpect(status().isNotFound());
    }

    @Test
    void tokenIsRequired() throws Exception {
        Delivery paid = delivery(DeliveryStatus.ACCEPTED, 100);

        mvc.perform(get(DELIVERIES)).andExpect(status().isUnauthorized());
        mvc.perform(get(DELIVERIES + "/" + paid.getId())).andExpect(status().isUnauthorized());
    }
}