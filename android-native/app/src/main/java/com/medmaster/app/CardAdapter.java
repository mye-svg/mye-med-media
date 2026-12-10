package com.medmaster.app;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** One practical card per row. The answer stays hidden until the card is tapped. */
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

    @Override public void onBindViewHolder(VH h, int pos) { h.bind(items.get(pos), pos, items.size()); }

    @Override public int getItemCount() { return items.size(); }

    static final class VH extends RecyclerView.ViewHolder {
        final ImageView img;
        final TextView no, label, q, a, reveal, meta;

        VH(View v) {
            super(v);
            img = (ImageView) v.findViewById(R.id.img);
            no = (TextView) v.findViewById(R.id.no);
            label = (TextView) v.findViewById(R.id.label);
            q = (TextView) v.findViewById(R.id.q);
            a = (TextView) v.findViewById(R.id.a);
            reveal = (TextView) v.findViewById(R.id.reveal);
            meta = (TextView) v.findViewById(R.id.meta);
            no.setTypeface(Theme.display(v.getContext()));
            label.setTypeface(Theme.display(v.getContext()));
        }

        void bind(final Repo.Card c, int pos, int total) {
            no.setText(String.format(Locale.US, "%02d", pos + 1));
            label.setText(String.format(Locale.US, "CARD %02d / %02d", pos + 1, total));
            q.setText(c.q == null ? "" : c.q);
            a.setText(c.a == null ? "" : c.a);
            a.setVisibility(View.GONE);
            reveal.setText(R.string.reveal_answer);
            View.OnClickListener toggle = new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean open = a.getVisibility() == View.VISIBLE;
                    a.setVisibility(open ? View.GONE : View.VISIBLE);
                    reveal.setText(open ? R.string.reveal_answer : R.string.hide_answer);
                }
            };
            reveal.setOnClickListener(toggle);
            itemView.setOnClickListener(toggle);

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
