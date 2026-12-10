package com.lostnfound.api.listing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.OffsetDateTime;

@Entity
@Table(name = "listings", schema = "public")
public class Listing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(length = 50)
    private String category;

    @Column(length = 255)
    private String location;

    @Column(name = "listing_type", nullable = false, length = 10)
    private String listingType = "LOST";

    @Column(nullable = false, length = 20)
    private String status = "OPEN";

    @Generated(event = EventType.INSERT)
    @Column(
            name = "created_at",
            nullable = false,
            insertable = false,
            updatable = false
    )
    private OffsetDateTime createdAt;

    protected Listing() {
    }

    // Existing constructor for backward compatibility.
    public Listing(
            Long userId,
            String title,
            String description,
            String category,
            String location
    ) {
        this(
                userId,
                title,
                description,
                category,
                location,
                "LOST"
        );
    }

    // General constructor supporting LOST and FOUND listings.
    public Listing(
            Long userId,
            String title,
            String description,
            String category,
            String location,
            String listingType
    ) {
        if (!"LOST".equals(listingType)
                && !"FOUND".equals(listingType)) {
            throw new IllegalArgumentException(
                    "Listing type must be LOST or FOUND"
            );
        }

        this.userId = userId;
        this.title = title;
        this.description = description;
        this.category = category;
        this.location = location;
        this.listingType = listingType;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getCategory() {
        return category;
    }

    public String getLocation() {
        return location;
    }

    public String getListingType() {
        return listingType;
    }

    public String getStatus() {
        return status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
