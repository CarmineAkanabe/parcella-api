package com.carmineabk.parcella;

import com.carmineabk.parcella.support.AuthTestHelper;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "parcella.pricing.base-fee=500",
        "parcella.pricing.rate-per-km=100",
        "parcella.pricing.size-modifiers.SMALL=0",
        "parcella.pricing.size-modifiers.MEDIUM=300",
        "parcella.pricing.size-modifiers.LARGE=800"
})
class DeliveryQuoteFlowTest {

    private static final String QUOTE = "/api/v1/deliveries/quote";

    // One degree of longitude at 60 degrees north: about 55.7 km.
    private static final String BODY = """
            {"pickup":{"lat":60.0,"lng":10.0,"address":"A"},
             "destination":{"lat":60.0,"lng":11.0,"address":"B"},
             "packageSize":"%s"}
            """;

    @Autowired MockMvc mvc;

    @Test
    void customerGetsConsistentBreakdown() throws Exception {
        String token = AuthTestHelper.registerAndLogin(mvc, "CUSTOMER");

        String json = mvc.perform(post(QUOTE)
                        .header(AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.formatted("MEDIUM")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        long meters = ((Number) JsonPath.read(json, "$.distanceMeters")).longValue();
        long baseFee = ((Number) JsonPath.read(json, "$.baseFee")).longValue();
        long distanceFee = ((Number) JsonPath.read(json, "$.distanceFee")).longValue();
        long sizeModifier = ((Number) JsonPath.read(json, "$.sizeModifier")).longValue();
        long total = ((Number) JsonPath.read(json, "$.total")).longValue();

        assertThat(meters).isBetween(55_000L, 56_500L);
        assertThat(baseFee).isEqualTo(500);
        assertThat(sizeModifier).isEqualTo(300);
        assertThat(distanceFee).isEqualTo(Math.round(meters / 10.0)); // 100 XAF per km
        assertThat(total).isEqualTo(baseFee + distanceFee + sizeModifier);
    }

    @Test
    void sizeChangesOnlyTheModifier() throws Exception {
        String token = AuthTestHelper.registerAndLogin(mvc, "CUSTOMER");

        mvc.perform(post(QUOTE)
                        .header(AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.formatted("LARGE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sizeModifier").value(800));
    }

    @Test
    void missingTokenIs401() throws Exception {
        mvc.perform(post(QUOTE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.formatted("SMALL")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void driverIsForbidden() throws Exception {
        String token = AuthTestHelper.registerAndLogin(mvc, "DRIVER");

        mvc.perform(post(QUOTE)
                        .header(AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.formatted("SMALL")))
                .andExpect(status().isForbidden());
    }

    @Test
    void latitudeOutOfRangeIs422() throws Exception {
        String token = AuthTestHelper.registerAndLogin(mvc, "CUSTOMER");

        mvc.perform(post(QUOTE)
                        .header(AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pickup":{"lat":200,"lng":10.0,"address":"A"},
                                 "destination":{"lat":60.0,"lng":11.0,"address":"B"},
                                 "packageSize":"SMALL"}
                                """))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors").exists());
    }

    @Test
    void missingPackageSizeIs422() throws Exception {
        String token = AuthTestHelper.registerAndLogin(mvc, "CUSTOMER");

        mvc.perform(post(QUOTE)
                        .header(AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pickup":{"lat":60.0,"lng":10.0,"address":"A"},
                                 "destination":{"lat":60.0,"lng":11.0,"address":"B"}}
                                """))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.packageSize").exists());
    }

    @Test
    void unknownPackageSizeIs422() throws Exception {
        String token = AuthTestHelper.registerAndLogin(mvc, "CUSTOMER");

        mvc.perform(post(QUOTE)
                        .header(AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.formatted("HUGE")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.packageSize").exists());
    }

    @Test
    void brokenJsonStaysBadRequest() throws Exception {
        String token = AuthTestHelper.registerAndLogin(mvc, "CUSTOMER");

        mvc.perform(post(QUOTE)
                        .header(AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not json"))
                .andExpect(status().isBadRequest());
    }
}