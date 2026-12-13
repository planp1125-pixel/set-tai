package com.combo.monkeycompanion.visits

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

internal data class VisitActionSettings(val mode: String = "everyone", val chosen: Set<String> = emptySet())

internal fun orderChats(peers: List<VisitPeer>): List<VisitPeer> = peers.sortedWith(
    compareByDescending<VisitPeer> { it.previewAt }.thenByDescending { it.latest }
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.profile.displayName }.thenBy { it.profile.handle }
)

internal fun updateChatRow(peer: VisitPeer, latest: VisitMessage?, unread: Int): VisitPeer =
    peer.copy(unread = unread, latest = latest?.id ?: 0, previewAt = latest?.sent ?: 0,
        preview = latest?.let { if (it.kind.isAction) it.kind.actionLabel else it.text })

/** The local archive has its own retention window, independent of server cleanup. */
internal class VisitChatStore(context: Context, path: String, private val now: () -> Long = System::currentTimeMillis) :
    SQLiteOpenHelper(context, path, null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE snapshot (id INTEGER PRIMARY KEY CHECK(id = 1), profile TEXT, peers TEXT, cursor INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("INSERT INTO snapshot (id) VALUES (1)")
        db.execSQL("""CREATE TABLE messages (
            id INTEGER PRIMARY KEY, peer TEXT NOT NULL, sender TEXT NOT NULL, recipient TEXT NOT NULL,
            character TEXT NOT NULL, body TEXT NOT NULL, kind TEXT NOT NULL, appearance TEXT, wardrobe TEXT,
            sent INTEGER NOT NULL, incoming INTEGER NOT NULL, seen INTEGER NOT NULL,
            notified INTEGER NOT NULL DEFAULT 0
        )""")
        db.execSQL("CREATE INDEX by_peer ON messages(peer, id)")
        db.execSQL("CREATE INDEX by_unread ON messages(incoming, seen, peer)")
        db.execSQL("CREATE INDEX by_sent ON messages(sent)")
        db.execSQL("CREATE TABLE read_outbox (id INTEGER PRIMARY KEY, peer TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("CREATE INDEX by_sent ON messages(sent)")
            db.execSQL("CREATE TABLE read_outbox (id INTEGER PRIMARY KEY, peer TEXT NOT NULL)")
            db.execSQL("INSERT INTO read_outbox SELECT id, peer FROM messages WHERE pending_read = 1")
            pruneExpired(db)
            val peers = db.rawQuery("SELECT DISTINCT peer FROM messages", null).use {
                buildList { while (it.moveToNext()) add(it.getString(0)) }
            }
            for (peer in peers) pruneCount(db, peer)
        }
    }

    fun saveHome(home: VisitHome) {
        val peers = JSONArray(home.peers.map { it.profile.json().put("streak", it.streak) })
        writableDatabase.execSQL("UPDATE snapshot SET profile = ?, peers = ? WHERE id = 1",
            arrayOf(home.profile.json().toString(), peers.toString()))
    }

    fun hidePeer(peer: String) {
        val db = writableDatabase
        val remaining = db.rawQuery("SELECT peers FROM snapshot", null).use {
            if (!it.moveToFirst() || it.isNull(0)) return
            val peers = JSONArray(it.getString(0))
            JSONArray(List(peers.length(), peers::getJSONObject).filter { profile -> profile.getString("handle") != peer })
        }
        db.execSQL("UPDATE snapshot SET peers = ? WHERE id = 1", arrayOf(remaining.toString()))
    }

    fun accountHandle(): String? = readableDatabase.rawQuery("SELECT profile FROM snapshot", null).use {
        if (it.moveToFirst() && !it.isNull(0)) JSONObject(it.getString(0)).getString("handle") else null
    }

    fun cursor(): Long = readableDatabase.rawQuery("SELECT cursor FROM snapshot", null).use {
        if (it.moveToFirst()) it.getLong(0) else 0
    }

    fun home(): VisitHome? {
        val (profile, peers) = readableDatabase.rawQuery("SELECT profile, peers FROM snapshot", null).use {
            if (!it.moveToFirst() || it.isNull(0)) return null
            JSONObject(it.getString(0)).profile() to JSONArray(it.getString(1))
        }
        val db = writableDatabase
        pruneExpired(db)
        val rows = List(peers.length(), peers::getJSONObject).map { saved ->
            val peer = saved.profile()
            val latest = db.rawQuery("SELECT $fields FROM messages WHERE peer = ? ORDER BY id DESC LIMIT 1", arrayOf(peer.handle)).use {
                if (it.moveToFirst()) it.message() else null
            }
            val unread = db.rawQuery("SELECT COUNT(*) FROM messages WHERE peer = ? AND incoming = 1 AND seen = 0",
                arrayOf(peer.handle)).use { it.moveToFirst(); it.getInt(0) }
            updateChatRow(VisitPeer(peer, 0, 0, streak = saved.optInt("streak")), latest, unread)
        }
        return VisitHome(profile, orderChats(rows))
    }

    fun thread(peer: String): List<VisitMessage> {
        val db = writableDatabase
        pruneExpired(db)
        return db.rawQuery("SELECT $fields FROM messages WHERE peer = ? ORDER BY id", arrayOf(peer)).use {
            buildList { while (it.moveToNext()) add(it.message()) }
        }
    }

    fun savePage(owner: String, messages: List<VisitMessage>) {
        if (messages.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            messages.forEach { db.save(owner, it) }
            pruneExpired(db)
            for (peer in messages.map { if (it.recipient == owner) it.sender else it.recipient }.toSet()) pruneCount(db, peer)
            db.execSQL("UPDATE snapshot SET cursor = MAX(cursor, ?) WHERE id = 1", arrayOf(messages.last().id))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun saveOutgoing(message: VisitMessage) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.save(message.sender, message)
            pruneExpired(db)
            pruneCount(db, message.recipient)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun pruneExpired(db: SQLiteDatabase) {
        db.execSQL("DELETE FROM messages WHERE sent < ?", arrayOf(now() - TimeUnit.DAYS.toMillis(90)))
    }

    private fun pruneCount(db: SQLiteDatabase, peer: String) {
        db.execSQL("""
            DELETE FROM messages WHERE id IN (
                SELECT id FROM messages WHERE peer = ? ORDER BY sent DESC, id DESC LIMIT -1 OFFSET 1000
            )
        """.trimIndent(), arrayOf(peer))
    }

    private fun SQLiteDatabase.save(owner: String, message: VisitMessage) {
        val incoming = message.recipient == owner
        val peer = if (incoming) message.sender else message.recipient
        val seen = if (!incoming || message.read) 1 else 0
        execSQL("""INSERT OR IGNORE INTO messages (id, peer, sender, recipient, character, body, kind, appearance, wardrobe, sent, incoming, seen)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
            arrayOf<Any?>(message.id, peer, message.sender, message.recipient, message.character, message.text, message.kind.wire,
                message.appearance, message.wardrobe, message.sent, if (incoming) 1 else 0, seen))
        execSQL("UPDATE messages SET body = ?, sent = ?, seen = MAX(seen, ?) WHERE id = ?",
            arrayOf<Any>(message.text, message.sent, seen, message.id))
    }

    fun markRead(peer: String, through: Long) {
        val db = writableDatabase
        val match = "incoming = 1 AND seen = 0 AND peer = ? AND id <= ?"
        db.beginTransaction()
        try {
            db.execSQL("INSERT OR IGNORE INTO read_outbox SELECT id, peer FROM messages WHERE $match", arrayOf<Any>(peer, through))
            db.execSQL("UPDATE messages SET seen = 1 WHERE $match", arrayOf<Any>(peer, through))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun pendingReads(): List<Pair<Long, String>> =
        readableDatabase.rawQuery("SELECT id, peer FROM read_outbox ORDER BY id LIMIT 100", null).use {
            buildList { while (it.moveToNext()) add(it.getLong(0) to it.getString(1)) }
        }

    fun confirmRead(id: Long) = writableDatabase.execSQL("DELETE FROM read_outbox WHERE id = ?", arrayOf(id))

    fun unnotified(peer: String): List<Long> = readableDatabase.rawQuery(
        "SELECT id FROM messages WHERE incoming = 1 AND seen = 0 AND notified = 0 AND peer = ? ORDER BY id",
        arrayOf(peer)
    ).use { buildList { while (it.moveToNext()) add(it.getLong(0)) } }

    fun notified(peer: String, through: Long) = writableDatabase.execSQL(
        "UPDATE messages SET notified = 1 WHERE incoming = 1 AND peer = ? AND id <= ?", arrayOf<Any>(peer, through)
    )

    private fun VisitProfile.json() = JSONObject().put("handle", handle).put("name", displayName)
        .put("character", character).put("appearance", appearance).put("wardrobe", wardrobe)
        .put("username", username).put("status", status?.wire)

    private fun JSONObject.profile() = VisitProfile(getString("handle"), getString("character"), getString("name"),
        optString("appearance").ifEmpty { null }, optString("wardrobe").ifEmpty { null },
        optString("username").ifEmpty { null }, VisitStatus.fromWire(optString("status")))

    private fun android.database.Cursor.message() = VisitMessage(getLong(0), getString(1), getString(2), getString(3),
        VisitKind.fromWire(getString(4)), getString(5), getString(6), getLong(7), getString(8), getInt(9) != 0)

    companion object {
        private const val fields = "id, sender, character, body, kind, appearance, wardrobe, sent, recipient, seen"
        private val stores = mutableMapOf<String, VisitChatStore>()

        @Synchronized
        fun open(context: Context, endpoint: String): VisitChatStore {
            val scope = MessageDigest.getInstance("SHA-256").digest(endpoint.toByteArray()).joinToString("") { "%02x".format(it) }
            val file = File(context.noBackupFilesDir, "settai-chats-$scope.db")
            return stores.getOrPut(file.path) { VisitChatStore(context.applicationContext, file.path) }
        }
    }
}
