package eu.domob.shopt2;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.PopupMenu;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import eu.domob.shopt2.adapters.ItemEditAdapter;
import eu.domob.shopt2.data.DatabaseHelper;
import eu.domob.shopt2.data.Item;
import eu.domob.shopt2.data.ItemTransfer;
import eu.domob.shopt2.data.ShoppingListItem;
import eu.domob.shopt2.utils.ItemTouchHelperCallback;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class ItemsEditActivity extends BaseActivity implements ItemEditAdapter.OnItemEditListener, ItemTouchHelperCallback.ItemTouchHelperAdapter {

    private RecyclerView recyclerViewItems;
    private TextView tvEmptyState;
    private EditText etItemName;
    private FloatingActionButton fabAddItem;
    
    private ItemEditAdapter itemEditAdapter;
    private InputInsetsHandler inputInsetsHandler;
    private DatabaseHelper databaseHelper;
    private List<Item> items = new ArrayList<>();
    private long shopId;
    private String shopName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_items_edit);

        // As on the main screen, keep the item input from grabbing focus
        // (and showing the soft keyboard) by default on a fresh start.
        if (savedInstanceState == null) {
            findViewById(R.id.rootLayout).requestFocus();
        }

        getIntentExtras();
        initViews();
        inputInsetsHandler = new InputInsetsHandler(findViewById(R.id.rootLayout), etItemName);
        inputInsetsHandler.install();
        setupToolbar();
        setupRecyclerView();
        setupAddItemInput();
        loadData();
    }

    private void getIntentExtras() {
        shopId = getIntent().getLongExtra("shopId", -1);
        shopName = getIntent().getStringExtra("shopName");
        if (shopId == -1 || shopName == null) {
            finish();
            return;
        }
    }

    private void initViews() {
        recyclerViewItems = findViewById(R.id.recyclerViewItems);
        tvEmptyState = findViewById(R.id.tvEmptyState);
        etItemName = findViewById(R.id.etItemName);
        fabAddItem = findViewById(R.id.fabAddItem);
        databaseHelper = DatabaseHelper.getInstance(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        inputInsetsHandler.onResume();
    }

    @Override
    protected void onPause() {
        inputInsetsHandler.onPause();
        super.onPause();
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(getString(R.string.edit_items, shopName));
        }
    }

    private void setupRecyclerView() {
        items = new ArrayList<>();
        itemEditAdapter = new ItemEditAdapter(this, items, this);
        recyclerViewItems.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewItems.setAdapter(itemEditAdapter);

        // Setup drag and drop
        ItemTouchHelper.Callback callback = new ItemTouchHelperCallback(this);
        ItemTouchHelper touchHelper = new ItemTouchHelper(callback);
        touchHelper.attachToRecyclerView(recyclerViewItems);
    }

    private void setupAddItemInput() {
        AddInputBinder.bind(findViewById(R.id.tilItemName), etItemName,
                fabAddItem, this::addItem);

        // The list below acts as the suggestions: filter it by the typed
        // prefix (same semantics as the main screen's autocomplete).
        etItemName.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                itemEditAdapter.setFilter(s.toString());
                updateEmptyState();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void addItem() {
        String itemName = etItemName.getText().toString().trim();
        if (TextUtils.isEmpty(itemName)) {
            Toast.makeText(this, R.string.item_name_empty, Toast.LENGTH_SHORT).show();
            return;
        }

        if (hasDuplicateName(itemName, -1)) {
            Toast.makeText(this, getString(R.string.duplicate_item, itemName), Toast.LENGTH_SHORT).show();
            return;
        }

        Item newItem = new Item(itemName, shopId, databaseHelper.getItemCountForShop(shopId));
        databaseHelper.addItem(newItem);
        // Clear first so the filter resets, then reload; keep the input
        // focused so the next item can be typed straight away.
        etItemName.setText("");
        loadData();
        Toast.makeText(this, R.string.item_added, Toast.LENGTH_SHORT).show();
        etItemName.requestFocus();
    }

    /** Case-insensitive duplicate check within this shop, excluding {@code excludeId}. */
    private boolean hasDuplicateName(String itemName, long excludeId) {
        for (Item existing : items) {
            if (existing.getId() != excludeId && existing.getName().equalsIgnoreCase(itemName)) {
                return true;
            }
        }
        return false;
    }

    private void showEditItemDialog(Item item) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(getString(R.string.edit_item));

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_edit_item, null);
        EditText editText = dialogView.findViewById(R.id.etItemName);
        editText.setText(item.getName());
        editText.setSelection(editText.getText().length());
        builder.setView(dialogView);

        builder.setPositiveButton(R.string.save, null);
        builder.setNegativeButton(R.string.cancel, null);

        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> {
            View.OnClickListener submit = v -> {
                String itemName = editText.getText().toString().trim();
                if (TextUtils.isEmpty(itemName)) {
                    Toast.makeText(this, R.string.item_name_empty, Toast.LENGTH_SHORT).show();
                    return;
                }
                if (hasDuplicateName(itemName, item.getId())) {
                    Toast.makeText(this, getString(R.string.duplicate_item, itemName), Toast.LENGTH_SHORT).show();
                    return;
                }
                item.setName(itemName);
                databaseHelper.updateItem(item);
                loadData();
                dialog.dismiss();
            };
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(submit);
            editText.setOnEditorActionListener((v, actionId, event) -> {
                submit.onClick(v);
                return true;
            });
        });

        dialog.show();
        editText.requestFocus();
    }

    private void addCheckedItemsToShoppingList() {
        Set<Long> checkedItemIds = itemEditAdapter.getCheckedItems();
        if (checkedItemIds.isEmpty()) {
            Toast.makeText(this, R.string.no_items_selected, Toast.LENGTH_SHORT).show();
            return;
        }

        int addedCount = 0;
        for (long itemId : checkedItemIds) {
            if (!databaseHelper.isItemOnShoppingList(itemId)) {
                for (Item item : items) {
                    if (item.getId() == itemId) {
                        ShoppingListItem shoppingItem = ShoppingListItem.fromItem(item);
                        databaseHelper.addToShoppingList(shoppingItem);
                        addedCount++;
                        break;
                    }
                }
            }
        }

        itemEditAdapter.clearCheckedItems();
        loadData();

        Toast.makeText(this, getResources().getQuantityString(R.plurals.items_added_to_shopping_list, addedCount, addedCount), Toast.LENGTH_SHORT).show();
    }

    private void copyOrMoveCheckedItems() {
        Set<Long> checkedItemIds = itemEditAdapter.getCheckedItems();
        if (checkedItemIds.isEmpty()) {
            Toast.makeText(this, R.string.no_items_selected, Toast.LENGTH_SHORT).show();
            return;
        }

        List<ItemTransfer> transfers = new ArrayList<>();
        for (Item item : items) {
            if (!checkedItemIds.contains(item.getId())) {
                continue;
            }
            ShoppingListItem shoppingItem = databaseHelper.getShoppingListItemByItemId(item.getId());
            transfers.add(new ItemTransfer(
                    item.getId(),
                    shoppingItem != null ? shoppingItem.getId() : null,
                    item.getName(),
                    item.getShopId(),
                    shoppingItem != null ? shoppingItem.getQuantity() : ""));
        }

        CopyMoveDialog.show(this, transfers, databaseHelper.getAllShops(), () -> {
            itemEditAdapter.clearCheckedItems();
            loadData();
        });
    }

    private void deleteCheckedItems() {
        Set<Long> checkedItemIds = itemEditAdapter.getCheckedItems();
        if (checkedItemIds.isEmpty()) {
            Toast.makeText(this, R.string.no_items_selected, Toast.LENGTH_SHORT).show();
            return;
        }

        int count = checkedItemIds.size();

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.delete_items);
        builder.setMessage(getResources().getQuantityString(R.plurals.delete_items_confirm, count, count));
        builder.setPositiveButton(R.string.delete, (dialog, which) -> {
            for (long itemId : checkedItemIds) {
                databaseHelper.deleteItem(itemId);
            }
            itemEditAdapter.clearCheckedItems();
            loadData();
            Toast.makeText(this, getResources().getQuantityString(R.plurals.items_deleted, count, count), Toast.LENGTH_SHORT).show();
        });
        builder.setNegativeButton(R.string.cancel, null);
        builder.show();
    }

    private void loadData() {
        items = databaseHelper.getItemsForShop(shopId);
        itemEditAdapter.updateItems(items);
        updateEmptyState();
    }

    private void updateEmptyState() {
        if (itemEditAdapter.getItemCount() == 0) {
            tvEmptyState.setText(itemEditAdapter.getAllItemCount() == 0
                    ? R.string.no_items_yet : R.string.no_items_matching);
            tvEmptyState.setVisibility(View.VISIBLE);
            recyclerViewItems.setVisibility(View.GONE);
        } else {
            tvEmptyState.setVisibility(View.GONE);
            recyclerViewItems.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.items_edit_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int itemId = item.getItemId();
        if (itemId == android.R.id.home) {
            finish();
            return true;
        } else if (itemId == R.id.action_add_to_shopping_list) {
            addCheckedItemsToShoppingList();
            return true;
        } else if (itemId == R.id.action_delete_checked) {
            deleteCheckedItems();
            return true;
        } else if (itemId == R.id.action_copy_move) {
            copyOrMoveCheckedItems();
            return true;
        } else if (itemId == R.id.action_sort_alphabetically) {
            sortItemsAlphabetically();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void sortItemsAlphabetically() {
        if (items == null || items.isEmpty()) {
            return;
        }
        items.sort((i1, i2) -> i1.getName().compareToIgnoreCase(i2.getName()));

        List<Long> newOrder = new ArrayList<>();
        for (Item item : items) {
            newOrder.add(item.getId());
        }
        databaseHelper.reorderItems(shopId, newOrder);
        itemEditAdapter.updateItems(items);
    }

    @Override
    public void onEditItem(Item item) {
        showEditItemDialog(item);
    }

    @Override
    public boolean onLongPressItem(Item item, View anchor) {
        Set<Long> checkedItemIds = itemEditAdapter.getCheckedItems();
        if (checkedItemIds.isEmpty() || checkedItemIds.contains(item.getId())) {
            return false;
        }
        PopupMenu popup = new PopupMenu(this, anchor);
        getMenuInflater().inflate(R.menu.item_move_checked_menu, popup.getMenu());
        popup.setOnMenuItemClickListener(menuItem -> {
            if (menuItem.getItemId() == R.id.action_move_selected_above) {
                moveCheckedItems(item, true);
                return true;
            } else if (menuItem.getItemId() == R.id.action_move_selected_below) {
                moveCheckedItems(item, false);
                return true;
            }
            return false;
        });
        popup.show();
        return true;
    }

    private void moveCheckedItems(Item target, boolean above) {
        int movedCount = itemEditAdapter.moveCheckedItems(target, above);
        if (movedCount == 0) {
            return;
        }
        databaseHelper.reorderItems(shopId, itemEditAdapter.getOrderedItemIds());
        itemEditAdapter.clearCheckedItems();
        Toast.makeText(this, getResources().getQuantityString(R.plurals.items_moved, movedCount, movedCount), Toast.LENGTH_SHORT).show();
    }



    @Override
    public void onItemMoved(int fromPosition, int toPosition) {
        // The adapter already updated the local list, now save to database
        List<Long> newOrder = new ArrayList<>();
        for (Item item : items) {
            newOrder.add(item.getId());
        }
        databaseHelper.reorderItems(shopId, newOrder);
    }

    @Override
    public void onItemMove(int fromPosition, int toPosition) {
        itemEditAdapter.moveItem(fromPosition, toPosition);
    }

    @Override
    public boolean isDragEnabled() {
        // No dragging while items are checked: a long-press on an unchecked
        // row then shows the move-selected menu instead, and a long-press on
        // a checked row is a no-op.
        return itemEditAdapter != null
                && !itemEditAdapter.isFiltered()
                && itemEditAdapter.getCheckedItems().isEmpty();
    }
}
