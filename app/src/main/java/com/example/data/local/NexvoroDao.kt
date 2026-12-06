package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NexvoroDao {
    @Query("SELECT * FROM video_projects ORDER BY updatedAtMs DESC")
    fun observeProjects(): Flow<List<VideoProjectEntity>>

    @Query("SELECT * FROM video_projects WHERE id = :projectId LIMIT 1")
    fun observeProjectById(projectId: Long): Flow<VideoProjectEntity?>

    @Query("SELECT * FROM video_projects WHERE id = :projectId LIMIT 1")
    suspend fun getProjectById(projectId: Long): VideoProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: VideoProjectEntity): Long

    @Update
    suspend fun updateProject(project: VideoProjectEntity)

    @Query("DELETE FROM video_projects WHERE id = :projectId")
    suspend fun deleteProject(projectId: Long)

    // Clips
    @Query("SELECT * FROM timeline_clips WHERE projectId = :projectId ORDER BY orderIndex ASC")
    fun observeClipsForProject(projectId: Long): Flow<List<TimelineClipEntity>>

    @Query("SELECT * FROM timeline_clips WHERE projectId = :projectId ORDER BY orderIndex ASC")
    suspend fun getClipsForProject(projectId: Long): List<TimelineClipEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClip(clip: TimelineClipEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClips(clips: List<TimelineClipEntity>)

    @Update
    suspend fun updateClip(clip: TimelineClipEntity)

    @Query("DELETE FROM timeline_clips WHERE id = :clipId")
    suspend fun deleteClip(clipId: Long)

    @Query("DELETE FROM timeline_clips WHERE projectId = :projectId")
    suspend fun deleteClipsForProject(projectId: Long)

    // Moments
    @Query("SELECT * FROM detected_moments WHERE projectId = :projectId ORDER BY timestampMs ASC")
    fun observeMomentsForProject(projectId: Long): Flow<List<DetectedMomentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMoments(moments: List<DetectedMomentEntity>)

    @Update
    suspend fun updateMoment(moment: DetectedMomentEntity)

    @Query("DELETE FROM detected_moments WHERE id = :momentId")
    suspend fun deleteMoment(momentId: Long)

    @Query("DELETE FROM detected_moments WHERE projectId = :projectId")
    suspend fun deleteMomentsForProject(projectId: Long)

    // Exports
    @Query("SELECT * FROM export_records ORDER BY createdAtMs DESC")
    fun observeExports(): Flow<List<ExportRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExport(export: ExportRecordEntity): Long

    @Query("DELETE FROM export_records WHERE id = :exportId")
    suspend fun deleteExport(exportId: Long)

    // Custom Memes
    @Query("SELECT * FROM custom_meme_assets ORDER BY createdAtMs DESC")
    fun observeCustomMemes(): Flow<List<CustomMemeAssetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomMeme(asset: CustomMemeAssetEntity): Long

    @Query("DELETE FROM custom_meme_assets WHERE id = :assetId")
    suspend fun deleteCustomMeme(assetId: Long)

    // Saved Scripts & Production Documents
    @Query("SELECT * FROM saved_documents ORDER BY createdAtMs DESC")
    fun observeDocuments(): Flow<List<SavedDocumentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(doc: SavedDocumentEntity): Long

    @Query("DELETE FROM saved_documents WHERE id = :docId")
    suspend fun deleteDocument(docId: Long)

    // Scheduled YouTube Publishes
    @Query("SELECT * FROM scheduled_publishes ORDER BY scheduledPublishAtMs ASC")
    fun observeScheduledPublishes(): Flow<List<ScheduledPublishEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScheduledPublish(item: ScheduledPublishEntity): Long

    @Query("DELETE FROM scheduled_publishes WHERE id = :id")
    suspend fun deleteScheduledPublish(id: Long)

    // Captured NEXVORO Chat History Sessions & Voice/Chat Logs (ChatGPT / Grok style)
    @Query("SELECT * FROM nexvoro_chat_sessions ORDER BY updatedAtMs DESC")
    fun observeChatSessions(): Flow<List<NexvoroChatSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChatSession(session: NexvoroChatSessionEntity)

    @Query("DELETE FROM nexvoro_chat_sessions WHERE sessionId = :sessionId")
    suspend fun deleteChatSession(sessionId: String)

    @Query("SELECT * FROM nexvoro_chat_logs WHERE sessionId = :sessionId ORDER BY createdAtMs ASC")
    suspend fun getChatLogsForSession(sessionId: String): List<NexvoroChatLogEntity>

    @Query("SELECT * FROM nexvoro_chat_logs ORDER BY createdAtMs ASC")
    suspend fun getAllChatLogs(): List<NexvoroChatLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatLog(log: NexvoroChatLogEntity): Long

    @Query("DELETE FROM nexvoro_chat_logs WHERE sessionId = :sessionId")
    suspend fun deleteChatLogsForSession(sessionId: String)

    @Query("DELETE FROM nexvoro_chat_logs")
    suspend fun clearChatLogs()

    // Persistent Owner Memory (Name, Preferences, Routine, Notes)
    @Query("SELECT * FROM nexvoro_memories ORDER BY updatedAtMs DESC")
    fun observeMemories(): Flow<List<NexvoroMemoryEntity>>

    @Query("SELECT * FROM nexvoro_memories ORDER BY updatedAtMs DESC")
    suspend fun getAllMemories(): List<NexvoroMemoryEntity>

    @Query("SELECT * FROM nexvoro_memories WHERE LOWER(memoryKey) = LOWER(:key) LIMIT 1")
    suspend fun findMemoryByKey(key: String): NexvoroMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(memory: NexvoroMemoryEntity): Long

    @Query("DELETE FROM nexvoro_memories WHERE id = :id")
    suspend fun deleteMemory(id: Long)

    @Query("DELETE FROM nexvoro_memories")
    suspend fun clearMemories()
}

