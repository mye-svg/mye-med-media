package com.medmaster.app;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class SectionAdapter extends RecyclerView.Adapter<SectionAdapter.VH> {

    interface Listener { void onClick(Repo.Section s); }

    private final List<Repo.Section> items = new ArrayList<Repo.Section>();
    private final Listener listener;

    SectionAdapter(Listener l) { listener = l; }

    void set(List<Repo.Section> sections) {
        items.clear();
        items.addAll(sections);
        notifyDataSetChanged();
    }

    @Override public VH onCreateViewHolder(ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_section, parent, false);
        return new VH(v);
    }

    @Override public void onBindViewHolder(VH h, int pos) { h.bind(items.get(pos), pos, listener); }

    @Override public int getItemCount() { return items.size(); }

    static final class VH extends RecyclerView.ViewHolder {
        final TextView no, nameAr, nameEn, count;

        VH(View v) {
            super(v);
            no = (TextView) v.findViewById(R.id.no);
            nameAr = (TextView) v.findViewById(R.id.name_ar);
            nameEn = (TextView) v.findViewById(R.id.name_en);
            count = (TextView) v.findViewById(R.id.count);
            no.setTypeface(Theme.display(v.getContext()));
            count.setTypeface(Theme.display(v.getContext()));
        }

        void bind(final Repo.Section s, int pos, final Listener l) {
            no.setText(String.format(Locale.US, "%02d", pos + 1));
            nameAr.setText(s.nameAr);
            nameEn.setText(s.nameEn);
            int parts = 0;
            for (int i = 0; i < s.subjects.size(); i++) parts += s.subjects.get(i).parts;
            count.setText(String.valueOf(parts));
            itemView.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { if (l != null) l.onClick(s); }
            });
        }
    }
}
