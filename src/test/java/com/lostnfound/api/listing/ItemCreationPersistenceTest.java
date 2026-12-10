package com.lostnfound.api.listing;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:item-creation-test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL"
})
@Transactional
@Sql(statements = "ALTER TABLE public.listings ALTER COLUMN created_at SET DEFAULT CURRENT_TIMESTAMP")
class ItemCreationPersistenceTest {

    @Autowired
    private ListingService listingService;

    @Autowired
    private ListingRepository listingRepository;

    @Autowired
    private EntityManager entityManager;

    private CreateItemRequest createRequest(
            String title,
            String listingType
    ) {
        return new CreateItemRequest(
                title,
                "Test item description",
                "Electronics",
                "Library",
                listingType
        );
    }

    private void flushAndClear() {
        listingRepository.flush();
        entityManager.clear();
    }

    private Listing reloadListing(Long id) {
        flushAndClear();

        return listingRepository.findById(id)
                .orElseThrow();
    }

    @Test
    void persistsLostListing() {
        ListingResponse response = listingService.createItem(
                createRequest("Lost Phone", "LOST"),
                1L
        );

        assertNotNull(response.id());

        Listing saved = reloadListing(response.id());

        assertEquals("Lost Phone", saved.getTitle());
        assertEquals("Test item description", saved.getDescription());
        assertEquals("Electronics", saved.getCategory());
        assertEquals("Library", saved.getLocation());
        assertEquals("LOST", saved.getListingType());
        assertEquals("OPEN", saved.getStatus());
        assertEquals(1L, saved.getUserId());
        assertNotNull(saved.getCreatedAt());
    }

    @Test
    void persistsFoundListing() {
        ListingResponse response = listingService.createItem(
                createRequest("Found Phone", "FOUND"),
                1L
        );

        assertNotNull(response.id());

        Listing saved = reloadListing(response.id());

        assertEquals("Found Phone", saved.getTitle());
        assertEquals("Test item description", saved.getDescription());
        assertEquals("Electronics", saved.getCategory());
        assertEquals("Library", saved.getLocation());
        assertEquals("FOUND", saved.getListingType());
        assertEquals("OPEN", saved.getStatus());
        assertEquals(1L, saved.getUserId());
        assertNotNull(saved.getCreatedAt());
    }

    @Test
    void persistsAuthenticatedOwner() {
        ListingResponse response = listingService.createItem(
                createRequest("Found Laptop", "FOUND"),
                25L
        );

        Listing saved = reloadListing(response.id());

        assertEquals(25L, saved.getUserId());
    }

    @Test
    void persistsMultipleListingTypes() {
        ListingResponse lost = listingService.createItem(
                createRequest("Lost Phone", "LOST"),
                1L
        );

        ListingResponse found = listingService.createItem(
                createRequest("Found Phone", "FOUND"),
                2L
        );

        assertNotNull(lost.id());
        assertNotNull(found.id());
        assertNotEquals(lost.id(), found.id());

        flushAndClear();

        Listing savedLost = listingRepository
                .findById(lost.id())
                .orElseThrow();

        Listing savedFound = listingRepository
                .findById(found.id())
                .orElseThrow();

        assertEquals("LOST", savedLost.getListingType());
        assertEquals("FOUND", savedFound.getListingType());

        assertEquals(1L, savedLost.getUserId());
        assertEquals(2L, savedFound.getUserId());
    }

    @Test
    void newlyCreatedLostListingAppearsInSearch() {
        ListingResponse created = listingService.createItem(
                createRequest("Lost Calculator", "LOST"),
                1L
        );

        flushAndClear();

        List<ListingResponse> results =
                listingService.searchListings(
                        "Calculator",
                        "LOST"
                );

        assertTrue(results.stream().anyMatch(
                listing -> created.id().equals(listing.id())
        ));
    }

    @Test
    void newlyCreatedFoundListingAppearsInSearch() {
        ListingResponse created = listingService.createItem(
                createRequest("Found Calculator", "FOUND"),
                1L
        );

        flushAndClear();

        List<ListingResponse> results =
                listingService.searchListings(
                        "Calculator",
                        "FOUND"
                );

        assertTrue(results.stream().anyMatch(
                listing -> created.id().equals(listing.id())
        ));
    }

