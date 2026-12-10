package com.lostnfound.api.listing;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SupabaseStorageService {

    private final RestClient restClient;

    private final String supabaseUrl;

    private final String bucket;

    private final String serviceRoleKey;

    private final int signedUrlExpirationSeconds;

    public SupabaseStorageService(
            @Value("${supabase.url}")
            String supabaseUrl,

            @Value("${supabase.storage.bucket:listing-images}")
            String bucket,

            @Value("${supabase.storage.service-role-key:}")
            String serviceRoleKey,

            @Value("${supabase.storage.signed-url-expiration-seconds:3600}")
            int signedUrlExpirationSeconds
    ) {

        this.supabaseUrl =
                supabaseUrl.replaceAll("/+$", "");

        this.bucket = bucket;

        this.serviceRoleKey = serviceRoleKey;

        this.signedUrlExpirationSeconds =
                signedUrlExpirationSeconds;

        this.restClient = RestClient.builder()
                .baseUrl(this.supabaseUrl)
                .build();
    }

    public String generateStoragePath(
            Long listingId,
            String extension
    ) {

        if (listingId == null || listingId <= 0) {
            throw new IllegalArgumentException(
                    "A valid listing ID is required."
            );
        }

        if (extension == null
                || !List.of("jpg", "png", "webp")
                .contains(extension)) {

            throw new IllegalArgumentException(
                    "Unsupported image extension."
            );
        }

        return "listings/"
                + listingId
                + "/"
                + UUID.randomUUID()
                + "."
                + extension;
    }

    public void uploadImage(
            String storagePath,
            ImageValidationService.ValidatedImage image
    ) {

        ensureConfigured();

        validateStoragePath(storagePath);

        try {

            restClient.post()
                    .uri(builder -> builder
                            .path("/storage/v1/object/")
                            .pathSegment(bucket)
                            .path("/" + storagePath)
                            .build()
                    )
                    .headers(headers -> {
                        headers.set("apikey", serviceRoleKey);
                        headers.setBearerAuth(serviceRoleKey);
                        headers.set("x-upsert", "false");
                    })
                    .contentType(
                            MediaType.parseMediaType(
                                    image.contentType()
                            )
                    )
                    .body(image.bytes())
                    .retrieve()
                    .toBodilessEntity();

        } catch (RestClientException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to upload image to storage."
            );
        }
    }

    public String createSignedUrl(String storagePath) {

        ensureConfigured();

        validateStoragePath(storagePath);

        Map<String, Object> response;

        try {

            response = restClient.post()
                    .uri(builder -> builder
                            .path("/storage/v1/object/sign/")
                            .pathSegment(bucket)
                            .path("/" + storagePath)
                            .build()
                    )
                    .headers(headers -> {
                        headers.set("apikey", serviceRoleKey);
                        headers.setBearerAuth(serviceRoleKey);
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(
                            Map.of(
                                    "expiresIn",
                                    signedUrlExpirationSeconds
                            )
                    )
                    .retrieve()
                    .body(
                            new ParameterizedTypeReference<
                                    Map<String, Object>>() {}
                    );

        } catch (RestClientException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to retrieve the listing image."
            );
        }

        if (response == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Storage returned an empty response."
            );
        }

        Object signedUrlValue = response.get("signedURL");

        if (signedUrlValue == null) {
            signedUrlValue = response.get("signedUrl");
        }

        if (!(signedUrlValue instanceof String signedUrl)
                || signedUrl.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Storage did not return an image URL."
            );
        }

        if (signedUrl.startsWith("/object/sign/")) {

            return supabaseUrl
                    + "/storage/v1"
                    + signedUrl;
        }

        if (signedUrl.startsWith("/storage/v1/object/sign/")) {

            return supabaseUrl + signedUrl;
        }

        if (signedUrl.startsWith(
                supabaseUrl + "/storage/v1/object/sign/"
        )) {

            return signedUrl;
        }

        throw new ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                "Storage returned an invalid image URL."
        );
    }

    public void deleteImage(String storagePath) {

        ensureConfigured();

        validateStoragePath(storagePath);

        try {

            restClient.method(HttpMethod.DELETE)
                    .uri(
                            "/storage/v1/object/{bucket}",
                            bucket
                    )
                    .headers(headers -> {
                        headers.set("apikey", serviceRoleKey);
                        headers.setBearerAuth(serviceRoleKey);
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(
                            Map.of(
                                    "prefixes",
                                    List.of(storagePath)
                            )
                    )
                    .retrieve()
                    .toBodilessEntity();

        } catch (RestClientException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to remove image from storage."
            );
        }
    }

    private void ensureConfigured() {

        if (serviceRoleKey == null
                || serviceRoleKey.isBlank()
                || serviceRoleKey.startsWith("<")) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Image storage is not configured."
            );
        }
    }

    private void validateStoragePath(String storagePath) {

        if (storagePath == null
                || !storagePath.matches(
                        "listings/[1-9][0-9]*/"
                                + "[a-f0-9-]{36}"
                                + "\\.(jpg|png|webp)"
                )) {

            throw new IllegalArgumentException(
                    "Invalid image storage path."
            );
        }
    }
}