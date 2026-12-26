package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.dao.*
import com.example.data.entity.*

@Database(
    entities = [
        UserAccountEntity::class,
        JobSiteEntity::class,
        ClientEntity::class,
        ShiftLogEntity::class,
        ShiftPhotoEntity::class,
        InvoiceEntity::class,
        AuditAlertEntity::class,
        InviteTokenEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun jobSiteDao(): JobSiteDao
    abstract fun clientDao(): ClientDao
    abstract fun shiftLogDao(): ShiftLogDao
    abstract fun shiftPhotoDao(): ShiftPhotoDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun auditAlertDao(): AuditAlertDao
    abstract fun inviteDao(): InviteDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "shifttrack_pro_v3_clean.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
