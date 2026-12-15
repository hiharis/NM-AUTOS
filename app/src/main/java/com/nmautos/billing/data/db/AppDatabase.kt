package com.nmautos.billing.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ShopEntity::class,
        PartEntity::class,
        PartAliasEntity::class,
        BillEntity::class,
        BillItemEntity::class,
        ClientEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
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

        private fun buildDatabase(appContext: Context): AppDatabase {
            return Room.databaseBuilder(
                appContext,
                AppDatabase::class.java,
                DATABASE_NAME,
            )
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
            db.execSQL(
                "INSERT OR IGNORE INTO shops (name, prefix, nextBillNumber, phone, address, isActive, createdAt) VALUES (?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any>("NM Autos", DEFAULT_SHOP_PREFIX, 1, "", "", 1, now),
            )
            db.execSQL(
                "INSERT OR IGNORE INTO shops (name, prefix, nextBillNumber, phone, address, isActive, createdAt) VALUES (?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any>("Second Shop", SECOND_SHOP_PREFIX, 1, "", "", 1, now),
            )
        }
    }
}
