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

class S3RoutesMediaTest{

    @Test
    fun `status-upload READY creates post exactly once`() = testApplication {
        application { module(TestAppConfig.create()) }
        val client = jsonClient()

        val userId = TestData.createUser("u-${UUID.randomUUID()}@test.com")
        val mediaId = TestData.createMedia(userId, status = UploadingStatus.UPLOADING)
        val token = TestData.generateToken(userId)

        val r1 = client.post("/api/momentum/status-upload") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(S3UpdateStatusDTO(UploadingStatus.READY, mediaId.toString(), "title"))
        }
        assertEquals(HttpStatusCode.OK, r1.status)

        val r2 = client.post("/api/momentum/status-upload") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(S3UpdateStatusDTO(UploadingStatus.READY, mediaId.toString(), "title"))
        }
        assertEquals(HttpStatusCode.OK, r2.status)

        val posts = PostsTable.getPostsOfUser(userId)
        assertEquals(1, posts.size, "Post must be created exactly once")
        assertEquals(mediaId, posts[0].mediaId)

        val media = MediaTable.getMediaById(mediaId)
        assertEquals(UploadingStatus.READY, media?.status)
    }

    @Test
    fun `status-upload FAILED deletes media`() = testApplication {
        application { module(TestAppConfig.create()) }
        val client = jsonClient()

        val userId = TestData.createUser("u-${UUID.randomUUID()}@test.com")
        val mediaId = TestData.createMedia(userId, status = UploadingStatus.UPLOADING)
        val token = TestData.generateToken(userId)

        val r = client.post("/api/momentum/status-upload") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(S3UpdateStatusDTO(UploadingStatus.FAILED, mediaId.toString()))
        }
        assertEquals(HttpStatusCode.OK, r.status)

        assertNull(MediaTable.getMediaById(mediaId), "Media must be deleted on FAILED")
        assertEquals(0, PostsTable.getPostsOfUser(userId).size)
    }

    @Test
    fun `get-friends-media returns friends posts but not own`() = testApplication {
        application { module(TestAppConfig.create()) }
        val client = jsonClient()

        val me = TestData.createUser("me-${UUID.randomUUID()}@test.com")
        val friend = TestData.createUser("friend-${UUID.randomUUID()}@test.com")
        TestData.createFriendship(me, friend)

        val myMedia = TestData.createMedia(me)
        TestData.createPost(me, myMedia, "my post")

        val friendMedia = TestData.createMedia(friend, mediaType = MediaType.VIDEO)
        val friendPost = TestData.createPost(friend, friendMedia, "friend post")

        val token = TestData.generateToken(me)
        val response = client.post("/api/momentum/get-friends-media") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }

        assertEquals(HttpStatusCode.OK, response.status)
        val body = response.body<List<PostDTO>>()
        assertEquals(1, body.size, "Only friend's post must be returned")
        assertEquals(friendPost.toString(), body[0].id)
        assertEquals(friend.toString(), body[0].userId)
        assertEquals("friend post", body[0].title)
        assertEquals(MediaType.VIDEO, body[0].mediaType)
    }

    @Test
    fun `get-friends-media returns empty list when no friends`() = testApplication {
        application { module(TestAppConfig.create()) }
        val client = jsonClient()

        val me = TestData.createUser("me-${UUID.randomUUID()}@test.com")
        val token = TestData.generateToken(me)

        val response = client.post("/api/momentum/get-friends-media") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(0, response.body<List<PostDTO>>().size)
    }
}