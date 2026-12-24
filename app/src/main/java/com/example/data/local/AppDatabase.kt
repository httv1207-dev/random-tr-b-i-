package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface PickHistoryDao {
    @Query("SELECT * FROM pick_history ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<PickRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: PickRecord): Long

    @Query("UPDATE pick_history SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Int, status: String)

    @Query("DELETE FROM pick_history WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("DELETE FROM pick_history")
    suspend fun clearAll()
}

@Dao
interface StudentDao {
    @Query("SELECT * FROM students ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<StudentEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(student: StudentEntry): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(students: List<StudentEntry>)

    @Query("UPDATE students SET isCalled = :isCalled, lastCalledAt = :calledAt WHERE id = :id")
    suspend fun markCalled(id: Int, isCalled: Boolean, calledAt: Long?)

    @Query("UPDATE students SET isAbsent = :isAbsent WHERE id = :id")
    suspend fun markAbsent(id: Int, isAbsent: Boolean)

    @Query("UPDATE students SET isCalled = 0")
    suspend fun resetAllCalled()

    @Query("DELETE FROM students WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("DELETE FROM students")
    suspend fun clearAll()
}

@Database(
    entities = [PickRecord::class, StudentEntry::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun pickHistoryDao(): PickHistoryDao
    abstract fun studentDao(): StudentDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "tra_bai_ai.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
