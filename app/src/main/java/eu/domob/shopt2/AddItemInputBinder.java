package eu.domob.shopt2;

import android.content.Context;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import com.google.android.material.textfield.TextInputLayout;

/**
 * Wires a shared "add item" input bar: the add button and the keyboard's
 * editor action both invoke {@code onAdd}, and the clear ("x") end icon
 * inside the text box clears the field and dismisses the soft keyboard.
 * The add logic itself (and any suggestions/filtering on the text) is left
 * to the caller.
 */
public final class AddItemInputBinder {

    private AddItemInputBinder() {
    }

    public static void bind(TextInputLayout inputLayout, EditText editText,
                            View addButton, Runnable onAdd) {
        addButton.setOnClickListener(v -> onAdd.run());
        editText.setOnEditorActionListener((v, actionId, event) -> {
            onAdd.run();
            return true;
        });
        inputLayout.setEndIconOnClickListener(v -> {
            editText.setText("");
            InputMethodManager inputMethodManager =
                    (InputMethodManager) editText.getContext()
                            .getSystemService(Context.INPUT_METHOD_SERVICE);
            if (inputMethodManager != null) {
                inputMethodManager.hideSoftInputFromWindow(
                        editText.getWindowToken(), 0);
            }
            editText.clearFocus();
        });
    }
}
