package com.example

import com.example.Models.UploadInfoDTO
import com.example.Models.UploadAvatarInfoDTO
import com.example.Models.S3UpdateStatusDTO
import com.example.Models.PresignedURLDTO
import com.example.Models.ReactionsDTO
import com.example.Models.PostDTO
import com.example.Models.DeletePostResponseDTO
import com.example.database.MediaTable
import com.example.database.MediaType
import com.example.database.PostsTable
import com.example.database.PostActionsTable
import com.example.database.UploadingStatus
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.UUID
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.serialization.kotlinx.json.*

class S3RoutesPostsTest{
    @Test
    fun `delete post by non-owner returns forbidden`() = testApplication {
        application { module(TestAppConfig.create()) }
        val client = jsonClient()

        val owner = TestData.createUser("owner-${UUID.randomUUID()}@test.com")
        val other = TestData.createUser("other-${UUID.randomUUID()}@test.com")
        val mediaId = TestData.createMedia(owner)
        val postId = TestData.createPost(owner, mediaId)

        val token = TestData.generateToken(other)
        val response = client.delete("/api/momentum/post/$postId") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }

        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertNotNull(PostsTable.getPostById(postId), "Post must remain")
    }

    @Test
    fun `delete post removes post media and reactions`() = testApplication {
        application { module(TestAppConfig.create()) }
        val client = jsonClient()

        val userId = TestData.createUser("u-${UUID.randomUUID()}@test.com")
        val mediaId = TestData.createMedia(userId, status = UploadingStatus.READY)
        val postId = TestData.createPost(userId, mediaId, "to delete")

        val token = TestData.generateToken(userId)
        val response = client.delete("/api/momentum/post/$postId") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }

        assertEquals(HttpStatusCode.OK, response.status)
        val body = response.body<DeletePostResponseDTO>()
        assertTrue(body.success)

        assertNull(PostsTable.getPostById(postId))
        assertNull(MediaTable.getMediaById(mediaId))
        assertTrue(PostActionsTable.getAllPostReactions(userId, postId).isEmpty())
    }

    @Test
    fun `get-my-media returns own posts with media and reactions`() = testApplication {
        application { module(TestAppConfig.create()) }
        val client = jsonClient()

        val me = TestData.createUser("me-${UUID.randomUUID()}@test.com")
        val media = TestData.createMedia(me, mediaType = MediaType.AUDIO)
        val post = TestData.createPost(me, media, "my post")

        val token = TestData.generateToken(me)
        val response = client.post("/api/momentum/get-my-media") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }

        assertEquals(HttpStatusCode.OK, response.status)
        val body = response.body<List<PostDTO>>()
        assertEquals(1, body.size)
        assertEquals(post.toString(), body[0].id)
        assertEquals("my post", body[0].title)
        assertEquals(MediaType.AUDIO, body[0].mediaType)
        assertEquals(0, body[0].reactions.size)
    }
}