    @Test
    void searchFiltersNewListingsByType() {
        ListingResponse lost = listingService.createItem(
                createRequest("Lost Headphones", "LOST"),
                1L
        );

        ListingResponse found = listingService.createItem(
                createRequest("Found Headphones", "FOUND"),
                2L
        );

        flushAndClear();

        List<ListingResponse> lostResults =
                listingService.searchListings(
                        "Headphones",
                        "LOST"
                );

        List<ListingResponse> foundResults =
                listingService.searchListings(
                        "Headphones",
                        "FOUND"
                );

        assertTrue(lostResults.stream().anyMatch(
                listing -> lost.id().equals(listing.id())
        ));

        assertFalse(lostResults.stream().anyMatch(
                listing -> found.id().equals(listing.id())
        ));

        assertTrue(foundResults.stream().anyMatch(
                listing -> found.id().equals(listing.id())
        ));

        assertFalse(foundResults.stream().anyMatch(
                listing -> lost.id().equals(listing.id())
        ));
    }

    @Test
    void persistsListingWithoutOptionalFields() {
        CreateItemRequest request = new CreateItemRequest(
                "Found Keys",
                "Silver keys",
                null,
                null,
                "FOUND"
        );

        ListingResponse response =
                listingService.createItem(request, 1L);

        Listing saved = reloadListing(response.id());

        assertNull(saved.getCategory());
        assertNull(saved.getLocation());
        assertEquals("FOUND", saved.getListingType());
    }

    @Test
    void invalidListingTypeDoesNotCreateDatabaseRecord() {
        long countBefore = listingRepository.count();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> listingService.createItem(
                        createRequest("Invalid Item", "INVALID"),
                        1L
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        flushAndClear();

        assertEquals(countBefore, listingRepository.count());
    }

    @Test
    void unauthenticatedCreationDoesNotCreateDatabaseRecord() {
        long countBefore = listingRepository.count();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> listingService.createItem(
                        createRequest("Found Item", "FOUND"),
                        null
                )
        );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        flushAndClear();

        assertEquals(countBefore, listingRepository.count());
    }

    @Test
    void legacyLostListingCreationStillPersists() {
        CreateListingRequest request = new CreateListingRequest(
                "Legacy Lost Phone",
                "Black phone",
                "Electronics",
                "Library"
        );

        ListingResponse response =
                listingService.createListing(request, 1L);

        Listing saved = reloadListing(response.id());

        assertEquals("LOST", saved.getListingType());
        assertEquals("OPEN", saved.getStatus());
        assertEquals(1L, saved.getUserId());
    }

    // Timestamp regression tests.

    @Test
    void lostCreationResponseIncludesGeneratedTimestamp() {
        ListingResponse response = listingService.createItem(
                createRequest("Timestamp Lost Test", "LOST"),
                1L
        );

        assertNotNull(response.id());

        assertNotNull(
                response.createdAt(),
                "LOST creation response must include createdAt"
        );

        Listing saved = reloadListing(response.id());

        assertNotNull(saved.getCreatedAt());

        assertEquals(
                saved.getCreatedAt().toInstant(),
                response.createdAt().toInstant()
        );
    }

    @Test
    void foundCreationResponseIncludesGeneratedTimestamp() {
        ListingResponse response = listingService.createItem(
                createRequest("Timestamp Found Test", "FOUND"),
                1L
        );

        assertNotNull(response.id());

        assertNotNull(
                response.createdAt(),
                "FOUND creation response must include createdAt"
        );

        Listing saved = reloadListing(response.id());

        assertNotNull(saved.getCreatedAt());

        assertEquals(
                saved.getCreatedAt().toInstant(),
                response.createdAt().toInstant()
        );
    }

    @Test
    void legacyCreationResponseIncludesGeneratedTimestamp() {
        CreateListingRequest request = new CreateListingRequest(
                "Legacy Timestamp Test",
                "Test database-generated timestamp",
                "Electronics",
                "Library"
        );

        ListingResponse response =
                listingService.createListing(request, 1L);

        assertNotNull(response.id());

        assertNotNull(
                response.createdAt(),
                "Legacy creation response must include createdAt"
        );

        Listing saved = reloadListing(response.id());

        assertNotNull(saved.getCreatedAt());

        assertEquals(
                saved.getCreatedAt().toInstant(),
                response.createdAt().toInstant()
        );
    }
}
