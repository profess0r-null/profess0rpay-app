package com.profess0rpay.companion.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.profess0rpay.companion.R;
import com.profess0rpay.companion.model.AccountInfo;
import com.profess0rpay.companion.network.ApiClient;
import com.profess0rpay.companion.util.PrefManager;
import com.profess0rpay.companion.view.DonutChartView;

public class AnalyticFragment extends Fragment {

    private DonutChartView donutChart;
    private TextView tvCountStored, tvCountUsed, tvCountError;
    private TextView tvSuccessRate, tvTotalSynced;
    private PrefManager prefManager;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_analytic, container, false);

        prefManager = new PrefManager(requireContext());

        donutChart = view.findViewById(R.id.donut_chart);
        tvCountStored = view.findViewById(R.id.tv_count_stored);
        tvCountUsed = view.findViewById(R.id.tv_count_used);
        tvCountError = view.findViewById(R.id.tv_count_error);
        tvSuccessRate = view.findViewById(R.id.tv_success_rate);
        tvTotalSynced = view.findViewById(R.id.tv_total_synced);

        loadAnalytics();
        return view;
    }

    private void loadAnalytics() {
        ApiClient.getInstance(requireContext()).fetchAccountInfo(
                prefManager.getBaseUrl(),
                prefManager.getAdminPath(),
                prefManager.getToken(),
                new ApiClient.ApiCallback<AccountInfo>() {
                    @Override
                    public void onSuccess(AccountInfo result) {
                        if (isAdded() && getView() != null) {
                            int stored = result.getStoredCount();
                            int used = result.getUsedCount();
                            int error = result.getErrorCount();

                            donutChart.setData(stored, used, error);

                            tvCountStored.setText(String.valueOf(stored));
                            tvCountUsed.setText(String.valueOf(used));
                            tvCountError.setText(String.valueOf(error));

                            int total = stored + used + error;
                            tvTotalSynced.setText(String.valueOf(total));

                            if (total > 0) {
                                int success = stored + used;
                                int rate = (int) (((float) success / total) * 100);
                                tvSuccessRate.setText(rate + "%");
                            } else {
                                tvSuccessRate.setText(R.string.payment_no_sync_data);
                            }
                        }
                    }

                    @Override
                    public void onError(String errorMessage) {
                        if (isAdded() && getView() != null) {
                            if (isResumed() && !isHidden()) com.profess0rpay.companion.util.UiFeedback.show(requireContext(), errorMessage);
                        }
                    }
                }
        );
    }
}
