package com.stencilia.stenciliaback.storage.service.implementation

import com.stencilia.stenciliaback.storage.StorageConfig
import com.stencilia.stenciliaback.storage.exception.StoredObjectNotFoundException
import com.stencilia.stenciliaback.storage.service.StorageService
import org.springframework.stereotype.Service
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.CopyObjectRequest
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.model.S3Exception
import software.amazon.awssdk.services.s3.S3Configuration
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest
import java.net.URI
import java.time.Duration

@Service
class S3StorageServiceImpl(
    private val config: StorageConfig
) : StorageService {

    private val credentials by lazy {
        StaticCredentialsProvider.create(
            AwsBasicCredentials.create(config.accessKey, config.secretKey)
        )
    }

    private val client: S3Client by lazy {
        S3Client.builder()
            .endpointOverride(URI.create(config.endpoint))
            .region(Region.of(config.region))
            .credentialsProvider(credentials)
            .forcePathStyle(true)
            .build()
    }

    private val presigner: S3Presigner by lazy {
        S3Presigner.builder()
            .endpointOverride(URI.create(config.endpoint))
            .region(Region.of(config.region))
            .credentialsProvider(credentials)
            .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
            .build()
    }

    override fun upload(key: String, bytes: ByteArray, contentType: String): String {
        client.putObject(
            PutObjectRequest.builder()
                .bucket(config.bucket)
                .key(key)
                .contentType(contentType)
                .build(),
            RequestBody.fromBytes(bytes)
        )
        return getSignedUrl(key)
    }

    override fun copy(sourceKey: String, targetKey: String) {
        try {
            client.copyObject(
                CopyObjectRequest.builder()
                    .sourceBucket(config.bucket)
                    .sourceKey(sourceKey)
                    .destinationBucket(config.bucket)
                    .destinationKey(targetKey)
                    .build()
            )
        } catch (e: S3Exception) {
            if (e.awsErrorDetails()?.errorCode() == "NoSuchKey") throw StoredObjectNotFoundException(sourceKey)
            throw e
        }
    }

    override fun delete(key: String) {
        client.deleteObject(
            DeleteObjectRequest.builder()
                .bucket(config.bucket)
                .key(key)
                .build()
        )
    }

    override fun getSignedUrl(key: String): String =
        presigner.presignGetObject(
            GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofHours(1))
                .getObjectRequest(
                    GetObjectRequest.builder()
                        .bucket(config.bucket)
                        .key(key)
                        .build()
                )
                .build()
        ).url().toString()
}
