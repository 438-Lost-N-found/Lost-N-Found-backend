package com.lostnfound.api.listing;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:listing-photo-test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL"
})
@Transactional
@Sql(statements = {
        "ALTER TABLE public.listings ALTER COLUMN created_at SET DEFAULT CURRENT_TIMESTAMP",
        "ALTER TABLE public.listing_photos ALTER COLUMN created_at SET DEFAULT CURRENT_TIMESTAMP"
})
class ListingPhotoPersistenceTest {

    @Autowired
    private ListingRepository listingRepository;

    @Autowired
    private ListingPhotoRepository photoRepository;

    @Autowired
    private EntityManager entityManager;

    private Listing createListing(String listingType) {

        Listing listing = new Listing(
                1L,
                "Test " + listingType + " Item",
                "Test listing description",
                "Electronics",
                "Library",
                listingType
        );

        return listingRepository.saveAndFlush(listing);
    }

    private String createStoragePath(
            Long listingId,
            String extension
    ) {
        return "listings/"
                + listingId
                + "/"
                + UUID.randomUUID()
                + "."
                + extension;
    }

    private ListingPhoto createPhoto(
            Long listingId,
            int displayOrder
    ) {

        ListingPhoto photo = new ListingPhoto(
                listingId,
                createStoragePath(listingId, "jpg"),
                "image/jpeg",
                245760L,
                displayOrder
        );

        return photoRepository.saveAndFlush(photo);
    }

    private void flushAndClear() {
        photoRepository.flush();
        entityManager.clear();
    }

    private ListingPhoto reloadPhoto(Long photoId) {

        flushAndClear();

        return photoRepository.findById(photoId)
                .orElseThrow();
    }

    // -------------------------------------------------
    // Basic photo persistence
    // -------------------------------------------------

    @Test
    void persistsPhotoForLostListing() {

        Listing listing = createListing("LOST");

        ListingPhoto created = createPhoto(
                listing.getId(),
                0
        );

        ListingPhoto saved = reloadPhoto(created.getId());

        assertNotNull(saved.getId());
        assertEquals(listing.getId(), saved.getListingId());
        assertEquals(created.getStoragePath(), saved.getStoragePath());
        assertEquals("image/jpeg", saved.getContentType());
        assertEquals(245760L, saved.getFileSize());
        assertEquals(0, saved.getDisplayOrder());
        assertNotNull(saved.getCreatedAt());
    }

    @Test
    void persistsPhotoForFoundListing() {

        Listing listing = createListing("FOUND");

        ListingPhoto created = createPhoto(
                listing.getId(),
                0
        );

        ListingPhoto saved = reloadPhoto(created.getId());

        assertNotNull(saved.getId());
        assertEquals(listing.getId(), saved.getListingId());
        assertEquals("image/jpeg", saved.getContentType());
        assertEquals(0, saved.getDisplayOrder());
    }

    @Test
    void persistsPngPhoto() {

        Listing listing = createListing("LOST");

        ListingPhoto photo = new ListingPhoto(
                listing.getId(),
                createStoragePath(listing.getId(), "png"),
                "image/png",
                102400L,
                0
        );

        ListingPhoto created =
                photoRepository.saveAndFlush(photo);

        ListingPhoto saved = reloadPhoto(created.getId());

        assertEquals("image/png", saved.getContentType());
        assertEquals(102400L, saved.getFileSize());
        assertTrue(saved.getStoragePath().endsWith(".png"));
    }

    @Test
    void persistsWebPPhoto() {

        Listing listing = createListing("FOUND");

        ListingPhoto photo = new ListingPhoto(
                listing.getId(),
                createStoragePath(listing.getId(), "webp"),
                "image/webp",
                51200L,
                0
        );

        ListingPhoto created =
                photoRepository.saveAndFlush(photo);

        ListingPhoto saved = reloadPhoto(created.getId());

        assertEquals("image/webp", saved.getContentType());
        assertEquals(51200L, saved.getFileSize());
        assertTrue(saved.getStoragePath().endsWith(".webp"));
    }

    @Test
    void generatesUniquePhotoIds() {

        Listing listing = createListing("LOST");

        ListingPhoto first = createPhoto(
                listing.getId(),
                0
        );

        ListingPhoto second = createPhoto(
                listing.getId(),
                1
        );

        assertNotNull(first.getId());
        assertNotNull(second.getId());
        assertNotEquals(first.getId(), second.getId());
    }

    @Test
    void generatesTimestampImmediatelyAfterSaving() {

        Listing listing = createListing("LOST");

        ListingPhoto photo = createPhoto(
                listing.getId(),
                0
        );

        assertNotNull(
                photo.getCreatedAt(),
                "Saved photo must include a generated timestamp"
        );
    }

