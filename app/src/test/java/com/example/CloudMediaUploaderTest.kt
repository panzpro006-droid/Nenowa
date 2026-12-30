package com.example

import com.example.data.CloudStorageConfig
import com.example.data.CloudStorageProvider
import com.example.data.buildBackblazePublicUrl
import com.example.data.buildCloudinaryUploadUrl
import com.example.data.computeCloudinarySignature
import com.example.data.encodeB2FileName
import com.example.data.inferMediaMimeAndExt
import com.example.data.isLocalMediaUri
import com.example.data.isRemoteHttpUrl
import com.example.data.sanitizeStoragePath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudMediaUploaderTest {

    @Test
    fun cloudinarySignature_matchesOfficialSha1Formula() {
        val sig = computeCloudinarySignature(
            params = mapOf(
                "public_id" to "sample_image",
                "eager" to "w_400,h_300,c_pad|w_260,h_200,c_crop",
                "timestamp" to "1315060510"
            ),
            apiSecret = "abcd"
        )
        // Official Cloudinary signature test vector
        assertEquals("bfd09f95f331f558cbd1320e67aa8d488770583e", sig)
    }

    @Test
    fun storageConfig_resolvesProvidersAndAuthModes() {
        val empty = CloudStorageConfig()
        assertFalse(empty.hasAnyProvider)
        assertNull(empty.resolveProvider(CloudStorageProvider.AUTO))

        val unsignedCloudinary = CloudStorageConfig(
            cloudinaryCloudName = "nenowa",
            cloudinaryUploadPreset = "mobile_unsigned"
        )
        assertTrue(unsignedCloudinary.isCloudinaryConfigured)
        assertEquals("Unsigned preset", unsignedCloudinary.cloudinaryAuthModeLabel())
        assertEquals(CloudStorageProvider.CLOUDINARY, unsignedCloudinary.resolveProvider(CloudStorageProvider.AUTO))
        assertNull(unsignedCloudinary.resolveProvider(CloudStorageProvider.BACKBLAZE_B2))

        val both = unsignedCloudinary.copy(
            backblazeKeyId = "key123",
            backblazeApplicationKey = "secret456",
            backblazeBucket = "nenowa-media"
        )
        assertEquals(CloudStorageProvider.CLOUDINARY, both.resolveProvider(CloudStorageProvider.AUTO))
        assertEquals(CloudStorageProvider.BACKBLAZE_B2, both.resolveProvider(CloudStorageProvider.BACKBLAZE_B2))
        assertEquals(CloudStorageProvider.BACKBLAZE_B2, CloudStorageProvider.fromKey("backblaze_b2"))
        assertEquals(CloudStorageProvider.AUTO, CloudStorageProvider.fromKey("unknown"))
    }

    @Test
    fun urlAndPathBuilders_produceSafeHttpsUrls() {
        assertEquals(
            "https://api.cloudinary.com/v1_1/nenowa/video/upload",
            buildCloudinaryUploadUrl("nenowa", "video")
        )
        assertEquals(
            "https://api.cloudinary.com/v1_1/nenowa/image/upload",
            buildCloudinaryUploadUrl("nenowa", "image")
        )
        assertEquals(
            "nenowa/posts/clip_1.mp4",
            sanitizeStoragePath("nenowa/posts/", "clip 1.mp4")
        )
        assertEquals(
            "nenowa/posts/my%20clip.mp4",
            encodeB2FileName("nenowa/posts/my clip.mp4")
        )
        assertEquals(
            "https://f005.backblazeb2.com/file/nenowa-media/nenowa/posts/clip.mp4",
            buildBackblazePublicUrl(
                downloadUrl = "https://f005.backblazeb2.com",
                bucketName = "nenowa-media",
                objectKey = "nenowa/posts/clip.mp4"
            )
        )
        assertEquals(
            "https://cdn.nenowa.app/nenowa/posts/clip.mp4",
            buildBackblazePublicUrl(
                downloadUrl = "https://f005.backblazeb2.com",
                bucketName = "nenowa-media",
                objectKey = "nenowa/posts/clip.mp4",
                customEndpoint = "https://cdn.nenowa.app/"
            )
        )
        assertEquals(
            "https://s3.us-west-004.backblazeb2.com/nenowa-media/nenowa/posts/clip.mp4",
            buildBackblazePublicUrl(
                downloadUrl = "https://f005.backblazeb2.com",
                bucketName = "nenowa-media",
                objectKey = "nenowa/posts/clip.mp4",
                customEndpoint = "https://s3.us-west-004.backblazeb2.com"
            )
        )
    }

    @Test
    fun mimeAndUriClassification_handlesImagesAndVideos() {
        assertEquals("video/mp4" to "mp4", inferMediaMimeAndExt("video/mp4", "video"))
        assertEquals("image/png" to "png", inferMediaMimeAndExt("image/png", "photo"))
        assertEquals("video/quicktime" to "mov", inferMediaMimeAndExt("video/quicktime", "video"))
        assertEquals("video/mp4" to "mp4", inferMediaMimeAndExt(null, "video"))
        assertEquals("image/jpeg" to "jpg", inferMediaMimeAndExt(null, "photo"))

        assertTrue(isRemoteHttpUrl("https://res.cloudinary.com/demo/image/upload/sample.jpg"))
        assertFalse(isRemoteHttpUrl("file:///data/user/0/app/files/post_1.jpg"))
        assertTrue(isLocalMediaUri("file:///data/user/0/app/files/post_1.jpg"))
        assertTrue(isLocalMediaUri("content://media/picker/0/item/7"))
    }
}
