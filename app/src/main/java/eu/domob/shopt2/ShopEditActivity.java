package eu.domob.shopt2;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import eu.domob.shopt2.adapters.ShopEditAdapter;
import eu.domob.shopt2.data.DatabaseHelper;
import eu.domob.shopt2.data.Shop;
import eu.domob.shopt2.utils.ItemTouchHelperCallback;
import java.util.ArrayList;
import java.util.List;

public class ShopEditActivity extends BaseActivity implements ShopEditAdapter.OnShopEditListener, ItemTouchHelperCallback.ItemTouchHelperAdapter {

    private RecyclerView recyclerViewShops;
    private TextView tvEmptyState;
    private EditText etShopName;
    private FloatingActionButton fabAddShop;

    private ShopEditAdapter shopEditAdapter;
    private InputInsetsHandler inputInsetsHandler;
    private DatabaseHelper databaseHelper;
    private List<Shop> shops = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_shop_edit);

        // As on the main screen, keep the shop input from grabbing focus
        // (and showing the soft keyboard) by default on a fresh start.
        if (savedInstanceState == null) {
            findViewById(R.id.rootLayout).requestFocus();
        }

        initViews();
        inputInsetsHandler = new InputInsetsHandler(findViewById(R.id.rootLayout), etShopName);
        inputInsetsHandler.install();
        setupToolbar();
        setupRecyclerView();
        setupAddShopInput();
        loadData();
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
        etShopName = findViewById(R.id.etShopName);
        fabAddShop = findViewById(R.id.fabAddShop);
        databaseHelper = DatabaseHelper.getInstance(this);
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    private void setupRecyclerView() {
        shops = new ArrayList<>();
        shopEditAdapter = new ShopEditAdapter(this, shops, this);
        recyclerViewShops.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewShops.setAdapter(shopEditAdapter);

        // Setup drag and drop
        ItemTouchHelper.Callback callback = new ItemTouchHelperCallback(this);
        ItemTouchHelper touchHelper = new ItemTouchHelper(callback);
        touchHelper.attachToRecyclerView(recyclerViewShops);
    }

    private void setupAddShopInput() {
        AddInputBinder.bind(findViewById(R.id.tilShopName), etShopName,
                fabAddShop, this::addShop);

        // The list below acts as the suggestions: filter it by the typed
        // prefix (same semantics as the main screen's autocomplete).
        etShopName.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                shopEditAdapter.setFilter(s.toString());
                updateEmptyState();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void addShop() {
        String shopName = etShopName.getText().toString().trim();
        if (TextUtils.isEmpty(shopName)) {
            Toast.makeText(this, R.string.shop_name_empty, Toast.LENGTH_SHORT).show();
            return;
        }

        if (hasDuplicateName(shopName, -1)) {
            Toast.makeText(this, getString(R.string.duplicate_shop, shopName), Toast.LENGTH_SHORT).show();
            return;
        }

        Shop newShop = new Shop(shopName, shops.size());
        databaseHelper.addShop(newShop);
        // Clear first so the filter resets, then reload; keep the input
        // focused so the next shop can be typed straight away.
        etShopName.setText("");
        loadData();
        Toast.makeText(this, R.string.shop_added, Toast.LENGTH_SHORT).show();
        etShopName.requestFocus();
    }

    /** Case-insensitive duplicate check, excluding {@code excludeId}. */
    private boolean hasDuplicateName(String shopName, long excludeId) {
        for (Shop existing : shops) {
            if (existing.getId() != excludeId && existing.getName().equalsIgnoreCase(shopName)) {
                return true;
            }
        }
        return false;
    }

    private void showEditShopDialog(Shop shop) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(getString(R.string.edit_shop));

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_edit_shop, null);
        com.google.android.material.textfield.TextInputEditText etName = dialogView.findViewById(R.id.etShopName);
        etName.setText(shop.getName());
        etName.setSelection(etName.getText().length());
        builder.setView(dialogView);

        builder.setPositiveButton(R.string.save, null);
        builder.setNegativeButton(R.string.cancel, null);

        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> {
            View.OnClickListener submit = v -> {
                String shopName = etName.getText().toString().trim();
                if (TextUtils.isEmpty(shopName)) {
                    Toast.makeText(this, R.string.shop_name_empty, Toast.LENGTH_SHORT).show();
                    return;
                }
                if (hasDuplicateName(shopName, shop.getId())) {
                    Toast.makeText(this, getString(R.string.duplicate_shop, shopName), Toast.LENGTH_SHORT).show();
                    return;
                }
                shop.setName(shopName);
                databaseHelper.updateShop(shop);
                loadData();
                Toast.makeText(this, R.string.shop_updated, Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            };
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(submit);
            etName.setOnEditorActionListener((v, actionId, event) -> {
                submit.onClick(v);
                return true;
            });
        });

        dialog.show();
        etName.requestFocus();
    }

    private void showDeleteShopDialog(Shop shop) {
        int itemCount = databaseHelper.getItemCountForShop(shop.getId());
        String message = getString(R.string.delete_shop_message, shop.getName(), itemCount);

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.delete_shop);
        builder.setMessage(message);
        builder.setPositiveButton(R.string.delete, (dialog, which) -> {
            databaseHelper.deleteShop(shop.getId());
            loadData();
            Toast.makeText(this, R.string.shop_deleted, Toast.LENGTH_SHORT).show();
        });
        builder.setNegativeButton(R.string.cancel, null);
        builder.show();
    }

    private void loadData() {
        shops = databaseHelper.getAllShops();
        shopEditAdapter.updateShops(shops);
        updateEmptyState();
    }

    private void updateEmptyState() {
        if (shopEditAdapter.getItemCount() == 0) {
            tvEmptyState.setText(shopEditAdapter.getAllShopCount() == 0
                    ? R.string.no_shops_yet : R.string.no_shops_matching);
            tvEmptyState.setVisibility(View.VISIBLE);
            recyclerViewShops.setVisibility(View.GONE);
        } else {
            tvEmptyState.setVisibility(View.GONE);
            recyclerViewShops.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.shop_edit_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int itemId = item.getItemId();
        if (itemId == android.R.id.home) {
            finish();
            return true;
        } else if (itemId == R.id.action_sort_alphabetically) {
            sortShopsAlphabetically();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void sortShopsAlphabetically() {
        if (shops == null || shops.isEmpty()) {
            return;
        }
        shops.sort((s1, s2) -> s1.getName().compareToIgnoreCase(s2.getName()));

        List<Long> newOrder = new ArrayList<>();
        for (Shop shop : shops) {
            newOrder.add(shop.getId());
        }
        databaseHelper.reorderShops(newOrder);
        shopEditAdapter.updateShops(shops);
        updateEmptyState();
    }

    @Override
    public void onEditItems(Shop shop) {
        Intent intent = new Intent(this, ItemsEditActivity.class);
        intent.putExtra("shopId", shop.getId());
        intent.putExtra("shopName", shop.getName());
        startActivity(intent);
    }

    @Override
    public void onEditShop(Shop shop) {
        showEditShopDialog(shop);
    }

    @Override
    public void onDeleteShop(Shop shop) {
        showDeleteShopDialog(shop);
    }

    @Override
    public void onShopMoved(int fromPosition, int toPosition) {
        // The adapter already updated the local list, now save to database
        List<Long> newOrder = new ArrayList<>();
        for (Shop shop : shops) {
            newOrder.add(shop.getId());
        }
        databaseHelper.reorderShops(newOrder);
    }

    @Override
    public void onItemMove(int fromPosition, int toPosition) {
        shopEditAdapter.moveItem(fromPosition, toPosition);
    }

    @Override
    public boolean isDragEnabled() {
        return !shopEditAdapter.isFiltered();
    }
}
