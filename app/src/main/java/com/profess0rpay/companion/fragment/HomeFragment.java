package com.profess0rpay.companion.fragment;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.profess0rpay.companion.R;
import com.profess0rpay.companion.adapter.TransactionAdapter;
import com.profess0rpay.companion.model.AccountInfo;
import com.profess0rpay.companion.model.TransactionItem;
import com.profess0rpay.companion.network.ApiClient;
import com.profess0rpay.companion.network.PendingPaymentsClient;
import com.profess0rpay.companion.util.PrefManager;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class HomeFragment extends Fragment {

    private TextView tvGreeting, tvShopName;
    private LinearLayout tabPending, tabStored, tabUsed, tabError;
    private TextView countPending, countStored, countUsed, countError;
    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView rvTransactions;
    private LinearLayout layoutEmpty;
    private TextView tvEmptyMsg;

    private TransactionAdapter adapter;
    private PrefManager prefManager;
    private AccountInfo currentAccountInfo;
    private String activeCategory = "all";
    private boolean refreshing;
    private final android.os.Handler statusHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final java.util.List<TransactionItem> localAll = new ArrayList<>();
    private final java.util.List<TransactionItem> localPending = new ArrayList<>();
    private final java.util.List<TransactionItem> localSynced = new ArrayList<>();
    private final java.util.List<TransactionItem> localFailed = new ArrayList<>();
    private boolean statusLoading;
    private int allCount, pendingCount, syncedCount, failedCount;
    private int paymentCountRequest;
    private final Runnable statusPoll = new Runnable() { public void run() { updateSyncStatus(); statusHandler.postDelayed(this, 2500); } };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);

        prefManager = new PrefManager(requireContext());
        view.findViewById(R.id.btn_pending_payments).setOnClickListener(
                button -> ((com.profess0rpay.companion.activity.MainActivity) requireActivity()).openPayments());

        tvGreeting = view.findViewById(R.id.tv_greeting);
        tvShopName = view.findViewById(R.id.tv_shop_name);
        MaterialButton btnSync = view.findViewById(R.id.btn_sync);

        tabPending = view.findViewById(R.id.tab_pending);
        tabStored = view.findViewById(R.id.tab_stored);
        tabUsed = view.findViewById(R.id.tab_used);
        tabError = view.findViewById(R.id.tab_error);

        countPending = view.findViewById(R.id.count_pending);
        countStored = view.findViewById(R.id.count_stored);
        countUsed = view.findViewById(R.id.count_used);
        countError = view.findViewById(R.id.count_error);
        swipeRefresh = view.findViewById(R.id.swipe_refresh);
        ((com.profess0rpay.companion.view.MessageSwipeLayout)swipeRefresh).setOnCategorySwipe(direction -> {
            String[] categories = {"all", "pending", "synced", "failed"};
            int index = java.util.Arrays.asList(categories).indexOf(activeCategory);
            int next = index + direction;
            if (next >= 0 && next < categories.length) {
                selectTab(categories[next]);
                rvTransactions.scrollToPosition(0);
                View content = rvTransactions.getVisibility() == View.VISIBLE ? rvTransactions : layoutEmpty;
                content.animate().cancel();content.setAlpha(.5f);content.setTranslationX(direction * com.profess0rpay.companion.view.FeatureUi.dp(requireContext(),20));
                content.animate().alpha(1f).translationX(0).setDuration(180).start();
            }
        });
        rvTransactions = view.findViewById(R.id.rv_transactions);
        layoutEmpty = view.findViewById(R.id.layout_empty);
        tvEmptyMsg = view.findViewById(R.id.tv_empty_msg);

        rvTransactions.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new TransactionAdapter();
        rvTransactions.setAdapter(adapter);

        updateGreeting();
        view.findViewById(R.id.btn_sync_history).setOnClickListener(v -> startActivity(new android.content.Intent(requireContext(), com.profess0rpay.companion.activity.SyncHistoryActivity.class)));
        view.findViewById(R.id.btn_phone_setup).setOnClickListener(v -> startActivity(new android.content.Intent(requireContext(), com.profess0rpay.companion.activity.SetupCheckActivity.class)));
        view.findViewById(R.id.btn_reconnect).setOnClickListener(v -> startActivity(new android.content.Intent(requireContext(), com.profess0rpay.companion.activity.LoginActivity.class).putExtra("reconnect", true)));

        View btnRunService = view.findViewById(R.id.btn_run_service);
        if (btnRunService != null) {
            btnRunService.setOnClickListener(v -> {
                prefManager.setServiceEnabled(true);
                com.profess0rpay.companion.sync.SyncScheduler.start(requireContext());
                try {
                    androidx.core.content.ContextCompat.startForegroundService(requireContext(),
                            new android.content.Intent(requireContext(), com.profess0rpay.companion.service.Profess0rPayService.class));
                } catch (RuntimeException ignored) { }
                com.profess0rpay.companion.util.UiFeedback.show(requireContext(), "Sync Service Started & Running!");
                updateSyncStatus();
                refreshData();
            });
        }

        btnSync.setOnClickListener(v -> {
            if (!prefManager.isServiceEnabled()) {
                prefManager.setServiceEnabled(true);
                com.profess0rpay.companion.sync.SyncScheduler.start(requireContext());
                try {
                    androidx.core.content.ContextCompat.startForegroundService(requireContext(),
                            new android.content.Intent(requireContext(), com.profess0rpay.companion.service.Profess0rPayService.class));
                } catch (RuntimeException ignored) { }
            }
            com.profess0rpay.companion.sync.SmsInboxScanner.scanAsync(requireContext());
            com.profess0rpay.companion.sync.SyncScheduler.kick(requireContext(), true);
            refreshData();
        });
        swipeRefresh.setOnRefreshListener(() -> {
            com.profess0rpay.companion.sync.SmsInboxScanner.scanAsync(requireContext());
            refreshData();
        });

        tabPending.setOnClickListener(v -> selectTab("all"));
        tabStored.setOnClickListener(v -> selectTab("pending"));
        tabUsed.setOnClickListener(v -> selectTab("synced"));
        tabError.setOnClickListener(v -> selectTab("failed"));

        if (savedInstanceState != null) activeCategory = savedInstanceState.getString("message_category", "all");
        selectTab(activeCategory);
        view.findViewById(R.id.tv_connection_status).setOnClickListener(v -> {
            String explanation = com.profess0rpay.companion.sync.SyncState.reason(requireContext());
            if (explanation.isEmpty()) explanation = "Messages are saved on this phone until the website accepts them. Open history for delivery details.";
            long lastSync = com.profess0rpay.companion.sync.SyncState.lastSync(requireContext());
            explanation += lastSync == 0 ? "\n\nNo messages synced yet." : "\n\nLast sync: " + android.text.format.DateFormat.format("dd MMM, hh:mm a", new java.util.Date(lastSync));
            new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle("Sync status").setMessage(explanation)
                    .setPositiveButton("History", (d, which) -> startActivity(new android.content.Intent(requireContext(), com.profess0rpay.companion.activity.SyncHistoryActivity.class)))
                    .setNegativeButton("Close", null).show();
        });
        refreshData();
        return view;
    }

    private void updateGreeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String greeting;
        if (hour >= 5 && hour < 12) {
            greeting = "Good Morning,";
        } else if (hour >= 12 && hour < 17) {
            greeting = "Good Afternoon,";
        } else if (hour >= 17 && hour < 21) {
            greeting = "Good Evening,";
        } else {
            greeting = "Good Night,";
        }
        tvGreeting.setText(greeting);
        tvShopName.setText(prefManager.getUserName());
    }

    private void selectTab(String category) {
        activeCategory = category;
        View[] tabs = {tabPending, tabStored, tabUsed, tabError};
        String[] categories = {"all", "pending", "synced", "failed"};
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setSelected(category.equals(categories[i]));

        }
        displayCategoryData();
    }
    private void updateTabCounts() {
        tabCount(countPending, "All", allCount);
        tabCount(countStored, "Pending", pendingCount);
        tabCount(countUsed, "Synced", syncedCount);
        tabCount(countError, "Failed", failedCount);
    }
    private void tabCount(TextView tab, String label, int count) {
        tab.setText(count > 99 ? "99+" : Integer.toString(count));
        tab.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        ((View)tab.getParent()).setContentDescription(label + ", " + count + " messages");
        tab.setContentDescription(label + ", " + count + " messages");
    }

    public void refreshData() {
        refreshPendingPaymentsCount();
        if (refreshing) return;
        refreshing = true;
        com.profess0rpay.companion.sync.SyncScheduler.kick(requireContext(), false);
        swipeRefresh.setRefreshing(true);

        ApiClient.getInstance(requireContext()).fetchAccountInfo(
                prefManager.getBaseUrl(),
                prefManager.getAdminPath(),
                prefManager.getToken(),
                new ApiClient.ApiCallback<AccountInfo>() {
                    @Override
                    public void onSuccess(AccountInfo result) {
                        refreshing = false;
                        if (isAdded() && getView() != null) {
                            swipeRefresh.setRefreshing(false);
                            currentAccountInfo = result;

                            if (result.getFullName() != null && !result.getFullName().isEmpty()) {
                                prefManager.setUserName(result.getFullName());
                                tvShopName.setText(result.getFullName());
                            }
                            if (result.getEmail() != null) {
                                prefManager.setUserEmail(result.getEmail());
                            }

                            displayCategoryData();
                        }
                    }

                    @Override
                    public void onError(String errorMessage) {
                        refreshing = false;
                        if (isAdded() && getView() != null) {
                            swipeRefresh.setRefreshing(false);
                            if (isResumed() && !isHidden() && !com.profess0rpay.companion.sync.SyncState.reconnect(requireContext())) com.profess0rpay.companion.util.UiFeedback.show(requireContext(), errorMessage);
                        }
                    }
                }
        );
    }

    private void displayCategoryData() {
        updateTabCounts();

        List<TransactionItem> displayList = new ArrayList<>();
        if ("all".equals(activeCategory)) {
            displayList = new ArrayList<>(localAll);
            tvEmptyMsg.setText("No payment messages detected yet");
        } else if ("pending".equals(activeCategory)) {
            displayList = new ArrayList<>(localPending);
            tvEmptyMsg.setText("No messages waiting to sync");
        } else if ("synced".equals(activeCategory)) {
            displayList = new ArrayList<>(localSynced);
            tvEmptyMsg.setText("No synced messages yet");
        } else if ("failed".equals(activeCategory)) {
            displayList = new ArrayList<>(localFailed);
            tvEmptyMsg.setText("No failed messages");
        }

        if (displayList.isEmpty()) {
            layoutEmpty.setVisibility(View.VISIBLE);
            rvTransactions.setVisibility(View.GONE);
        } else {
            layoutEmpty.setVisibility(View.GONE);
            rvTransactions.setVisibility(View.VISIBLE);
            adapter.setData(displayList);
        }
    }
    @Override public void onSaveInstanceState(@NonNull Bundle state) { super.onSaveInstanceState(state); state.putString("message_category", activeCategory); }
    @Override
    public void onResume() {
        super.onResume();
        statusHandler.post(statusPoll);
        refreshPendingPaymentsCount();
    }

    private void refreshPendingPaymentsCount() {
        View view = getView();
        if (view == null) return;

        TextView review = view.findViewById(R.id.home_review_count);
        TextView today = view.findViewById(R.id.home_today_received);
        int request = ++paymentCountRequest;
        final PendingPaymentsClient payments;
        try {
            payments = new PendingPaymentsClient(prefManager);
        } catch (IllegalArgumentException error) {
            review.setText(R.string.payment_amount_unavailable);
            today.setText(R.string.payment_amount_unavailable);
            return;
        }
        payments.summary(result -> {
            if (getView() != view || paymentCountRequest != request) return;
            boolean ok = result.optBoolean("status") || "true".equalsIgnoreCase(result.optString("status"));
            if (!ok) {
                payments.load(1, "completed", "", listResult -> {
                    if (getView() != view || paymentCountRequest != request) return;
                    boolean listOk = listResult.optBoolean("status") || "true".equalsIgnoreCase(listResult.optString("status"));
                    if (!listOk) {
                        review.setText(R.string.payment_amount_unavailable);
                        today.setText(R.string.payment_amount_unavailable);
                        return;
                    }
                    int count = listResult.optInt("pending");
                    review.setText(String.valueOf(count));
                    view.findViewById(R.id.btn_pending_payments)
                            .setContentDescription(getString(R.string.payment_count_accessibility, count));
                    ((com.profess0rpay.companion.activity.MainActivity) requireActivity()).setPaymentBadge(count);
                    String todayPrefix = new java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.US).format(new java.util.Date());
                    java.util.Map<String, Double> sums = new java.util.LinkedHashMap<>();
                    org.json.JSONArray items = listResult.optJSONArray("payments");
                    if (items != null) {
                        for (int i = 0; i < items.length(); i++) {
                            org.json.JSONObject p = items.optJSONObject(i);
                            if (p == null) continue;
                            String dateStr = p.optString("date", "");
                            if (!dateStr.startsWith(todayPrefix)) continue;
                            String amtStr = p.optString("amount", "").trim();
                            if (amtStr.isEmpty()) continue;
                            String[] parts = amtStr.split("\\s+", 2);
                            try {
                                double val = Double.parseDouble(parts[0].replace(",", ""));
                                String cur = parts.length > 1 ? parts[1].trim() : "";
                                sums.put(cur, (sums.containsKey(cur) ? sums.get(cur) : 0.0) + val);
                            } catch (NumberFormatException ignored) { }
                        }
                    }
                    if (sums.isEmpty()) {
                        today.setText(getString(R.string.payment_zero_today));
                    } else {
                        List<String> totals = new ArrayList<>();
                        for (java.util.Map.Entry<String, Double> entry : sums.entrySet()) {
                            String formatted = String.format(java.util.Locale.US, "%,.2f", entry.getValue());
                            totals.add(entry.getKey().isEmpty() ? formatted : formatted + " " + entry.getKey());
                        }
                        today.setText(android.text.TextUtils.join("\n", totals));
                    }
                });
                return;
            }
            int count = result.optInt("pending");
            review.setText(String.valueOf(count));
            view.findViewById(R.id.btn_pending_payments)
                    .setContentDescription(getString(R.string.payment_count_accessibility, count));
            ((com.profess0rpay.companion.activity.MainActivity) requireActivity()).setPaymentBadge(count);
            org.json.JSONArray amounts = result.optJSONArray("today");
            List<String> totals = new ArrayList<>();
            if (amounts != null) {
                for (int i = 0; i < amounts.length(); i++) totals.add(amounts.optString(i));
            }
            today.setText(totals.isEmpty() ? getString(R.string.payment_zero_today) : android.text.TextUtils.join("\n", totals));
        });
    }
    @Override public void onPause() { statusHandler.removeCallbacks(statusPoll); super.onPause(); }
    private void updateSyncStatus() {
        if (!isAdded() || getView() == null || statusLoading) return;
        statusLoading = true;
        android.content.Context app = requireContext().getApplicationContext();
        String owner = com.profess0rpay.companion.sync.SyncState.owner(prefManager);
        com.profess0rpay.companion.sync.Outbox.IO.execute(() -> {
            java.util.List<TransactionItem> allItems = new ArrayList<>();
            java.util.List<TransactionItem> pendItems = new ArrayList<>();
            java.util.List<TransactionItem> syncItems = new ArrayList<>();
            java.util.List<TransactionItem> failItems = new ArrayList<>();
            int pCount = 0;
            try (com.profess0rpay.companion.sync.Outbox db = new com.profess0rpay.companion.sync.Outbox(app)) {
                pCount = db.count(owner, "pending");
                for (com.profess0rpay.companion.sync.Outbox.Item r : db.history(owner, "all", false)) {
                    TransactionItem item = new TransactionItem();
                    item.setId(r.id);
                    item.setSender(r.sender);
                    item.setMessage(r.body);
                    item.setReason(r.reason);
                    item.setSimSlot(r.sim);
                    item.setStatus("sent".equals(r.state) ? "synced" : r.state);
                    item.setTimestamp(android.text.format.DateFormat.format("dd MMM, hh:mm a", new java.util.Date(r.received)).toString());
                    allItems.add(item);
                    if ("pending".equals(r.state) || "needs_sim".equals(r.state)) {
                        pendItems.add(item);
                    } else if ("sent".equals(r.state)) {
                        syncItems.add(item);
                    } else if ("failed".equals(r.state)) {
                        failItems.add(item);
                    }
                }
            } catch (RuntimeException ignored) { }
            final int pending = pCount;
            statusHandler.post(() -> {
                statusLoading = false;
                if (!isAdded() || getView() == null || !owner.equals(com.profess0rpay.companion.sync.SyncState.owner(prefManager))) return;
                localAll.clear(); localAll.addAll(allItems);
                localPending.clear(); localPending.addAll(pendItems);
                localSynced.clear(); localSynced.addAll(syncItems);
                localFailed.clear(); localFailed.addAll(failItems);
                allCount = allItems.size();
                pendingCount = Math.max(pending, pendItems.size());
                syncedCount = syncItems.size();
                failedCount = failItems.size();
                updateTabCounts();
                boolean reconnect = com.profess0rpay.companion.sync.SyncState.reconnect(app);
                boolean online = com.profess0rpay.companion.activity.SetupCheckActivity.isNetworkConnected(app);
                String reason = com.profess0rpay.companion.sync.SyncState.reason(app);
                long verified = com.profess0rpay.companion.sync.SyncState.lastVerified(app);
                String status = reconnect ? "Reconnect required" : !prefManager.isServiceEnabled() ? "Sync paused" : !online ? "Offline \u2014 messages saved" : !reason.isEmpty() ? "Connection needs attention" : System.currentTimeMillis() - verified < 300000 ? "Website connected" : "Checking website connection\u2026";
                ((TextView)getView().findViewById(R.id.tv_connection_status)).setText(status + (pending > 0 ? " \u00b7 " + pending + " waiting" : ""));
                View dot = getView().findViewById(R.id.view_connection_dot);
                if (dot != null && dot.getBackground() instanceof android.graphics.drawable.GradientDrawable) {
                    int dotColor = (reconnect || !online) ? Color.parseColor("#DC2626")
                            : (!prefManager.isServiceEnabled() || !reason.isEmpty() || System.currentTimeMillis() - verified >= 300000) ? Color.parseColor("#D97706")
                            : Color.parseColor("#16A34A");
                    ((android.graphics.drawable.GradientDrawable) dot.getBackground().mutate()).setColor(dotColor);
                }
                long synced = com.profess0rpay.companion.sync.SyncState.lastSync(app);
                String last = synced == 0 ? "No recent sync" : android.text.format.DateFormat.format("dd MMM, hh:mm a", new java.util.Date(synced)).toString();
                ((TextView)getView().findViewById(R.id.tv_last_sync)).setText(reconnect ? "Reconnect to resume sending." : synced == 0 ? last : "Last sync · " + last);
                boolean smsAllowed = androidx.core.content.ContextCompat.checkSelfPermission(app, android.Manifest.permission.RECEIVE_SMS) == android.content.pm.PackageManager.PERMISSION_GRANTED;
                boolean serviceDisabled = !prefManager.isServiceEnabled();
                View runBtn = getView().findViewById(R.id.btn_run_service);
                if (runBtn != null) runBtn.setVisibility(serviceDisabled ? View.VISIBLE : View.GONE);
                getView().findViewById(R.id.btn_phone_setup).setVisibility(!smsAllowed || !online || serviceDisabled ? View.VISIBLE : View.GONE);
                getView().findViewById(R.id.btn_reconnect).setVisibility(reconnect ? View.VISIBLE : View.GONE);
                displayCategoryData();
            });
        });
    }
}
