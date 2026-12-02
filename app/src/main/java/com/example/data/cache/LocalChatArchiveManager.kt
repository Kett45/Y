package com.example.data.cache

import android.content.Context
import android.util.Log
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMessageType
import com.google.firebase.Timestamp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.Date
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Manages local GZIP-compressed message archives per chat room (`filesDir/chat_archives/`):
 * - Keeps ONLY the latest [ChatMessage.PAGE_SIZE] (15) messages in the fast recent window so
 *   opening any conversation is instantaneous and never lags.
 * - Compresses all older messages into a dedicated GZIP archive file (`archive_<roomKey>.json.gz`)
 *   that sits idle on disk until the user requests older messages.
 * - Loads older messages from the compressed archive in small chunks of [ChatMessage.PAGE_SIZE] (15)
 *   at a time on [Dispatchers.IO].
 */
object LocalChatArchiveManager {
    private const val TAG = "LocalChatArchive"
    private const val ARCHIVE_DIR_NAME = "chat_archives"
    private const val MAX_ARCHIVED_MESSAGES_PER_ROOM = 600
    private val SAFE_KEY_REGEX = Regex("[^a-zA-Z0-9_-]")

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val roomMutexes = ConcurrentHashMap<String, Mutex>()

    // Fast in-memory cache of ONLY the latest 15 messages per room for instant 0ms chat opening
    private val recentWindowByRoom = ConcurrentHashMap<String, List<ChatMessage>>()

    private fun mutexForRoom(roomKey: String): Mutex {
        return roomMutexes.getOrPut(roomKey) { Mutex() }
    }

    private fun archiveDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, ARCHIVE_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    private fun recentWindowFile(context: Context, roomKey: String): File {
        val safeKey = roomKey.replace(SAFE_KEY_REGEX, "_").take(90)
        return File(archiveDir(context), "recent_$safeKey.json.gz")
    }

    private fun coldArchiveFile(context: Context, roomKey: String): File {
        val safeKey = roomKey.replace(SAFE_KEY_REGEX, "_").take(90)
        return File(archiveDir(context), "archive_$safeKey.json.gz")
    }

    /**
     * Returns the cached latest 15 messages in memory (if already loaded) so the room opens immediately.
     */
    fun peekRecentWindow(roomKey: String): List<ChatMessage> {
        if (roomKey.isBlank()) return emptyList()
        return recentWindowByRoom[roomKey].orEmpty()
    }

    /**
     * Loads the latest 15 messages from the local compressed recent window file on [Dispatchers.IO].
     */
    suspend fun loadRecentWindowAsync(
        context: Context?,
        roomKey: String
    ): List<ChatMessage> = withContext(Dispatchers.IO) {
        if (context == null || roomKey.isBlank()) return@withContext emptyList()
        recentWindowByRoom[roomKey]?.takeIf { it.isNotEmpty() }?.let { return@withContext it }

        mutexForRoom(roomKey).withLock {
            recentWindowByRoom[roomKey]?.takeIf { it.isNotEmpty() }?.let { return@withLock it }
            val file = recentWindowFile(context, roomKey)
            val loaded = readCompressedMessageList(file)
                .sortedWith(compareBy<ChatMessage> { it.effectiveTimeMillis }.thenBy { it.id })
                .takeLast(ChatMessage.PAGE_SIZE)
            if (loaded.isNotEmpty()) {
                recentWindowByRoom[roomKey] = loaded
            }
            loaded
        }
    }

