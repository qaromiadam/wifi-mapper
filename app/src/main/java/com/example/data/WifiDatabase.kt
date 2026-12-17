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
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "wifi_sessions")
data class WifiSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val startTime: Long,
    val durationMs: Long,
    val ssid: String,
    val bssid: String,
    val sampleCount: Int,
    val minRssi: Int,
    val maxRssi: Int,
    val avgRssi: Float,
    val pathLength: Float,
    val pdfPath: String,
    val thumbnailPath: String,
    val isDemo: Boolean
)

@Entity(tableName = "wifi_samples")
data class WifiSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val timestamp: Long,
    val x: Float,
    val y: Float,
    val rssi: Int,
    val score: Float,
    val ssid: String,
    val bssid: String
)

@Dao
interface WifiDao {
    @Query("SELECT * FROM wifi_sessions ORDER BY startTime DESC")
    fun getAllSessions(): Flow<List<WifiSessionEntity>>

    @Query("SELECT * FROM wifi_sessions ORDER BY startTime DESC")
    suspend fun getAllSessionsOnce(): List<WifiSessionEntity>

    @Query("SELECT * FROM wifi_sessions WHERE id = :sessionId")
    suspend fun getSessionById(sessionId: Long): WifiSessionEntity?

    @Query("SELECT * FROM wifi_samples WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    suspend fun getSamplesForSession(sessionId: Long): List<WifiSampleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: WifiSessionEntity): Long

    @Update
    suspend fun updateSession(session: WifiSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSamples(samples: List<WifiSampleEntity>)

    @Query("DELETE FROM wifi_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Long)

    @Query("DELETE FROM wifi_samples WHERE sessionId = :sessionId")
    suspend fun deleteSamplesForSession(sessionId: Long)

    @Query("DELETE FROM wifi_sessions")
    suspend fun deleteAllSessions()

    @Query("DELETE FROM wifi_samples")
    suspend fun deleteAllSamples()
}

@Database(entities = [WifiSessionEntity::class, WifiSampleEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun wifiDao(): WifiDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "wifi_mapper.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}

class WifiRepository(private val dao: WifiDao) {
    val allSessions: Flow<List<WifiSessionEntity>> = dao.getAllSessions()

    suspend fun getAllSessionsOnce() = dao.getAllSessionsOnce()
    suspend fun getSession(id: Long) = dao.getSessionById(id)
    suspend fun getSamples(sessionId: Long) = dao.getSamplesForSession(sessionId)

    suspend fun insertSessionWithSamples(session: WifiSessionEntity, samples: List<WifiSampleEntity>): Long {
        val sessionId = dao.insertSession(session)
        val taggedSamples = samples.map { it.copy(sessionId = sessionId) }
        dao.insertSamples(taggedSamples)
        return sessionId
    }

    suspend fun updateSession(session: WifiSessionEntity) {
        dao.updateSession(session)
    }

    suspend fun deleteSessionCompletely(sessionId: Long) {
        dao.deleteSamplesForSession(sessionId)
        dao.deleteSession(sessionId)
    }

    suspend fun deleteAllSessionsCompletely() {
        dao.deleteAllSamples()
        dao.deleteAllSessions()
    }
}
