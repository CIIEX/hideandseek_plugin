package ru.server.hunterandhider.listener;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.ItemStack;
import ru.server.hunterandhider.HunterAndHider;
import ru.server.hunterandhider.item.ItemType;

import java.util.Collection;

/**
 * Prevents players from losing ability items during a round.
 */
public final class InventoryListener implements Listener {

    private final HunterAndHider plugin;

    public InventoryListener(HunterAndHider plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!plugin.getGameManager().isGameRunning()) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        ItemStack current = event.getCurrentItem();
        if (!isCustom(current)) {
            return;
        }
        boolean ownInventory = event.getClickedInventory() != null
                && event.getClickedInventory().equals(event.getWhoClicked().getInventory());
        if (!ownInventory) {
            event.setCancelled(true);
            return;
        }
        if (event.isShiftClick()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (!plugin.getGameManager().isGameRunning()) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        Collection<ItemStack> items = event.getNewItems().values();
        for (ItemStack item : items) {
            if (isCustom(item)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (!plugin.getGameManager().isGameRunning()) {
            return;
        }
        if (isCustom(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
            plugin.getMessageManager().send(event.getPlayer(), "item.drop-denied");
        }
    }

    private boolean isCustom(ItemStack item) {
        if (item == null) {
            return false;
        }
        return plugin.getItemFactory().identifyCustomItem(item) != null;
    }
}
