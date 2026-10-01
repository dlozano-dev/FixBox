package com.fixbox.config

import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.S3Configuration
import software.amazon.awssdk.services.s3.model.NoSuchBucketException
import software.amazon.awssdk.services.s3.model.S3Exception
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import java.net.URI

/** S3 clients for the configured bucket (docs/infrastructure.md §3): path-style, static credentials. */
@Configuration(proxyBeanMethods = false)
class StorageConfig(properties: FixboxProperties) {

    private val storage = properties.storage
    private val credentials = StaticCredentialsProvider.create(AwsBasicCredentials.create(storage.accessKey, storage.secretKey))
    private val s3Configuration = S3Configuration.builder().pathStyleAccessEnabled(true).build()

    @Bean(destroyMethod = "close")
    fun s3Client(): S3Client =
        S3Client.builder()
            .endpointOverride(URI.create(storage.endpoint))
            .region(Region.of(storage.region))
            .credentialsProvider(credentials)
            .serviceConfiguration(s3Configuration)
            // Default CRC checksums (SDK ≥ 2.30) are not supported by every S3-compatible server; R2 and SeaweedFS
            // only need them when the operation requires one.
            .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
            .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
            .build()

    @Bean(destroyMethod = "close")
    fun s3Presigner(): S3Presigner =
        S3Presigner.builder()
            .endpointOverride(URI.create(storage.endpoint))
            .region(Region.of(storage.region))
            .credentialsProvider(credentials)
            .serviceConfiguration(s3Configuration)
            .build()

    /** Local and tests only (`fixbox.storage.create-bucket=true`); production buckets are created by hand. */
    @Bean
    @ConditionalOnProperty("fixbox.storage.create-bucket", havingValue = "true")
    fun createBucket(s3: S3Client) = ApplicationRunner {
        try {
            s3.headBucket { it.bucket(storage.bucket) }
        } catch (e: S3Exception) {
            if (e !is NoSuchBucketException && e.statusCode() != 404) throw e
            s3.createBucket { it.bucket(storage.bucket) }
            log.info("Created storage bucket {}", storage.bucket)
        }
    }

    private companion object {
        val log = LoggerFactory.getLogger(StorageConfig::class.java)
    }
}
