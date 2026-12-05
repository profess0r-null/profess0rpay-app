package com.profess0rpay.companion.fragment;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SearchView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.profess0rpay.companion.R;
import com.profess0rpay.companion.activity.LoginActivity;
import com.profess0rpay.companion.activity.MainActivity;
import com.profess0rpay.companion.activity.PendingPaymentsActivity;
import com.profess0rpay.companion.network.PendingPaymentsClient;
import com.profess0rpay.companion.util.PrefManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.Date;

public final class PaymentsFragment extends Fragment {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable searchRefresh = () -> load(1);
    private final BroadcastReceiver connection = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (stale && !loading && isResumed()) load(page);
        }
    };
    private PendingPaymentsClient client;
    private PaymentRows rows;
    private SwipeRefreshLayout refresh;
    private TextView caption, banner, empty, pageNumber;
    private MaterialButton retry, pair, previous, next;
    private String filter = "pending";
    private String query = "";
    private String loadedFilter = "";
    private String loadedQuery = "";
    private long lastUpdated;
    private int page = 1, pages = 1, request;
    private boolean stale, loading;

    @Nullable
    @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup parent, @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_payments, parent, false);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (state != null) {
            filter = state.getString("payment_filter", "pending");
            query = state.getString("payment_query", "");
            page = state.getInt("payment_page", 1);
        }
        caption = view.findViewById(R.id.payment_list_caption);
        banner = view.findViewById(R.id.payment_list_status);
        empty = view.findViewById(R.id.payment_list_empty);
        retry = view.findViewById(R.id.payment_list_retry);
        pair = view.findViewById(R.id.payment_list_pair);
        previous = view.findViewById(R.id.payment_list_previous);
        next = view.findViewById(R.id.payment_list_next);
        pageNumber = view.findViewById(R.id.payment_list_page);
        refresh = view.findViewById(R.id.payment_list_swipe);
        rows = new PaymentRows();
        RecyclerView list = view.findViewById(R.id.payment_list_rows);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(rows);
        refresh.setOnRefreshListener(() -> load(page));
        retry.setOnClickListener(v -> load(page));
        previous.setOnClickListener(v -> load(page - 1));
        next.setOnClickListener(v -> load(page + 1));
        pair.setOnClickListener(v -> startActivity(new Intent(requireContext(), LoginActivity.class)
                .putExtra("reconnect", true).putExtra(LoginActivity.EXTRA_START_WITH_QR, true)));
        ChipGroup filters = view.findViewById(R.id.payment_filters);
        filters.check("completed".equals(filter) ? R.id.payment_filter_completed
                : "canceled".equals(filter) ? R.id.payment_filter_canceled : R.id.payment_filter_review);
        filters.setOnCheckedStateChangeListener((group, checked) -> {
            if (checked.isEmpty()) return;
            int selected = checked.get(0);
            filter = selected == R.id.payment_filter_completed ? "completed"
                    : selected == R.id.payment_filter_canceled ? "canceled" : "pending";
            page = 1;
            handler.removeCallbacks(searchRefresh);
            load(1);
        });
        SearchView search = view.findViewById(R.id.payment_list_search);
        View searchPlate = search.findViewById(androidx.appcompat.R.id.search_plate);
        if (searchPlate != null) searchPlate.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        search.setQuery(query, false);
        search.clearFocus();
        search.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override public boolean onQueryTextSubmit(String value) {
                handler.removeCallbacks(searchRefresh);
                query = value.trim();
                load(1);
                search.clearFocus();
                return true;
            }
            @Override public boolean onQueryTextChange(String value) {
                String normalized = value.trim();
                if (query.equals(normalized)) return true;
                query = normalized;
                page = 1;
                handler.removeCallbacks(searchRefresh);
                handler.postDelayed(searchRefresh, 280);
                return true;
            }
        });
        try {
            client = new PendingPaymentsClient(new PrefManager(requireContext()));
        } catch (IllegalArgumentException error) {
            banner.setText(error.getMessage());
            banner.setVisibility(View.VISIBLE);
            pair.setVisibility(View.VISIBLE);
        }
    }

    @Override public void onStart() {
        super.onStart();
        ContextCompat.registerReceiver(requireContext(), connection,
                new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    @Override public void onSaveInstanceState(@NonNull Bundle state) {
        state.putString("payment_filter", filter);
        state.putString("payment_query", query);
        state.putInt("payment_page", page);
        super.onSaveInstanceState(state);
    }

    @Override public void onResume() {
        super.onResume();
        if (!loading && client != null) load(page);
    }

    @Override public void onStop() {
        requireContext().unregisterReceiver(connection);
        super.onStop();
    }

    @Override public void onDestroyView() {
        request++;
        loading = false;
        client = null;
        handler.removeCallbacks(searchRefresh);
        super.onDestroyView();
    }

    private void load(int target) {
        if (client == null || target < 1 || getView() == null) return;
        int current = ++request;
        String requestedFilter = filter, requestedQuery = query;
        boolean sameList = loadedFilter.equals(filter) && loadedQuery.equals(query);
        if (!sameList) {
            rows.set(new JSONArray());
            empty.setVisibility(View.GONE);
        }
        loading = true;
        refresh.setRefreshing(true);
        retry.setVisibility(View.GONE);
        pair.setVisibility(View.GONE);
        previous.setEnabled(false);
        next.setEnabled(false);
        client.load(target, requestedFilter, requestedQuery, result -> {
            if (getView() == null || request != current || !requestedQuery.equals(query)) return;
            loading = false;
            refresh.setRefreshing(false);
            if (!result.optBoolean("status")) {
                String code = result.optString("code");
                boolean requiresPair = "PAIR_REQUIRED".equals(code);
                boolean forbidden = "FORBIDDEN".equals(code);
                stale = !requiresPair && !forbidden;
                if (!stale) rows.set(new JSONArray());
                String text = result.optString("message", getString(R.string.pending_payments_load_failed));
                if (stale && sameList && lastUpdated > 0) {
                    text = getString(R.string.payment_list_stale,
                            DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(lastUpdated)));
                }
                caption.setVisibility(sameList && stale ? View.VISIBLE : View.GONE);
                empty.setVisibility(View.GONE);
                banner.setText(text);
                banner.setVisibility(View.VISIBLE);
                retry.setVisibility(stale ? View.VISIBLE : View.GONE);
                pair.setVisibility(requiresPair ? View.VISIBLE : View.GONE);
                previous.setVisibility(View.GONE);
                next.setVisibility(View.GONE);
                pageNumber.setVisibility(View.GONE);
                return;
            }
            stale = false;
            banner.setVisibility(View.GONE);
            lastUpdated = System.currentTimeMillis();
            loadedFilter = requestedFilter;
            loadedQuery = requestedQuery;
            page = result.optInt("page", 1);
            pages = result.optInt("pages", 1);
            JSONArray payments = result.optJSONArray("payments");
            rows.set(payments == null ? new JSONArray() : payments);
            int count = result.optInt("count", result.optInt("pending"));
            caption.setText(getString(R.string.payment_list_caption, result.optString("brand"),
                    getResources().getQuantityString(R.plurals.payment_list_results, count, count)));
            caption.setVisibility(View.VISIBLE);
            empty.setText(!requestedQuery.isEmpty() ? R.string.payment_list_no_matches
                    : "pending".equals(requestedFilter) ? R.string.payment_list_empty_pending : R.string.payment_list_empty);
            empty.setVisibility(rows.getItemCount() == 0 ? View.VISIBLE : View.GONE);
            previous.setVisibility(pages > 1 ? View.VISIBLE : View.GONE);
            next.setVisibility(pages > 1 ? View.VISIBLE : View.GONE);
            previous.setEnabled(page > 1);
            next.setEnabled(page < pages);
            pageNumber.setText(getString(R.string.payment_list_page, page, pages));
            pageNumber.setVisibility(pages > 1 ? View.VISIBLE : View.GONE);
            ((MainActivity) requireActivity()).setPaymentBadge(result.optInt("pending", -1));
        });
    }

    private final class PaymentRows extends RecyclerView.Adapter<PaymentRows.Row> {
        private JSONArray items = new JSONArray();
        void set(JSONArray newItems) { items = newItems; notifyDataSetChanged(); }
        @Override public int getItemCount() { return items.length(); }

        @NonNull @Override public Row onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Row(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_payment_review, parent, false));
        }

        @Override public void onBindViewHolder(@NonNull Row holder, int position) {
            JSONObject item = items.optJSONObject(position);
            if (item == null) return;
            holder.amount.setText(item.optString("amount"));
            String gateway = item.optString("gateway", "—").trim();
            String date = item.optString("date", "").trim();
            String trx = item.optString("trx_id", "").trim();
            String ref = item.optString("ref", "").trim();
            holder.meta.setText(gateway.isEmpty() ? "Payment" : gateway);
            if (holder.trx != null) {
                if (!trx.isEmpty() && !"—".equals(trx) && !"--".equals(trx)) {
                    holder.trx.setText("TrxID: " + trx);
                } else if (!ref.isEmpty()) {
                    holder.trx.setText("Ref: " + ref);
                } else {
                    holder.trx.setText("Tap to view details");
                }
            }
            if (holder.date != null) {
                holder.date.setText(date);
            }
            PendingPaymentsActivity.applyStatus(holder.status, item.optString("payment_status", filter));
            holder.itemView.setOnClickListener(v -> startActivity(new Intent(requireContext(), PendingPaymentsActivity.class)
                    .putExtra(PendingPaymentsActivity.EXTRA_PAYMENT_REF, ref)));
        }

        final class Row extends RecyclerView.ViewHolder {
            final TextView amount, meta, status, trx, date;
            Row(View view) {
                super(view);
                amount = view.findViewById(R.id.payment_row_amount);
                meta = view.findViewById(R.id.payment_row_meta);
                status = view.findViewById(R.id.payment_row_status);
                trx = view.findViewById(R.id.payment_row_trx);
                date = view.findViewById(R.id.payment_row_date);
            }
        }
    }
}
