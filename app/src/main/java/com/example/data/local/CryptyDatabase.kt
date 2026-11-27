package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RestaurantEntity::class,
        MealEntity::class,
        CartItemEntity::class,
        AddressEntity::class,
        OrderEntity::class,
        FavoriteEntity::class,
        NotificationEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class CryptyDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao
    abstract fun cartDao(): CartDao
    abstract fun addressDao(): AddressDao
    abstract fun orderDao(): OrderDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun notificationDao(): NotificationDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE orders ADD COLUMN scheduledSlotLabel TEXT")
                db.execSQL("ALTER TABLE orders ADD COLUMN cashTenderedCdf INTEGER")
                db.execSQL("ALTER TABLE orders ADD COLUMN reviewJson TEXT")
            }
        }

        @Volatile
        private var INSTANCE: CryptyDatabase? = null

        fun getInstance(context: Context): CryptyDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CryptyDatabase::class.java,
                    "crypty_local.db"
                ).addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
