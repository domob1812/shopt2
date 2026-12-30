# Shopt - Android Shopping List App

A basic shopping list app, focusing on simplicity and performance.

[<img src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png"
     alt="Get it on F-Droid"
     height="80">](https://f-droid.org/packages/eu.domob.shopt2/)

## Features

- **Shop Management**: Create, edit, delete, and reorder shops
- **Item Management**: Add items to shops, edit, delete, and reorder within shops
- **Smart Shopping List**: Add items from configured items or create ad-hoc items
- **Quantity Support**: Add quantities to shopping list items (e.g., "2 kg", "3 bottles")
- **Check Off Items**: Mark items as completed while shopping
- **Autocomplete**: Smart suggestions when adding items based on existing items
- **Drag & Drop**: Reorder shops and items by dragging
- **SQLite Storage**: All data stored locally in SQLite database

## Reordering items

On the *edit items* screen for a shop, a single item can be reordered by
long-pressing it and dragging it to the new position.

To move several items at once:

1. Check one or more items.
2. Long-press another (unchecked) item. A context menu offers **Move selection above** and **Move selection below**.

The checked items are then placed immediately above or below the long-pressed item, keeping their existing relative order, and the selection is cleared. This also works while the list is filtered: checked items hidden by the filter move along with the rest. While items are checked, dragging is disabled (long-pressing a checked item does nothing), so that the long-press gesture is reserved for choosing the move target.