    /**
     * Updates the active 15-message recent window for [roomKey], and compresses any older messages
     * that fell outside the latest 15 window into the room's cold `.json.gz` archive file.
     */
    fun syncLatestWindowAndArchiveOverflow(
        context: Context?,
        roomKey: String,
        latestMessages: List<ChatMessage>
    ) {
        val appCtx = context?.applicationContext ?: return
        if (roomKey.isBlank() || latestMessages.isEmpty()) return

        val sorted = latestMessages
            .distinctBy { it.id }
            .sortedWith(compareBy<ChatMessage> { it.effectiveTimeMillis }.thenBy { it.id })

        val prevWindow = recentWindowByRoom[roomKey].orEmpty()
        val combined = (prevWindow + sorted)
            .distinctBy { it.id }
            .sortedWith(compareBy<ChatMessage> { it.effectiveTimeMillis }.thenBy { it.id })

        val recentSlice = combined.takeLast(ChatMessage.PAGE_SIZE)
        val overflowOlder = if (combined.size > ChatMessage.PAGE_SIZE) {
            combined.dropLast(ChatMessage.PAGE_SIZE)
        } else {
            emptyList()
        }

        recentWindowByRoom[roomKey] = recentSlice

        ioScope.launch {
            mutexForRoom(roomKey).withLock {
                writeCompressedMessageList(recentWindowFile(appCtx, roomKey), recentSlice)
                if (overflowOlder.isNotEmpty()) {
                    mergeIntoColdArchiveLocked(appCtx, roomKey, overflowOlder)
                }
            }
        }
    }

    /**
     * Compresses and stores a batch of older messages into the room's cold `.json.gz` archive file
     * so they sit idle on disk without consuming RAM when the conversation is closed.
     */
    fun archiveOlderMessagesAsync(
        context: Context?,
        roomKey: String,
        olderMessages: List<ChatMessage>
    ) {
        val appCtx = context?.applicationContext ?: return
        if (roomKey.isBlank() || olderMessages.isEmpty()) return
        ioScope.launch {
            mutexForRoom(roomKey).withLock {
                mergeIntoColdArchiveLocked(appCtx, roomKey, olderMessages)
            }
        }
    }

    /**
     * Reads at most [limit] (15) older messages from the local GZIP archive file that are strictly
     * older than [beforeTimeMillis] and not already in [excludeIds].
     */
    suspend fun readOlderChunkFromArchive(
        context: Context?,
        roomKey: String,
        beforeTimeMillis: Long,
        excludeIds: Set<String>,
        limit: Int = ChatMessage.PAGE_SIZE
    ): List<ChatMessage> = withContext(Dispatchers.IO) {
        val appCtx = context?.applicationContext ?: return@withContext emptyList()
        if (roomKey.isBlank() || limit <= 0) return@withContext emptyList()

        mutexForRoom(roomKey).withLock {
            val archiveFile = coldArchiveFile(appCtx, roomKey)
            if (!archiveFile.exists()) return@withLock emptyList()

            val allArchived = readCompressedMessageList(archiveFile)
            if (allArchived.isEmpty()) return@withLock emptyList()

            allArchived
                .filter { msg ->
                    msg.id.isNotBlank() &&
                        msg.id !in excludeIds &&
                        msg.effectiveTimeMillis <= beforeTimeMillis
                }
                .sortedWith(compareBy<ChatMessage> { it.effectiveTimeMillis }.thenBy { it.id })
                .takeLast(limit)
        }
    }

    private fun mergeIntoColdArchiveLocked(
        context: Context,
        roomKey: String,
        incomingOlder: List<ChatMessage>
    ) {
        if (incomingOlder.isEmpty()) return
        val archiveFile = coldArchiveFile(context, roomKey)
        val existing = readCompressedMessageList(archiveFile)
        val byId = LinkedHashMap<String, ChatMessage>(existing.size + incomingOlder.size)
        for (m in existing) {
            if (m.id.isNotBlank()) byId[m.id] = m
        }
        for (m in incomingOlder) {
            if (m.id.isNotBlank()) byId[m.id] = m
        }
        val merged = byId.values
            .sortedWith(compareBy<ChatMessage> { it.effectiveTimeMillis }.thenBy { it.id })
            .takeLast(MAX_ARCHIVED_MESSAGES_PER_ROOM)
        writeCompressedMessageList(archiveFile, merged)
    }

