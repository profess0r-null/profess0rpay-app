package com.profess0rpay.companion.sync;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

/** Every detected receipt gets a row. Duplicate decisions belong to the website. */
public class Outbox extends SQLiteOpenHelper {
    public static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final long SENT_RETENTION_MS = 30L * 24 * 60 * 60 * 1000;

    public Outbox(Context c) {
        super(c.getApplicationContext(), "payment_sync.db", null, 2);
        setWriteAheadLoggingEnabled(true);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.enableWriteAheadLogging();
        try (Cursor ignored = db.rawQuery("PRAGMA busy_timeout = 5000", null)) {
            // Wait up to 5s on lock contention instead of immediately throwing SQLiteDatabaseLockedException
        }
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE outbox (id TEXT PRIMARY KEY, owner TEXT NOT NULL, portal TEXT NOT NULL, sender TEXT NOT NULL, body TEXT NOT NULL, sim TEXT NOT NULL, source TEXT NOT NULL, received INTEGER NOT NULL, state TEXT NOT NULL, reason TEXT NOT NULL DEFAULT '', attempts INTEGER NOT NULL DEFAULT 0, last_attempt INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE INDEX outbox_owner_state ON outbox(owner,state,received)");
        addSyncTimestamps(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) addSyncTimestamps(db);
    }

    private static void addSyncTimestamps(SQLiteDatabase db) {
        db.execSQL("ALTER TABLE outbox ADD COLUMN saved_at INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE outbox ADD COLUMN enqueued_at INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE outbox ADD COLUMN accepted_at INTEGER NOT NULL DEFAULT 0");
    }

    public static final class Item {
        public String id, owner, portal, sender, body, sim, source, state, reason;
        public long received, lastAttempt;
        public long savedAt, enqueuedAt, acceptedAt;
        public int attempts;

        public JSONObject payload() throws Exception {
            return new JSONObject().put("id", id).put("sender", sender).put("message", body)
                    .put("simSlot", sim).put("timestamp", Long.toString(received));
        }
    }

    private static Item item(Cursor c) {
        Item r = new Item();
        r.id = c.getString(0);
        r.owner = c.getString(1);
        r.portal = c.getString(2);
        r.sender = c.getString(3);
        r.body = c.getString(4);
        r.sim = c.getString(5);
        r.source = c.getString(6);
        r.received = c.getLong(7);
        r.state = c.getString(8);
        r.reason = c.getString(9);
        r.attempts = c.getInt(10);
        r.lastAttempt = c.getLong(11);
        r.savedAt = c.getLong(c.getColumnIndexOrThrow("saved_at"));
        r.enqueuedAt = c.getLong(c.getColumnIndexOrThrow("enqueued_at"));
        r.acceptedAt = c.getLong(c.getColumnIndexOrThrow("accepted_at"));
        return r;
    }

    public boolean existsRecently(String owner, String body, long received) {
        if (body == null) return false;
        String clean = body.trim();
        long minTime = received - (10L * 60 * 1000L);
        long maxTime = received + (10L * 60 * 1000L);
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT 1 FROM outbox WHERE owner=? AND body=? AND received BETWEEN ? AND ? LIMIT 1",
                new String[]{owner, clean, Long.toString(minTime), Long.toString(maxTime)})) {
            return c.moveToFirst();
        }
    }

    public String add(String owner, String portal, String sender, String body, String sim, String source, long received) {
        ContentValues v = new ContentValues();
        String id = UUID.randomUUID().toString();
        v.put("id", id);
        v.put("owner", owner);
        v.put("portal", portal);
        v.put("sender", sender);
        v.put("body", body);
        v.put("sim", sim);
        v.put("source", source);
        v.put("received", received);
        v.put("saved_at", System.currentTimeMillis());
        v.put("state", "unknown".equals(sim) ? "needs_sim" : "pending");
        v.put("reason", "unknown".equals(sim) ? "Choose the receiving SIM before sending." : "");
        getWritableDatabase().insertOrThrow("outbox", null, v);
        return id;
    }

    public void enqueued(String id, String owner) {
        ContentValues values = new ContentValues();
        values.put("enqueued_at", System.currentTimeMillis());
        getWritableDatabase().update("outbox", values, "id=? AND owner=?", new String[]{id, owner});
    }

    /** Pick fresh items first (lowest attempts) so one failing item never blocks newer payments. */
    public Item next(String owner) {
        try (Cursor c = getReadableDatabase().query("outbox", null, "owner=? AND state='pending'",
                new String[]{owner}, null, null, "attempts ASC, last_attempt ASC, received ASC", "1")) {
            return c.moveToFirst() ? item(c) : null;
        }
    }

    public List<Item> history(String owner, String state, boolean allConnections) {
        List<Item> rows = new ArrayList<>();
        String where = allConnections ? "1=1" : "owner=?";
        List<String> args = new ArrayList<>();
        if (!allConnections) args.add(owner);
        if ("pending".equals(state)) where += " AND state IN ('pending','needs_sim')";
        else if (!"all".equals(state)) {
            where += " AND state=?";
            args.add(state);
        }
        try (Cursor c = getReadableDatabase().query("outbox", null, where, args.toArray(new String[0]), null, null, "received DESC", "150")) {
            while (c.moveToNext()) rows.add(item(c));
        }
        return rows;
    }

    public int count(String owner, String state) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM outbox WHERE owner=? AND " +
                        ("pending".equals(state) ? "state IN ('pending','needs_sim')" : "state=?"),
                "pending".equals(state) ? new String[]{owner} : new String[]{owner, state})) {
            c.moveToFirst();
            return c.getInt(0);
        }
    }

    public boolean attempted(Item r) {
        ContentValues v = new ContentValues();
        v.put("attempts", r.attempts + 1);
        v.put("last_attempt", System.currentTimeMillis());
        return getWritableDatabase().update("outbox", v, "id=? AND owner=? AND state='pending'", new String[]{r.id, r.owner}) > 0;
    }

    public void requireSim(Item r) {
        ContentValues values = new ContentValues();
        values.put("state", "needs_sim");
        values.put("sim", "unknown");
        values.put("reason", "Choose the receiving SIM before sending.");
        getWritableDatabase().update("outbox", values, "id=? AND owner=? AND state='pending'", new String[]{r.id, r.owner});
    }

    public void finish(Item r, String state, String reason) {
        ContentValues v = new ContentValues();
        v.put("state", state);
        v.put("reason", reason);
        if ("sent".equals(state)) v.put("accepted_at", System.currentTimeMillis());
        getWritableDatabase().update("outbox", v, "id=? AND owner=? AND state='pending'", new String[]{r.id, r.owner});
    }

    public void retry(String id, String owner, String sim) {
        ContentValues v = new ContentValues();
        v.put("state", "pending");
        v.put("reason", "");
        v.put("attempts", 0);
        v.put("last_attempt", 0);
        if (sim != null) v.put("sim", sim);
        getWritableDatabase().update("outbox", v, "id=? AND owner=? AND state IN ('failed','pending','needs_sim')", new String[]{id, owner});
    }

    public void retryFailed(String owner) {
        ContentValues v = new ContentValues();
        v.put("state", "pending");
        v.put("reason", "");
        v.put("attempts", 0);
        v.put("last_attempt", 0);
        getWritableDatabase().update("outbox", v, "owner=? AND state='failed'", new String[]{owner});
    }

    public void moveUnsent(String oldOwner, String newOwner) {
        ContentValues v = new ContentValues();
        v.put("owner", newOwner);
        getWritableDatabase().update("outbox", v, "owner=? AND state!='sent'", new String[]{oldOwner});
    }

    public List<String> unfinishedOwners(String portal, String exceptOwner) {
        List<String> owners = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT DISTINCT owner FROM outbox WHERE portal=? AND owner!=? AND state!='sent'", new String[]{portal, exceptOwner})) {
            while (c.moveToNext()) owners.add(c.getString(0));
        }
        return owners;
    }

    public boolean hasPrevious(String owner) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT 1 FROM outbox WHERE owner!=? LIMIT 1", new String[]{owner})) {
            return c.moveToFirst();
        }
    }

    public int clearSelected(String owner, boolean pending, boolean failed) {
        return clearLocal(owner, pending, false, failed);
    }

    public int clearLocal(String owner, boolean pending, boolean sent, boolean failed) {
        List<String> states = new ArrayList<>();
        if (pending) { states.add("'pending'"); states.add("'needs_sim'"); }
        if (sent) states.add("'sent'");
        if (failed) states.add("'failed'");
        if (states.isEmpty()) return 0;
        return getWritableDatabase().delete("outbox", "owner=? AND state IN (" + android.text.TextUtils.join(",", states) + ")", new String[]{owner});
    }

    public void clearCompleted(String owner) {
        getWritableDatabase().delete("outbox", "owner=? AND state IN ('sent','failed')", new String[]{owner});
    }

    /** Automatically prune old sent/failed records (7 days) to minimize plaintext SMS retention. */
    public void pruneOldSent(String owner) {
        long cutoff = System.currentTimeMillis() - (7L * 24L * 60L * 60L * 1000L);
        getWritableDatabase().delete("outbox", "owner=? AND state IN ('sent','failed') AND received < ?",
                new String[]{owner, Long.toString(cutoff)});
    }
}
