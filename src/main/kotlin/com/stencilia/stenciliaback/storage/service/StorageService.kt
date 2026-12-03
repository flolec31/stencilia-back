package com.stencilia.stenciliaback.storage.service

import com.stencilia.stenciliaback.storage.exception.StoredObjectNotFoundException

interface StorageService {
    /**
     * Uploads [bytes] under the given [key] with the specified [contentType].
     * Returns a presigned URL (1h) for the uploaded object.
     */
    fun upload(key: String, bytes: ByteArray, contentType: String): String

    /**
     * Returns a presigned GET URL (1h) for the object stored under [key].
     */
    fun getSignedUrl(key: String): String

    /**
     * Copies the object stored under [sourceKey] to [targetKey], keeping its content type.
     * Throws [StoredObjectNotFoundException] if there is no object under [sourceKey].
     */
    fun copy(sourceKey: String, targetKey: String)

    /**
     * Deletes the object stored under [key]. No-ops if the key does not exist.
     */
    fun delete(key: String)
}
