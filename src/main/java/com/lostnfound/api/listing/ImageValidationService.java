package com.lostnfound.api.listing;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.Locale;

@Service
public class ImageValidationService {

    public static final long MAX_FILE_SIZE = 5242880L;

    public static final int MAX_PHOTOS_PER_LISTING = 5;

    public ValidatedImage validate(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "An image file is required."
            );
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "Image files must not exceed 5 MB."
            );
        }

        String declaredContentType = file.getContentType();

        if (declaredContentType == null
                || declaredContentType.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Image content type is required."
            );
        }

        declaredContentType = declaredContentType
                .trim()
                .toLowerCase(Locale.ROOT);

        if (!isSupportedContentType(declaredContentType)) {
            throw new ResponseStatusException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Only JPEG, PNG and WebP images are supported."
            );
        }

        byte[] bytes;

        try {
            bytes = file.getBytes();
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unable to read the uploaded image.",
                    exception
            );
        }

        if (bytes.length == 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The uploaded image is empty."
            );
        }

        if (bytes.length > MAX_FILE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "Image files must not exceed 5 MB."
            );
        }

        String detectedContentType = detectContentType(bytes);

        if (detectedContentType == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "The uploaded file is not a supported image."
            );
        }

        if (!detectedContentType.equals(declaredContentType)) {
            throw new ResponseStatusException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "The image content does not match its declared type."
            );
        }

        return new ValidatedImage(
                bytes,
                detectedContentType,
                getExtension(detectedContentType),
                bytes.length
        );
    }

    private boolean isSupportedContentType(String contentType) {

        return "image/jpeg".equals(contentType)
                || "image/png".equals(contentType)
                || "image/webp".equals(contentType);
    }

    private String detectContentType(byte[] bytes) {

        if (isJpeg(bytes)) {
            return "image/jpeg";
        }

        if (isPng(bytes)) {
            return "image/png";
        }

        if (isWebP(bytes)) {
            return "image/webp";
        }

        return null;
    }

    private boolean isJpeg(byte[] bytes) {

        return bytes.length >= 4
                && unsigned(bytes[0]) == 0xFF
                && unsigned(bytes[1]) == 0xD8
                && unsigned(bytes[2]) == 0xFF
                && unsigned(bytes[bytes.length - 2]) == 0xFF
                && unsigned(bytes[bytes.length - 1]) == 0xD9;
    }

    private boolean isPng(byte[] bytes) {

        int[] signature = {
                0x89,
                0x50,
                0x4E,
                0x47,
                0x0D,
                0x0A,
                0x1A,
                0x0A
        };

        if (bytes.length < signature.length) {
            return false;
        }

        for (int index = 0; index < signature.length; index++) {

            if (unsigned(bytes[index]) != signature[index]) {
                return false;
            }
        }

        return true;
    }

    private boolean isWebP(byte[] bytes) {

        if (bytes.length < 16) {
            return false;
        }

        boolean riffHeader =
                bytes[0] == 'R'
                        && bytes[1] == 'I'
                        && bytes[2] == 'F'
                        && bytes[3] == 'F';

        boolean webpHeader =
                bytes[8] == 'W'
                        && bytes[9] == 'E'
                        && bytes[10] == 'B'
                        && bytes[11] == 'P';

        boolean supportedChunk =
                bytes[12] == 'V'
                        && bytes[13] == 'P'
                        && bytes[14] == '8'
                        && (
                            bytes[15] == ' '
                            || bytes[15] == 'L'
                            || bytes[15] == 'X'
                        );

        return riffHeader
                && webpHeader
                && supportedChunk;
    }

    private int unsigned(byte value) {
        return value & 0xFF;
    }

    private String getExtension(String contentType) {

        return switch (contentType) {

            case "image/jpeg" -> "jpg";

            case "image/png" -> "png";

            case "image/webp" -> "webp";

            default -> throw new IllegalArgumentException(
                    "Unsupported image content type."
            );
        };
    }

    public record ValidatedImage(
            byte[] bytes,
            String contentType,
            String extension,
            long fileSize
    ) {
    }
}