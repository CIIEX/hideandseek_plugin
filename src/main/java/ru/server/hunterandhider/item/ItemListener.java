package ru.server.hunterandhider.item;

import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.entity.Player;
import ru.server.hunterandhider.HunterAndHider;

/**
 * Handles right-click activation of custom ability items.
 */
public final class ItemListener implements Listener {

    private final HunterAndHider plugin;

    public ItemListener(HunterAndHider plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        // TEMP DEBUG (remove after P18 diagnosis)
        plugin.getLogger().info("[DEBUG-ITEM] interact player=" + event.getPlayer().getName()
                + " hand=" + event.getHand() + " action=" + event.getAction()
                + " item=" + (event.getItem() != null ? event.getItem().getType() : "null")
                + " hasMeta=" + (event.getItem() != null && event.getItem().hasItemMeta())
                + " cancelled=" + event.isCancelled());
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_BLOCK && action != Action.RIGHT_CLICK_AIR) {
            return;
        }
        ItemStack item = event.getItem();
        ItemType type = plugin.getItemFactory().identifyCustomItem(item);
        // TEMP DEBUG (remove after P18 diagnosis)
        plugin.getLogger().info("[DEBUG-ITEM] identified=" + type);
        if (type == null) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!plugin.getGameManager().isGameRunning()) {
            plugin.getMessageManager().send(player, "item.not-in-game");
            return;
        }
        switch (type) {
            case DECOY -> {
                Block block = event.getClickedBlock();
                if (block == null) {
                    plugin.getMessageManager().send(player, "decoy.no-block");
                    return;
                }
                plugin.getAbilityManager().getDecoyService()
                        .placeDecoy(player, block, event.getBlockFace());
            }
            case TRAP -> {
                Block block = event.getClickedBlock();
                if (block == null) {
                    plugin.getMessageManager().send(player, "trap.no-block");
                    return;
                }
                plugin.getAbilityManager().getTrapService()
                        .placeTrap(player, block, event.getBlockFace());
            }
            case BLINDNESS -> plugin.getAbilityManager().getBlindnessService()
                    .activateBlindness(player);
        }
    }
}
