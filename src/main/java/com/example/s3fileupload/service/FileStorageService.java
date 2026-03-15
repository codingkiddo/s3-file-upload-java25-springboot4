package com.example.s3fileupload.service;

import com.example.s3fileupload.config.S3Properties;
import com.example.s3fileupload.dto.DownloadedFile;
import com.example.s3fileupload.dto.FileUploadResponse;
import com.example.s3fileupload.exception.FileStorageException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.io.IOException;
import java.time.LocalDate;
import java.util.UUID;

@Service
public class FileStorageService {

    private final S3Client s3Client;
    private final S3Properties properties;

    public FileStorageService(S3Client s3Client, S3Properties properties) {
        this.s3Client = s3Client;
        this.properties = properties;
    }

    public FileUploadResponse upload(MultipartFile file) {
        validate(file);

        String originalFilename = StringUtils.hasText(file.getOriginalFilename())
                ? StringUtils.cleanPath(file.getOriginalFilename())
                : "file.bin";

        if (originalFilename.contains("..")) {
            throw new FileStorageException("Invalid file name");
        }

        String safeFilename = originalFilename.replaceAll("\\s+", "-");
        String key = "uploads/" + LocalDate.now() + "/" + UUID.randomUUID() + "-" + safeFilename;

        String contentType = StringUtils.hasText(file.getContentType())
                ? file.getContentType()
                : MediaType.APPLICATION_OCTET_STREAM_VALUE;

        try {
            PutObjectRequest request = PutObjectRequest.builder()
                    .bucket(properties.bucket())
                    .key(key)
                    .contentType(contentType)
                    .build();

            PutObjectResponse response = s3Client.putObject(
                    request,
                    RequestBody.fromBytes(file.getBytes())
            );

            return new FileUploadResponse(
                    properties.bucket(),
                    key,
                    response.eTag(),
                    contentType,
                    file.getSize()
            );
        } catch (IOException e) {
            throw new FileStorageException("Failed to read uploaded file", e);
        } catch (SdkException e) {
            throw new FileStorageException("Failed to upload file to S3: " + e.getMessage(), e);
        }
    }

    public DownloadedFile download(String key) {
        if (!StringUtils.hasText(key)) {
            throw new FileStorageException("Key must not be blank");
        }

        try {
            ResponseBytes<GetObjectResponse> object = s3Client.getObjectAsBytes(
                    GetObjectRequest.builder()
                            .bucket(properties.bucket())
                            .key(key)
                            .build()
            );

            GetObjectResponse response = object.response();
            byte[] content = object.asByteArray();

            String contentType = StringUtils.hasText(response.contentType())
                    ? response.contentType()
                    : MediaType.APPLICATION_OCTET_STREAM_VALUE;

            long size = response.contentLength() != null
                    ? response.contentLength()
                    : content.length;

            return new DownloadedFile(
                    extractFilename(key),
                    contentType,
                    content,
                    size
            );
        } catch (NoSuchKeyException e) {
            throw new FileStorageException("File not found: " + key, e);
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                throw new FileStorageException("File not found: " + key, e);
            }
            throw new FileStorageException("Failed to download file from S3: " + e.getMessage(), e);
        } catch (SdkException e) {
            throw new FileStorageException("Failed to download file from S3: " + e.getMessage(), e);
        }
    }

    public void delete(String key) {
        if (!StringUtils.hasText(key)) {
            throw new FileStorageException("Key must not be blank");
        }

        try {
            s3Client.deleteObject(
                    DeleteObjectRequest.builder()
                            .bucket(properties.bucket())
                            .key(key)
                            .build()
            );
        } catch (SdkException e) {
            throw new FileStorageException("Failed to delete file from S3: " + e.getMessage(), e);
        }
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new FileStorageException("File must not be empty");
        }
    }

    private String extractFilename(String key) {
        int idx = key.lastIndexOf('/');
        return (idx >= 0) ? key.substring(idx + 1) : key;
    }
}