    @Test
    void generatedTimestampMatchesReloadedTimestamp() {

        Listing listing = createListing("FOUND");

        ListingPhoto created = createPhoto(
                listing.getId(),
                0
        );

        assertNotNull(created.getCreatedAt());

        ListingPhoto saved = reloadPhoto(created.getId());

        assertNotNull(saved.getCreatedAt());

        assertEquals(
                created.getCreatedAt().toInstant(),
                saved.getCreatedAt().toInstant()
        );
    }

    // -------------------------------------------------
    // Repository retrieval
    // -------------------------------------------------

    @Test
    void retrievesPhotosInDisplayOrder() {

        Listing listing = createListing("LOST");

        createPhoto(listing.getId(), 2);
        createPhoto(listing.getId(), 0);
        createPhoto(listing.getId(), 1);

        flushAndClear();

        List<ListingPhoto> photos =
                photoRepository
                        .findByListingIdOrderByDisplayOrderAsc(
                                listing.getId()
                        );

        assertEquals(3, photos.size());

        assertEquals(
                List.of(0, 1, 2),
                photos.stream()
                        .map(ListingPhoto::getDisplayOrder)
                        .toList()
        );
    }

    @Test
    void retrievesOnlyPhotosBelongingToRequestedListing() {

        Listing firstListing = createListing("LOST");
        Listing secondListing = createListing("FOUND");

        createPhoto(firstListing.getId(), 0);
        createPhoto(firstListing.getId(), 1);
        createPhoto(secondListing.getId(), 0);

        flushAndClear();

        List<ListingPhoto> photos =
                photoRepository
                        .findByListingIdOrderByDisplayOrderAsc(
                                firstListing.getId()
                        );

        assertEquals(2, photos.size());

        assertTrue(
                photos.stream().allMatch(
                        photo -> firstListing.getId()
                                .equals(photo.getListingId())
                )
        );
    }

    @Test
    void returnsEmptyCollectionForListingWithoutPhotos() {

        Listing listing = createListing("FOUND");

        List<ListingPhoto> photos =
                photoRepository
                        .findByListingIdOrderByDisplayOrderAsc(
                                listing.getId()
                        );

        assertTrue(photos.isEmpty());
    }

    @Test
    void findsCoverPhotoByDisplayOrder() {

        Listing listing = createListing("LOST");

        ListingPhoto cover = createPhoto(
                listing.getId(),
                0
        );

        createPhoto(listing.getId(), 1);

        flushAndClear();

        ListingPhoto result =
                photoRepository
                        .findByListingIdAndDisplayOrder(
                                listing.getId(),
                                0
                        )
                        .orElseThrow();

        assertEquals(cover.getId(), result.getId());
        assertEquals(0, result.getDisplayOrder());
    }

    @Test
    void returnsEmptyWhenDisplayOrderDoesNotExist() {

        Listing listing = createListing("LOST");

        createPhoto(listing.getId(), 0);

        assertTrue(
                photoRepository
                        .findByListingIdAndDisplayOrder(
                                listing.getId(),
                                4
                        )
                        .isEmpty()
        );
    }

    @Test
    void findsPhotoByListingIdAndPhotoId() {

        Listing listing = createListing("FOUND");

        ListingPhoto created = createPhoto(
                listing.getId(),
                0
        );

        flushAndClear();

        ListingPhoto result =
                photoRepository
                        .findByListingIdAndId(
                                listing.getId(),
                                created.getId()
                        )
                        .orElseThrow();

        assertEquals(created.getId(), result.getId());
        assertEquals(listing.getId(), result.getListingId());
    }

    @Test
    void doesNotFindPhotoUnderDifferentListing() {

        Listing firstListing = createListing("LOST");
        Listing secondListing = createListing("FOUND");

        ListingPhoto photo = createPhoto(
                firstListing.getId(),
                0
        );

        assertTrue(
                photoRepository
                        .findByListingIdAndId(
                                secondListing.getId(),
                                photo.getId()
                        )
                        .isEmpty()
        );
    }

    @Test
    void findsPhotoByStoragePath() {

        Listing listing = createListing("LOST");

        ListingPhoto created = createPhoto(
                listing.getId(),
                0
        );

        flushAndClear();

        ListingPhoto result =
                photoRepository
                        .findByStoragePath(
                                created.getStoragePath()
                        )
                        .orElseThrow();

        assertEquals(created.getId(), result.getId());
    }

