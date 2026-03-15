package com.example.s3fileupload.dto;

public record FileUploadResponse(
        String bucket,
        String key,
        String eTag,
        String contentType,
        long size
) {
}
