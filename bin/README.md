# S3 File Upload / Download / Delete

Spring Boot 4 + Java 25 + AWS SDK v2 + S3 + unit tests + LocalStack integration tests.

## Features

- Upload file to S3
- Download file from S3
- Delete file from S3
- Controller slice tests with `@WebMvcTest`
- Service unit tests with Mockito
- End-to-end integration tests with Testcontainers + LocalStack

## API

### Upload

```bash
curl -X POST http://localhost:8080/api/files \
  -F "file=@/path/to/sample.txt"
```

### Download

```bash
curl "http://localhost:8080/api/files?key=uploads/2026-03-13/abc-file.txt" -OJ
```

### Delete

```bash
curl -X DELETE "http://localhost:8080/api/files?key=uploads/2026-03-13/abc-file.txt"
```

## Configuration

Set the bucket/region in `src/main/resources/application.yml`.

For real AWS credentials, you can use environment variables:

```bash
export AWS_ACCESS_KEY_ID=your-access-key
export AWS_SECRET_ACCESS_KEY=your-secret-key
export AWS_REGION=ap-south-1
```

## Run

```bash
mvn spring-boot:run
```

## Test

Unit + MVC tests:

```bash
mvn test
```

The LocalStack integration tests require Docker.

## Project structure

- `POST /api/files` → upload
- `GET /api/files?key=...` → download
- `DELETE /api/files?key=...` → delete
