package com.example.voidbound.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "game_save")
data class SaveSnapshot(
    @PrimaryKey val slotId: Int = 1,
    val planetId: String = "frontier",
    val roomId: String = "exterior",
    val posX: Float = 0f,
    val posY: Float = 0f,
    val posZ: Float = 2f,
    val camYawRad: Float = 0f,
    val hp: Float = 100f,
    val shield: Float = 50f,
    val lampEnergy: Float = 100f,
    val lampUpgradeLevel: Int = 1,
    val vitalityUpgradeLevel: Int = 1,
    val shieldUpgradeLevel: Int = 1,
    val staminaUpgradeLevel: Int = 1,
    val equippedWeaponId: String = "shock_baton",
    val ownedWeaponIds: String = "shock_baton",
    val coins: Int = 0,
    val crystals: Int = 0,
    val relics: Int = 0,
    val medCells: Int = 1,
    val lampShards: Int = 0,
    val collectedIds: String = "",
    val solvedRuneIds: String = "",
    val discoveredLocations: String = "Arrival Ridge",
    val discoveredPlanets: String = "frontier",
    val unlockedPortals: String = "",
    val graphicsQuality: String = "MEDIUM",
    val shadowEnabled: Boolean = true,
    val touchSensitivity: Float = 1.0f,
    val fovDeg: Float = 66f,
    val invertY: Boolean = false,
    val controlOpacity: Float = 0.85f,
    val audioVolume: Float = 0.7f,
    val audioMuted: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Dao
interface SaveDao {
    @Query("SELECT * FROM game_save WHERE slotId = 1 LIMIT 1")
    fun observeSave(): Flow<SaveSnapshot?>

    @Query("SELECT * FROM game_save WHERE slotId = 1 LIMIT 1")
    suspend fun getSave(): SaveSnapshot?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(snapshot: SaveSnapshot)

    @Query("DELETE FROM game_save")
    suspend fun clear()
}

@Database(entities = [SaveSnapshot::class], version = 2, exportSchema = false)
abstract class VoidDatabase : RoomDatabase() {
    abstract fun saveDao(): SaveDao
}

class GameSaveRepository(private val dao: SaveDao) {
    val saveFlow: Flow<SaveSnapshot?> = dao.observeSave()

    suspend fun loadLatest(): SaveSnapshot? = dao.getSave()

    suspend fun saveGame(snapshot: SaveSnapshot) =
        dao.save(snapshot.copy(updatedAtMs = System.currentTimeMillis()))
}
