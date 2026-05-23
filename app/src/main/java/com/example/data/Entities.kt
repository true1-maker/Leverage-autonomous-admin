package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "vault_secrets")
data class VaultSecret(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val accountName: String,
    val username: String,
    val passcode: String,
    val targetAccountSecretKey: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "automation_logs")
data class AutomationLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val agentName: String,
    val message: String,
    val category: String, // "INFO", "NAV", "MUTATION", "SUCCESS", "FAILURE"
    val timestamp: Long = System.currentTimeMillis(),
    val screenshotBase64: String? = null // Captured on-device image of failed DOM states
)

@Dao
interface LeverageDao {
    @Query("SELECT * FROM vault_secrets ORDER BY createdAt DESC")
    fun getAllSecrets(): Flow<List<VaultSecret>>

    @Query("SELECT COUNT(*) FROM vault_secrets")
    suspend fun getSecretsCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSecret(secret: VaultSecret)

    @Delete
    suspend fun deleteSecret(secret: VaultSecret)

    @Query("SELECT * FROM automation_logs ORDER BY timestamp DESC")
    fun getAllLogs(): Flow<List<AutomationLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: AutomationLog)

    @Query("DELETE FROM automation_logs")
    suspend fun clearLogs()
}

@Database(entities = [VaultSecret::class, AutomationLog::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): LeverageDao
}
