package com.example.s3fileupload.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import com.example.s3fileupload.config.S3Properties;
import com.example.s3fileupload.dto.DownloadedFile;
import com.example.s3fileupload.dto.FileUploadResponse;
import com.example.s3fileupload.exception.FileStorageException;

import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;

@ExtendWith(MockitoExtension.class)
class FileStorageServiceTest {

    @Mock
    private S3Client s3Client;

    private FileStorageService fileStorageService;

    @BeforeEach
    void setUp() {
        S3Properties properties = new S3Properties("ap-south-1", "demo-bucket", null, null, null, false);
        fileStorageService = new FileStorageService(s3Client, properties);
    }

    @Test
    void shouldUploadFileToS3() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "hello.txt",
                "text/plain",
                "hello world".getBytes(StandardCharsets.UTF_8)
        );

        when(s3Client.putObject(
                any(PutObjectRequest.class),
                any(RequestBody.class)
        )).thenReturn(PutObjectResponse.builder().eTag("etag-123").build());

        FileUploadResponse response = fileStorageService.upload(file);

        ArgumentCaptor<PutObjectRequest> captor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(captor.capture(), any(RequestBody.class));

        PutObjectRequest request = captor.getValue();

        assertThat(request.bucket()).isEqualTo("demo-bucket");
        assertThat(request.key()).startsWith("uploads/");
        assertThat(request.key()).endsWith("hello.txt");
        assertThat(request.contentType()).isEqualTo("text/plain");

        assertThat(response.bucket()).isEqualTo("demo-bucket");
        assertThat(response.key()).isEqualTo(request.key());
        assertThat(response.eTag()).isEqualTo("etag-123");
        assertThat(response.contentType()).isEqualTo("text/plain");
        assertThat(response.size()).isEqualTo(11);
    }

    @Test
    void shouldRejectEmptyFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "empty.txt",
                "text/plain",
                new byte[0]
        );

        assertThatThrownBy(() -> fileStorageService.upload(file))
                .isInstanceOf(FileStorageException.class)
                .hasMessage("File must not be empty");

        verifyNoInteractions(s3Client);
    }

    @Test
    void shouldRejectInvalidFileName() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "../secret.txt",
                "text/plain",
                "bad".getBytes(StandardCharsets.UTF_8)
        );

        assertThatThrownBy(() -> fileStorageService.upload(file))
                .isInstanceOf(FileStorageException.class)
                .hasMessage("Invalid file name");

        verifyNoInteractions(s3Client);
    }

    @Test
    void shouldDownloadFileFromS3() {
        String key = "uploads/2026-03-13/abc-hello.txt";
        byte[] content = "hello world".getBytes(StandardCharsets.UTF_8);

        ResponseBytes<GetObjectResponse> responseBytes = ResponseBytes.fromByteArray(
                GetObjectResponse.builder()
                        .contentType("text/plain")
                        .contentLength((long) content.length)
                        .build(),
                content
        );

        when(s3Client.getObjectAsBytes(any(software.amazon.awssdk.services.s3.model.GetObjectRequest.class)))
                .thenReturn(responseBytes);

        DownloadedFile downloadedFile = fileStorageService.download(key);

        assertThat(downloadedFile.filename()).isEqualTo("abc-hello.txt");
        assertThat(downloadedFile.contentType()).isEqualTo("text/plain");
        assertThat(downloadedFile.content()).isEqualTo(content);
        assertThat(downloadedFile.size()).isEqualTo(content.length);
    }

    @Test
    void shouldRejectBlankKeyForDownload() {
        assertThatThrownBy(() -> fileStorageService.download(" "))
                .isInstanceOf(FileStorageException.class)
                .hasMessage("Key must not be blank");

        verifyNoInteractions(s3Client);
    }

    @Test
    void shouldDeleteFileFromS3() {
        String key = "uploads/2026-03-13/abc-hello.txt";

        fileStorageService.delete(key);

        verify(s3Client).deleteObject(argThat((DeleteObjectRequest request) ->
                request.bucket().equals("demo-bucket") &&
                        request.key().equals(key)
        ));
    }

    @Test
    void shouldRejectBlankKeyForDelete() {
        assertThatThrownBy(() -> fileStorageService.delete(" "))
                .isInstanceOf(FileStorageException.class)
                .hasMessage("Key must not be blank");

        verifyNoInteractions(s3Client);
    }
}
