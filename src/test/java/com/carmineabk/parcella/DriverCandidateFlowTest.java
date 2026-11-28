package com.carmineabk.parcella;

import com.carmineabk.parcella.domain.entity.Driver;
import com.carmineabk.parcella.domain.enums.PackageSize;
import com.carmineabk.parcella.support.AuthTestHelper;
import com.carmineabk.parcella.support.DriverFixtures;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import java.util.List;
import java.util.Map;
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
class DriverCandidateFlowTest {

    private static final String CANDIDATES = "/api/v1/deliveries/driver-candidates";

    @Autowired MockMvc mvc;
    @Autowired DriverFixtures fixtures;

    // about 1.1, 2.2 and 3.3 km north of the pickup point (60.0, 10.0)
    private Driver d1, d2, d3;

    private void seed() {
        d1 = fixtures.availableDriver(60.01, 10.0, "4.0", "80", PackageSize.MEDIUM);
        d2 = fixtures.availableDriver(60.02, 10.0, "5.0", "60", PackageSize.LARGE);
        d3 = fixtures.availableDriver(60.03, 10.0, "3.0", "90", PackageSize.SMALL);
    }

    private MockHttpServletRequestBuilder search(String token, String packageSize) {
        return get(CANDIDATES)
                .header(AUTHORIZATION, "Bearer " + token)
                .param("pickupLat", "60.0")
                .param("pickupLng", "10.0")
                .param("packageSize", packageSize);
    }

    private List<Map<String, Object>> items(String json) {
        return JsonPath.read(json, "$.items");
    }

    private List<String> mineOnly(List<Map<String, Object>> items) {
        List<String> mine = List.of(d1.getId().toString(), d2.getId().toString(), d3.getId().toString());
        return items.stream().map(i -> (String) i.get("driverId")).filter(mine::contains).toList();
    }

    @Test
    void returnsCardFieldsIncludingAvatarUrlAndPaging() throws Exception {
        seed();
        d1.setAvatarImage("avatars/" + d1.getId() + "/" + UUID.randomUUID() + ".png");
        String token = AuthTestHelper.registerAndLogin(mvc, "CUSTOMER");

        String json = mvc.perform(search(token, "SMALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andReturn().getResponse().getContentAsString();

        Map<String, Object> first = items(json).stream()
                .filter(i -> d1.getId().toString().equals(i.get("driverId"))).findFirst().orElseThrow();
        assertThat((String) first.get("avatarUrl")).startsWith("/users/" + d1.getId() + "/avatar?v=");
        assertThat(first.get("vehicleType")).isEqualTo("CAR");
        assertThat(((Number) first.get("distanceMeters")).longValue()).isBetween(1_000L, 1_250L);
        assertThat(first).containsKeys("fullName", "averageRating", "trustScore");

        Map<String, Object> noAvatar = items(json).stream()
                .filter(i -> d2.getId().toString().equals(i.get("driverId"))).findFirst().orElseThrow();
        assertThat(noAvatar.get("avatarUrl")).isNull();
    }

    @Test
    void packageSizeFiltersByVehicleCapacity() throws Exception {
        seed();
        String token = AuthTestHelper.registerAndLogin(mvc, "CUSTOMER");

        String large = mvc.perform(search(token, "LARGE")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String medium = mvc.perform(search(token, "MEDIUM")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String small = mvc.perform(search(token, "SMALL")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(mineOnly(items(large))).containsExactly(d2.getId().toString());
        assertThat(mineOnly(items(medium))).containsExactly(d1.getId().toString(), d2.getId().toString());
        assertThat(mineOnly(items(small)))
                .containsExactly(d1.getId().toString(), d2.getId().toString(), d3.getId().toString());
    }

    @Test
    void sortParameterChangesTheOrder() throws Exception {
        seed();
        String token = AuthTestHelper.registerAndLogin(mvc, "CUSTOMER");

        String byRating = mvc.perform(search(token, "SMALL").param("sort", "RATING"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String byTrust = mvc.perform(search(token, "SMALL").param("sort", "TRUST"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(mineOnly(items(byRating)))
                .containsExactly(d2.getId().toString(), d1.getId().toString(), d3.getId().toString());
        assertThat(mineOnly(items(byTrust)))
                .containsExactly(d3.getId().toString(), d1.getId().toString(), d2.getId().toString());
    }

    @Test
    void radiusParameterNarrowsTheList() throws Exception {
        seed();
        String token = AuthTestHelper.registerAndLogin(mvc, "CUSTOMER");

        String json = mvc.perform(search(token, "SMALL").param("radiusMeters", "2000"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(mineOnly(items(json))).containsExactly(d1.getId().toString());
    }

    @Test
    void sizeIsClampedBetween1And100() throws Exception {
        String token = AuthTestHelper.registerAndLogin(mvc, "CUSTOMER");

        mvc.perform(search(token, "SMALL").param("size", "500"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.size").value(100));
        mvc.perform(search(token, "SMALL").param("size", "0"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.size").value(1));
    }

    @Test
    void emptyResultIsAnOrdinaryPage() throws Exception {
        String token = AuthTestHelper.registerAndLogin(mvc, "CUSTOMER");

        // far from any seeded driver
        mvc.perform(get(CANDIDATES).header(AUTHORIZATION, "Bearer " + token)
                        .param("pickupLat", "-45.0").param("pickupLng", "170.0").param("packageSize", "SMALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void invalidParametersAre422WithFieldKeys() throws Exception {
        String token = AuthTestHelper.registerAndLogin(mvc, "CUSTOMER");

        mvc.perform(get(CANDIDATES).header(AUTHORIZATION, "Bearer " + token)
                        .param("pickupLng", "10.0").param("packageSize", "SMALL"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.pickupLat").exists());

        mvc.perform(search(token, "HUGE"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.packageSize").exists());

        mvc.perform(search(token, "SMALL").param("sort", "FOO"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.sort").exists());

        mvc.perform(get(CANDIDATES).header(AUTHORIZATION, "Bearer " + token)
                        .param("pickupLat", "200").param("pickupLng", "10.0").param("packageSize", "SMALL"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.pickupLat").exists());

        mvc.perform(search(token, "SMALL").param("radiusMeters", "999999"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.radiusMeters").exists());

        mvc.perform(search(token, "SMALL").param("page", "-1"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors.page").exists());
    }

    @Test
    void tokenAndRoleAreRequired() throws Exception {
        String driverToken = AuthTestHelper.registerAndLogin(mvc, "DRIVER");

        mvc.perform(get(CANDIDATES).param("pickupLat", "60.0").param("pickupLng", "10.0")
                        .param("packageSize", "SMALL"))
                .andExpect(status().isUnauthorized());
        mvc.perform(search(driverToken, "SMALL"))
                .andExpect(status().isForbidden());
    }
}