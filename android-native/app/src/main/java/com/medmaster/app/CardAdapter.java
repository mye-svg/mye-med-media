package com.medmaster.app;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

final class CardAdapter extends RecyclerView.Adapter<CardAdapter.VH> {

    private final List<Repo.Card> items = new ArrayList<Repo.Card>();

    void set(List<Repo.Card> cards) {
        items.clear();
        items.addAll(cards);
        notifyDataSetChanged();
    }

    @Override public VH onCreateViewHolder(ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_card, parent, false);
        return new VH(v);
    }

    @Override public void onBindViewHolder(VH h, int pos) { h.bind(items.get(pos)); }

    @Override public int getItemCount() { return items.size(); }

    static final class VH extends RecyclerView.ViewHolder {
        final ImageView img;
        final TextView q, a, meta;

        VH(View v) {
            super(v);
            img = (ImageView) v.findViewById(R.id.img);
            q = (TextView) v.findViewById(R.id.q);
            a = (TextView) v.findViewById(R.id.a);
            meta = (TextView) v.findViewById(R.id.meta);
        }

        void bind(final Repo.Card c) {
            q.setText(c.q);
            a.setText(c.a);
            StringBuilder sb = new StringBuilder();
            if (c.title != null && c.title.length() > 0) sb.append(c.title);
            if (c.credit != null && c.credit.length() > 0) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(c.credit);
            }
            if (c.lic != null && c.lic.length() > 0) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(c.lic);
            }
            meta.setText(sb.toString());
            if (c.img == null || c.img.length() == 0) {
                img.setVisibility(View.GONE);
            } else {
                img.setVisibility(View.VISIBLE);
                Images.load(itemView.getContext(), img, c.img);
            }
        }
    }
}
