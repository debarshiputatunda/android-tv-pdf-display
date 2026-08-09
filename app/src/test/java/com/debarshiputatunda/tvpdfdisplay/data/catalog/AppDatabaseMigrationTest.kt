package com.debarshiputatunda.tvpdfdisplay.data.catalog

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppDatabaseMigrationTest {
    @Test
    fun migration_1_to_2_preserves_catalog_and_creates_variant_tables() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-${System.nanoTime()}.db"
        val path = context.getDatabasePath(name)
        path.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(path, null).use { database ->
            database.execSQL(
                "CREATE TABLE pdf_documents (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, " +
                    "source TEXT NOT NULL, path TEXT NOT NULL, sha256 TEXT NOT NULL, " +
                    "pageCount INTEGER NOT NULL, available INTEGER NOT NULL, " +
                    "importedAtEpochMs INTEGER NOT NULL)",
            )
            database.execSQL(
                "CREATE UNIQUE INDEX index_pdf_documents_sha256 ON pdf_documents(sha256)",
            )
            database.execSQL(
                "CREATE TABLE playlist_entries (documentId TEXT NOT NULL PRIMARY KEY, " +
                    "orderIndex INTEGER NOT NULL, selected INTEGER NOT NULL, " +
                    "FOREIGN KEY(documentId) REFERENCES pdf_documents(id) ON DELETE CASCADE)",
            )
            database.execSQL(
                "CREATE UNIQUE INDEX index_playlist_entries_orderIndex " +
                    "ON playlist_entries(orderIndex)",
            )
            database.execSQL(
                "INSERT INTO pdf_documents VALUES " +
                    "('bundled-policy', 'Policy - Original', 'BUNDLED', 'original.pdf', " +
                    "'hash-original', 2, 1, 0)",
            )
            database.execSQL(
                "INSERT INTO playlist_entries VALUES ('bundled-policy', 4, 1)",
            )
            database.version = 1
        }

        val room = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        val database = room.openHelper.writableDatabase

        database.query("SELECT orderIndex, selected FROM playlist_entries").use { cursor ->
            cursor.moveToFirst()
            assertEquals(4, cursor.getInt(0))
            assertEquals(1, cursor.getInt(1))
        }
        assertEquals(0, tableCount(database, "pdf_variant_preferences"))
        assertEquals(0, tableCount(database, "excluded_pages"))
        room.close()
        context.deleteDatabase(name)
    }

    private fun tableCount(
        database: androidx.sqlite.db.SupportSQLiteDatabase,
        table: String,
    ): Int = database.query("SELECT COUNT(*) FROM $table").use { cursor ->
        cursor.moveToFirst()
        cursor.getInt(0)
    }
}
