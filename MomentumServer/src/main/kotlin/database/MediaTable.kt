package com.example.database
//TODO: изменить newSuspended на suspended, внутри роутов обернуть все в один вызов newSuspended
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.dao.id.EntityID
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.util.UUID

import kotlinx.coroutines.Dispatchers
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction


enum class UploadingStatus(val value: String) {
    UPLOADING("UPLOADING"),
    READY("READY"),
    FAILED("FAILED")
}

enum class MediaType(val value: String) {
    IMAGE("IMAGE"),
    AUDIO("AUDIO"),
    VIDEO("VIDEO")
}

data class MediaModel(
    val id: UUID = UUID.randomUUID(),
    val userId: UUID,
    val mediaType: MediaType,
    val mimeType: String,
    val status: UploadingStatus? = null,
    val objectKey: String,
    val sizeBytes: Long,
    val duration: Long? = null,
)

object MediaTable : Table(name = "media") {
    internal val id = uuid("id")
    internal val userId = uuid("user_id")
    internal val mediaType = varchar("media_type", length = 16)
    internal val mimeType = varchar("mime_type", length = 150)
    internal val status = varchar("status", length = 20).default("UPLOADING")
    internal val objectKey = varchar("object_key", length = 1024).uniqueIndex("ok_uq")
    internal val sizeBytes = long("size_bytes")
    internal val durationMs = long("duration_ms").nullable()

    override val primaryKey = PrimaryKey(id)

    suspend fun insertNewMedia(media: MediaModel): Unit = newSuspendedTransaction(Dispatchers.IO) {
        MediaTable.insert {
            it[id] = media.id
            it[userId] = media.userId
            it[mediaType] = media.mediaType.value
            it[mimeType] = media.mimeType
            it[objectKey] = media.objectKey
            it[sizeBytes] = media.sizeBytes
            it[durationMs] = media.duration
        }
    }

    suspend fun changeStatus(media: MediaModel): Unit = newSuspendedTransaction(Dispatchers.IO)  {
        if(media.status != null){
            MediaTable.update({MediaTable.id eq media.id}){
                it[MediaTable.status] = media.status.value
            }
        }
    }

    suspend fun changeStatus(mediaId: UUID, status: UploadingStatus): Unit = newSuspendedTransaction(Dispatchers.IO) {
        MediaTable.update({ MediaTable.id eq mediaId }) {
            it[MediaTable.status] = status.value
        }
    }

    suspend fun getObjectKeyOfPost(mediaId: UUID): String? = newSuspendedTransaction(Dispatchers.IO) {
            MediaTable
                .select(MediaTable.objectKey)
                .where { MediaTable.id eq mediaId }
                .map{it[MediaTable.objectKey]}
                .singleOrNull()
        }

    suspend fun deleteMedia(mediaId: UUID): Boolean = newSuspendedTransaction(Dispatchers.IO) {
        MediaTable.deleteWhere { MediaTable.id eq mediaId } > 0
    }

    suspend fun getMediaById(mediaId: UUID): MediaModel? = newSuspendedTransaction(Dispatchers.IO) {
        MediaTable
            .selectAll()
            .where { MediaTable.id eq mediaId }
            .map { row ->
                MediaModel(
                    id = row[MediaTable.id],
                    userId = row[MediaTable.userId],
                    mediaType = MediaType.valueOf(row[MediaTable.mediaType]),
                    mimeType = row[MediaTable.mimeType],
                    status = UploadingStatus.valueOf(row[MediaTable.status].uppercase()),
                    objectKey = row[MediaTable.objectKey],
                    sizeBytes = row[MediaTable.sizeBytes],
                    duration = row[MediaTable.durationMs]
                )
            }
            .singleOrNull()
    }

    suspend fun getMediaKeys(userId: UUID): List<String> = newSuspendedTransaction(Dispatchers.IO) {
        MediaTable.selectAll()
            .where { MediaTable.userId eq userId }
            .toList()
            .map{it[MediaTable.objectKey]}
    }

    suspend fun deleteAllMedia(userId: UUID): Boolean = newSuspendedTransaction(Dispatchers.IO){
        MediaTable.deleteWhere { MediaTable.userId eq userId } > 0
    }
}
