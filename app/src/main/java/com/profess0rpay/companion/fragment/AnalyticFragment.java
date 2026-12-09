package com.profess0rpay.companion.fragment;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.profess0rpay.companion.R;
import com.profess0rpay.companion.sync.Outbox;
import com.profess0rpay.companion.sync.SyncState;
import com.profess0rpay.companion.util.PrefManager;
import com.profess0rpay.companion.view.DonutChartView;

public class AnalyticFragment extends Fragment {

    private DonutChartView donutChart;
    private TextView tvCountSynced, tvCountPending, tvCountFailed;
    private TextView tvSuccessRate, tvTotalSynced;
    private PrefManager prefManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_analytic, container, false);

        prefManager = new PrefManager(requireContext());

        donutChart = view.findViewById(R.id.donut_chart);
        tvCountSynced = view.findViewById(R.id.tv_count_stored);
        tvCountPending = view.findViewById(R.id.tv_count_used);
        tvCountFailed = view.findViewById(R.id.tv_count_error);
        tvSuccessRate = view.findViewById(R.id.tv_success_rate);
        tvTotalSynced = view.findViewById(R.id.tv_total_synced);

        loadAnalytics();
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadAnalytics();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) {
            loadAnalytics();
        }
    }

    private void loadAnalytics() {
        if (!isAdded() || getView() == null) return;
        final Context app = requireContext().getApplicationContext();
        final String owner = SyncState.owner(prefManager);

        Outbox.IO.execute(() -> {
            int synced = 0;
            int pending = 0;
            int failed = 0;
            try (Outbox db = new Outbox(app)) {
                for (Outbox.Item item : db.history(owner, "all", false)) {
                    if ("sent".equals(item.state)) {
                        synced++;
                    } else if ("pending".equals(item.state) || "needs_sim".equals(item.state)) {
                        pending++;
                    } else if ("failed".equals(item.state)) {
                        failed++;
                    }
                }
            } catch (RuntimeException ignored) { }

            final int fSynced = synced;
            final int fPending = pending;
            final int fFailed = failed;

            mainHandler.post(() -> {
                if (!isAdded() || getView() == null) return;

                donutChart.setData(fSynced, fPending, fFailed);

                tvCountSynced.setText(String.valueOf(fSynced));
                tvCountPending.setText(String.valueOf(fPending));
                tvCountFailed.setText(String.valueOf(fFailed));

                int total = fSynced + fPending + fFailed;
                tvTotalSynced.setText(String.valueOf(total));

                int completed = fSynced + fFailed;
                if (completed > 0) {
                    int rate = Math.round(((float) fSynced / completed) * 100f);
                    tvSuccessRate.setText(rate + "%");
                } else {
                    tvSuccessRate.setText("—");
                }
            });
        });
    }
}
