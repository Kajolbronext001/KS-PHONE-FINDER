package com.example.data.local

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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "local_locations")
data class LocalLocationEntity(
    @PrimaryKey val id: String,
    val deviceId: String,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double,
    val speedMps: Double,
    val source: String,
    val recordedAtMillis: Long,
    val synced: Boolean
)

@Entity(tableName = "local_alerts")
data class LocalAlertEntity(
    @PrimaryKey val id: String,
    val deviceId: String,
    val deviceName: String,
    val type: String,
    val severity: String,
    val title: String,
    val details: String,
    val acknowledged: Boolean,
    val recordedAtMillis: Long,
    val synced: Boolean
)

@Entity(tableName = "cached_devices")
data class CachedDeviceEntity(
    @PrimaryKey val deviceId: String,
    val name: String,
    val model: String,
    val manufacturer: String,
    val androidVersion: String,
    val sdkInt: Int,
    val online: Boolean,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double,
    val speedMps: Double,
    val batteryPercent: Int,
    val charging: Boolean,
    val networkType: String,
    val simCount: Int,
    val simSummary: String,
    val ringActive: Boolean,
    val recoveryMessage: String,
    val lastSeenMillis: Long
)

@Dao
interface LocationDao {
    @Query("SELECT * FROM local_locations WHERE recordedAtMillis >= :sinceMillis ORDER BY recordedAtMillis DESC")
    fun observeLocationsSince(sinceMillis: Long): Flow<List<LocalLocationEntity>>

    @Query("SELECT * FROM local_locations WHERE synced = 0 ORDER BY recordedAtMillis ASC")
    suspend fun getUnsynced(): List<LocalLocationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: LocalLocationEntity)

    @Query("UPDATE local_locations SET synced = 1 WHERE id = :id")
    suspend fun markSynced(id: String)

    @Query("DELETE FROM local_locations WHERE recordedAtMillis < :cutoffMillis")
    suspend fun pruneOlderThan(cutoffMillis: Long)

    @Query("DELETE FROM local_locations")
    suspend fun clearAll()
}

@Dao
interface AlertDao {
    @Query("SELECT * FROM local_alerts ORDER BY recordedAtMillis DESC")
    fun observeAlerts(): Flow<List<LocalAlertEntity>>

    @Query("SELECT * FROM local_alerts WHERE synced = 0 ORDER BY recordedAtMillis ASC")
    suspend fun getUnsynced(): List<LocalAlertEntity>

    @Query("SELECT COUNT(*) FROM local_alerts WHERE synced = 0")
    fun observeUnsyncedCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: LocalAlertEntity)

    @Query("UPDATE local_alerts SET synced = 1 WHERE id = :id")
    suspend fun markSynced(id: String)

    @Query("UPDATE local_alerts SET acknowledged = 1 WHERE id = :id")
    suspend fun markAcknowledged(id: String)

    @Query("DELETE FROM local_alerts")
    suspend fun clearAll()
}

@Dao
interface DeviceCacheDao {
    @Query("SELECT * FROM cached_devices ORDER BY lastSeenMillis DESC")
    fun observeDevices(): Flow<List<CachedDeviceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(devices: List<CachedDeviceEntity>)

    @Query("DELETE FROM cached_devices WHERE deviceId = :deviceId")
    suspend fun deleteById(deviceId: String)
}

@Database(
    entities = [LocalLocationEntity::class, LocalAlertEntity::class, CachedDeviceEntity::class],
    version = 1,
    exportSchema = false
)
abstract class KsTrackDatabase : RoomDatabase() {
    abstract fun locationDao(): LocationDao
    abstract fun alertDao(): AlertDao
    abstract fun deviceCacheDao(): DeviceCacheDao

    companion object {
        @Volatile
        private var INSTANCE: KsTrackDatabase? = null

        fun getInstance(context: Context): KsTrackDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KsTrackDatabase::class.java,
                    "ks_phone_track.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
