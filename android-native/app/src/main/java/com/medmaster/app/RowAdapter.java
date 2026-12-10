package com.medmaster.app;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class RowAdapter extends RecyclerView.Adapter<RowAdapter.VH> {

    static final class Row {
        final String title, sub, badge;
        final Runnable action;

        Row(String title, String sub, String badge, Runnable action) {
            this.title = title;
            this.sub = sub;
            this.badge = badge;
            this.action = action;
        }
    }

    private final List<Row> items = new ArrayList<Row>();

    void set(List<Row> rows) {
        items.clear();
        items.addAll(rows);
        notifyDataSetChanged();
    }

    @Override public VH onCreateViewHolder(ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_row, parent, false);
        return new VH(v);
    }

    @Override public void onBindViewHolder(VH h, int pos) { h.bind(items.get(pos), pos); }

    @Override public int getItemCount() { return items.size(); }

    static final class VH extends RecyclerView.ViewHolder {
        final TextView no, title, sub, badge;

        VH(View v) {
            super(v);
            no = (TextView) v.findViewById(R.id.no);
            title = (TextView) v.findViewById(R.id.title);
            sub = (TextView) v.findViewById(R.id.sub);
            badge = (TextView) v.findViewById(R.id.badge);
            no.setTypeface(Theme.display(v.getContext()));
            badge.setTypeface(Theme.display(v.getContext()));
        }

        void bind(final Row r, int pos) {
            no.setText(String.format(Locale.US, "%02d", pos + 1));
            title.setText(r.title);
            sub.setText(r.sub == null ? "" : r.sub);
            if (r.badge == null || r.badge.length() == 0) {
                badge.setVisibility(View.GONE);
            } else {
                badge.setVisibility(View.VISIBLE);
                badge.setText(r.badge);
            }
            itemView.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (r.action != null) r.action.run();
                }
            });
        }
    }
}
