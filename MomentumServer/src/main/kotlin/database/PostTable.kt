package com.example.database


import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.javatime.timestampWithTimeZone
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.UUIDColumnType
import org.jetbrains.exposed.sql.deleteWhere
import java.util.UUID

import kotlinx.coroutines.Dispatchers
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction

data class PostModel(
    val id: UUID,
    val userId: UUID,
    val title: String,
    val inUse: Boolean,
    val createdAt: String? = null,
    val mediaId: UUID,
    val viewerIds: List<UUID>? = null
)

object PostsTable : Table("posts") {
    internal val id = uuid("id")
    internal val userId = uuid("user_id")
    internal val createdAt = timestampWithTimeZone("created_at")
    internal val text = varchar("text", 120).nullable()
    internal val inUse = bool("in_use").default(true)
    internal val mediaId = uuid("media_id")
    internal val viewerIds = array("viewer_ids", UUIDColumnType()).nullable()

    override val primaryKey = PrimaryKey(id)

    suspend fun insertNewPost(postModel: PostModel): Unit = newSuspendedTransaction(Dispatchers.IO) {
        PostsTable.insert {
                it[id] = postModel.id
                it[userId] = postModel.userId
                it[text] = postModel.title
                it[inUse] = postModel.inUse
                it[mediaId] = postModel.mediaId
                it[viewerIds] = postModel.viewerIds
        }
    }

    suspend fun getPostsOfUser(userId: UUID): List<PostModel> = newSuspendedTransaction(Dispatchers.IO) {
            PostsTable.selectAll()
                .where { (PostsTable.userId eq userId) and (PostsTable.inUse eq true) }
                .map { row ->
                    PostModel(
                        row[PostsTable.id],
                        row[PostsTable.userId],
                        row[PostsTable.text] ?: "",
                        row[PostsTable.inUse],
                        row[PostsTable.createdAt].toString(),
                        row[PostsTable.mediaId],
                        row[PostsTable.viewerIds]
                    )
                }
        }

    suspend fun deletePost(postId: UUID): Boolean = newSuspendedTransaction(Dispatchers.IO) {
        PostsTable.deleteWhere { PostsTable.id eq postId } > 0
    }

    suspend fun getPostById(postId: UUID): PostModel? = newSuspendedTransaction(Dispatchers.IO) {
        PostsTable
            .selectAll()
            .where { PostsTable.id eq postId }
            .map { row ->
                PostModel(
                    id = row[PostsTable.id],
                    userId = row[PostsTable.userId],
                    title = row[PostsTable.text] ?: "",
                    inUse = row[PostsTable.inUse],
                    createdAt = row[PostsTable.createdAt].toString(),
                    mediaId = row[PostsTable.mediaId],
                    viewerIds = row[PostsTable.viewerIds]
                )
            }
            .singleOrNull()
    }

    suspend fun getPostByMediaId(mediaId: UUID): PostModel? = newSuspendedTransaction(Dispatchers.IO) {
        val posts = PostsTable
            .selectAll()
            .where { PostsTable.mediaId eq mediaId }
            .map { row ->
                PostModel(
                    id = row[PostsTable.id],
                    userId = row[PostsTable.userId],
                    title = row[PostsTable.text] ?: "",
                    inUse = row[PostsTable.inUse],
                    createdAt = row[PostsTable.createdAt].toString(),
                    mediaId = row[PostsTable.mediaId],
                    viewerIds = row[PostsTable.viewerIds]
                )
            }
        if (posts.size > 1) {
            println("[WARN] Multiple posts found for mediaId $mediaId, using the first one")
        }

        posts.firstOrNull()
    }

    suspend fun getPostsIds(userId: UUID): List<UUID> =  newSuspendedTransaction(Dispatchers.IO){
        PostsTable.select(PostsTable.id)
            .where { PostsTable.userId eq userId }
            .map { it[PostsTable.id] }
    }

    suspend fun deleteAllPosts(userId: UUID): Boolean = newSuspendedTransaction(Dispatchers.IO){
        PostsTable.deleteWhere { PostsTable.userId eq userId } > 0
    }

}
