package com.example.barberlinknew;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class StyleAdapter extends RecyclerView.Adapter<StyleAdapter.VH> {

    public interface OnStyleClick {
        void onClick(HaircutStyle style);
    }

    private final List<HaircutStyle> items;
    private final OnStyleClick listener;

    public StyleAdapter(List<HaircutStyle> items, OnStyleClick listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_style, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        HaircutStyle s = items.get(position);
        holder.ivStyle.setImageResource(s.imageRes);
        holder.tvName.setText(s.name);
        holder.tvPrice.setText(s.priceLabel());
        holder.itemView.setOnClickListener(v -> listener.onClick(s));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView ivStyle;
        final TextView tvName, tvPrice;

        VH(@NonNull View itemView) {
            super(itemView);
            ivStyle = itemView.findViewById(R.id.ivStyle);
            tvName = itemView.findViewById(R.id.tvName);
            tvPrice = itemView.findViewById(R.id.tvPrice);
        }
    }
}