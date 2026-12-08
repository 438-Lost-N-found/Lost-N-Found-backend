package com.lostnfound.api.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class CorsConfigurationTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc() {
        return MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void allowsRegistrationPreflightFromFrontend() throws Exception {
        mockMvc().perform(options("/api/auth/register")
                        .header("Origin", "http://localhost:8081")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Access-Control-Allow-Origin",
                        "http://localhost:8081"));
    }

    @Test
    void allowsLoginPreflightFromFrontend() throws Exception {
        mockMvc().perform(options("/api/auth/login")
                        .header("Origin", "http://localhost:8081")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Access-Control-Allow-Origin",
                        "http://localhost:8081"));
    }

    @Test
    void allowsListingsPreflightWithAuthorizationHeader() throws Exception {
        mockMvc().perform(options("/api/v1/items")
                        .header("Origin", "http://localhost:8081")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Access-Control-Allow-Origin",
                        "http://localhost:8081"));
    }

    @Test
    void rejectsUnapprovedOrigin() throws Exception {
        mockMvc().perform(options("/api/auth/register")
                        .header("Origin", "https://unapproved.example")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(status().isForbidden());
    }

    @Test
    void listingsRequireAuthenticationWithoutToken() throws Exception {
        mockMvc().perform(get("/api/v1/items").header("Origin", "http://localhost:8081")).andExpect(result -> {
                    int status = result.getResponse().getStatus();

                    org.junit.jupiter.api.Assertions.assertTrue(status == 401 || status == 403, "Listings must needs authentication");
                });
    }

    @Test
    void creatingListingsRequiresAuthentication() throws Exception {
        mockMvc().perform(post("/api/v1/items").header("Origin", "http://localhost:8081")).andExpect(result -> {
                    int status= result.getResponse().getStatus();

                    org.junit.jupiter.api.Assertions.assertTrue(status == 401 || status == 403, "Creating listings needs authentication");
                });
    }

    @Test
    void GitHubProfileCreationRequiresAuthentication() throws Exception {
        mockMvc().perform(post("/api/auth/profile")
                        .contentType("application/json")
                        .content("{\"username\":\"octocat\"}"))
                .andExpect(status().isUnauthorized());
    }
}