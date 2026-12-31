package com.combo.monkeycompanion.visits

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

internal enum class VisitDelivery(val value: Int) {
    PENDING(0), IN_APP(1), NOTIFICATION(2), STAGE(3), OVERLAY(4);
    val canPlayOnStage get() = this == PENDING || this == IN_APP || this == NOTIFICATION
}

internal enum class VisitReceipt(val label: String) {
    SENT("Sent"), DELIVERED("Delivered"), READ("Read");

    companion object {
        fun fromWire(value: String) = when (value) {
            "delivered" -> DELIVERED
            "read" -> READ
            else -> SENT
        }
    }
}

internal data class VisitReceiptUpdate(val revision: Long, val id: Long, val receipt: VisitReceipt)

internal data class VisitActionSettings(val mode: String = "everyone", val chosen: Set<String> = emptySet())

internal fun orderChats(peers: List<VisitPeer>): List<VisitPeer> = peers.sortedWith(
    compareByDescending<VisitPeer> { it.previewAt }.thenByDescending { it.latest }
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.profile.displayName }.thenBy { it.profile.handle }
)

internal fun updateChatRow(peer: VisitPeer, latest: VisitMessage?, unread: Int): VisitPeer =
    peer.copy(unread = unread, latest = latest?.id ?: 0, previewAt = latest?.sent ?: 0,
        preview = latest?.let { if (it.kind.isSurprise) "🎁 A surprise" else if (it.kind.isAction) it.displayActionLabel() else it.text })

