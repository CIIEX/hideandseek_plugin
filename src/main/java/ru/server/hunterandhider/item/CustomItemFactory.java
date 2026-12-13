package ru.server.hunterandhider.item;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import ru.server.hunterandhider.HunterAndHider;

import java.util.List;

/**
 * Creates ability items and identifies them through PersistentDataContainer.
 */
public final class CustomItemFactory {

    private final HunterAndHider plugin;
    private final NamespacedKey typeKey;

    public CustomItemFactory(HunterAndHider plugin) {
        this.plugin = plugin;
        this.typeKey = new NamespacedKey(plugin, "item_type");
    }

    public ItemStack createDecoyItem() {
        return create(ItemType.DECOY);
    }

    public ItemStack createTrapItem() {
        return create(ItemType.TRAP);
    }

    public ItemStack createBlindnessItem() {
        return create(ItemType.BLINDNESS);
    }

    public ItemStack create(ItemType type) {
        ItemStack item = new ItemStack(type.getMaterial());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(plugin.getMessageManager().component(type.getNameKey()));
            String lore = plugin.getMessageManager().plain(type.getLoreKey());
            if (!lore.isBlank()) {
                meta.lore(List.of(plugin.getMessageManager().fromLegacy(lore)));
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, type.name());
            item.setItemMeta(meta);
        }
        return item;
    }

    /**
     * @return the item type or null when the item is not a plugin item.
     */
    public ItemType identifyCustomItem(ItemStack item) {
        if (item == null || item.getType() == Material.AIR || !item.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return null;
        }
        String value = meta.getPersistentDataContainer().get(typeKey, PersistentDataType.STRING);
        if (value == null) {
            return null;
        }
        try {
            return ItemType.valueOf(value);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    public boolean isCustomItem(ItemStack item, ItemType type) {
        return identifyCustomItem(item) == type;
    }

    public NamespacedKey getTypeKey() {
        return typeKey;
    }
}
