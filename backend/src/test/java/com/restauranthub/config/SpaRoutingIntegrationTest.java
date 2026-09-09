package com.restauranthub.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class SpaRoutingIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext context;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("1. /api/v1/health remains dedicated backend health endpoint")
    void shouldServeBackendHealthEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("2. /api/v1/foods remains backend API returning JSON")
    void shouldServeBackendFoodsApi() throws Exception {
        mockMvc.perform(get("/api/v1/foods"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @DisplayName("3. /menu resolves to Angular index.html in static-serving scenario")
    void shouldResolveMenuRouteToAngularIndex() throws Exception {
        mockMvc.perform(get("/menu"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("<app-root></app-root>")));
    }

    @Test
    @DisplayName("4. /about resolves to Angular index.html in static-serving scenario")
    void shouldResolveAboutRouteToAngularIndex() throws Exception {
        mockMvc.perform(get("/about"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("<app-root></app-root>")));
    }

    @Test
    @DisplayName("5. /admin resolves to Angular index.html in static-serving scenario")
    void shouldResolveAdminRouteToAngularIndex() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("<app-root></app-root>")));
    }

    @Test
    @DisplayName("6. unknown frontend path resolves to Angular index.html for client 404 handler")
    void shouldResolveUnknownFrontendPathToAngularIndex() throws Exception {
        mockMvc.perform(get("/nonexistent-page"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("<app-root></app-root>")));
    }

    @Test
    @DisplayName("7. /api/nonexistent does NOT return Angular index.html")
    void shouldNotForwardNonexistentApiToAngularIndex() throws Exception {
        mockMvc.perform(get("/api/v1/nonexistent"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(not(containsString("<app-root></app-root>"))));
    }

    @Test
    @DisplayName("8. static JS/CSS assets are served directly and not routed through API")
    void shouldServeStaticAssetsDirectly() throws Exception {
        mockMvc.perform(get("/assets/test-bundle.js"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.valueOf("text/javascript")))
                .andExpect(content().string(containsString("RestaurantHub SPA Static Bundle Loaded")));

        mockMvc.perform(get("/styles.css"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/css"))
                .andExpect(content().string(containsString("margin: 0;")));
    }

    @Test
    @DisplayName("9. Spring Security authorization remains intact for secured API operations")
    void shouldEnforceSecurityOnRestrictedEndpoints() throws Exception {
        // Unauthenticated admin API request must be rejected
        mockMvc.perform(get("/api/v1/admin/orders"))
                .andExpect(status().isUnauthorized());

        // Unauthenticated customer order access must be rejected
        mockMvc.perform(get("/api/v1/orders"))
                .andExpect(status().isUnauthorized());

        // Unauthenticated mutating request without CSRF rejected with 403 Forbidden
        mockMvc.perform(post("/api/v1/foods")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        // Unauthenticated mutating request with CSRF rejected with 401 Unauthorized
        mockMvc.perform(post("/api/v1/foods")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
