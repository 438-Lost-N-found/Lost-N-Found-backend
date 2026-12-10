package com.lostnfound.api.listing;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ImageValidationServiceTest {

    private ImageValidationService service;

    private static final byte[] JPEG_BYTES = {
            (byte) 0xFF,
            (byte) 0xD8,
            (byte) 0xFF,
            (byte) 0xE0,
            0x00,
            0x01,
            (byte) 0xFF,
            (byte) 0xD9
    };

    private static final byte[] PNG_BYTES = {
            (byte) 0x89,
            0x50,
            0x4E,
            0x47,
            0x0D,
            0x0A,
            0x1A,
            0x0A
    };

    private static final byte[] WEBP_BYTES = {
            'R', 'I', 'F', 'F',
            0x08, 0x00, 0x00, 0x00,
            'W', 'E', 'B', 'P',
            'V', 'P', '8', ' '
    };

    @BeforeEach
    void setUp() {
        service = new ImageValidationService();
    }

    private MockMultipartFile createFile(
            String filename,
            String contentType,
            byte[] bytes
    ) {
        return new MockMultipartFile(
                "file",
                filename,
                contentType,
                bytes
        );
    }

    private void assertRejected(
            MultipartFile file,
            int expectedStatus
    ) {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.validate(file)
        );

        assertEquals(
                expectedStatus,
                exception.getStatusCode().value()
        );
    }

    @Test
    void acceptsJpegSignature() {

        MockMultipartFile file = createFile(
                "photo.jpg",
                "image/jpeg",
                JPEG_BYTES
        );

        ImageValidationService.ValidatedImage result =
                service.validate(file);

        assertEquals("image/jpeg", result.contentType());
        assertEquals("jpg", result.extension());
        assertEquals(JPEG_BYTES.length, result.fileSize());
        assertArrayEquals(JPEG_BYTES, result.bytes());
    }

    @Test
    void acceptsPngSignature() {

        MockMultipartFile file = createFile(
                "photo.png",
                "image/png",
                PNG_BYTES
        );

        ImageValidationService.ValidatedImage result =
                service.validate(file);

        assertEquals("image/png", result.contentType());
        assertEquals("png", result.extension());
        assertEquals(PNG_BYTES.length, result.fileSize());
        assertArrayEquals(PNG_BYTES, result.bytes());
    }

    @Test
    void acceptsWebPSignature() {

        MockMultipartFile file = createFile(
                "photo.webp",
                "image/webp",
                WEBP_BYTES
        );

        ImageValidationService.ValidatedImage result =
                service.validate(file);

        assertEquals("image/webp", result.contentType());
        assertEquals("webp", result.extension());
        assertEquals(WEBP_BYTES.length, result.fileSize());
        assertArrayEquals(WEBP_BYTES, result.bytes());
    }

    @Test
    void acceptsWebPLosslessSignature() {

        byte[] bytes = WEBP_BYTES.clone();
        bytes[15] = 'L';

        ImageValidationService.ValidatedImage result =
                service.validate(
                        createFile(
                                "photo.webp",
                                "image/webp",
                                bytes
                        )
                );

        assertEquals("image/webp", result.contentType());
        assertEquals("webp", result.extension());
    }

    @Test
    void acceptsWebPExtendedSignature() {

        byte[] bytes = WEBP_BYTES.clone();
        bytes[15] = 'X';

        ImageValidationService.ValidatedImage result =
                service.validate(
                        createFile(
                                "photo.webp",
                                "image/webp",
                                bytes
                        )
                );

        assertEquals("image/webp", result.contentType());
    }

    @Test
    void rejectsNullFile() {
        assertRejected(null, 400);
    }

    @Test
    void rejectsEmptyFile() {

        assertRejected(
                createFile(
                        "empty.jpg",
                        "image/jpeg",
                        new byte[0]
                ),
                400
        );
    }

    @Test
    void rejectsFileLargerThanFiveMegabytes() {

        byte[] bytes = new byte[
                (int) ImageValidationService.MAX_FILE_SIZE + 1
        ];

        assertRejected(
                createFile(
                        "large.png",
                        "image/png",
                        bytes
                ),
                413
        );
    }

    @Test
    void acceptsSignatureAtExactSizeLimit() {

        byte[] bytes = new byte[
                (int) ImageValidationService.MAX_FILE_SIZE
        ];

        System.arraycopy(
                PNG_BYTES,
                0,
                bytes,
                0,
                PNG_BYTES.length
        );

        ImageValidationService.ValidatedImage result =
                service.validate(
                        createFile(
                                "large.png",
                                "image/png",
                                bytes
                        )
                );

        assertEquals(
                ImageValidationService.MAX_FILE_SIZE,
                result.fileSize()
        );
    }

    @Test
    void rejectsMissingContentType() {

        assertRejected(
                createFile(
                        "photo.jpg",
                        null,
                        JPEG_BYTES
                ),
                415
        );
    }

    @Test
    void rejectsBlankContentType() {

        assertRejected(
                createFile(
                        "photo.jpg",
                        "   ",
                        JPEG_BYTES
                ),
                415
        );
    }

    @Test
    void rejectsGifContentType() {

        assertRejected(
                createFile(
                        "photo.gif",
                        "image/gif",
                        "GIF89a".getBytes(
                                StandardCharsets.US_ASCII
                        )
                ),
                415
        );
    }

    @Test
    void rejectsSvgContentType() {

        assertRejected(
                createFile(
                        "photo.svg",
                        "image/svg+xml",
                        "<svg></svg>".getBytes(
                                StandardCharsets.UTF_8
                        )
                ),
                415
        );
    }

    @Test
    void rejectsPdfContentType() {

        assertRejected(
                createFile(
                        "document.pdf",
                        "application/pdf",
                        "%PDF-1.7".getBytes(
                                StandardCharsets.US_ASCII
                        )
                ),
                415
        );
    }

    @Test
    void rejectsPlainTextDisguisedAsJpeg() {

        assertRejected(
                createFile(
                        "fake.jpg",
                        "image/jpeg",
                        "This is not an image.".getBytes(
                                StandardCharsets.UTF_8
                        )
                ),
                415
        );
    }

    @Test
    void rejectsPdfDisguisedAsPng() {

        assertRejected(
                createFile(
                        "fake.png",
                        "image/png",
                        "%PDF-1.7".getBytes(
                                StandardCharsets.US_ASCII
                        )
                ),
                415
        );
    }

    @Test
    void rejectsPngDeclaredAsJpeg() {

        assertRejected(
                createFile(
                        "photo.jpg",
                        "image/jpeg",
                        PNG_BYTES
                ),
                415
        );
    }

    @Test
    void rejectsJpegDeclaredAsPng() {

        assertRejected(
                createFile(
                        "photo.png",
                        "image/png",
                        JPEG_BYTES
                ),
                415
        );
    }

    @Test
    void rejectsWebPDeclaredAsJpeg() {

        assertRejected(
                createFile(
                        "photo.jpg",
                        "image/jpeg",
                        WEBP_BYTES
                ),
                415
        );
    }

    @Test
    void rejectsIncompleteJpegSignature() {

        byte[] bytes = {
                (byte) 0xFF,
                (byte) 0xD8,
                (byte) 0xFF
        };

        assertRejected(
                createFile(
                        "broken.jpg",
                        "image/jpeg",
                        bytes
                ),
                415
        );
    }

    @Test
    void rejectsJpegWithoutEndMarker() {

        byte[] bytes = JPEG_BYTES.clone();
        bytes[bytes.length - 1] = 0x00;

        assertRejected(
                createFile(
                        "broken.jpg",
                        "image/jpeg",
                        bytes
                ),
                415
        );
    }

    @Test
    void rejectsIncompletePngSignature() {

        byte[] bytes = {
                (byte) 0x89,
                0x50,
                0x4E,
                0x47
        };

        assertRejected(
                createFile(
                        "broken.png",
                        "image/png",
                        bytes
                ),
                415
        );
    }

    @Test
    void rejectsInvalidPngSignature() {

        byte[] bytes = PNG_BYTES.clone();
        bytes[0] = 0x00;

        assertRejected(
                createFile(
                        "broken.png",
                        "image/png",
                        bytes
                ),
                415
        );
    }

    @Test
    void rejectsIncompleteWebPSignature() {

        byte[] bytes = {
                'R', 'I', 'F', 'F',
                0x00, 0x00, 0x00, 0x00,
                'W', 'E', 'B', 'P'
        };

        assertRejected(
                createFile(
                        "broken.webp",
                        "image/webp",
                        bytes
                ),
                415
        );
    }

    @Test
    void rejectsInvalidWebPContainer() {

        byte[] bytes = WEBP_BYTES.clone();
        bytes[0] = 'X';

        assertRejected(
                createFile(
                        "broken.webp",
                        "image/webp",
                        bytes
                ),
                415
        );
    }

    @Test
    void rejectsInvalidWebPChunk() {

        byte[] bytes = WEBP_BYTES.clone();
        bytes[15] = 'Z';

        assertRejected(
                createFile(
                        "broken.webp",
                        "image/webp",
                        bytes
                ),
                415
        );
    }

    @Test
    void normalizesUppercaseContentType() {

        ImageValidationService.ValidatedImage result =
                service.validate(
                        createFile(
                                "photo.jpg",
                                "IMAGE/JPEG",
                                JPEG_BYTES
                        )
                );

        assertEquals("image/jpeg", result.contentType());
    }

    @Test
    void trimsContentTypeWhitespace() {

        ImageValidationService.ValidatedImage result =
                service.validate(
                        createFile(
                                "photo.png",
                                "  image/png  ",
                                PNG_BYTES
                        )
                );

        assertEquals("image/png", result.contentType());
    }

    @Test
    void determinesExtensionFromDetectedContent() {

        ImageValidationService.ValidatedImage result =
                service.validate(
                        createFile(
                                "incorrect-extension.txt",
                                "image/jpeg",
                                JPEG_BYTES
                        )
                );

        assertEquals("jpg", result.extension());
        assertEquals("image/jpeg", result.contentType());
    }

    @Test
    void handlesFileReadFailure() throws IOException {

        MultipartFile file = mock(MultipartFile.class);

        when(file.isEmpty()).thenReturn(false);
        when(file.getSize()).thenReturn(100L);
        when(file.getContentType()).thenReturn("image/jpeg");

        when(file.getBytes()).thenThrow(
                new IOException("Unable to read file")
        );

        assertRejected(file, 400);
    }

    @Test
    void rejectsUnexpectedEmptyFileContents()
            throws IOException {

        MultipartFile file = mock(MultipartFile.class);

        when(file.isEmpty()).thenReturn(false);
        when(file.getSize()).thenReturn(100L);
        when(file.getContentType()).thenReturn("image/jpeg");
        when(file.getBytes()).thenReturn(new byte[0]);

        assertRejected(file, 400);
    }

    @Test
    void rejectsActualBytesExceedingSizeLimit()
            throws IOException {

        MultipartFile file = mock(MultipartFile.class);

        when(file.isEmpty()).thenReturn(false);
        when(file.getSize()).thenReturn(100L);
        when(file.getContentType()).thenReturn("image/png");

        when(file.getBytes()).thenReturn(
                new byte[
                        (int) ImageValidationService.MAX_FILE_SIZE + 1
                ]
        );

        assertRejected(file, 413);
    }

    @Test
    void verifiesMaximumFileSizeConstant() {

        assertEquals(
                5242880L,
                ImageValidationService.MAX_FILE_SIZE
        );
    }

    @Test
    void verifiesMaximumPhotosPerListingConstant() {

        assertEquals(
                5,
                ImageValidationService.MAX_PHOTOS_PER_LISTING
        );
    }
}