package com.profess0rpay.companion.activity;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.profess0rpay.companion.R;
import com.profess0rpay.companion.sync.Outbox;
import com.profess0rpay.companion.sync.SyncScheduler;
import com.profess0rpay.companion.sync.SyncState;
import com.profess0rpay.companion.util.PrefManager;
import com.profess0rpay.companion.util.UiFeedback;
import com.profess0rpay.companion.view.FeatureUi;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class SyncHistoryActivity extends AppCompatActivity {
    private final List<Outbox.Item> rows = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Adapter adapter = new Adapter();

    private TextView subtitle, statPending, statSent, statFailed, emptyTitle, emptyDesc;
    private View filterBar, actionBar;
    private LinearLayout emptyState;
    private RecyclerView list;
    private MaterialButton retryButton, previousButton, reconnectButton;

    private String selectedFilter = "all";
    private boolean showAllConnections = false;
    private boolean loading = false;

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            reload();
            handler.postDelayed(this, 2500);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_sync_history);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        subtitle = findViewById(R.id.tv_sync_subtitle);
        statPending = findViewById(R.id.tv_stat_pending);
        statSent = findViewById(R.id.tv_stat_sent);
        statFailed = findViewById(R.id.tv_stat_failed);
        filterBar = findViewById(R.id.sync_filter_bar);
        actionBar = findViewById(R.id.sync_action_bar);
        emptyState = findViewById(R.id.sync_empty_state);
        emptyTitle = findViewById(R.id.tv_empty_title);
        emptyDesc = findViewById(R.id.tv_empty_desc);
        retryButton = findViewById(R.id.btn_retry_failed);
        reconnectButton = findViewById(R.id.btn_reconnect);
        previousButton = findViewById(R.id.btn_previous_connections);

        list = findViewById(R.id.rv_sync_history);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        ChipGroup filterChips = findViewById(R.id.sync_filter_chips);
        filterChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chip_sync_pending) selectedFilter = "pending";
            else if (id == R.id.chip_sync_sent) selectedFilter = "sent";
            else if (id == R.id.chip_sync_failed) selectedFilter = "failed";
            else selectedFilter = "all";
            reload();
        });

        retryButton.setOnClickListener(v -> {
            if (SyncState.reconnect(this)) {
                reconnect();
                return;
            }
            String owner = SyncState.owner(new PrefManager(this));
            Outbox.IO.execute(() -> {
                try (Outbox db = new Outbox(this)) {
                    db.retryFailed(owner);
                    SyncScheduler.kick(this, true);
                    runOnUiThread(this::reload);
                } catch (RuntimeException e) {
                    runOnUiThread(() -> UiFeedback.show(this, "Could not update history. Check phone storage."));
                }
            });
        });

        reconnectButton.setOnClickListener(v -> reconnect());

        previousButton.setOnClickListener(v -> {
            showAllConnections = !showAllConnections;
            previousButton.setText(showAllConnections ? "Current" : "Previous");
            reload();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(poll);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(poll);
        super.onPause();
    }

    private void reconnect() {
        startActivity(new Intent(this, LoginActivity.class).putExtra("reconnect", true));
    }

    private void reload() {
        if (loading || isFinishing()) return;
        loading = true;
        String owner = SyncState.owner(new PrefManager(this));
        final String currentFilter = selectedFilter;
        final boolean all = showAllConnections;

        Outbox.IO.execute(() -> {
            try (Outbox db = new Outbox(this)) {
                List<Outbox.Item> data = db.history(owner, currentFilter, all);
                int pending = db.count(owner, "pending");
                int sent = db.count(owner, "sent");
                int failed = db.count(owner, "failed");
                int total = pending + sent + failed;
                boolean previous = db.hasPrevious(owner);
                boolean needsReconnect = SyncState.reconnect(this);

                runOnUiThread(() -> {
                    loading = false;
                    if (isFinishing() || isDestroyed()) return;
                    rows.clear();
                    rows.addAll(data);
                    adapter.notifyDataSetChanged();

                    statPending.setText(String.valueOf(pending));
                    statSent.setText(String.valueOf(sent));
                    statFailed.setText(String.valueOf(failed));

                    boolean hasRows = !data.isEmpty();
                    emptyState.setVisibility(hasRows ? View.GONE : View.VISIBLE);
                    list.setVisibility(hasRows ? View.VISIBLE : View.GONE);
                    filterBar.setVisibility(total > 0 || all ? View.VISIBLE : View.GONE);

                    boolean showRetry = failed > 0 && !all;
                    retryButton.setVisibility(showRetry ? View.VISIBLE : View.GONE);
                    reconnectButton.setVisibility(needsReconnect ? View.VISIBLE : View.GONE);
                    actionBar.setVisibility((showRetry || needsReconnect) ? View.VISIBLE : View.GONE);
                    previousButton.setVisibility(previous || all ? View.VISIBLE : View.GONE);

                    emptyTitle.setText(total > 0 ? "No matching messages" : "No messages yet");
                    emptyDesc.setText(total > 0 ? "Try another filter to view your messages." : "Incoming payment SMS receipts will appear here.");
                    subtitle.setText(needsReconnect
                            ? "Reconnect required before sending"
                            : data.size() + " shown (latest 150)");
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    loading = false;
                    subtitle.setText("Could not open history. Check phone storage.");
                });
            }
        });
    }

    private void details(Outbox.Item item) {
        String detail = item.body + "\n\nStatus: " + label(item) + "\nSIM: " + item.sim
                + "\nSource: " + item.source + syncTime("Received", item.received)
                + syncTime("Saved to phone", item.savedAt) + syncTime("Upload scheduled", item.enqueuedAt)
                + syncTime("Last upload attempt", item.lastAttempt) + syncTime("Server confirmed", item.acceptedAt)
                + "\nAttempts: " + item.attempts + "\nPortal: " + item.portal
                + (item.reason != null && !item.reason.isEmpty() ? "\n\n" + item.reason : "");
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle(item.sender)
                .setMessage(detail)
                .setNegativeButton("Close", null);
        if (!"sent".equals(item.state)) {
            dialog.setPositiveButton("needs_sim".equals(item.state) ? "Choose SIM" : "Retry", (d, w) -> retry(item));
        }
        dialog.show();
    }

    private static String syncTime(String label, long timestamp) {
        if (timestamp <= 0) return "";
        return "\n" + label + ": " + android.text.format.DateFormat.format("dd MMM yyyy, hh:mm:ss a", new Date(timestamp));
    }

    private void retry(Outbox.Item item) {
        String owner = SyncState.owner(new PrefManager(this));
        if (!owner.equals(item.owner)) {
            new AlertDialog.Builder(this)
                    .setTitle("Previous connection")
                    .setMessage("This message belongs to a previous connection. Reconnect to its original portal and choose to resume that queue before retrying.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        if (SyncState.reconnect(this)) {
            reconnect();
            return;
        }
        if ("needs_sim".equals(item.state)) {
            new AlertDialog.Builder(this)
                    .setTitle("Which SIM received this message?")
                    .setItems(new String[]{"SIM 1", "SIM 2"}, (d, pos) -> retrySaved(item, Integer.toString(pos + 1)))
                    .setNegativeButton("Cancel", null)
                    .show();
        } else {
            retrySaved(item, null);
        }
    }

    private void retrySaved(Outbox.Item item, String sim) {
        Outbox.IO.execute(() -> {
            try (Outbox db = new Outbox(this)) {
                db.retry(item.id, item.owner, sim);
                SyncScheduler.kick(this, true);
                runOnUiThread(() -> {
                    UiFeedback.show(this, "Queued for retry. Turn on Service Status if sync is paused.");
                    reload();
                });
            } catch (RuntimeException e) {
                runOnUiThread(() -> UiFeedback.show(this, "Could not queue retry. Check phone storage."));
            }
        });
    }

    private static String label(Outbox.Item r) {
        if ("needs_sim".equals(r.state)) return "Choose SIM";
        if (r.state == null || r.state.isEmpty()) return "Pending";
        return r.state.substring(0, 1).toUpperCase(Locale.ROOT) + r.state.substring(1);
    }

    private void applyBadge(TextView badge, String state) {
        int bgColor;
        int txtColor;
        if ("sent".equals(state)) {
            bgColor = Color.parseColor("#ECFDF5");
            txtColor = Color.parseColor("#059669");
        } else if ("failed".equals(state)) {
            bgColor = Color.parseColor("#FEF2F2");
            txtColor = Color.parseColor("#DC2626");
        } else if ("needs_sim".equals(state)) {
            bgColor = Color.parseColor("#EFF6FF");
            txtColor = Color.parseColor("#2563EB");
        } else {
            bgColor = Color.parseColor("#FFFBEB");
            txtColor = Color.parseColor("#D97706");
        }
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(bgColor);
        pill.setCornerRadius(FeatureUi.dp(this, 20));
        badge.setBackground(pill);
        badge.setTextColor(txtColor);
    }

    private static class Holder extends RecyclerView.ViewHolder {
        final TextView sender, status, body, meta, sim;

        Holder(View v) {
            super(v);
            sender = v.findViewById(R.id.tv_sync_sender);
            status = v.findViewById(R.id.tv_sync_status);
            body = v.findViewById(R.id.tv_sync_body);
            meta = v.findViewById(R.id.tv_sync_meta);
            sim = v.findViewById(R.id.tv_sync_sim);
        }
    }

    private class Adapter extends RecyclerView.Adapter<Holder> {
        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_sync_history, parent, false);
            return new Holder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int pos) {
            Outbox.Item r = rows.get(pos);
            h.sender.setText(r.sender);
            h.status.setText(label(r));
            applyBadge(h.status, r.state);
            h.body.setText(r.body);
            String dateStr = android.text.format.DateFormat.format("dd MMM, hh:mm a", new Date(r.received)).toString();
            h.meta.setText(dateStr + " \u00b7 " + r.attempts + (r.attempts == 1 ? " try" : " tries"));
            h.sim.setText("unknown".equals(r.sim) ? "SIM ?" : "SIM " + r.sim);
            h.itemView.setOnClickListener(v -> details(r));
        }

        @Override
        public int getItemCount() {
            return rows.size();
        }
    }
}
