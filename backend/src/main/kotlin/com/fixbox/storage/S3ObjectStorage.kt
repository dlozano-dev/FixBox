package com.fixbox.storage

import com.fixbox.config.FixboxProperties
import org.springframework.stereotype.Component
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.NoSuchKeyException
import software.amazon.awssdk.services.s3.model.S3Exception
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import java.time.Duration

/** [ObjectStorage] on the AWS SDK v2; clients are built in `StorageConfig`. */
@Component
class S3ObjectStorage(
    private val s3: S3Client,
    private val presigner: S3Presigner,
    properties: FixboxProperties,
) : ObjectStorage {

    private val bucket = properties.storage.bucket

    override fun presignPut(key: String, contentType: String, validity: Duration): PresignedUrl {
        val request = presigner.presignPutObject { presign ->
            presign.signatureDuration(validity)
            presign.putObjectRequest { it.bucket(bucket).key(key).contentType(contentType) }
        }
        return PresignedUrl(request.url().toString(), request.expiration())
    }

    override fun presignGet(key: String, validity: Duration): PresignedUrl {
        val request = presigner.presignGetObject { presign ->
            presign.signatureDuration(validity)
            presign.getObjectRequest { it.bucket(bucket).key(key) }
        }
        return PresignedUrl(request.url().toString(), request.expiration())
    }

    override fun head(key: String): StoredObject? =
        try {
            val response = s3.headObject { it.bucket(bucket).key(key) }
            StoredObject(response.contentType(), response.contentLength())
        } catch (_: NoSuchKeyException) {
            null
        } catch (e: S3Exception) {
            // HEAD has no body, so some servers answer a plain 404 without the NoSuchKey code.
            if (e.statusCode() == 404) null else throw e
        }

    override fun delete(key: String) {
        s3.deleteObject { it.bucket(bucket).key(key) }
    }
}
