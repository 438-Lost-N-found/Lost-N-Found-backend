package com.lostnfound.api.listing;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/items")
public class ItemCreationController {

    private final ListingService listingService;
    private final AuthenticatedUserLookup userLookup;

    public ItemCreationController(
            ListingService listingService,
            AuthenticatedUserLookup userLookup
    ) {
        this.listingService = listingService;
        this.userLookup = userLookup;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ListingResponse createItem(
            @Valid @RequestBody CreateItemRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        if (jwt == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        String subject = jwt.getSubject();

        if (subject == null || subject.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Missing authenticated user ID"
            );
        }

        UUID supabaseUserId;

        try {
            supabaseUserId = UUID.fromString(subject);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid authenticated user ID"
            );
        }

        Long databaseUserId =
                userLookup.findDatabaseUserId(supabaseUserId);

        if (databaseUserId == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user not registered"
            );
        }

        return listingService.createItem(
                request,
                databaseUserId
        );
    }
}
