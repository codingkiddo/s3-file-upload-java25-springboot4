package com.example.s3fileupload.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.localstack.LocalStackContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class FileControllerLocalStackIT {

    private static final String BUCKET = "demo-bucket";

    @Container
    static final LocalStackContainer LOCALSTACK =
            new LocalStackContainer(DockerImageName.parse("localstack/localstack:4.3.0"))
                    .withServices(LocalStackContainer.Service.S3);

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("app.aws.region", LOCALSTACK::getRegion);
        registry.add("app.aws.bucket", () -> BUCKET);
        registry.add("app.aws.endpoint", () -> LOCALSTACK.getEndpointOverride(LocalStackContainer.Service.S3).toString());
        registry.add("app.aws.access-key", LOCALSTACK::getAccessKey);
        registry.add("app.aws.secret-key", LOCALSTACK::getSecretKey);
        registry.add("app.aws.path-style", () -> true);
    }

    @Autowired
    private MockMvc mockMvc;


    @Autowired
    private S3Client s3Client;

    @BeforeEach
    void ensureBucketExists() {
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(BUCKET).build());
        } catch (S3Exception ex) {
            s3Client.createBucket(CreateBucketRequest.builder().bucket(BUCKET).build());
        }
    }

    @Test
    void shouldUploadFileToLocalStackS3() throws Exception {
        byte[] content = "hello from localstack".getBytes(StandardCharsets.UTF_8);

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "hello.txt",
                "text/plain",
                content
        );

        mockMvc.perform(multipart("/api/files").file(file))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bucket").value(BUCKET))
                .andExpect(jsonPath("$.contentType").value("text/plain"))
                .andExpect(jsonPath("$.size").value(content.length))
                .andExpect(jsonPath("$.key").value(containsString("hello.txt")))
                .andExpect(jsonPath("$.eTag").exists());
    }

    @Test
    void shouldUploadThenDownloadFileFromLocalStackS3() throws Exception {
        byte[] content = "hello from download test".getBytes(StandardCharsets.UTF_8);

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "hello.txt",
                "text/plain",
                content
        );

        var uploadResult = mockMvc.perform(multipart("/api/files").file(file))
                .andExpect(status().isCreated())
                .andReturn();
        String uploadedKey = extractKey(uploadResult.getResponse().getContentAsString());

        mockMvc.perform(get("/api/files").param("key", uploadedKey))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/plain")))
                .andExpect(header().string("Content-Disposition", containsString("hello.txt")))
                .andExpect(content().bytes(content));
    }

    @Test
    void shouldUploadThenDeleteFileFromLocalStackS3() throws Exception {
        byte[] content = "hello from delete test".getBytes(StandardCharsets.UTF_8);

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "hello.txt",
                "text/plain",
                content
        );

        var uploadResult = mockMvc.perform(multipart("/api/files").file(file))
                .andExpect(status().isCreated())
                .andReturn();
        String uploadedKey = extractKey(uploadResult.getResponse().getContentAsString());

        mockMvc.perform(delete("/api/files").param("key", uploadedKey))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/files").param("key", uploadedKey))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("File not found: " + uploadedKey));
    }

    private static String extractKey(String json) {
        Matcher matcher = Pattern.compile("\"key\"\s*:\s*\"([^\"]+)\"").matcher(json);
        if (!matcher.find()) {
            throw new IllegalStateException("Could not extract key from response: " + json);
        }
        return matcher.group(1);
    }

}
