package com.carmineabk.parcella;

import com.carmineabk.parcella.support.AuthTestHelper;
import com.carmineabk.parcella.support.AuthTestHelper.Session;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import java.util.concurrent.ThreadLocalRandom;

import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserLookupFlowTest {

    private static final String LOOKUP = "/api/v1/users/lookup";

    @Autowired MockMvc mvc;

    private String emailOf(Session s) throws Exception {
        String body = mvc.perform(get("/api/v1/me").header(AUTHORIZATION, "Bearer " + s.token()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.email");
    }

    @Test
    void findsCustomerByEmailAndReturnsOnlyIdAndName() throws Exception {
        Session sender = AuthTestHelper.register(mvc, "CUSTOMER");
        Session receiver = AuthTestHelper.register(mvc, "CUSTOMER");

        mvc.perform(get(LOOKUP).param("email", emailOf(receiver))
                        .header(AUTHORIZATION, "Bearer " + sender.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(receiver.id()))
                .andExpect(jsonPath("$.fullName").value("Test User"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.preferredContactNumber").doesNotExist());
    }

    @Test
    void emailMatchIgnoresCase() throws Exception {
        Session sender = AuthTestHelper.register(mvc, "CUSTOMER");
        Session receiver = AuthTestHelper.register(mvc, "CUSTOMER");

        mvc.perform(get(LOOKUP).param("email", emailOf(receiver).toUpperCase())
                        .header(AUTHORIZATION, "Bearer " + sender.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(receiver.id()));
    }

    @Test
    void findsCustomerByUniquePhone() throws Exception {
        Session sender = AuthTestHelper.register(mvc, "CUSTOMER");
        Session receiver = AuthTestHelper.register(mvc, "CUSTOMER");
        String phone = String.format("237%09d", ThreadLocalRandom.current().nextInt(1_000_000_000));

        mvc.perform(patch("/api/v1/me").header(AUTHORIZATION, "Bearer " + receiver.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"preferredContactNumber\":\"" + phone + "\"}"))
                .andExpect(status().isOk());

        mvc.perform(get(LOOKUP).param("phone", phone)
                        .header(AUTHORIZATION, "Bearer " + sender.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(receiver.id()));
    }

    @Test
    void sharedPhoneIsConflict() throws Exception {
        Session sender = AuthTestHelper.register(mvc, "CUSTOMER");
        AuthTestHelper.register(mvc, "CUSTOMER"); // the helper gives everyone 237677777777

        mvc.perform(get(LOOKUP).param("phone", "237677777777")
                        .header(AUTHORIZATION, "Bearer " + sender.token()))
                .andExpect(status().isConflict());
    }

    @Test
    void unknownEmailIs404() throws Exception {
        Session sender = AuthTestHelper.register(mvc, "CUSTOMER");

        mvc.perform(get(LOOKUP).param("email", "nobody-" + System.nanoTime() + "@test.dev")
                        .header(AUTHORIZATION, "Bearer " + sender.token()))
                .andExpect(status().isNotFound());
    }

    @Test
    void driversAreNotFound() throws Exception {
        Session sender = AuthTestHelper.register(mvc, "CUSTOMER");
        Session driver = AuthTestHelper.register(mvc, "DRIVER");

        mvc.perform(get(LOOKUP).param("email", emailOf(driver))
                        .header(AUTHORIZATION, "Bearer " + sender.token()))
                .andExpect(status().isNotFound());
    }

    @Test
    void neitherOrBothParametersIs422() throws Exception {
        Session sender = AuthTestHelper.register(mvc, "CUSTOMER");

        mvc.perform(get(LOOKUP).header(AUTHORIZATION, "Bearer " + sender.token()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.email").exists());

        mvc.perform(get(LOOKUP).param("email", "a@b.dev").param("phone", "237677777777")
                        .header(AUTHORIZATION, "Bearer " + sender.token()))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void tokenAndRoleAreRequired() throws Exception {
        Session driver = AuthTestHelper.register(mvc, "DRIVER");

        mvc.perform(get(LOOKUP).param("email", "a@b.dev"))
                .andExpect(status().isUnauthorized());

        mvc.perform(get(LOOKUP).param("email", "a@b.dev")
                        .header(AUTHORIZATION, "Bearer " + driver.token()))
                .andExpect(status().isForbidden());
    }
}