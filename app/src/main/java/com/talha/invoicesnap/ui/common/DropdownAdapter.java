package com.talha.invoicesnap.ui.common;

import android.content.Context;
import android.widget.ArrayAdapter;
import android.widget.Filter;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter for dropdown fields that always shows the whole list. The normal adapter filters by the text
 * already in the field, so after you pick "Soap" the list would only show "Soap" next time.
 */
public class DropdownAdapter extends ArrayAdapter<String> {

    private final List<String> items;

    public DropdownAdapter(Context context, List<String> items) {
        super(context, android.R.layout.simple_dropdown_item_1line, items);
        this.items = items;
    }

    /** Replaces the list and refreshes the dropdown. */
    public void setItems(List<String> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @Override
    public Filter getFilter() {
        return new Filter() {
            @Override
            protected FilterResults performFiltering(CharSequence constraint) {
                FilterResults r = new FilterResults();
                r.values = new ArrayList<>(items);
                r.count = items.size();
                return r;
            }

            @Override
            protected void publishResults(CharSequence constraint, FilterResults results) {
                // The list is never narrowed, so there is nothing to publish.
            }
        };
    }
}
