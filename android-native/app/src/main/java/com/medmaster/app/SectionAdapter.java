package com.medmaster.app;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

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

    @Override public void onBindViewHolder(VH h, int pos) { h.bind(items.get(pos), listener); }

    @Override public int getItemCount() { return items.size(); }

    static final class VH extends RecyclerView.ViewHolder {
        final TextView icon, nameAr, nameEn, count;

        VH(View v) {
            super(v);
            icon = (TextView) v.findViewById(R.id.icon);
            nameAr = (TextView) v.findViewById(R.id.name_ar);
            nameEn = (TextView) v.findViewById(R.id.name_en);
            count = (TextView) v.findViewById(R.id.count);
        }

        void bind(final Repo.Section s, final Listener l) {
            icon.setText(s.icon == null || s.icon.length() == 0 ? "📘" : s.icon);
            nameAr.setText(s.nameAr);
            nameEn.setText(s.nameEn);
            int parts = 0;
            for (int i = 0; i < s.subjects.size(); i++) parts += s.subjects.get(i).parts;
            count.setText(s.subjects.size() + " مادة · " + parts + " جزء");
            itemView.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { if (l != null) l.onClick(s); }
            });
        }
    }
}
