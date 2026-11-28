package com.carmineabk.parcella;

import com.carmineabk.parcella.domain.entity.Driver;
import com.carmineabk.parcella.domain.enums.AvailabilityStatus;
import com.carmineabk.parcella.domain.enums.PackageSize;
import com.carmineabk.parcella.domain.enums.VerificationStatus;
import com.carmineabk.parcella.support.AuthTestHelper;
import com.carmineabk.parcella.support.AuthTestHelper.Session;
import com.carmineabk.parcella.support.DriverFixtures;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DeliveryCreateFlowTest {

    private static final String DELIVERIES = "/api/v1/deliveries";

    @Autowired MockMvc mvc;
    @Autowired DriverFixtures fixtures;

    private Session sender;
    private Session receiver;
    private Driver driver;

    @BeforeEach
    void setUp() throws Exception {
        sender = AuthTestHelper.register(mvc, "CUSTOMER");
        receiver = AuthTestHelper.register(mvc, "CUSTOMER");
        driver = fixtures.availableDriver(60.01, 10.0, "4.0", "80", PackageSize.MEDIUM);
    }

    private String body(Object receiverId, Object driverId, String size) {
        return """
                {"pickup":{"lat":60.0,"lng":10.0,"address":"Pickup street"},
                 "destination":{"lat":60.0,"lng":10.5,"address":"Destination street"},
                 "packageDescription":"Documents","packageSize":"%s",
                 "receiverId":"%s","driverId":"%s"}
                """.formatted(size, receiverId, driverId);
    }

    private org.springframework.test.web.servlet.ResultActions create(String token, String json) throws Exception {
        return mvc.perform(post(DELIVERIES).header(AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void createsRequestedDeliveryAndShowsOnlyThePickupCodeToTheSender() throws Exception {
        String quote = mvc.perform(post(DELIVERIES + "/quote").header(AUTHORIZATION, "Bearer " + sender.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pickup":{"lat":60.0,"lng":10.0,"address":"A"},
                                 "destination":{"lat":60.0,"lng":10.5,"address":"B"},
                                 "packageSize":"SMALL"}
                                """))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long quoted = ((Number) JsonPath.read(quote, "$.total")).longValue();

        String json = create(sender.token(), body(receiver.id(), driver.getId(), "SMALL"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("REQUESTED"))
                .andExpect(jsonPath("$.paymentStatus").doesNotExist())
                .andExpect(jsonPath("$.allowedActions").isEmpty())
                .andExpect(jsonPath("$.deliveryCode").doesNotExist())
                .andExpect(jsonPath("$.sender.id").value(sender.id()))
                .andExpect(jsonPath("$.receiver.id").value(receiver.id()))
                .andExpect(jsonPath("$.driver.id").value(driver.getId().toString()))
                .andExpect(jsonPath("$.pickup.lat").value(60.0))
                .andExpect(jsonPath("$.pickup.lng").value(10.0))
                .andExpect(jsonPath("$.destination.lng").value(10.5))
                .andExpect(jsonPath("$.packageSize").value("SMALL"))
                .andReturn().getResponse().getContentAsString();

        assertThat((String) JsonPath.read(json, "$.pickupCode")).matches("\\d{6}");
        assertThat(((Number) JsonPath.read(json, "$.deliveryFee")).longValue()).isEqualTo(quoted);
    }

    @Test
    void receiverCannotBeTheSender() throws Exception {
        create(sender.token(), body(sender.id(), driver.getId(), "SMALL"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.receiverId").exists());
    }

    @Test
    void receiverMustBeAnExistingCustomer() throws Exception {
        create(sender.token(), body(UUID.randomUUID(), driver.getId(), "SMALL"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.receiverId").exists());

        // a driver's id is not a customer
        create(sender.token(), body(driver.getId(), driver.getId(), "SMALL"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.receiverId").exists());
    }

    @Test
    void driverMustExistAndBeADriver() throws Exception {
        create(sender.token(), body(receiver.id(), UUID.randomUUID(), "SMALL"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.driverId").exists());

        // a customer's id is not a driver
        create(sender.token(), body(receiver.id(), receiver.id(), "SMALL"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.driverId").exists());
    }

    @Test
    void ineligibleDriversAre409() throws Exception {
        Driver offline = fixtures.driver(60.01, 10.0, VerificationStatus.APPROVED,
                AvailabilityStatus.OFFLINE, "4", "80");
        fixtures.vehicle(offline, PackageSize.LARGE, true);
        Driver pending = fixtures.driver(60.01, 10.0, VerificationStatus.PENDING,
                AvailabilityStatus.AVAILABLE, "4", "80");
        fixtures.vehicle(pending, PackageSize.LARGE, true);
        Driver noActiveVehicle = fixtures.driver(60.01, 10.0, VerificationStatus.APPROVED,
                AvailabilityStatus.AVAILABLE, "4", "80");
        fixtures.vehicle(noActiveVehicle, PackageSize.LARGE, false);

        for (Driver d : new Driver[]{offline, pending, noActiveVehicle}) {
            create(sender.token(), body(receiver.id(), d.getId(), "SMALL"))
                    .andExpect(status().isConflict());
        }
    }

    @Test
    void vehicleTooSmallForThePackageIs409() throws Exception {
        // the driver in setUp has a MEDIUM vehicle
        create(sender.token(), body(receiver.id(), driver.getId(), "LARGE"))
                .andExpect(status().isConflict());
        create(sender.token(), body(receiver.id(), driver.getId(), "MEDIUM"))
                .andExpect(status().isCreated());
    }

    @Test
    void validationErrorsAre422() throws Exception {
        create(sender.token(), """
                {"pickup":{"lat":200,"lng":10.0,"address":"A"},
                 "destination":{"lat":60.0,"lng":10.5,"address":"B"},
                 "packageDescription":"Docs","packageSize":"SMALL",
                 "receiverId":"%s","driverId":"%s"}
                """.formatted(receiver.id(), driver.getId()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors['pickup.lat']").exists());

        create(sender.token(), body(receiver.id(), driver.getId(), "HUGE"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.packageSize").exists());

        create(sender.token(), """
                {"pickup":{"lat":60.0,"lng":10.0,"address":"A"},
                 "destination":{"lat":60.0,"lng":10.5,"address":"B"},
                 "packageDescription":"  ","packageSize":"SMALL","driverId":"%s"}
                """.formatted(driver.getId()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.packageDescription").exists())
                .andExpect(jsonPath("$.errors.receiverId").exists());
    }

    @Test
    void tokenAndRoleAreRequired() throws Exception {
        mvc.perform(post(DELIVERIES).contentType(MediaType.APPLICATION_JSON)
                        .content(body(receiver.id(), driver.getId(), "SMALL")))
                .andExpect(status().isUnauthorized());

        Session driverSession = AuthTestHelper.register(mvc, "DRIVER");
        create(driverSession.token(), body(receiver.id(), driver.getId(), "SMALL"))
                .andExpect(status().isForbidden());
    }
}