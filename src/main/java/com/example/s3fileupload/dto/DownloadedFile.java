package com.example.s3fileupload.dto;

public record DownloadedFile(
        String filename,
        String contentType,
        byte[] content,
        long size
) {
}
