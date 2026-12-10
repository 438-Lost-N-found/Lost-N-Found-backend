package com.lostnfound.api.listing;

import java.time.OffsetDateTime;

public record ListingPhotoResponse(
        Long id,
        Long listingId,
        String imageUrl,
        String contentType,
        Long fileSize,
        Integer displayOrder,
        boolean coverPhoto,
        OffsetDateTime createdAt
) {

    public static ListingPhotoResponse fromEntity(
            ListingPhoto photo,
            String imageUrl
    ) {
        return new ListingPhotoResponse(
                photo.getId(),
                photo.getListingId(),
                imageUrl,
                photo.getContentType(),
                photo.getFileSize(),
                photo.getDisplayOrder(),
                Integer.valueOf(0).equals(
                        photo.getDisplayOrder()
                ),
                photo.getCreatedAt()
        );
    }
}