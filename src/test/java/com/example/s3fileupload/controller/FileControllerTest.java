package com.example.s3fileupload.controller;

import com.example.s3fileupload.dto.DownloadedFile;
import com.example.s3fileupload.dto.FileUploadResponse;
import com.example.s3fileupload.exception.FileStorageException;
import com.example.s3fileupload.service.FileStorageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(FileController.class)
class FileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FileStorageService fileStorageService;

    @Test
    void shouldUploadFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "hello.txt",
                "text/plain",
                "hello world".getBytes()
        );

        when(fileStorageService.upload(any(MultipartFile.class)))
                .thenReturn(new FileUploadResponse(
                        "demo-bucket",
                        "uploads/2026-03-13/abc-hello.txt",
                        "etag-123",
                        "text/plain",
                        11
                ));

        mockMvc.perform(multipart("/api/files").file(file))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bucket").value("demo-bucket"))
                .andExpect(jsonPath("$.key").value("uploads/2026-03-13/abc-hello.txt"))
                .andExpect(jsonPath("$.eTag").value("etag-123"))
                .andExpect(jsonPath("$.contentType").value("text/plain"))
                .andExpect(jsonPath("$.size").value(11));

        verify(fileStorageService).upload(any(MultipartFile.class));
    }

    @Test
    void shouldReturnBadRequestWhenServiceThrowsException() throws Exception {
        MockMultipartFile emptyFile = new MockMultipartFile(
                "file",
                "empty.txt",
                "text/plain",
                new byte[0]
        );

        when(fileStorageService.upload(any(MultipartFile.class)))
                .thenThrow(new FileStorageException("File must not be empty"));

        mockMvc.perform(multipart("/api/files").file(emptyFile))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("File must not be empty"));
    }

    @Test
    void shouldDownloadFile() throws Exception {
        byte[] content = "hello world".getBytes();

        when(fileStorageService.download("uploads/2026-03-13/abc-hello.txt"))
                .thenReturn(new DownloadedFile(
                        "abc-hello.txt",
                        "text/plain",
                        content,
                        content.length
                ));

        mockMvc.perform(get("/api/files")
                        .param("key", "uploads/2026-03-13/abc-hello.txt"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/plain")))
                .andExpect(header().string("Content-Disposition", containsString("abc-hello.txt")))
                .andExpect(content().bytes(content));
    }

    @Test
    void shouldDeleteFile() throws Exception {
        mockMvc.perform(delete("/api/files")
                        .param("key", "uploads/2026-03-13/abc-hello.txt"))
                .andExpect(status().isNoContent());

        verify(fileStorageService).delete("uploads/2026-03-13/abc-hello.txt");
    }
}
