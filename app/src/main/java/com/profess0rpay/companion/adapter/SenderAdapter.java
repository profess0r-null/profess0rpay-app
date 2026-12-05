package com.profess0rpay.companion.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.switchmaterial.SwitchMaterial;
import com.profess0rpay.companion.R;
import com.profess0rpay.companion.model.SenderItem;

import java.util.ArrayList;
import java.util.List;

public class SenderAdapter extends RecyclerView.Adapter<SenderAdapter.ViewHolder> {

    public interface OnSenderToggleListener {
        void onToggle(SenderItem item, boolean isChecked);
    }

    private final List<SenderItem> list = new ArrayList<>();
    private final OnSenderToggleListener listener;

    public SenderAdapter(OnSenderToggleListener listener) {
        this.listener = listener;
    }

    public void setData(List<SenderItem> items) {
        list.clear();
        if (items != null) {
            list.addAll(items);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_sender, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        SenderItem item = list.get(position);

        holder.tvName.setText(item.getName());
        holder.tvDesc.setText(item.getDescription());
        
        holder.switchSender.setOnCheckedChangeListener(null);
        holder.switchSender.setChecked(item.isEnabled());
        holder.switchSender.setOnCheckedChangeListener((btn, isChecked) -> {
            item.setEnabled(isChecked);
            if (listener != null) {
                listener.onToggle(item, isChecked);
            }
            holder.tvDesc.setText(item.getDescription());
        });
    }

    @Override
    public int getItemCount() {
        return list.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvDesc;
        SwitchMaterial switchSender;

        ViewHolder(View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tv_sender_name);
            tvDesc = itemView.findViewById(R.id.tv_sender_desc);
            switchSender = itemView.findViewById(R.id.switch_sender);
        }
    }
}
