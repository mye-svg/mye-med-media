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
    private String subjectId = "", partKey = "", subjectName = "";

    void set(List<Repo.Card> cards) {
        items.clear();
        items.addAll(cards);
        notifyDataSetChanged();
    }

    /** where these cards live, so the star can save them with their address */
    void where(String subjectId, String partKey, String subjectName) {
        this.subjectId = subjectId == null ? "" : subjectId;
        this.partKey = partKey == null ? "" : partKey;
        this.subjectName = subjectName == null ? "" : subjectName;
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
        final TextView no, label, q, a, reveal, meta, fav;

        VH(View v) {
            super(v);
            img = (ImageView) v.findViewById(R.id.img);
            no = (TextView) v.findViewById(R.id.no);
            label = (TextView) v.findViewById(R.id.label);
            q = (TextView) v.findViewById(R.id.q);
            a = (TextView) v.findViewById(R.id.a);
            reveal = (TextView) v.findViewById(R.id.reveal);
            meta = (TextView) v.findViewById(R.id.meta);
            fav = (TextView) v.findViewById(R.id.fav);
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

            final Fav.Item item = new Fav.Item();
            item.subject = subjectId;
            item.part = partKey;
            item.id = c.id == null ? String.valueOf(pos) : c.id;
            item.q = c.q == null ? "" : c.q;
            item.sub = subjectName + "  ·  " + (c.title == null ? "" : c.title);
            final boolean saved = Fav.has(itemView.getContext(), item.subject, item.part, item.id);
            fav.setText(saved ? "\u2605" : "\u2606");
            fav.setTextColor(saved ? Theme.accent(itemView.getContext()) : Theme.dim(itemView.getContext()));
            fav.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean now = Fav.toggle(itemView.getContext(), item);
                    fav.setText(now ? "\u2605" : "\u2606");
                    fav.setTextColor(now ? Theme.accent(itemView.getContext()) : Theme.dim(itemView.getContext()));
                    android.widget.Toast.makeText(itemView.getContext(),
                            now ? R.string.fav_added : R.string.fav_removed,
                            android.widget.Toast.LENGTH_SHORT).show();
                }
            });
            if (c.img == null || c.img.length() == 0) {
                img.setVisibility(View.GONE);
            } else {
                img.setVisibility(View.VISIBLE);
                Images.load(itemView.getContext(), img, c.img);
            }
        }
    }
}
