package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.ReminderItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sender: String,
    val text: String,
    val language: String,
    val actionBadge: String?,
    val actionDetail: String?,
    val actionSuccess: Boolean,
    val timestampMillis: Long,
    val hasImage: Boolean
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val triggerAtMillis: Long,
    val isCompleted: Boolean,
    val createdAtMillis: Long
)

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestampMillis ASC, id ASC")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY isCompleted ASC, triggerAtMillis ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE isCompleted = 0 ORDER BY triggerAtMillis ASC")
    suspend fun getActiveOnce(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ReminderEntity): Long

    @Query("UPDATE reminders SET isCompleted = :completed WHERE id = :id")
    suspend fun setCompleted(id: Long, completed: Boolean)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Database(
    entities = [ChatMessageEntity::class, ReminderEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ShanviDatabase : RoomDatabase() {
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        @Volatile
        private var instance: ShanviDatabase? = null

        fun getInstance(context: Context): ShanviDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShanviDatabase::class.java,
                    "shanvi_local.db"
                ).build().also { instance = it }
            }
        }
    }
}

class ShanviLocalRepository(private val database: ShanviDatabase) {
    val messages: Flow<List<ChatMessage>> = database.chatMessageDao().observeAll().map { list ->
        list.map { entity ->
            ChatMessage(
                id = entity.id,
                sender = runCatching { MessageSender.valueOf(entity.sender) }.getOrDefault(MessageSender.SHANVI),
                text = entity.text,
                language = entity.language,
                actionBadge = entity.actionBadge,
                actionDetail = entity.actionDetail,
                actionSuccess = entity.actionSuccess,
                timestampMillis = entity.timestampMillis,
                hasImage = entity.hasImage
            )
        }
    }

    val reminders: Flow<List<ReminderItem>> = database.reminderDao().observeAll().map { list ->
        list.map { entity ->
            ReminderItem(
                id = entity.id,
                title = entity.title,
                triggerAtMillis = entity.triggerAtMillis,
                isCompleted = entity.isCompleted,
                createdAtMillis = entity.createdAtMillis
            )
        }
    }

    suspend fun insertMessage(message: ChatMessage): Long =
        database.chatMessageDao().insert(
            ChatMessageEntity(
                sender = message.sender.name,
                text = message.text,
                language = message.language,
                actionBadge = message.actionBadge,
                actionDetail = message.actionDetail,
                actionSuccess = message.actionSuccess,
                timestampMillis = message.timestampMillis,
                hasImage = message.hasImage
            )
        )

    suspend fun clearMessages() = database.chatMessageDao().clearAll()

    suspend fun insertReminder(title: String, triggerAtMillis: Long): Long =
        database.reminderDao().insert(
            ReminderEntity(
                title = title,
                triggerAtMillis = triggerAtMillis,
                isCompleted = false,
                createdAtMillis = System.currentTimeMillis()
            )
        )

    suspend fun setReminderCompleted(id: Long, completed: Boolean) =
        database.reminderDao().setCompleted(id, completed)

    suspend fun deleteReminder(id: Long) = database.reminderDao().deleteById(id)

    suspend fun getActiveRemindersOnce(): List<ReminderItem> =
        database.reminderDao().getActiveOnce().map {
            ReminderItem(
                id = it.id,
                title = it.title,
                triggerAtMillis = it.triggerAtMillis,
                isCompleted = it.isCompleted,
                createdAtMillis = it.createdAtMillis
            )
        }
}
