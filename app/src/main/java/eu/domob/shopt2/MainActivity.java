package eu.domob.shopt2;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import eu.domob.shopt2.adapters.ShopCardAdapter;
import eu.domob.shopt2.adapters.ShoppingListAdapter;
import eu.domob.shopt2.adapters.ShopSelectionAdapter;
import eu.domob.shopt2.data.DatabaseHelper;
import eu.domob.shopt2.data.Item;
import eu.domob.shopt2.data.ItemTransfer;
import eu.domob.shopt2.data.Shop;
import eu.domob.shopt2.data.ShoppingListItem;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends BaseActivity implements ShopCardAdapter.OnShopCardListener {

    private RecyclerView recyclerViewShops;
    private TextView tvEmptyState;
    private AutoCompleteTextView etItemName;
    private FloatingActionButton fabAddItem;
    
    private ShopCardAdapter shopCardAdapter;
    private DatabaseHelper databaseHelper;
    private List<Shop> shops;
    private ExportHelper exportHelper;
    private ImportHelper importHelper;
    private ActivityResultLauncher<Intent> saveFileLauncher;
    private ActivityResultLauncher<Intent> openFileLauncher;
    private InputInsetsHandler inputInsetsHandler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // On a fresh start, keep the item input from grabbing focus (and
        // showing the soft keyboard) by default.  When the activity is
        // restored, the previously focused view is kept instead.
        if (savedInstanceState == null) {
            findViewById(R.id.rootLayout).requestFocus();
        }

        initViews();
        inputInsetsHandler = new InputInsetsHandler(findViewById(R.id.rootLayout), etItemName);
        inputInsetsHandler.install();
        setupToolbar();
        setupRecyclerView();
        setupAddItemInput();
        setupExport();
        setupImport();
        loadData();
        handleIncomingIntent();
    }

    @Override
    protected void onResume() {
        super.onResume();
        inputInsetsHandler.onResume();
        loadData();
    }

    @Override
    protected void onPause() {
        inputInsetsHandler.onPause();
        super.onPause();
    }

    private void initViews() {
        recyclerViewShops = findViewById(R.id.recyclerViewShops);
        tvEmptyState = findViewById(R.id.tvEmptyState);
        etItemName = findViewById(R.id.etItemName);
        fabAddItem = findViewById(R.id.fabAddItem);
        databaseHelper = DatabaseHelper.getInstance(this);
        exportHelper = new ExportHelper(this);
        importHelper = new ImportHelper(this);
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
    }

    private void setupRecyclerView() {
        shops = new ArrayList<>();
        shopCardAdapter = new ShopCardAdapter(this, shops, this, new ShoppingListAdapter.OnShoppingListListener() {
            @Override
            public void onItemChecked(ShoppingListItem item, boolean isChecked, int position) {
                // Already handled in adapter
            }

            @Override
            public void onQuantityClicked(ShoppingListItem item) {
                showQuantityDialog(item);
            }
        });
        recyclerViewShops.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewShops.setAdapter(shopCardAdapter);
    }

    private void setupAddItemInput() {
        // Setup autocomplete for item names
        updateAutoComplete();

        AddItemInputBinder.bind(findViewById(R.id.tilItemName), etItemName,
                fabAddItem, this::addItemToShoppingList);

        // Add item when clicking on autocomplete suggestion
        etItemName.setOnItemClickListener((parent, view, position, id) -> {
            addItemToShoppingList();
        });
    }

    private void updateAutoComplete() {
        List<Item> allItems = databaseHelper.getAllItems();
        List<String> itemNames = new ArrayList<>();
        for (Item item : allItems) {
            String itemName = item.getName();
            if (!itemNames.contains(itemName)) {
                itemNames.add(itemName);
            }
        }
        
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, 
            android.R.layout.simple_dropdown_item_1line, itemNames);
        etItemName.setAdapter(adapter);
    }

    private void addItemToShoppingList() {
        String itemName = etItemName.getText().toString().trim();
        if (TextUtils.isEmpty(itemName)) {
            return;
        }

        // Check if shops exist
        if (shops.isEmpty()) {
            Toast.makeText(this, R.string.please_add_shop_first, Toast.LENGTH_SHORT).show();
            return;
        }

        // Find all items with this name across all shops
        List<Item> allItems = databaseHelper.getAllItems();
        List<Item> matchingItems = new ArrayList<>();
        for (Item item : allItems) {
            if (item.getName().equalsIgnoreCase(itemName)) {
                matchingItems.add(item);
            }
        }

        if (!matchingItems.isEmpty()) {
            // Filter out items that are already on the shopping list
            List<Item> availableItems = new ArrayList<>();
            for (Item item : matchingItems) {
                if (!databaseHelper.isItemOnShoppingList(item.getId())) {
                    availableItems.add(item);
                }
            }
            
            if (availableItems.isEmpty()) {
                // All matching items are already on the shopping list
                // Find the shopping list item ID for the first matching item
                long shoppingListItemId = -1;
                for (Item item : matchingItems) {
                    ShoppingListItem slItem = databaseHelper.getShoppingListItemByItemId(item.getId());
                    if (slItem != null) {
                        shoppingListItemId = slItem.getId();
                        break;
                    }
                }
                Toast.makeText(this, getString(R.string.already_on_shopping_list, itemName), Toast.LENGTH_SHORT).show();
                etItemName.setText("");
                if (shoppingListItemId >= 0) {
                    shopCardAdapter.scrollToItem(recyclerViewShops, shoppingListItemId);
                }
                return;
            }
            
            if (availableItems.size() == 1) {
                // Only one shop has this item available, add it directly
                Item existingItem = availableItems.get(0);
                ShoppingListItem shoppingItem = ShoppingListItem.fromItem(existingItem);
                long newId = databaseHelper.addToShoppingList(shoppingItem);
                Toast.makeText(this, getString(R.string.added_to_shopping_list, itemName), Toast.LENGTH_SHORT).show();
                etItemName.setText("");
                loadDataAndScrollTo(newId);
            } else {
                // Multiple shops have this item available, show shop selection dialog
                showShopSelectionDialogForExistingItem(itemName, availableItems);
            }
        } else {
            // New item - show shop selection dialog for all shops with "add to shop" option
            showShopSelectionDialogForNewItem(itemName);
        }
    }

    private void showShopSelectionDialogForNewItem(String itemName) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.select_shop);

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_shop_selection, null);
        RecyclerView recyclerView = dialogView.findViewById(R.id.recyclerViewShops);
        CheckBox checkboxAddToShop = dialogView.findViewById(R.id.checkboxAddToShop);
        
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        checkboxAddToShop.setVisibility(View.VISIBLE);
        
        SharedPreferences prefs = getSharedPreferences("preferences", Context.MODE_PRIVATE);
        boolean lastState = prefs.getBoolean("add_to_shop_checkbox", false);
        checkboxAddToShop.setChecked(lastState);
        
        checkboxAddToShop.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("add_to_shop_checkbox", isChecked).apply();
        });

        builder.setView(dialogView);
        builder.setNegativeButton(R.string.cancel, null);
        
        AlertDialog dialog = builder.create();
        ShopSelectionAdapter adapter = new ShopSelectionAdapter(this, shops, shop -> {
            dialog.dismiss();
            
            boolean addToShop = checkboxAddToShop.isChecked();
            
            long newId;
            if (addToShop) {
                // Add item to the shop first
                Item newItem = new Item();
                newItem.setName(itemName);
                newItem.setShopId(shop.getId());
                newItem.setOrderIndex(databaseHelper.getItemCountForShop(shop.getId()));
                databaseHelper.addItem(newItem);
                
                // Add to shopping list as regular item
                ShoppingListItem shoppingItem = ShoppingListItem.fromItem(newItem);
                newId = databaseHelper.addToShoppingList(shoppingItem);
            } else {
                // Add as ad-hoc item to shopping list only
                ShoppingListItem shoppingItem = new ShoppingListItem(itemName, shop.getId(), true);
                newId = databaseHelper.addToShoppingList(shoppingItem);
            }
            
            Toast.makeText(this, getString(R.string.added_to_shopping_list, itemName), Toast.LENGTH_SHORT).show();
            etItemName.setText("");
            loadDataAndScrollTo(newId);
        });
        recyclerView.setAdapter(adapter);
        
        dialog.show();
    }

    private void showShopSelectionDialogForExistingItem(String itemName, List<Item> matchingItems) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.select_shop);

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_shop_selection, null);
        RecyclerView recyclerView = dialogView.findViewById(R.id.recyclerViewShops);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        // Get only the shops that have this item
        List<Shop> shopsWithItem = new ArrayList<>();
        for (Item item : matchingItems) {
            for (Shop shop : shops) {
                if (shop.getId() == item.getShopId()) {
                    shopsWithItem.add(shop);
                    break;
                }
            }
        }

        builder.setView(dialogView);
        builder.setNegativeButton(R.string.cancel, null);
        
        AlertDialog dialog = builder.create();
        ShopSelectionAdapter adapter = new ShopSelectionAdapter(this, shopsWithItem, shop -> {
            dialog.dismiss();
            // Find the item for this shop and add it to shopping list
            Item selectedItem = null;
            for (Item item : matchingItems) {
                if (item.getShopId() == shop.getId()) {
                    selectedItem = item;
                    break;
                }
            }
            
            if (selectedItem != null) {
                ShoppingListItem shoppingItem = ShoppingListItem.fromItem(selectedItem);
                long newId = databaseHelper.addToShoppingList(shoppingItem);
                Toast.makeText(this, getString(R.string.added_to_shopping_list, itemName), Toast.LENGTH_SHORT).show();
                etItemName.setText("");
                loadDataAndScrollTo(newId);
            }
        });
        recyclerView.setAdapter(adapter);
        
        dialog.show();
    }

    private void showQuantityDialog(ShoppingListItem item) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.edit_quantity);

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_quantity, null);
        EditText etQuantity = dialogView.findViewById(R.id.etQuantity);
        etQuantity.setText(item.getQuantity());

        builder.setView(dialogView);
        builder.setPositiveButton(R.string.save, (dialog, which) -> {
            String quantity = etQuantity.getText().toString().trim();
            item.setQuantity(quantity);
            databaseHelper.updateShoppingListItem(item);
            loadData();
        });
        builder.setNegativeButton(R.string.cancel, null);
        builder.show();
    }

    private void loadData() {
        shops = databaseHelper.getAllShops();

        // Only the main shopping-list screen moves shops with no currently
        // listed items to the bottom; all other places use the configured order.
        SharedPreferences prefs = getSharedPreferences("preferences", Context.MODE_PRIVATE);
        boolean hideEmptyShops = prefs.getBoolean("hide_empty_shops", false);

        List<Shop> displayShops = new ArrayList<>(shops);
        if (hideEmptyShops) {
            displayShops.removeIf(shop ->
                    databaseHelper.getShoppingListForShop(shop.getId(), false).isEmpty());
        } else {
            displayShops.sort((s1, s2) -> Boolean.compare(
                    databaseHelper.getShoppingListForShop(s1.getId(), false).isEmpty(),
                    databaseHelper.getShoppingListForShop(s2.getId(), false).isEmpty()));
        }
        shopCardAdapter.updateShops(displayShops);

        updateAutoComplete();

        if (displayShops.isEmpty()) {
            tvEmptyState.setText(shops.isEmpty() ? R.string.no_shops_message : R.string.no_items_on_list);
            tvEmptyState.setVisibility(View.VISIBLE);
            recyclerViewShops.setVisibility(View.GONE);
        } else {
            tvEmptyState.setVisibility(View.GONE);
            recyclerViewShops.setVisibility(View.VISIBLE);
        }
    }

    private void loadDataAndScrollTo(long shoppingListItemId) {
        loadData();
        recyclerViewShops.post(() -> shopCardAdapter.scrollToItem(recyclerViewShops, shoppingListItemId));
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.action_edit_shops) {
            startActivity(new Intent(this, ShopEditActivity.class));
            return true;
        } else if (id == R.id.action_uncheck_all) {
            uncheckAllItems();
            return true;
        } else if (id == R.id.action_clear_checked) {
            clearCheckedItems();
            return true;
        } else if (id == R.id.action_copy_move) {
            copyOrMoveCheckedItems();
            return true;
        } else if (id == R.id.action_preferences) {
            startActivity(new Intent(this, PreferencesActivity.class));
            return true;
        } else if (id == R.id.action_export) {
            showExportDialog();
            return true;
        } else if (id == R.id.action_import) {
            importData();
            return true;
        } else if (id == R.id.action_share_text) {
            shareAsText();
            return true;
        } else if (id == R.id.action_about) {
            startActivity(new Intent(this, AboutActivity.class));
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    private void setupExport() {
        saveFileLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        Uri uri = result.getData().getData();
                        if (uri != null) {
                            try {
                                exportHelper.writeToUri(uri);
                                Toast.makeText(this, R.string.export_successful, Toast.LENGTH_SHORT).show();
                            } catch (Exception e) {
                                Toast.makeText(this, R.string.export_failed, Toast.LENGTH_SHORT).show();
                                e.printStackTrace();
                            }
                        }
                    }
                });
    }

    private void setupImport() {
        openFileLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        Uri uri = result.getData().getData();
                        if (uri != null) {
                            handleImportUri(uri);
                        }
                    }
                });
    }

    private void showExportDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_export_method, null);

        Button btnSaveToFile = dialogView.findViewById(R.id.btnSaveToFile);
        Button btnShare = dialogView.findViewById(R.id.btnShare);
        Button btnCancel = dialogView.findViewById(R.id.btnCancel);

        builder.setView(dialogView);
        AlertDialog dialog = builder.create();

        btnSaveToFile.setOnClickListener(v -> {
            dialog.dismiss();
            exportToFile();
        });

        btnShare.setOnClickListener(v -> {
            dialog.dismiss();
            shareExport();
        });

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }

    private void exportToFile() {
        try {
            Intent intent = exportHelper.createSaveIntent();
            saveFileLauncher.launch(intent);
        } catch (Exception e) {
            Toast.makeText(this, R.string.export_failed, Toast.LENGTH_SHORT).show();
            e.printStackTrace();
        }
    }

    private void shareExport() {
        try {
            Intent shareIntent = exportHelper.createShareIntent();
            startActivity(shareIntent);
        } catch (Exception e) {
            Toast.makeText(this, R.string.export_failed, Toast.LENGTH_SHORT).show();
            e.printStackTrace();
        }
    }

    private void shareAsText() {
        StringBuilder sb = new StringBuilder();
        boolean first = true;

        for (Shop shop : shops) {
            List<ShoppingListItem> items = databaseHelper.getShoppingListForShop(shop.getId(), false);
            if (items.isEmpty()) {
                continue;
            }

            if (!first) {
                sb.append("\n");
            }
            first = false;

            sb.append(shop.getName()).append(":\n");

            for (ShoppingListItem item : items) {
                sb.append("  - ").append(item.getName());

                String quantity = item.getQuantity();
                if (quantity != null && !quantity.trim().isEmpty()) {
                    sb.append(" (").append(quantity.trim()).append(")");
                }

                sb.append("\n");
            }
        }

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, sb.toString().trim());

        startActivity(Intent.createChooser(shareIntent, getString(R.string.share_shopping_list)));
    }

    private void importData() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        openFileLauncher.launch(intent);
    }

    private void handleImportUri(Uri uri) {
        try {
            importHelper.validateBackup(uri);
            showImportConfirmation(uri);
        } catch (Exception e) {
            Toast.makeText(this, R.string.import_failed, Toast.LENGTH_LONG).show();
            e.printStackTrace();
        }
    }

    private void showImportConfirmation(Uri uri) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.import_confirm_title)
                .setMessage(R.string.import_confirm_message)
                .setPositiveButton(R.string.replace, (dialog, which) -> {
                    try {
                        importHelper.importFromUri(uri);
                        loadData();
                        Toast.makeText(this, R.string.import_successful, Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(this, R.string.import_failed, Toast.LENGTH_LONG).show();
                        e.printStackTrace();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void handleIncomingIntent() {
        Intent intent = getIntent();
        String action = intent.getAction();
        
        if (Intent.ACTION_VIEW.equals(action) || Intent.ACTION_SEND.equals(action)) {
            Uri uri = null;
            if (Intent.ACTION_VIEW.equals(action)) {
                uri = intent.getData();
            } else if (Intent.ACTION_SEND.equals(action)) {
                uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            }
            
            if (uri != null) {
                handleImportUri(uri);
            }
        }
    }

    private void uncheckAllItems() {
        databaseHelper.uncheckAllItems();
        loadData();
        Toast.makeText(this, R.string.all_items_unchecked, Toast.LENGTH_SHORT).show();
    }

    private void copyOrMoveCheckedItems() {
        List<ItemTransfer> transfers = new ArrayList<>();
        for (Shop shop : shops) {
            List<ShoppingListItem> listItems = databaseHelper.getShoppingListForShop(shop.getId(), false);
            for (ShoppingListItem listItem : listItems) {
                if (listItem.isChecked()) {
                    transfers.add(new ItemTransfer(
                            listItem.getItemId(),
                            listItem.getId(),
                            listItem.getName(),
                            listItem.getShopId(),
                            listItem.getQuantity()));
                }
            }
        }

        if (transfers.isEmpty()) {
            Toast.makeText(this, R.string.no_items_selected, Toast.LENGTH_SHORT).show();
            return;
        }

        CopyMoveDialog.show(this, transfers, shops, this::loadData);
    }

    private void clearCheckedItems() {
        databaseHelper.removeCheckedItems();
        loadData();
        Toast.makeText(this, R.string.checked_items_cleared, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onEditItemsClicked(Shop shop) {
        Intent intent = new Intent(this, ItemsEditActivity.class);
        intent.putExtra("shopId", shop.getId());
        intent.putExtra("shopName", shop.getName());
        startActivity(intent);
    }
}
