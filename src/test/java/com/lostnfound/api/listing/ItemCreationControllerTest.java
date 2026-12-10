package com.lostnfound.api.listing;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ItemCreationControllerTest {

    private ListingService listingService;
    private AuthenticatedUserLookup userLookup;
    private ItemCreationController controller;

    @BeforeEach
    void setUp() {
        listingService = mock(ListingService.class);
        userLookup = mock(AuthenticatedUserLookup.class);

        controller = new ItemCreationController(
                listingService,
                userLookup
        );
    }

    private CreateItemRequest createRequest(String listingType) {
        return new CreateItemRequest(
                "Test Backpack",
                "Blue backpack",
                "Bags",
                "Library",
                listingType
        );
    }

    private Jwt createJwt(String subject) {
        Jwt jwt = mock(Jwt.class);

        when(jwt.getSubject()).thenReturn(subject);

        return jwt;
    }

    private ListingResponse createResponse(String listingType) {
        return new ListingResponse(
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
    }

    @Test
    void createsLostListingForAuthenticatedUser() {
        UUID supabaseUserId = UUID.randomUUID();
        Jwt jwt = createJwt(supabaseUserId.toString());

        CreateItemRequest request = createRequest("LOST");
        ListingResponse expected = createResponse("LOST");

        when(userLookup.findDatabaseUserId(supabaseUserId))
                .thenReturn(5L);

        when(listingService.createItem(request, 5L))
                .thenReturn(expected);

        ListingResponse response =
                controller.createItem(request, jwt);

        assertEquals(10L, response.id());
        assertEquals(5L, response.userId());
        assertEquals("LOST", response.listingType());

        verify(userLookup).findDatabaseUserId(supabaseUserId);
        verify(listingService).createItem(request, 5L);
    }

    @Test
    void createsFoundListingForAuthenticatedUser() {
        UUID supabaseUserId = UUID.randomUUID();
        Jwt jwt = createJwt(supabaseUserId.toString());

        CreateItemRequest request = createRequest("FOUND");
        ListingResponse expected = createResponse("FOUND");

        when(userLookup.findDatabaseUserId(supabaseUserId))
                .thenReturn(5L);

        when(listingService.createItem(request, 5L))
                .thenReturn(expected);

        ListingResponse response =
                controller.createItem(request, jwt);

        assertEquals(10L, response.id());
        assertEquals(5L, response.userId());
        assertEquals("FOUND", response.listingType());

        verify(userLookup).findDatabaseUserId(supabaseUserId);
        verify(listingService).createItem(request, 5L);
    }

    @Test
    void rejectsMissingAuthentication() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.createItem(
                        createRequest("LOST"),
                        null
                )
        );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(userLookup, listingService);
    }

    @Test
    void rejectsMissingJwtSubject() {
        Jwt jwt = createJwt(null);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.createItem(
                        createRequest("FOUND"),
                        jwt
                )
        );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(userLookup, listingService);
    }

    @Test
    void rejectsBlankJwtSubject() {
        Jwt jwt = createJwt("");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.createItem(
                        createRequest("FOUND"),
                        jwt
                )
        );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(userLookup, listingService);
    }

    @Test
    void rejectsInvalidJwtSubject() {
        Jwt jwt = createJwt("not-a-uuid");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.createItem(
                        createRequest("FOUND"),
                        jwt
                )
        );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(userLookup, listingService);
    }

    @Test
    void rejectsUnregisteredAuthenticatedUser() {
        UUID supabaseUserId = UUID.randomUUID();
        Jwt jwt = createJwt(supabaseUserId.toString());

        when(userLookup.findDatabaseUserId(supabaseUserId))
                .thenReturn(null);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.createItem(
                        createRequest("FOUND"),
                        jwt
                )
        );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verify(userLookup).findDatabaseUserId(supabaseUserId);
        verifyNoInteractions(listingService);
    }
}
