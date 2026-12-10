package com.lostnfound.api.listing;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ItemCreationServiceTest {

    @Mock
    private ListingRepository listingRepository;

    private ListingService listingService;

    @BeforeEach
    void setUp() {
        listingService = new ListingService(listingRepository);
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

    private void mockSuccessfulSave() {
        when(listingRepository.save(any(Listing.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void createsLostListingForAuthenticatedUser() {
        mockSuccessfulSave();

        ListingResponse response = listingService.createItem(
                createRequest("LOST"),
                1L
        );

        assertEquals(1L, response.userId());
        assertEquals("Test Backpack", response.title());
        assertEquals("Blue backpack", response.description());
        assertEquals("Bags", response.category());
        assertEquals("Library", response.location());
        assertEquals("LOST", response.listingType());
        assertEquals("OPEN", response.status());

        verify(listingRepository).save(any(Listing.class));
    }

    @Test
    void createsFoundListingForAuthenticatedUser() {
        mockSuccessfulSave();

        ListingResponse response = listingService.createItem(
                createRequest("FOUND"),
                2L
        );

        assertEquals(2L, response.userId());
        assertEquals("Test Backpack", response.title());
        assertEquals("FOUND", response.listingType());
        assertEquals("OPEN", response.status());

        verify(listingRepository).save(any(Listing.class));
    }

    @Test
    void persistsCorrectListingTypeAndOwner() {
        mockSuccessfulSave();

        listingService.createItem(
                createRequest("FOUND"),
                25L
        );

        ArgumentCaptor<Listing> captor =
                ArgumentCaptor.forClass(Listing.class);

        verify(listingRepository).save(captor.capture());

        Listing savedListing = captor.getValue();

        assertEquals(25L, savedListing.getUserId());
        assertEquals("FOUND", savedListing.getListingType());
        assertEquals("OPEN", savedListing.getStatus());
    }

    @Test
    void rejectsCreationWithoutAuthenticatedUser() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> listingService.createItem(
                        createRequest("LOST"),
                        null
                )
        );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(listingRepository);
    }

    @Test
    void rejectsInvalidListingType() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> listingService.createItem(
                        createRequest("INVALID"),
                        1L
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(listingRepository);
    }

    @Test
    void rejectsMissingListingType() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> listingService.createItem(
                        createRequest(null),
                        1L
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(listingRepository);
    }

    @Test
    void rejectsBlankListingType() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> listingService.createItem(
                        createRequest(""),
                        1L
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(listingRepository);
    }

    @Test
    void rejectsLowercaseListingType() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> listingService.createItem(
                        createRequest("found"),
                        1L
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(listingRepository);
    }

    @Test
    void allowsOptionalCategoryAndLocation() {
        mockSuccessfulSave();

        CreateItemRequest request = new CreateItemRequest(
                "Found Keys",
                "Silver keys",
                null,
                null,
                "FOUND"
        );

        ListingResponse response =
                listingService.createItem(request, 1L);

        assertNull(response.category());
        assertNull(response.location());
        assertEquals("FOUND", response.listingType());
    }

    @Test
    void preservesLegacyLostListingCreation() {
        mockSuccessfulSave();

        CreateListingRequest request =
                new CreateListingRequest(
                        "Lost Phone",
                        "Black phone",
                        "Electronics",
                        "Library"
                );

        ListingResponse response =
                listingService.createListing(request, 1L);

        assertEquals("LOST", response.listingType());
        assertEquals(1L, response.userId());
        assertEquals("OPEN", response.status());

        verify(listingRepository).save(any(Listing.class));
    }
}
