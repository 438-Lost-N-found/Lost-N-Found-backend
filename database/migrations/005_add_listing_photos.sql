-- Migration 005: Add listing photo metadata
--
-- Actual image files are stored in the private
-- Supabase Storage bucket named listing-images.
--
-- This table associates stored images with
-- LOST and FOUND listings.

BEGIN;

CREATE TABLE IF NOT EXISTS public.listing_photos (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    listing_id BIGINT NOT NULL,

    storage_path VARCHAR(512) NOT NULL,

    content_type VARCHAR(50) NOT NULL,

    file_size BIGINT NOT NULL,

    display_order INTEGER NOT NULL DEFAULT 0,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_listing_photos_listing
        FOREIGN KEY (listing_id)
        REFERENCES public.listings(id)
        ON DELETE CASCADE,

    CONSTRAINT uq_listing_photos_storage_path
        UNIQUE (storage_path),

    CONSTRAINT uq_listing_photos_display_order
        UNIQUE (listing_id, display_order),

    CONSTRAINT chk_listing_photos_content_type
        CHECK (
            content_type IN (
                'image/jpeg',
                'image/png',
                'image/webp'
            )
        ),

    CONSTRAINT chk_listing_photos_file_size
        CHECK (
            file_size > 0
            AND file_size <= 5242880
        ),

    CONSTRAINT chk_listing_photos_display_order
        CHECK (
            display_order >= 0
            AND display_order <= 4
        )
);

-- Protect photo metadata from direct client access.
ALTER TABLE public.listing_photos
    ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.listing_photos
    FROM PUBLIC, anon, authenticated;

COMMIT;