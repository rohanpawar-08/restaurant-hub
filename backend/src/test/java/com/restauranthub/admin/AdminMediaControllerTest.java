package com.restauranthub.admin;

import com.restauranthub.common.exception.GlobalExceptionHandler;
import com.restauranthub.media.MediaStorageService;
import com.restauranthub.media.dto.MediaUploadResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AdminMediaControllerTest {

    private MockMvc mockMvc;

    @Mock
    private MediaStorageService mediaStorageService;

    @InjectMocks
    private AdminMediaController adminMediaController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(adminMediaController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/admin/media/images should accept valid PNG header (89 50 4E 47)")
    void shouldAcceptValidPngUpload() throws Exception {
        byte[] validPngHeader = new byte[]{
                (byte) 0x89, (byte) 0x50, (byte) 0x4E, (byte) 0x47,
                0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D
        };
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "valid-image.png",
                "image/png",
                validPngHeader
        );

        when(mediaStorageService.isConfigured()).thenReturn(true);
        when(mediaStorageService.uploadImage(any(), eq("FOOD")))
                .thenReturn(new MediaUploadResult("/media/food/valid-image.png", "food/valid-image.png"));

        mockMvc.perform(multipart("/api/v1/admin/media/images").file(file))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.url").value("/media/food/valid-image.png"))
                .andExpect(jsonPath("$.publicId").value("food/valid-image.png"));

        verify(mediaStorageService).uploadImage(any(), eq("FOOD"));
    }

    @Test
    @DisplayName("POST /api/v1/admin/media/images should reject corrupt PNG header")
    void shouldRejectCorruptPngUpload() throws Exception {
        byte[] corruptPngHeader = new byte[]{
                (byte) 0x89, (byte) 0x50, (byte) 0x4E, (byte) 0x00,
                0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00
        };
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "corrupt-image.png",
                "image/png",
                corruptPngHeader
        );

        mockMvc.perform(multipart("/api/v1/admin/media/images").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Corrupt or invalid image format detected."));

        verify(mediaStorageService, never()).uploadImage(any(), any());
    }

    @Test
    @DisplayName("POST /api/v1/admin/media/images should reject PNG with old buggy 4th byte (89 50 4E 4E)")
    void shouldRejectPngWithOldBuggyHeader() throws Exception {
        byte[] buggyPngHeader = new byte[]{
                (byte) 0x89, (byte) 0x50, (byte) 0x4E, (byte) 0x4E,
                0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00
        };
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "buggy-signature.png",
                "image/png",
                buggyPngHeader
        );

        mockMvc.perform(multipart("/api/v1/admin/media/images").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Corrupt or invalid image format detected."));

        verify(mediaStorageService, never()).uploadImage(any(), any());
    }

    @Test
    @DisplayName("POST /api/v1/admin/media/images should accept valid JPEG header (FF D8 FF)")
    void shouldAcceptValidJpegUpload() throws Exception {
        byte[] validJpegHeader = new byte[]{
                (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0,
                0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0x01
        };
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "delicious-dish.jpg",
                "image/jpeg",
                validJpegHeader
        );

        when(mediaStorageService.isConfigured()).thenReturn(true);
        when(mediaStorageService.uploadImage(any(), eq("FOOD")))
                .thenReturn(new MediaUploadResult("/media/food/delicious-dish.jpg", "food/delicious-dish.jpg"));

        mockMvc.perform(multipart("/api/v1/admin/media/images").file(file))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.url").value("/media/food/delicious-dish.jpg"))
                .andExpect(jsonPath("$.publicId").value("food/delicious-dish.jpg"));

        verify(mediaStorageService).uploadImage(any(), eq("FOOD"));
    }

    @Test
    @DisplayName("POST /api/v1/admin/media/images should accept valid WEBP header (RIFF....WEBP)")
    void shouldAcceptValidWebpUpload() throws Exception {
        byte[] validWebpHeader = new byte[]{
                'R', 'I', 'F', 'F',
                0x24, 0x00, 0x00, 0x00,
                'W', 'E', 'B', 'P'
        };
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "hero-banner.webp",
                "image/webp",
                validWebpHeader
        );

        when(mediaStorageService.isConfigured()).thenReturn(true);
        when(mediaStorageService.uploadImage(any(), eq("FOOD")))
                .thenReturn(new MediaUploadResult("/media/food/hero-banner.webp", "food/hero-banner.webp"));

        mockMvc.perform(multipart("/api/v1/admin/media/images").file(file))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.url").value("/media/food/hero-banner.webp"))
                .andExpect(jsonPath("$.publicId").value("food/hero-banner.webp"));

        verify(mediaStorageService).uploadImage(any(), eq("FOOD"));
    }
}
