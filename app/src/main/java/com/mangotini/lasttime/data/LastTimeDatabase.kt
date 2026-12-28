package com.mangotini.lasttime.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "items")
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String?,
    val colorKey: String?,
    val intervalDays: Int?,
    val note: String,
    val lastDoneAt: Long?,
    val createdAt: Long
)

@Entity(
    tableName = "logs",
    foreignKeys = [
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("itemId")]
)
data class LogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    val doneAt: Long
)

@Dao
interface LastTimeDao {
    @Query("SELECT * FROM items ORDER BY name COLLATE NOCASE, id")
    fun observeItems(): Flow<List<ItemEntity>>

    @Query("SELECT * FROM logs ORDER BY doneAt DESC, id DESC")
    fun observeLogs(): Flow<List<LogEntity>>

    @Query("SELECT * FROM items ORDER BY id")
    suspend fun allItems(): List<ItemEntity>

    @Query("SELECT * FROM logs ORDER BY id")
    suspend fun allLogs(): List<LogEntity>

    @Query("SELECT * FROM items WHERE id = :id LIMIT 1")
    suspend fun getItem(id: Long): ItemEntity?

    @Query("SELECT * FROM logs WHERE id = :id LIMIT 1")
    suspend fun getLog(id: Long): LogEntity?

    @Insert
    suspend fun insertItem(item: ItemEntity): Long

    @Update
    suspend fun updateItem(item: ItemEntity)

    @Query("DELETE FROM items WHERE id = :id")
    suspend fun deleteItem(id: Long)

    @Insert
    suspend fun insertLog(log: LogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(logs: List<LogEntity>)

    @Query("DELETE FROM logs WHERE id = :id")
    suspend fun deleteLog(id: Long)

    @Query("UPDATE items SET lastDoneAt = :lastDoneAt WHERE id = :id")
    suspend fun setLastDoneAt(id: Long, lastDoneAt: Long?)

    @Query("SELECT MAX(doneAt) FROM logs WHERE itemId = :itemId")
    suspend fun newestLogTime(itemId: Long): Long?

    @Query("DELETE FROM logs")
    suspend fun clearLogs()

    @Query("DELETE FROM items")
    suspend fun clearItems()
}

@Database(entities = [ItemEntity::class, LogEntity::class], version = 1, exportSchema = true)
abstract class LastTimeDatabase : RoomDatabase() {
    abstract fun dao(): LastTimeDao

    companion object {
        @Volatile
        private var instance: LastTimeDatabase? = null

        fun get(context: Context): LastTimeDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LastTimeDatabase::class.java,
                    "lasttime.db"
                ).build().also { instance = it }
            }
    }
}
