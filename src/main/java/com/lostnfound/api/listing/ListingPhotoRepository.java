package com.lostnfound.api.listing;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ListingPhotoRepository
        extends JpaRepository<ListingPhoto, Long> {

    List<ListingPhoto> findByListingIdOrderByDisplayOrderAsc(
            Long listingId
    );

    Optional<ListingPhoto> findByListingIdAndDisplayOrder(
            Long listingId,
            Integer displayOrder
    );

    Optional<ListingPhoto> findByListingIdAndId(
            Long listingId,
            Long id
    );

    Optional<ListingPhoto> findByStoragePath(
            String storagePath
    );

    long countByListingId(
            Long listingId
    );

    boolean existsByListingIdAndDisplayOrder(
            Long listingId,
            Integer displayOrder
    );
}