    private fun writeCompressedMessageList(file: File, messages: List<ChatMessage>) {
        runCatching {
            val arr = JSONArray()
            for (msg in messages) {
                arr.put(serializeMessage(msg))
            }
            val tempFile = File(file.parentFile, "${file.name}.tmp")
            FileOutputStream(tempFile).use { fos ->
                GZIPOutputStream(fos).use { gzip ->
                    OutputStreamWriter(gzip, Charsets.UTF_8).use { writer ->
                        writer.write(arr.toString())
                        writer.flush()
                    }
                }
            }
            if (file.exists()) {
                file.delete()
            }
            tempFile.renameTo(file)
        }.onFailure { err ->
            Log.w(TAG, "writeCompressedMessageList(${file.name}) failed: ${err.message}")
        }
    }

    private fun readCompressedMessageList(file: File): List<ChatMessage> {
        if (!file.exists() || file.length() <= 0L) return emptyList()
        return runCatching {
            val jsonText = FileInputStream(file).use { fis ->
                GZIPInputStream(fis).use { gzip ->
                    BufferedReader(InputStreamReader(gzip, Charsets.UTF_8)).use { reader ->
                        reader.readText()
                    }
                }
            }
            if (jsonText.isBlank()) return@runCatching emptyList()
            val arr = JSONArray(jsonText)
            val result = ArrayList<ChatMessage>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                result.add(deserializeMessage(obj))
            }
            result
        }.onFailure { err ->
            Log.w(TAG, "readCompressedMessageList(${file.name}) failed: ${err.message}")
        }.getOrDefault(emptyList())
    }

    private fun serializeMessage(m: ChatMessage): JSONObject = JSONObject().apply {
        put("id", m.id)
        put("chatId", m.chatId)
        put("groupId", m.groupId)
        put("senderUid", m.senderUid)
        put("senderName", m.senderName)
        put("type", m.type)
        put("text", m.text)
        put("isDeleted", m.isDeleted)
        // Media files are already cached on disk by ChatMediaStorageProvider (`filesDir/chat_media_cache`),
        // so we only keep mediaBase64 in the archive if it's small or needed as fallback.
        if (m.mediaBase64.length <= 120_000) {
            put("mediaBase64", m.mediaBase64)
        }
        put("mediaUrl", m.mediaUrl)
        put("mediaMimeType", m.mediaMimeType)
        put("imageWidth", m.imageWidth)
        put("imageHeight", m.imageHeight)
        put("audioDurationSec", m.audioDurationSec)
        put("notificationCategory", m.notificationCategory)
        put("childId", m.childId)
        put("childName", m.childName)
        put("childBlockName", m.childBlockName)
        put("forwardedFromName", m.forwardedFromName)
        put("effectiveTimeMillis", m.effectiveTimeMillis)
    }

    private fun deserializeMessage(obj: JSONObject): ChatMessage {
        val timeMs = obj.optLong("effectiveTimeMillis", 0L)
        val ts = if (timeMs > 0L) Timestamp(Date(timeMs)) else null
        return ChatMessage(
            id = obj.optString("id", ""),
            chatId = obj.optString("chatId", ""),
            groupId = obj.optString("groupId", ""),
            senderUid = obj.optString("senderUid", ""),
            senderName = obj.optString("senderName", ""),
            type = obj.optString("type", ChatMessageType.TEXT.id),
            text = obj.optString("text", ""),
            isDeleted = obj.optBoolean("isDeleted", false),
            mediaBase64 = obj.optString("mediaBase64", ""),
            mediaUrl = obj.optString("mediaUrl", ""),
            mediaMimeType = obj.optString("mediaMimeType", ""),
            imageWidth = obj.optInt("imageWidth", 0),
            imageHeight = obj.optInt("imageHeight", 0),
            audioDurationSec = obj.optInt("audioDurationSec", 0),
            notificationCategory = obj.optString("notificationCategory", ""),
            childId = obj.optString("childId", ""),
            childName = obj.optString("childName", ""),
            childBlockName = obj.optString("childBlockName", ""),
            forwardedFromName = obj.optString("forwardedFromName", ""),
            createdAt = ts,
            updatedAt = ts,
            isPendingOffline = false,
            clientCreatedAtMillis = timeMs
        )
    }
}