    @Test
    void returnsEmptyForUnknownStoragePath() {

        assertTrue(
                photoRepository
                        .findByStoragePath(
                                "listings/nonexistent.jpg"
                        )
                        .isEmpty()
        );
    }

    @Test
    void countsPhotosForSpecificListing() {

        Listing firstListing = createListing("LOST");
        Listing secondListing = createListing("FOUND");

        createPhoto(firstListing.getId(), 0);
        createPhoto(firstListing.getId(), 1);
        createPhoto(secondListing.getId(), 0);

        assertEquals(
                2L,
                photoRepository.countByListingId(
                        firstListing.getId()
                )
        );

        assertEquals(
                1L,
                photoRepository.countByListingId(
                        secondListing.getId()
                )
        );
    }

    @Test
    void returnsZeroCountForListingWithoutPhotos() {

        Listing listing = createListing("FOUND");

        assertEquals(
                0L,
                photoRepository.countByListingId(
                        listing.getId()
                )
        );
    }

    @Test
    void detectsExistingDisplayOrder() {

        Listing listing = createListing("LOST");

        createPhoto(listing.getId(), 0);

        assertTrue(
                photoRepository
                        .existsByListingIdAndDisplayOrder(
                                listing.getId(),
                                0
                        )
        );

        assertFalse(
                photoRepository
                        .existsByListingIdAndDisplayOrder(
                                listing.getId(),
                                1
                        )
        );
    }

    // -------------------------------------------------
    // Database uniqueness constraints
    // -------------------------------------------------

    @Test
    void rejectsDuplicateStoragePath() {

        Listing firstListing = createListing("LOST");
        Listing secondListing = createListing("FOUND");

        ListingPhoto existing = createPhoto(
                firstListing.getId(),
                0
        );

        ListingPhoto duplicate = new ListingPhoto(
                secondListing.getId(),
                existing.getStoragePath(),
                "image/jpeg",
                245760L,
                0
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> photoRepository.saveAndFlush(duplicate)
        );
    }

    @Test
    void rejectsDuplicateDisplayOrderWithinListing() {

        Listing listing = createListing("LOST");

        createPhoto(listing.getId(), 0);

        ListingPhoto duplicate = new ListingPhoto(
                listing.getId(),
                createStoragePath(listing.getId(), "jpg"),
                "image/jpeg",
                245760L,
                0
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> photoRepository.saveAndFlush(duplicate)
        );
    }

    @Test
    void allowsSameDisplayOrderForDifferentListings() {

        Listing firstListing = createListing("LOST");
        Listing secondListing = createListing("FOUND");

        ListingPhoto first = createPhoto(
                firstListing.getId(),
                0
        );

        ListingPhoto second = createPhoto(
                secondListing.getId(),
                0
        );

        assertNotNull(first.getId());
        assertNotNull(second.getId());
        assertNotEquals(first.getId(), second.getId());

        assertEquals(0, first.getDisplayOrder());
        assertEquals(0, second.getDisplayOrder());
    }

    @Test
    void persistsFivePhotosForOneListing() {

        Listing listing = createListing("FOUND");

        for (int index = 0; index < 5; index++) {
            createPhoto(listing.getId(), index);
        }

        flushAndClear();

        List<ListingPhoto> photos =
                photoRepository
                        .findByListingIdOrderByDisplayOrderAsc(
                                listing.getId()
                        );

        assertEquals(5, photos.size());

        assertEquals(
                List.of(0, 1, 2, 3, 4),
                photos.stream()
                        .map(ListingPhoto::getDisplayOrder)
                        .toList()
        );
    }

    // -------------------------------------------------
    // Entity validation
    // -------------------------------------------------

