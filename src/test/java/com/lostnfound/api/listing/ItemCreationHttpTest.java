package com.lostnfound.api.listing;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ItemCreationHttpTest {

    private ListingService listingService;
    private AuthenticatedUserLookup userLookup;
    private MockMvc mockMvc;
    private UUID supabaseUserId;
    private LocalValidatorFactoryBean validator;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();

        listingService = mock(ListingService.class);
        userLookup = mock(AuthenticatedUserLookup.class);
        supabaseUserId = UUID.randomUUID();

        ItemCreationController controller =
                new ItemCreationController(
                        listingService,
                        userLookup
                );

        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setValidator(validator)
                .setCustomArgumentResolvers(
                        new AuthenticationPrincipalArgumentResolver()
                )
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        validator.close();
    }

    private void authenticateUser() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "ES256")
                .subject(supabaseUserId.toString())
                .build();

        JwtAuthenticationToken authentication =
                new JwtAuthenticationToken(jwt);

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);
    }

    private String requestBody(String listingType) {
        return """
                {
                  "title": "Test Backpack",
                  "description": "Blue backpack",
                  "category": "Bags",
                  "location": "Library",
                  "listingType": "%s"
                }
                """.formatted(listingType);
    }

    private void mockSuccessfulCreation(String listingType) {
        when(userLookup.findDatabaseUserId(supabaseUserId))
                .thenReturn(5L);

        CreateItemRequest request = new CreateItemRequest(
                "Test Backpack",
                "Blue backpack",
                "Bags",
                "Library",
                listingType
        );

        ListingResponse response = new ListingResponse(
                10L,
                5L,
                "Test Backpack",
                "Blue backpack",
                "Bags",
                "Library",
                listingType,
                "OPEN",
                null
        );

        when(listingService.createItem(request, 5L))
                .thenReturn(response);
    }

    @Test
    void createsLostListingAndReturns201() throws Exception {
        authenticateUser();
        mockSuccessfulCreation("LOST");

        mockMvc.perform(post("/api/v1/items")
                        .contentType("application/json")
                        .content(requestBody("LOST")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.userId").value(5))
                .andExpect(jsonPath("$.title").value("Test Backpack"))
                .andExpect(jsonPath("$.listingType").value("LOST"))
                .andExpect(jsonPath("$.status").value("OPEN"));

        verify(userLookup)
                .findDatabaseUserId(supabaseUserId);

        verify(listingService)
                .createItem(any(CreateItemRequest.class), eq(5L));
    }

    @Test
    void createsFoundListingAndReturns201() throws Exception {
        authenticateUser();
        mockSuccessfulCreation("FOUND");

        mockMvc.perform(post("/api/v1/items")
                        .contentType("application/json")
                        .content(requestBody("FOUND")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.userId").value(5))
                .andExpect(jsonPath("$.listingType").value("FOUND"))
                .andExpect(jsonPath("$.status").value("OPEN"));

        verify(listingService)
                .createItem(any(CreateItemRequest.class), eq(5L));
    }

    @Test
    void rejectsUnauthenticatedRequest() throws Exception {
        mockMvc.perform(post("/api/v1/items")
                        .contentType("application/json")
                        .content(requestBody("LOST")))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(userLookup, listingService);
    }

    @Test
    void rejectsUnregisteredAuthenticatedUser() throws Exception {
        authenticateUser();

        when(userLookup.findDatabaseUserId(supabaseUserId))
                .thenReturn(null);

        mockMvc.perform(post("/api/v1/items")
                        .contentType("application/json")
                        .content(requestBody("FOUND")))
                .andExpect(status().isUnauthorized());

        verify(userLookup)
                .findDatabaseUserId(supabaseUserId);

        verifyNoInteractions(listingService);
    }

    @Test
    void rejectsInvalidListingType() throws Exception {
        authenticateUser();

        mockMvc.perform(post("/api/v1/items")
                        .contentType("application/json")
                        .content(requestBody("INVALID")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userLookup, listingService);
    }

    @Test
    void rejectsLowercaseListingType() throws Exception {
        authenticateUser();

        mockMvc.perform(post("/api/v1/items")
                        .contentType("application/json")
                        .content(requestBody("found")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userLookup, listingService);
    }

    @Test
    void rejectsBlankListingType() throws Exception {
        authenticateUser();

        mockMvc.perform(post("/api/v1/items")
                        .contentType("application/json")
                        .content(requestBody("")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userLookup, listingService);
    }

    @Test
    void rejectsMissingListingType() throws Exception {
        authenticateUser();

        String request = """
                {
                  "title": "Test Backpack",
                  "description": "Blue backpack",
                  "category": "Bags",
                  "location": "Library"
                }
                """;

        mockMvc.perform(post("/api/v1/items")
                        .contentType("application/json")
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userLookup, listingService);
    }

    @Test
    void rejectsBlankTitle() throws Exception {
        authenticateUser();

        String request = """
                {
                  "title": "",
                  "description": "Blue backpack",
                  "category": "Bags",
                  "location": "Library",
                  "listingType": "FOUND"
                }
                """;

        mockMvc.perform(post("/api/v1/items")
                        .contentType("application/json")
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userLookup, listingService);
    }

    @Test
    void rejectsBlankDescription() throws Exception {
        authenticateUser();

        String request = """
                {
                  "title": "Test Backpack",
                  "description": "",
                  "category": "Bags",
                  "location": "Library",
                  "listingType": "FOUND"
                }
                """;

        mockMvc.perform(post("/api/v1/items")
                        .contentType("application/json")
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userLookup, listingService);
    }

    @Test
    void rejectsTitleExceedingMaximumLength() throws Exception {
        authenticateUser();

        String request = """
                {
                  "title": "%s",
                  "description": "Blue backpack",
                  "category": "Bags",
                  "location": "Library",
                  "listingType": "FOUND"
                }
                """.formatted("A".repeat(151));

        mockMvc.perform(post("/api/v1/items")
                        .contentType("application/json")
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userLookup, listingService);
    }

    @Test
    void rejectsCategoryExceedingMaximumLength() throws Exception {
        authenticateUser();

        String request = """
                {
                  "title": "Test Backpack",
                  "description": "Blue backpack",
                  "category": "%s",
                  "location": "Library",
                  "listingType": "FOUND"
                }
                """.formatted("A".repeat(51));

        mockMvc.perform(post("/api/v1/items")
                        .contentType("application/json")
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userLookup, listingService);
    }

    @Test
    void rejectsLocationExceedingMaximumLength() throws Exception {
        authenticateUser();

        String request = """
                {
                  "title": "Test Backpack",
                  "description": "Blue backpack",
                  "category": "Bags",
                  "location": "%s",
                  "listingType": "FOUND"
                }
                """.formatted("A".repeat(256));

        mockMvc.perform(post("/api/v1/items")
                        .contentType("application/json")
                        .content(request))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userLookup, listingService);
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        authenticateUser();

        mockMvc.perform(post("/api/v1/items")
                        .contentType("application/json")
                        .content("{ invalid json }"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userLookup, listingService);
    }
}
