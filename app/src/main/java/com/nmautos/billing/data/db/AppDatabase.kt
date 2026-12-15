package com.nmautos.billing.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.Calendar

@Database(
    entities = [
        ShopEntity::class,
        PartEntity::class,
        PartAliasEntity::class,
        BillEntity::class,
        BillItemEntity::class,
        ClientEntity::class,
    ],
    version = 6,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun shopDao(): ShopDao
    abstract fun partDao(): PartDao
    abstract fun partAliasDao(): PartAliasDao
    abstract fun billDao(): BillDao
    abstract fun billItemDao(): BillItemDao
    abstract fun clientDao(): ClientDao

    companion object {
        const val DATABASE_NAME = "nm_billing.db"
        const val DEFAULT_SHOP_PREFIX = "NMA"
        const val SECOND_SHOP_PREFIX = "SH2"

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: buildDatabase(context.applicationContext).also { instance = it }
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shops ADD COLUMN ownerName TEXT")
            }
        }

        private fun buildDatabase(appContext: Context): AppDatabase {
            return Room.databaseBuilder(
                appContext,
                AppDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_5_6)
                .addCallback(
                    object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            seedDefaultShops(db)
                        }
                    }
                )
                .build()
        }

        internal fun seedDefaultShops(db: SupportSQLiteDatabase) {
            val now = System.currentTimeMillis()
            val currentYear = Calendar.getInstance().get(Calendar.YEAR)
            db.execSQL(
                "INSERT OR IGNORE INTO shops (name, prefix, nextBillNumber, seqYear, ownerName, tagline, phone, address, ntnStrn, isActive, createdAt) VALUES (?, ?, ?, ?, NULL, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any>("NM Autos", DEFAULT_SHOP_PREFIX, 1, currentYear, "", "", "", "", 1, now),
            )
            db.execSQL(
                "INSERT OR IGNORE INTO shops (name, prefix, nextBillNumber, seqYear, ownerName, tagline, phone, address, ntnStrn, isActive, createdAt) VALUES (?, ?, ?, ?, NULL, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any>("Second Shop", SECOND_SHOP_PREFIX, 1, currentYear, "", "", "", "", 1, now),
            )
        }
    }
}
