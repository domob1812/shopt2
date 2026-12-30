package eu.domob.shopt2.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import eu.domob.shopt2.R;
import eu.domob.shopt2.data.DatabaseHelper;
import eu.domob.shopt2.data.Item;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ItemEditAdapter extends RecyclerView.Adapter<ItemEditAdapter.ItemEditViewHolder> {

    public interface OnItemEditListener {
        void onEditItem(Item item);
        void onItemMoved(int fromPosition, int toPosition);
        /**
         * Handle a long-press on a row. Return {@code true} if the press was
         * consumed (e.g. a menu was shown), {@code false} otherwise.
         */
        boolean onLongPressItem(Item item, View anchor);
    }

    // Master list (all items for the shop, in stored order) and the
    // currently displayed (possibly prefix-filtered) view of it. When no
    // filter is active, displayedItems is the same reference as allItems,
    // so drag-and-drop mutates the master list directly.
    private List<Item> allItems;
    private List<Item> displayedItems;
    private String filterPrefix = "";
    private Context context;
    private DatabaseHelper databaseHelper;
    private OnItemEditListener listener;
    private Set<Long> checkedItems = new HashSet<>();

    public ItemEditAdapter(Context context, List<Item> items, OnItemEditListener listener) {
        this.context = context;
        this.allItems = items;
        this.displayedItems = items;
        this.listener = listener;
        this.databaseHelper = DatabaseHelper.getInstance(context);
    }

    @NonNull
    @Override
    public ItemEditViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_edit, parent, false);
        return new ItemEditViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ItemEditViewHolder holder, int position) {
        Item item = displayedItems.get(position);
        holder.bind(item);
    }

    @Override
    public int getItemCount() {
        return displayedItems.size();
    }

    public void updateItems(List<Item> newItems) {
        this.allItems = newItems;
        applyFilter();
    }

    /**
     * Filters the displayed items by a case-insensitive name prefix, matching
     * the default {@link android.widget.ArrayAdapter} suggestion behaviour on
     * the main screen. An empty prefix shows all items.
     */
    public void setFilter(String prefix) {
        this.filterPrefix = prefix == null ? "" : prefix;
        applyFilter();
    }

    private void applyFilter() {
        if (filterPrefix.isEmpty()) {
            displayedItems = allItems;
        } else {
            List<Item> filtered = new ArrayList<>();
            for (Item item : allItems) {
                if (item.getName().regionMatches(true, 0, filterPrefix, 0, filterPrefix.length())) {
                    filtered.add(item);
                }
            }
            displayedItems = filtered;
        }
        notifyDataSetChanged();
    }

    public int getAllItemCount() {
        return allItems.size();
    }

    /** Ids of all items in stored order, regardless of any active filter. */
    public List<Long> getOrderedItemIds() {
        List<Long> ids = new ArrayList<>();
        for (Item item : allItems) {
            ids.add(item.getId());
        }
        return ids;
    }

    /**
     * Moves all checked items, in their existing relative order (as found in
     * the unfiltered master list), to immediately before ({@code above}) or
     * after the target item. Checked items hidden by an active filter move
     * along with the rest. Returns the number of items moved, or 0 if there
     * is no selection or the target itself is checked.
     */
    public int moveCheckedItems(Item target, boolean above) {
        if (checkedItems.isEmpty() || checkedItems.contains(target.getId())) {
            return 0;
        }
        if (!allItems.contains(target)) {
            return 0;
        }
        List<Item> selected = new ArrayList<>();
        for (Item item : allItems) {
            if (checkedItems.contains(item.getId())) {
                selected.add(item);
            }
        }
        if (selected.isEmpty()) {
            return 0;
        }
        allItems.removeAll(selected);
        int targetIndex = -1;
        for (int i = 0; i < allItems.size(); i++) {
            if (allItems.get(i).getId() == target.getId()) {
                targetIndex = i;
                break;
            }
        }
        if (targetIndex < 0) {
            // Target vanished (should not happen); restore the selection.
            allItems.addAll(0, selected);
            return 0;
        }
        allItems.addAll(above ? targetIndex : targetIndex + 1, selected);
        applyFilter();
        return selected.size();
    }

    public boolean isFiltered() {
        return !filterPrefix.isEmpty();
    }

    public Set<Long> getCheckedItems() {
        return new HashSet<>(checkedItems);
    }

    public void clearCheckedItems() {
        checkedItems.clear();
        notifyDataSetChanged();
    }

    public void moveItem(int fromPosition, int toPosition) {
        // Filtered positions do not map to the underlying order; refuse to
        // reorder while a filter is active.
        if (!filterPrefix.isEmpty()) {
            return;
        }
        if (fromPosition < toPosition) {
            for (int i = fromPosition; i < toPosition; i++) {
                Collections.swap(allItems, i, i + 1);
            }
        } else {
            for (int i = fromPosition; i > toPosition; i--) {
                Collections.swap(allItems, i, i - 1);
            }
        }
        notifyItemMoved(fromPosition, toPosition);
        
        if (listener != null) {
            listener.onItemMoved(fromPosition, toPosition);
        }
    }

    class ItemEditViewHolder extends RecyclerView.ViewHolder {
        private CheckBox cbItemSelect;
        private TextView tvItemName;
        private TextView tvOnShoppingList;
        private ImageButton btnEditItem;

        public ItemEditViewHolder(@NonNull View itemView) {
            super(itemView);
            cbItemSelect = itemView.findViewById(R.id.cbItemSelect);
            tvItemName = itemView.findViewById(R.id.tvItemName);
            tvOnShoppingList = itemView.findViewById(R.id.tvOnShoppingList);
            btnEditItem = itemView.findViewById(R.id.btnEditItem);
        }

        public void bind(Item item) {
            tvItemName.setText(item.getName());

            // Check if item is on shopping list
            boolean isOnShoppingList = databaseHelper.isItemOnShoppingList(item.getId());
            if (isOnShoppingList) {
                tvOnShoppingList.setVisibility(View.VISIBLE);
            } else {
                tvOnShoppingList.setVisibility(View.GONE);
            }

            // Set checkbox state
            cbItemSelect.setOnCheckedChangeListener(null);
            cbItemSelect.setChecked(checkedItems.contains(item.getId()));
            cbItemSelect.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) {
                    checkedItems.add(item.getId());
                } else {
                    checkedItems.remove(item.getId());
                }
            });

            // Toggle checkbox on item name click
            itemView.setOnClickListener(v -> {
                cbItemSelect.toggle();
            });

            itemView.setOnLongClickListener(v ->
                    listener != null && listener.onLongPressItem(item, v));

            btnEditItem.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onEditItem(item);
                }
            });
        }
    }
}
