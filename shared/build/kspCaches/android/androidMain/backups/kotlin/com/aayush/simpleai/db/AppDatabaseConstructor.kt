package com.aayush.simpleai.db

import androidx.room.RoomDatabaseConstructor

public actual object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
  actual override fun initialize(): AppDatabase = com.aayush.simpleai.db.AppDatabase_Impl()
}
