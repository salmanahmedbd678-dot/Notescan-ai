package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.DocumentEntity
import com.example.data.model.FolderEntity
import com.example.data.model.PageEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [DocumentEntity::class, PageEntity::class, FolderEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun pageDao(): PageDao
    abstract fun folderDao(): FolderDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "DELETE FROM pages WHERE documentId IN (SELECT id FROM documents WHERE title = 'CS201 & Calc Summary Notes')"
                )
                db.execSQL(
                    "DELETE FROM documents WHERE title = 'CS201 & Calc Summary Notes'"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "notescan_database.db"
                )
                .addMigrations(MIGRATION_1_2)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        // Prepopulate default student folders
                        CoroutineScope(Dispatchers.IO).launch {
                            val folderDao = getInstance(context).folderDao()
                            val defaults = listOf(
                                FolderEntity(name = "Lecture Notes", colorHex = "#2563EB"),
                                FolderEntity(name = "Assignments", colorHex = "#10B981"),
                                FolderEntity(name = "Exams & Cheatsheets", colorHex = "#F59E0B"),
                                FolderEntity(name = "Lab Reports", colorHex = "#8B5CF6"),
                                FolderEntity(name = "Research Papers", colorHex = "#EC4899")
                            )
                            defaults.forEach { folderDao.insertFolder(it) }
                        }
                    }
                })
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
