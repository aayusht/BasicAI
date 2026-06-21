package com.aayush.simpleai.db

import androidx.room.InvalidationTracker
import androidx.room.RoomOpenDelegate
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.room.util.TableInfo
import androidx.room.util.TableInfo.Companion.read
import androidx.room.util.dropFtsSyncTriggers
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import javax.`annotation`.processing.Generated
import kotlin.Lazy
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.Map
import kotlin.collections.MutableList
import kotlin.collections.MutableMap
import kotlin.collections.MutableSet
import kotlin.collections.Set
import kotlin.collections.mutableListOf
import kotlin.collections.mutableMapOf
import kotlin.collections.mutableSetOf
import kotlin.reflect.KClass

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class AppDatabase_Impl : AppDatabase() {
  private val _chatHistoryDao: Lazy<ChatHistoryDao> = lazy {
    ChatHistoryDao_Impl(this)
  }

  protected override fun createOpenDelegate(): RoomOpenDelegate {
    val _openDelegate: RoomOpenDelegate = object : RoomOpenDelegate(1, "9d4031d3d4287f89c814a95c60fb489a", "bbdff48753b875f0fa2348adc805654f") {
      public override fun createAllTables(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE IF NOT EXISTS `ChatHistory` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `additionalSystemPrompt` TEXT NOT NULL, `messages` TEXT NOT NULL, `timestamp` INTEGER NOT NULL)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        connection.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '9d4031d3d4287f89c814a95c60fb489a')")
      }

      public override fun dropAllTables(connection: SQLiteConnection) {
        connection.execSQL("DROP TABLE IF EXISTS `ChatHistory`")
      }

      public override fun onCreate(connection: SQLiteConnection) {
      }

      public override fun onOpen(connection: SQLiteConnection) {
        internalInitInvalidationTracker(connection)
      }

      public override fun onPreMigrate(connection: SQLiteConnection) {
        dropFtsSyncTriggers(connection)
      }

      public override fun onPostMigrate(connection: SQLiteConnection) {
      }

      public override fun onValidateSchema(connection: SQLiteConnection): RoomOpenDelegate.ValidationResult {
        val _columnsChatHistory: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsChatHistory.put("id", TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChatHistory.put("additionalSystemPrompt", TableInfo.Column("additionalSystemPrompt", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChatHistory.put("messages", TableInfo.Column("messages", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsChatHistory.put("timestamp", TableInfo.Column("timestamp", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysChatHistory: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesChatHistory: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoChatHistory: TableInfo = TableInfo("ChatHistory", _columnsChatHistory, _foreignKeysChatHistory, _indicesChatHistory)
        val _existingChatHistory: TableInfo = read(connection, "ChatHistory")
        if (!_infoChatHistory.equals(_existingChatHistory)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |ChatHistory(com.aayush.simpleai.db.ChatHistory).
              | Expected:
              |""".trimMargin() + _infoChatHistory + """
              |
              | Found:
              |""".trimMargin() + _existingChatHistory)
        }
        return RoomOpenDelegate.ValidationResult(true, null)
      }
    }
    return _openDelegate
  }

  protected override fun createInvalidationTracker(): InvalidationTracker {
    val _shadowTablesMap: MutableMap<String, String> = mutableMapOf()
    val _viewTables: MutableMap<String, Set<String>> = mutableMapOf()
    return InvalidationTracker(this, _shadowTablesMap, _viewTables, "ChatHistory")
  }

  public override fun clearAllTables() {
    super.performClear(false, "ChatHistory")
  }

  protected override fun getRequiredTypeConverterClasses(): Map<KClass<*>, List<KClass<*>>> {
    val _typeConvertersMap: MutableMap<KClass<*>, List<KClass<*>>> = mutableMapOf()
    _typeConvertersMap.put(ChatHistoryDao::class, ChatHistoryDao_Impl.getRequiredConverters())
    return _typeConvertersMap
  }

  public override fun getRequiredAutoMigrationSpecClasses(): Set<KClass<out AutoMigrationSpec>> {
    val _autoMigrationSpecsSet: MutableSet<KClass<out AutoMigrationSpec>> = mutableSetOf()
    return _autoMigrationSpecsSet
  }

  public override fun createAutoMigrations(autoMigrationSpecs: Map<KClass<out AutoMigrationSpec>, AutoMigrationSpec>): List<Migration> {
    val _autoMigrations: MutableList<Migration> = mutableListOf()
    return _autoMigrations
  }

  public override fun chatHistoryDao(): ChatHistoryDao = _chatHistoryDao.value
}
