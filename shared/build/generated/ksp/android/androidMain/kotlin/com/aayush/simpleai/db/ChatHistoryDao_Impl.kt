package com.aayush.simpleai.db

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.aayush.simpleai.llm.Message
import javax.`annotation`.processing.Generated
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.MutableList
import kotlin.collections.mutableListOf
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class ChatHistoryDao_Impl(
  __db: RoomDatabase,
) : ChatHistoryDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfChatHistory: EntityInsertAdapter<ChatHistory>

  private val __converters: Converters = Converters()
  init {
    this.__db = __db
    this.__insertAdapterOfChatHistory = object : EntityInsertAdapter<ChatHistory>() {
      protected override fun createQuery(): String = "INSERT OR ABORT INTO `ChatHistory` (`id`,`additionalSystemPrompt`,`messages`,`timestamp`) VALUES (nullif(?, 0),?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: ChatHistory) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.additionalSystemPrompt)
        val _tmp: String = __converters.fromMessageList(entity.messages)
        statement.bindText(3, _tmp)
        statement.bindLong(4, entity.timestamp)
      }
    }
  }

  public override suspend fun insert(chatHistory: ChatHistory): Long = performSuspending(__db, false, true) { _connection ->
    val _result: Long = __insertAdapterOfChatHistory.insertAndReturnId(_connection, chatHistory)
    _result
  }

  public override fun getAll(): Flow<List<ChatHistory>> {
    val _sql: String = "SELECT * FROM ChatHistory ORDER BY timestamp DESC"
    return createFlow(__db, false, arrayOf("ChatHistory")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfAdditionalSystemPrompt: Int = getColumnIndexOrThrow(_stmt, "additionalSystemPrompt")
        val _columnIndexOfMessages: Int = getColumnIndexOrThrow(_stmt, "messages")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _result: MutableList<ChatHistory> = mutableListOf()
        while (_stmt.step()) {
          val _item: ChatHistory
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpAdditionalSystemPrompt: String
          _tmpAdditionalSystemPrompt = _stmt.getText(_columnIndexOfAdditionalSystemPrompt)
          val _tmpMessages: List<Message>
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfMessages)
          _tmpMessages = __converters.toMessageList(_tmp)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          _item = ChatHistory(_tmpId,_tmpAdditionalSystemPrompt,_tmpMessages,_tmpTimestamp)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getById(id: Long): ChatHistory? {
    val _sql: String = "SELECT * FROM ChatHistory WHERE id = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, id)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfAdditionalSystemPrompt: Int = getColumnIndexOrThrow(_stmt, "additionalSystemPrompt")
        val _columnIndexOfMessages: Int = getColumnIndexOrThrow(_stmt, "messages")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _result: ChatHistory?
        if (_stmt.step()) {
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpAdditionalSystemPrompt: String
          _tmpAdditionalSystemPrompt = _stmt.getText(_columnIndexOfAdditionalSystemPrompt)
          val _tmpMessages: List<Message>
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfMessages)
          _tmpMessages = __converters.toMessageList(_tmp)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          _result = ChatHistory(_tmpId,_tmpAdditionalSystemPrompt,_tmpMessages,_tmpTimestamp)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun update(
    id: Long,
    messages: String,
    timestamp: Long,
  ) {
    val _sql: String = "UPDATE ChatHistory SET messages = ?, timestamp = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, messages)
        _argIndex = 2
        _stmt.bindLong(_argIndex, timestamp)
        _argIndex = 3
        _stmt.bindLong(_argIndex, id)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteById(id: Long) {
    val _sql: String = "DELETE FROM ChatHistory WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, id)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteAll() {
    val _sql: String = "DELETE FROM ChatHistory"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
