package com.profess0rpay.companion.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageButton;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.profess0rpay.companion.R;
import com.profess0rpay.companion.adapter.SenderAdapter;
import com.profess0rpay.companion.model.SenderItem;
import com.profess0rpay.companion.util.PrefManager;

import java.util.ArrayList;
import java.util.List;

public class SendersFragment extends Fragment {

    private RecyclerView rvSenders;
    private View layoutEmpty;
    private android.widget.TextView tvSendersCount;
    private SenderAdapter adapter;
    private PrefManager prefManager;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_senders, container, false);

        prefManager = new PrefManager(requireContext());
        rvSenders = view.findViewById(R.id.rv_senders);
        layoutEmpty = view.findViewById(R.id.layout_senders_empty);
        tvSendersCount = view.findViewById(R.id.tv_senders_count);
        ImageButton btnRefresh = view.findViewById(R.id.btn_refresh_senders);

        rvSenders.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new SenderAdapter((item, isChecked) -> {
            prefManager.setSenderActive(item.getName(), isChecked);
            item.setDescription(senderDescription(isChecked));
            updateActiveCount();
        });
        rvSenders.setAdapter(adapter);

        btnRefresh.setOnClickListener(v -> {
            btnRefresh.setEnabled(false);
            com.profess0rpay.companion.network.ApiClient.getInstance(requireContext()).fetchSenders(new com.profess0rpay.companion.network.ApiClient.ApiCallback<java.util.List<String>>() {
                @Override public void onSuccess(java.util.List<String> result) {
                    btnRefresh.setEnabled(true); prefManager.setAvailableSenders(result);
                    if (isAdded() && getView() != null) { loadSenders(); com.profess0rpay.companion.util.UiFeedback.show(requireContext(), "Senders updated. Your added senders and on/off choices were kept."); }
                }
                @Override public void onError(String message) {
                    btnRefresh.setEnabled(true);
                    if (isAdded() && isResumed() && !isHidden()) com.profess0rpay.companion.util.UiFeedback.show(requireContext(), message);
                }
            });
        });
        view.findViewById(R.id.btn_add_sender).setOnClickListener(v -> showAddSender());

        loadSenders();
        return view;
    }

    private void loadSenders() {
        List<SenderItem> senders = new ArrayList<>();
        for (String name : prefManager.getAvailableSenders()) {
            boolean isEnabled = prefManager.isSenderActive(name);
            senders.add(new SenderItem(name, senderDescription(isEnabled), isEnabled));
        }

        adapter.setData(senders);
        if (layoutEmpty != null) {
            layoutEmpty.setVisibility(senders.isEmpty() ? View.VISIBLE : View.GONE);
            rvSenders.setVisibility(senders.isEmpty() ? View.GONE : View.VISIBLE);
        }
        updateActiveCount();
    }

    private void updateActiveCount() {
        if (tvSendersCount == null) return;
        int active = 0;
        for (String name : prefManager.getAvailableSenders()) {
            if (prefManager.isSenderActive(name)) active++;
        }
        tvSendersCount.setText(active + " active");
    }

    private String senderDescription(boolean enabled) {
        return getString(enabled ? R.string.sender_enabled_description : R.string.sender_disabled_description);
    }

    private void showAddSender() {
        View form = getLayoutInflater().inflate(R.layout.dialog_add_sender, null);
        TextInputLayout input = form.findViewById(R.id.sender_name_input);

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.sender_add)
                .setView(form)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.sender_add_confirm, null)
                .create();
        dialog.setOnShowListener(ignored -> {
            input.getEditText().requestFocus();
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
                String name = input.getEditText().getText().toString().trim();
                if (name.isEmpty()) {
                    input.setError(getString(R.string.sender_name_required));
                } else if (!prefManager.addCustomSender(name)) {
                    input.setError(getString(R.string.sender_name_duplicate));
                } else {
                    loadSenders();
                    rvSenders.scrollToPosition(prefManager.getAvailableSenders().indexOf(name));
                    dialog.dismiss();
                }
            });
        });
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dialog.show();
    }
}
