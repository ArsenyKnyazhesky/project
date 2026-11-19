package com.taskplanner.mobile.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        TaskEntity::class,
        CategoryEntity::class,
        ProjectEntity::class,
        UserEntity::class,
        TagEntity::class,
        CommentEntity::class,
        HistoryLogEntity::class,
        SyncQueueEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun taskDao(): TaskDao
    abstract fun categoryDao(): CategoryDao
    abstract fun projectDao(): ProjectDao
    abstract fun userDao(): UserDao
    abstract fun tagDao(): TagDao
    abstract fun commentDao(): CommentDao
    abstract fun historyLogDao(): HistoryLogDao
    abstract fun syncQueueDao(): SyncQueueDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private const val DATABASE_NAME = "taskplanner.db"

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .addCallback(object : RoomDatabase.Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            // Предзаполнение можно сделать здесь при необходимости
                        }
                    })
                    .fallbackToDestructiveMigration() // Для dev версии, в prod — миграции
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

class Converters {
    @androidx.room.TypeConverter
    fun fromTimestamp(value: Long?): java.time.OffsetDateTime? {
        return value?.let { java.time.Instant.ofEpochMilli(it).atOffset(java.time.ZoneOffset.UTC) }
    }

    @androidx.room.TypeConverter
    fun toTimestamp(value: java.time.OffsetDateTime?): Long? {
        return value?.toInstant()?.toEpochMilli()
    }

    @androidx.room.TypeConverter
    fun fromTaskStatus(value: String?): com.taskplanner.mobile.data.remote.model.TaskStatus? {
        return value?.let { com.taskplanner.mobile.data.remote.model.TaskStatus.fromValue(it) }
    }

    @androidx.room.TypeConverter
    fun toTaskStatus(value: com.taskplanner.mobile.data.remote.model.TaskStatus?): String? {
        return value?.value
    }

    @androidx.room.TypeConverter
    fun fromTaskPriority(value: String?): com.taskplanner.mobile.data.remote.model.TaskPriority? {
        return value?.let { com.taskplanner.mobile.data.remote.model.TaskPriority.fromValue(it) }
    }

    @androidx.room.TypeConverter
    fun toTaskPriority(value: com.taskplanner.mobile.data.remote.model.TaskPriority?): String? {
        return value?.value
    }
}