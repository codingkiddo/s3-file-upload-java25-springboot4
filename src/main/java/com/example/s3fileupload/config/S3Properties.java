package com.example.s3fileupload.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.aws")
public record S3Properties(
        @NotBlank String region,
        @NotBlank String bucket,
        String endpoint,
        String accessKey,
        String secretKey,
        boolean pathStyle
) {
}
