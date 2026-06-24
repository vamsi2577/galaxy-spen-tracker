package com.vamsi.spenguard.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [SpenEvent::class],
    version = 1,
    exportSchema = true
)
abstract class SpenDatabase : RoomDatabase() {
    abstract fun spenEventDao(): SpenEventDao
}
