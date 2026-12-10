package com.lostnfound.api.listing;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class ListingPhotoService {

    private static final Logger logger =
            LoggerFactory.getLogger(ListingPhotoService.class);

    private final ListingRepository listingRepository;

    private final ListingPhotoRepository photoRepository;

    private final ImageValidationService imageValidationService;

    private final SupabaseStorageService storageService;

    private final EntityManager entityManager;

    public ListingPhotoService(
            ListingRepository listingRepository,
            ListingPhotoRepository photoRepository,
            ImageValidationService imageValidationService,
            SupabaseStorageService storageService,
            EntityManager entityManager
    ) {
        this.listingRepository = listingRepository;
        this.photoRepository = photoRepository;
        this.imageValidationService = imageValidationService;
        this.storageService = storageService;
        this.entityManager = entityManager;
    }

    @Transactional
    public ListingPhotoResponse uploadPhoto(
            Long listingId,
            Long authenticatedUserId,
            MultipartFile file
    ) {

        if (authenticatedUserId == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required."
            );
        }

        Listing listing = entityManager.find(
                Listing.class,
                listingId,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (listing == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Listing not found."
            );
        }

        if (!authenticatedUserId.equals(
                listing.getUserId()
        )) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only upload photos to your own listings."
            );
        }

        List<ListingPhoto> existingPhotos =
                photoRepository
                        .findByListingIdOrderByDisplayOrderAsc(
                                listingId
                        );

        if (existingPhotos.size()
                >= ImageValidationService.MAX_PHOTOS_PER_LISTING) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A listing can contain a maximum of 5 photos."
            );
        }

        int displayOrder = findAvailableDisplayOrder(
                existingPhotos
        );

        ImageValidationService.ValidatedImage image =
                imageValidationService.validate(file);

        String storagePath =
                storageService.generateStoragePath(
                        listingId,
                        image.extension()
                );

        TransactionSynchronizationManager
                .registerSynchronization(
                        new TransactionSynchronization() {

                            @Override
                            public void afterCompletion(int status) {

                                if (status == STATUS_ROLLED_BACK) {

                                    try {
                                        storageService.deleteImage(
                                                storagePath
                                        );
                                    } catch (RuntimeException exception) {
                                        logger.warn(
                                                "Unable to clean up image for listing {}",
                                                listingId
                                        );
                                    }
                                }
                            }
                        }
                );

        storageService.uploadImage(
                storagePath,
                image
        );

        ListingPhoto photo = new ListingPhoto(
                listingId,
                storagePath,
                image.contentType(),
                image.fileSize(),
                displayOrder
        );

        ListingPhoto savedPhoto =
                photoRepository.saveAndFlush(photo);

        String signedUrl =
                storageService.createSignedUrl(
                        storagePath
                );

        return ListingPhotoResponse.fromEntity(
                savedPhoto,
                signedUrl
        );
    }

    @Transactional(readOnly = true)
    public List<ListingPhotoResponse> getPhotos(
            Long listingId
    ) {

        if (!listingRepository.existsById(listingId)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Listing not found."
            );
        }

        return photoRepository
                .findByListingIdOrderByDisplayOrderAsc(
                        listingId
                )
                .stream()
                .map(photo ->
                        ListingPhotoResponse.fromEntity(
                                photo,
                                storageService.createSignedUrl(
                                        photo.getStoragePath()
                                )
                        )
                )
                .toList();
    }

    private int findAvailableDisplayOrder(
            List<ListingPhoto> existingPhotos
    ) {

        for (int order = 0;
             order < ImageValidationService.MAX_PHOTOS_PER_LISTING;
             order++) {

            final int candidate = order;

            boolean occupied = existingPhotos
                    .stream()
                    .anyMatch(photo ->
                            photo.getDisplayOrder() == candidate
                    );

            if (!occupied) {
                return order;
            }
        }

        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "No additional photo slots are available."
        );
    }
}