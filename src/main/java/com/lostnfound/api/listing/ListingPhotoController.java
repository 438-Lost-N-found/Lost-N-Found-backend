package com.lostnfound.api.listing;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/items/{listingId}/photos")
public class ListingPhotoController {

    private final ListingPhotoService photoService;

    private final AuthenticatedUserLookup userLookup;

    public ListingPhotoController(
            ListingPhotoService photoService,
            AuthenticatedUserLookup userLookup
    ) {
        this.photoService = photoService;
        this.userLookup = userLookup;
    }

    @PostMapping(
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @ResponseStatus(HttpStatus.CREATED)
    public ListingPhotoResponse uploadPhoto(
            @PathVariable Long listingId,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal Jwt jwt
    ) {

        Long authenticatedUserId =
                resolveAuthenticatedUserId(jwt);

        return photoService.uploadPhoto(
                listingId,
                authenticatedUserId,
                file
        );
    }

    @GetMapping
    public List<ListingPhotoResponse> getPhotos(
            @PathVariable Long listingId,
            @AuthenticationPrincipal Jwt jwt
    ) {

        resolveAuthenticatedUserId(jwt);

        return photoService.getPhotos(listingId);
    }

    private Long resolveAuthenticatedUserId(Jwt jwt) {

        if (jwt == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required."
            );
        }

        String subject = jwt.getSubject();

        if (subject == null || subject.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Missing authenticated user ID."
            );
        }

        UUID supabaseUserId;

        try {

            supabaseUserId = UUID.fromString(subject);

        } catch (IllegalArgumentException exception) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid authenticated user ID."
            );
        }

        Long databaseUserId =
                userLookup.findDatabaseUserId(
                        supabaseUserId
                );

        if (databaseUserId == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user not registered."
            );
        }

        return databaseUserId;
    }
}