package com.raceengineer.mobile.data.local

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey val sessionUid: String,
    val trackName: String,
    val sessionTypeName: String,
    val teamName: String?,
    val weatherName: String?,
    val bestLapTimeMs: Long?,
    val startedAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "radio_messages")
data class RadioMessageEntity(
    @PrimaryKey val id: String,
    val eventKey: String,
    val category: String,
    val priority: String,
    val message: String,
    val triggerCondition: String,
    val timestampMs: Long
)

@Entity(tableName = "app_preferences")
data class AppPreferenceEntity(
    @PrimaryKey val key: String,
    val value: String
)

@Dao
interface SessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: SessionEntity)

    @Query("SELECT * FROM sessions ORDER BY updatedAtMs DESC LIMIT 30")
    fun observeRecentSessions(): Flow<List<SessionEntity>>
}

@Dao
interface RadioMessageDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(msg: RadioMessageEntity)

    @Query("SELECT * FROM radio_messages ORDER BY timestampMs DESC LIMIT 150")
    fun observeRecentMessages(): Flow<List<RadioMessageEntity>>

    @Query("DELETE FROM radio_messages")
    suspend fun clearAll()
}

@Dao
interface PreferenceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(pref: AppPreferenceEntity)

    @Query("SELECT value FROM app_preferences WHERE `key` = :key LIMIT 1")
    suspend fun get(key: String): String?
}

@Database(
    entities = [SessionEntity::class, RadioMessageEntity::class, AppPreferenceEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun radioMessageDao(): RadioMessageDao
    abstract fun preferenceDao(): PreferenceDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "race_engineer_mobile.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
