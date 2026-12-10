package com.lostnfound.api.listing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.OffsetDateTime;

@Entity
@Table(
        name = "listing_photos",
        schema = "public",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_listing_photos_storage_path",
                        columnNames = {"storage_path"}
                ),
                @UniqueConstraint(
                        name = "uq_listing_photos_display_order",
                        columnNames = {
                                "listing_id",
                                "display_order"
                        }
                )
        }
)
public class ListingPhoto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(
            name = "listing_id",
            nullable = false
    )
    private Long listingId;

    @Column(
            name = "storage_path",
            nullable = false,
            length = 512
    )
    private String storagePath;

    @Column(
            name = "content_type",
            nullable = false,
            length = 50
    )
    private String contentType;

    @Column(
            name = "file_size",
            nullable = false
    )
    private Long fileSize;

    @Column(
            name = "display_order",
            nullable = false
    )
    private Integer displayOrder;

    @Generated(event = EventType.INSERT)
    @Column(
            name = "created_at",
            nullable = false,
            insertable = false,
            updatable = false
    )
    private OffsetDateTime createdAt;

    protected ListingPhoto() {
        // Required by JPA.
    }

    public ListingPhoto(
            Long listingId,
            String storagePath,
            String contentType,
            Long fileSize,
            Integer displayOrder
    ) {

        if (listingId == null || listingId <= 0) {
            throw new IllegalArgumentException(
                    "A valid listing ID is required."
            );
        }

        if (storagePath == null
                || storagePath.isBlank()
                || storagePath.length() > 512) {
            throw new IllegalArgumentException(
                    "A valid storage path is required."
            );
        }

        if (!"image/jpeg".equals(contentType)
                && !"image/png".equals(contentType)
                && !"image/webp".equals(contentType)) {
            throw new IllegalArgumentException(
                    "Unsupported image content type."
            );
        }

        if (fileSize == null
                || fileSize <= 0
                || fileSize > 5242880L) {
            throw new IllegalArgumentException(
                    "Image size must be between 1 byte and 5 MB."
            );
        }

        if (displayOrder == null
                || displayOrder < 0
                || displayOrder > 4) {
            throw new IllegalArgumentException(
                    "Photo display order must be between 0 and 4."
            );
        }

        this.listingId = listingId;
        this.storagePath = storagePath;
        this.contentType = contentType;
        this.fileSize = fileSize;
        this.displayOrder = displayOrder;
    }

    public Long getId() {
        return id;
    }

    public Long getListingId() {
        return listingId;
    }

    public String getStoragePath() {
        return storagePath;
    }

    public String getContentType() {
        return contentType;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public Integer getDisplayOrder() {
        return displayOrder;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}