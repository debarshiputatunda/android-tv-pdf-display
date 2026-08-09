package com.debarshiputatunda.tvpdfdisplay.data.catalog

import androidx.room.Database
import androidx.room.migration.Migration
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PdfDocumentEntity::class,
        PlaylistEntryEntity::class,
        PdfVariantPreferenceEntity::class,
        ExcludedPageEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE pdf_documents ADD COLUMN familyId TEXT")
                db.execSQL("ALTER TABLE pdf_documents ADD COLUMN variant TEXT")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS pdf_variant_preferences (" +
                        "familyId TEXT NOT NULL, preferredVariant TEXT NOT NULL, " +
                        "PRIMARY KEY(familyId))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS excluded_pages (" +
                        "documentId TEXT NOT NULL, pageIndex INTEGER NOT NULL, " +
                        "PRIMARY KEY(documentId, pageIndex), " +
                        "FOREIGN KEY(documentId) REFERENCES pdf_documents(id) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_excluded_pages_documentId " +
                        "ON excluded_pages(documentId)",
                )
            }
        }
    }
}