    @Test
    void rejectsNullListingId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ListingPhoto(
                        null,
                        "listings/photo.jpg",
                        "image/jpeg",
                        100L,
                        0
                )
        );
    }

    @Test
    void rejectsNonPositiveListingId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ListingPhoto(
                        0L,
                        "listings/photo.jpg",
                        "image/jpeg",
                        100L,
                        0
                )
        );
    }

    @Test
    void rejectsNullStoragePath() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ListingPhoto(
                        1L,
                        null,
                        "image/jpeg",
                        100L,
                        0
                )
        );
    }

    @Test
    void rejectsBlankStoragePath() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ListingPhoto(
                        1L,
                        "   ",
                        "image/jpeg",
                        100L,
                        0
                )
        );
    }

    @Test
    void rejectsStoragePathLongerThan512Characters() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ListingPhoto(
                        1L,
                        "a".repeat(513),
                        "image/jpeg",
                        100L,
                        0
                )
        );
    }

    @Test
    void rejectsUnsupportedContentType() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ListingPhoto(
                        1L,
                        "listings/photo.gif",
                        "image/gif",
                        100L,
                        0
                )
        );
    }

    @Test
    void rejectsNullContentType() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ListingPhoto(
                        1L,
                        "listings/photo.jpg",
                        null,
                        100L,
                        0
                )
        );
    }

    @Test
    void rejectsNullFileSize() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ListingPhoto(
                        1L,
                        "listings/photo.jpg",
                        "image/jpeg",
                        null,
                        0
                )
        );
    }

    @Test
    void rejectsZeroFileSize() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ListingPhoto(
                        1L,
                        "listings/photo.jpg",
                        "image/jpeg",
                        0L,
                        0
                )
        );
    }

    @Test
    void rejectsNegativeFileSize() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ListingPhoto(
                        1L,
                        "listings/photo.jpg",
                        "image/jpeg",
                        -1L,
                        0
                )
        );
    }

    @Test
    void rejectsFileSizeGreaterThanFiveMegabytes() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ListingPhoto(
                        1L,
                        "listings/photo.jpg",
                        "image/jpeg",
                        5242881L,
                        0
                )
        );
    }

    @Test
    void acceptsFileSizeAtExactMaximum() {

        Listing listing = createListing("LOST");

        ListingPhoto photo = new ListingPhoto(
                listing.getId(),
                createStoragePath(listing.getId(), "jpg"),
                "image/jpeg",
                5242880L,
                0
        );

        ListingPhoto saved =
                photoRepository.saveAndFlush(photo);

        assertEquals(5242880L, saved.getFileSize());
    }

    @Test
    void rejectsNullDisplayOrder() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ListingPhoto(
                        1L,
                        "listings/photo.jpg",
                        "image/jpeg",
                        100L,
                        null
                )
        );
    }

    @Test
    void rejectsNegativeDisplayOrder() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ListingPhoto(
                        1L,
                        "listings/photo.jpg",
                        "image/jpeg",
                        100L,
                        -1
                )
        );
    }

    @Test
    void rejectsSixthPhotoDisplayPosition() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ListingPhoto(
                        1L,
                        "listings/photo.jpg",
                        "image/jpeg",
                        100L,
                        5
                )
        );
    }

    // -------------------------------------------------
    // API response conversion
    // -------------------------------------------------

    @Test
    void convertsPhotoEntityToResponse() {

        Listing listing = createListing("LOST");

        ListingPhoto photo = createPhoto(
                listing.getId(),
                0
        );

        String signedUrl =
                "https://example.supabase.co/storage/test-photo.jpg";

        ListingPhotoResponse response =
                ListingPhotoResponse.fromEntity(
                        photo,
                        signedUrl
                );

        assertEquals(photo.getId(), response.id());
        assertEquals(photo.getListingId(), response.listingId());
        assertEquals(signedUrl, response.imageUrl());
        assertEquals(photo.getContentType(), response.contentType());
        assertEquals(photo.getFileSize(), response.fileSize());
        assertEquals(photo.getDisplayOrder(), response.displayOrder());
        assertEquals(photo.getCreatedAt(), response.createdAt());
        assertTrue(response.coverPhoto());
    }

    @Test
    void marksFirstPhotoAsCoverPhoto() {

        Listing listing = createListing("FOUND");

        ListingPhoto photo = createPhoto(
                listing.getId(),
                0
        );

        ListingPhotoResponse response =
                ListingPhotoResponse.fromEntity(
                        photo,
                        "https://example.supabase.co/cover.jpg"
                );

        assertTrue(response.coverPhoto());
    }

    @Test
    void doesNotMarkAdditionalPhotoAsCoverPhoto() {

        Listing listing = createListing("FOUND");

        ListingPhoto photo = createPhoto(
                listing.getId(),
                1
        );

        ListingPhotoResponse response =
                ListingPhotoResponse.fromEntity(
                        photo,
                        "https://example.supabase.co/additional.jpg"
                );

        assertFalse(response.coverPhoto());
    }

    @Test
    void responseIncludesGeneratedTimestamp() {

        Listing listing = createListing("LOST");

        ListingPhoto photo = createPhoto(
                listing.getId(),
                0
        );

        ListingPhotoResponse response =
                ListingPhotoResponse.fromEntity(
                        photo,
                        "https://example.supabase.co/photo.jpg"
                );

        assertNotNull(response.createdAt());

        assertEquals(
                photo.getCreatedAt().toInstant(),
                response.createdAt().toInstant()
        );
    }
}