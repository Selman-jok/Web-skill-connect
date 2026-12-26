package com.skillconnect;

import com.skillconnect.common.ApiException;
import com.skillconnect.dto.BookingDtos.UploadPayload;
import com.skillconnect.service.MediaService;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class MediaValidationTest {

    private final MediaService mediaService = new MediaService(null);

    @Test
    void acceptsValidPngAndPdfWhereAllowed() {
        byte[] png = new byte[]{(byte) 137, 80, 78, 71, 13, 10, 26, 10, 0, 0};
        byte[] decoded = mediaService.decodeUpload(
            new UploadPayload("image/png", Base64.getEncoder().encodeToString(png), "img"), false);
        assertArrayEquals(png, decoded);

        byte[] pdf = "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII);
        byte[] decodedPdf = mediaService.decodeUpload(
            new UploadPayload("application/pdf", Base64.getEncoder().encodeToString(pdf), "cert"), true);
        assertArrayEquals(pdf, decodedPdf);
    }

    @Test
    void rejectsSpoofedMimeAndPublicPdf() {
        byte[] notPng = "hello world".getBytes(StandardCharsets.UTF_8);
        assertThrows(ApiException.class, () -> mediaService.decodeUpload(
            new UploadPayload("image/png", Base64.getEncoder().encodeToString(notPng), "bad"), false));

        byte[] pdf = "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII);
        assertThrows(ApiException.class, () -> mediaService.decodeUpload(
            new UploadPayload("application/pdf", Base64.getEncoder().encodeToString(pdf), "cert"), false));
    }
}
