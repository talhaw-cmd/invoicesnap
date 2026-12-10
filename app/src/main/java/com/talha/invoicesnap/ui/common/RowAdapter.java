package com.talha.invoicesnap.ui.common;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.talha.invoicesnap.R;

import java.util.ArrayList;
import java.util.List;

/** Generic two-line row (title/sub on the left, value/sub on the right) used by many list screens. */
public class RowAdapter<T> extends RecyclerView.Adapter<RowAdapter.VH> {

    public interface Binder<T> {
        void bind(T item, TextView title, TextView sub, TextView right, TextView rightSub, View row);
    }

    private final List<T> items = new ArrayList<>();
    private final Binder<T> binder;

    public RowAdapter(Binder<T> binder) {
        this.binder = binder;
    }

    public void setItems(List<T> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    public T get(int position) {
        return items.get(position);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_row, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        h.row.setOnClickListener(null);
        h.right.setTextColor(h.sub.getTextColors());
        h.right.setVisibility(View.VISIBLE);
        h.rightSub.setVisibility(View.VISIBLE);
        h.sub.setVisibility(View.VISIBLE);
        binder.bind(items.get(position), h.title, h.sub, h.right, h.rightSub, h.row);
    }

    static class VH extends RecyclerView.ViewHolder {
        final View row;
        final TextView title;
        final TextView sub;
        final TextView right;
        final TextView rightSub;

        VH(View v) {
            super(v);
            row = v;
            title = v.findViewById(R.id.tvTitle);
            sub = v.findViewById(R.id.tvSub);
            right = v.findViewById(R.id.tvRight);
            rightSub = v.findViewById(R.id.tvRightSub);
        }
    }
}