/** The local archive has its own retention window, independent of server cleanup. */
internal class VisitChatStore(context: Context, path: String, private val now: () -> Long = System::currentTimeMillis) :
    SQLiteOpenHelper(context, path, null, 5) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE snapshot (id INTEGER PRIMARY KEY CHECK(id = 1), profile TEXT, peers TEXT, cursor INTEGER NOT NULL DEFAULT 0, receipt_cursor INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("INSERT INTO snapshot (id) VALUES (1)")
        db.execSQL("""CREATE TABLE messages (
            id INTEGER PRIMARY KEY, peer TEXT NOT NULL, sender TEXT NOT NULL, recipient TEXT NOT NULL,
            character TEXT NOT NULL, body TEXT NOT NULL, kind TEXT NOT NULL, appearance TEXT, wardrobe TEXT,
            sent INTEGER NOT NULL, incoming INTEGER NOT NULL, seen INTEGER NOT NULL,
            delivery INTEGER NOT NULL DEFAULT 0, missed INTEGER NOT NULL DEFAULT 0, receipt INTEGER NOT NULL DEFAULT 0,
            power TEXT
        )""")
        db.execSQL("CREATE INDEX by_peer ON messages(peer, id)")
        db.execSQL("CREATE INDEX by_unread ON messages(incoming, seen, peer)")
        db.execSQL("CREATE INDEX by_sent ON messages(sent)")
        db.execSQL("CREATE TABLE read_outbox (id INTEGER PRIMARY KEY, peer TEXT NOT NULL)")
        createReturnOutbox(db)
        createDeliveryOutbox(db)
    }

    private fun createReturnOutbox(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE return_outbox (id INTEGER PRIMARY KEY, due INTEGER NOT NULL)")
    }

    private fun createDeliveryOutbox(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE delivery_outbox (id INTEGER PRIMARY KEY)")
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
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE messages ADD COLUMN delivery INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE messages ADD COLUMN missed INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE messages SET delivery = ? WHERE seen = 1", arrayOf(VisitDelivery.STAGE.value))
            db.execSQL("UPDATE messages SET delivery = ?, missed = 1 WHERE seen = 0 AND notified = 1",
                arrayOf(VisitDelivery.NOTIFICATION.value))
            createReturnOutbox(db)
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE messages ADD COLUMN receipt INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE snapshot ADD COLUMN receipt_cursor INTEGER NOT NULL DEFAULT 0")
            createDeliveryOutbox(db)
            db.execSQL("INSERT INTO delivery_outbox SELECT id FROM messages WHERE incoming = 1 AND seen = 0")
        }
        if (oldVersion < 5) db.execSQL("ALTER TABLE messages ADD COLUMN power TEXT")   // v10.90.8
    }

    fun saveHome(home: VisitHome) {
        val peers = JSONArray(home.peers.map {
            it.profile.json().put("streak", it.streak).put("streak_ends_at", it.streakEndsAt)
        })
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

    fun receiptCursor(): Long = readableDatabase.rawQuery("SELECT receipt_cursor FROM snapshot", null).use {
        if (it.moveToFirst()) it.getLong(0) else 0
    }

    /** Saves receipts; returns the friends who have now watched (read) a surprise you sent (v10.117 stars). */
    fun saveReceipts(updates: List<VisitReceiptUpdate>): List<String> {
        if (updates.isEmpty()) return emptyList()
        val watched = mutableListOf<String>()
        val db = writableDatabase
        db.beginTransaction()
        try {
            updates.forEach { event ->
                if (event.receipt == VisitReceipt.READ) db.rawQuery(
                    "SELECT recipient, kind FROM messages WHERE id = ? AND incoming = 0 AND receipt < ?",
                    arrayOf(event.id.toString(), VisitReceipt.READ.ordinal.toString())).use {
                    if (it.moveToFirst() && VisitKind.fromWire(it.getString(1)).isSurprise) watched += it.getString(0)
                }
                db.execSQL("UPDATE messages SET receipt = MAX(receipt, ?) WHERE id = ? AND incoming = 0",
                    arrayOf<Any>(event.receipt.ordinal, event.id))
            }
            db.execSQL("UPDATE snapshot SET receipt_cursor = MAX(receipt_cursor, ?) WHERE id = 1",
                arrayOf(updates.last().revision))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return watched
    }

    fun pendingDeliveries(): List<Long> = readableDatabase.rawQuery("SELECT id FROM delivery_outbox ORDER BY id LIMIT 100", null).use {
        buildList { while (it.moveToNext()) add(it.getLong(0)) }
    }

    fun confirmDeliveries(ids: List<Long>) {
        if (ids.isEmpty()) return
        writableDatabase.execSQL("DELETE FROM delivery_outbox WHERE id IN (${ids.joinToString(",") { "?" }})", ids.toTypedArray())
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
            val unread = db.rawQuery("SELECT COUNT(*), COALESCE(SUM(missed), 0) FROM messages WHERE peer = ? AND incoming = 1 AND seen = 0",
                arrayOf(peer.handle)).use { it.moveToFirst(); it.getInt(0) to it.getInt(1) }
            val unreadPreview = db.rawQuery("SELECT kind, body FROM messages WHERE peer = ? AND incoming = 1 AND seen = 0 ORDER BY id DESC LIMIT 1",
                arrayOf(peer.handle)).use {
                if (!it.moveToFirst()) null else {
                    val wire = it.getString(0)
                    val kind = VisitKind.fromWire(wire)
                    when {
                        kind == VisitKind.UNKNOWN && wire.isNotBlank() -> "✨ ${formatWireEffectTitle(wire)}"
                        kind.isSurprise -> "🎁 A surprise for you"
                        kind.isAction -> kind.actionLabel
                        else -> it.getString(1)
                    }
                }
            }
            updateChatRow(VisitPeer(peer, 0, 0, streak = saved.optInt("streak"),
                streakEndsAt = if (saved.isNull("streak_ends_at")) null else saved.getLong("streak_ends_at"),
                missedVisits = unread.second, unreadPreview = unreadPreview), latest, unread.first)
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
        execSQL("""INSERT OR IGNORE INTO messages (id, peer, sender, recipient, character, body, kind, appearance, wardrobe, sent, incoming, seen, delivery, receipt, power)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
            arrayOf<Any?>(message.id, peer, message.sender, message.recipient, message.character, message.text, message.wireKind,
                message.appearance, message.wardrobe, message.sent, if (incoming) 1 else 0, seen,
                if (seen == 1) VisitDelivery.STAGE.value else VisitDelivery.PENDING.value, message.receipt.ordinal, message.power))
        execSQL("UPDATE messages SET body = ?, sent = ?, seen = MAX(seen, ?), receipt = MAX(receipt, ?) WHERE id = ?",
            arrayOf<Any>(message.text, message.sent, seen, message.receipt.ordinal, message.id))
        if (incoming && !message.read && message.receipt == VisitReceipt.SENT) {
            execSQL("INSERT OR IGNORE INTO delivery_outbox VALUES (?)", arrayOf(message.id))
        }
    }

    fun delivery(id: Long): VisitDelivery? = readableDatabase.rawQuery(
        "SELECT delivery FROM messages WHERE id = ? AND incoming = 1", arrayOf(id.toString())
    ).use { if (it.moveToFirst()) VisitDelivery.entries[it.getInt(0)] else null }

    fun pendingIncoming(peer: String): List<Long> = readableDatabase.rawQuery(
        "SELECT id FROM messages WHERE incoming = 1 AND seen = 0 AND delivery = 0 AND peer = ? ORDER BY id",
        arrayOf(peer)
    ).use { buildList { while (it.moveToNext()) add(it.getLong(0)) } }

    /** Reserve that presentation and the return receipt together. Stage can consume an earlier preview. */
    fun claim(ids: List<Long>, destination: VisitDelivery, due: Long = now()): Set<Long> {
        if (ids.isEmpty()) return emptySet()
        val db = writableDatabase
        val prior = if (destination == VisitDelivery.STAGE) "delivery IN (0, 1, 2)" else "delivery = 0"
        val claimed = mutableSetOf<Long>()
        db.beginTransaction()
        try {
            db.compileStatement("UPDATE messages SET delivery = ?, missed = MAX(missed, ?) WHERE id = ? AND incoming = 1 AND $prior").use { update ->
                update.bindLong(1, destination.value.toLong())
                update.bindLong(2, if (destination == VisitDelivery.NOTIFICATION) 1 else 0)
                for (id in ids) {
                    update.bindLong(3, id)
                    if (update.executeUpdateDelete() == 0) continue
                    claimed += id
                    db.execSQL("INSERT OR IGNORE INTO return_outbox VALUES (?, ?)", arrayOf(id, due))
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return claimed
    }

    fun pendingLocalVisits(): List<FloatingVisit> {
        val names = readableDatabase.rawQuery("SELECT peers FROM snapshot", null).use {
            if (!it.moveToFirst() || it.isNull(0)) emptyMap() else {
                val arr = JSONArray(it.getString(0))
                List(arr.length(), arr::getJSONObject).associate { o ->
                    val p = o.profile()
                    p.handle to p.displayName
                }
            }
        }
        return readableDatabase.rawQuery(
            "SELECT $fields FROM messages WHERE incoming = 1 AND seen = 0 AND delivery = ? ORDER BY id LIMIT 24",
            arrayOf(VisitDelivery.PENDING.value.toString()),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val msg = cursor.message()
                    add(FloatingVisit(msg, names[msg.sender] ?: msg.sender, journey = false))
                }
            }
        }
    }

    /**
     * v10.119.2: the same account on another phone already read everything from [peer] (the server says nothing is
     * unread): what this phone still holds as unseen was seen there, so it is not shown or notified again here.
     * A visit playing right now (OVERLAY) is left alone.
     */
    fun seenElsewhere(peer: String): Int {
        val db = writableDatabase
        val count = db.rawQuery("SELECT COUNT(*) FROM messages WHERE peer = ? AND incoming = 1 AND seen = 0 AND delivery IN (?, ?, ?)",
            arrayOf(peer, VisitDelivery.PENDING.value.toString(), VisitDelivery.IN_APP.value.toString(), VisitDelivery.NOTIFICATION.value.toString()))
            .use { it.moveToFirst(); it.getInt(0) }
        if (count > 0) db.execSQL(
            "UPDATE messages SET seen = 1, delivery = ? WHERE peer = ? AND incoming = 1 AND seen = 0 AND delivery IN (?, ?, ?)",
            arrayOf<Any>(VisitDelivery.STAGE.value, peer, VisitDelivery.PENDING.value, VisitDelivery.IN_APP.value, VisitDelivery.NOTIFICATION.value))
        return count
    }

    fun requeuePeerForOverlay(peer: String) {
        writableDatabase.execSQL(
            "UPDATE messages SET delivery = ?, missed = 0 WHERE peer = ? AND incoming = 1 AND seen = 0 AND delivery IN (?, ?)",
            arrayOf<Any>(VisitDelivery.PENDING.value, peer, VisitDelivery.NOTIFICATION.value, VisitDelivery.OVERLAY.value),
        )
    }

    /** Returns true when [missed] marks at least one visit missed for the first time. */
    fun finishOverlay(ids: List<Long>, missed: Boolean, attached: Boolean): Boolean {
        val db = writableDatabase
        var fresh = false
        db.beginTransaction()
        try {
            if (missed && attached) for (id in ids) db.rawQuery("SELECT missed FROM messages WHERE id = ?", arrayOf(id.toString())).use {
                if (it.moveToFirst() && it.getInt(0) == 0) fresh = true
            }
            for (id in ids) {
                if (attached) {
                    if (missed) db.execSQL("UPDATE messages SET missed = 1 WHERE id = ?", arrayOf(id))
                    db.execSQL("UPDATE return_outbox SET due = ? WHERE id = ?", arrayOf(now(), id))
                } else {
                    db.execSQL("UPDATE messages SET delivery = 0 WHERE id = ? AND delivery = 4", arrayOf(id))
                    db.execSQL("DELETE FROM return_outbox WHERE id = ?", arrayOf(id))
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return fresh
    }

    fun pendingReturns(): List<Long> = readableDatabase.rawQuery(
        "SELECT id FROM return_outbox WHERE due <= ? ORDER BY id LIMIT 64", arrayOf(now().toString())
    ).use { buildList { while (it.moveToNext()) add(it.getLong(0)) } }

    fun confirmReturn(id: Long) = writableDatabase.execSQL("DELETE FROM return_outbox WHERE id = ?", arrayOf(id))

    fun markRead(peer: String, ids: List<Long>) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (id in ids) {
                val match = "incoming = 1 AND seen = 0 AND peer = ? AND id = ?"
                db.execSQL("INSERT OR IGNORE INTO read_outbox SELECT id, peer FROM messages WHERE $match", arrayOf<Any>(peer, id))
                val pendingText = "$match AND delivery = 0 AND kind IN ('text', 'heart', 'safe', 'smile')"
                db.execSQL("INSERT OR IGNORE INTO return_outbox SELECT id, ? FROM messages WHERE $pendingText",
                    arrayOf<Any>(now(), peer, id))
                db.execSQL("UPDATE messages SET delivery = ? WHERE $pendingText",
                    arrayOf<Any>(VisitDelivery.STAGE.value, peer, id))
                db.execSQL("UPDATE messages SET seen = 1 WHERE $match", arrayOf<Any>(peer, id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun hasUnread(peer: String): Boolean = readableDatabase.rawQuery(
        "SELECT 1 FROM messages WHERE incoming = 1 AND seen = 0 AND peer = ? LIMIT 1", arrayOf(peer)
    ).use { it.moveToFirst() }

    fun pendingReads(): List<Pair<Long, String>> =
        readableDatabase.rawQuery("SELECT id, peer FROM read_outbox ORDER BY id LIMIT 100", null).use {
            buildList { while (it.moveToNext()) add(it.getLong(0) to it.getString(1)) }
        }

    fun confirmRead(id: Long) = writableDatabase.execSQL("DELETE FROM read_outbox WHERE id = ?", arrayOf(id))

    private fun VisitProfile.json() = JSONObject().put("handle", handle).put("name", displayName)
        .put("character", character).put("appearance", appearance).put("wardrobe", wardrobe)
        .put("username", username).put("status", status?.wire)

    private fun JSONObject.profile() = VisitProfile(getString("handle"), getString("character"), getString("name"),
        optString("appearance").ifEmpty { null }, optString("wardrobe").ifEmpty { null },
        optString("username").ifEmpty { null }, VisitStatus.fromWire(optString("status")))

    private fun android.database.Cursor.message(): VisitMessage {
        val wire = getString(4)
        val kind = VisitKind.fromWire(wire)
        return VisitMessage(getLong(0), getString(1), getString(2), getString(3),
            kind, getString(5), getString(6), getLong(7), getString(8), getInt(9) != 0,
            VisitDelivery.entries[getInt(10)], VisitReceipt.entries[getInt(11)],
            power = if (columnCount > 12 && !isNull(12)) getString(12) else null,
            rawKind = wire.takeIf { kind == VisitKind.UNKNOWN && it.isNotBlank() })
    }

    companion object {
        private const val fields = "id, sender, character, body, kind, appearance, wardrobe, sent, recipient, seen, delivery, receipt, power"
        private val stores = mutableMapOf<String, VisitChatStore>()

        /** v10.124 Delete my account: close and remove this server's chat archive from the phone. */
        @Synchronized
        fun forget(context: Context, endpoint: String) {
            val scope = MessageDigest.getInstance("SHA-256").digest(endpoint.toByteArray()).joinToString("") { "%02x".format(it) }
            val file = File(context.noBackupFilesDir, "settai-chats-$scope.db")
            stores.remove(file.path)?.close()
            android.database.sqlite.SQLiteDatabase.deleteDatabase(file)
        }

        @Synchronized
        fun open(context: Context, endpoint: String): VisitChatStore {
            val scope = MessageDigest.getInstance("SHA-256").digest(endpoint.toByteArray()).joinToString("") { "%02x".format(it) }
            val file = File(context.noBackupFilesDir, "settai-chats-$scope.db")
            return stores.getOrPut(file.path) { VisitChatStore(context.applicationContext, file.path) }
        }
    }
}
