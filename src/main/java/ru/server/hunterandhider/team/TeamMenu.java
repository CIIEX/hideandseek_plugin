package ru.server.hunterandhider.team;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.server.hunterandhider.HunterAndHider;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Team selection GUI built with the Bukkit Inventory API.
 * A menu is created per player when opened so the lore can show that
 * player's current team.
 */
public final class TeamMenu implements InventoryHolder, Listener {

    private static final int MENU_SIZE = 27;
    private static final int HUNTERS_SLOT = 11;
    private static final int HIDERS_SLOT = 15;

    private final HunterAndHider plugin;
    private final TeamManager teamManager;
    private final Map<UUID, Inventory> openMenus = new HashMap<>();
    private final Inventory fallbackInventory;

    public TeamMenu(HunterAndHider plugin, TeamManager teamManager) {
        this.plugin = plugin;
        this.teamManager = teamManager;
        this.fallbackInventory = Bukkit.createInventory(this, MENU_SIZE,
                plugin.getMessageManager().component("team.menu-title"));
        fill(fallbackInventory);
    }

    private void fill(Inventory inventory) {
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta fillerMeta = filler.getItemMeta();
        if (fillerMeta != null) {
            fillerMeta.displayName(Component.empty());
            filler.setItemMeta(fillerMeta);
        }
        for (int slot = 0; slot < MENU_SIZE; slot++) {
            inventory.setItem(slot, filler);
        }
    }

    private Inventory createMenu(Player viewer) {
        Inventory inventory = Bukkit.createInventory(this, MENU_SIZE,
                plugin.getMessageManager().component("team.menu-title"));
        fill(inventory);
        TeamType current = teamManager.getPlayerTeam(viewer.getUniqueId());
        inventory.setItem(HUNTERS_SLOT, createTeamItem(TeamType.HUNTERS, current));
        inventory.setItem(HIDERS_SLOT, createTeamItem(TeamType.HIDERS, current));
        return inventory;
    }

    private ItemStack createTeamItem(TeamType team, TeamType viewerTeam) {
        ItemStack item = new ItemStack(team == TeamType.HUNTERS ? Material.RED_BANNER : Material.LIME_BANNER);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String name = plugin.getMessageManager().plain(team.getNameKey());
            meta.displayName(plugin.getMessageManager().fromLegacy(name));
            int current = teamManager.getTeamSize(team);
            int max = team == TeamType.HUNTERS
                    ? plugin.getConfigManager().getMaxHunters()
                    : plugin.getConfigManager().getMaxHiders();
            List<Component> lore = new ArrayList<>();
            lore.add(plugin.getMessageManager().component("team.menu-members",
                    "%current%", String.valueOf(current), "%max%", String.valueOf(max)));
            if (team == viewerTeam) {
                lore.add(plugin.getMessageManager().component("team.menu-current"));
            }
            lore.add(plugin.getMessageManager().component("team.menu-click"));
            meta.lore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    public void openMenu(Player player) {
        if (!plugin.getConfigManager().allowPlayerSelection()
                && !player.hasPermission("hunterandhider.admin")) {
            plugin.getMessageManager().send(player, "team.menu-selection-disabled");
            return;
        }
        if (plugin.getGameManager() != null && plugin.getGameManager().isGameRunning()
                && !plugin.getConfigManager().allowTeamSwitchDuringRound()) {
            plugin.getMessageManager().send(player, "team.switch-denied");
            return;
        }
        Inventory menu = createMenu(player);
        openMenus.put(player.getUniqueId(), menu);
        player.openInventory(menu);
    }

    public void updateTeamCounters() {
        for (Map.Entry<UUID, Inventory> entry : new ArrayList<>(openMenus.entrySet())) {
            Player viewer = Bukkit.getPlayer(entry.getKey());
            Inventory inventory = entry.getValue();
            if (viewer == null || !viewer.isOnline()) {
                openMenus.remove(entry.getKey());
                continue;
            }
            TeamType current = teamManager.getPlayerTeam(viewer.getUniqueId());
            inventory.setItem(HUNTERS_SLOT, createTeamItem(TeamType.HUNTERS, current));
            inventory.setItem(HIDERS_SLOT, createTeamItem(TeamType.HIDERS, current));
        }
    }

    public boolean selectTeam(Player player, TeamType team) {
        if (!plugin.getConfigManager().allowPlayerSelection()
                && !player.hasPermission("hunterandhider.admin")) {
            plugin.getMessageManager().send(player, "team.menu-selection-disabled");
            return false;
        }
        if (plugin.getGameManager() != null && plugin.getGameManager().isGameRunning()
                && !plugin.getConfigManager().allowTeamSwitchDuringRound()) {
            plugin.getMessageManager().send(player, "team.switch-denied");
            return false;
        }
        TeamType current = teamManager.getPlayerTeam(player.getUniqueId());
        if (current == team) {
            plugin.getMessageManager().send(player, "team.already-in",
                    "%team%", plugin.getMessageManager().plain(team.getNameKey()));
            return false;
        }
        if (!teamManager.canPlayerJoinTeam(player.getUniqueId(), team)) {
            plugin.getMessageManager().send(player, "team.full",
                    "%team%", plugin.getMessageManager().plain(team.getNameKey()));
            return false;
        }
        teamManager.assignPlayer(player.getUniqueId(), team);
        plugin.getMessageManager().send(player, "team.assigned",
                "%team%", plugin.getMessageManager().plain(team.getNameKey()));
        updateTeamCounters();
        player.closeInventory();
        return true;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getInventory().getHolder() != this) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        int slot = event.getRawSlot();
        TeamType team = slot == HUNTERS_SLOT ? TeamType.HUNTERS
                : slot == HIDERS_SLOT ? TeamType.HIDERS : null;
        if (team != null) {
            selectTeam(player, team);
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() == this) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() == this
                && event.getPlayer() instanceof Player player) {
            openMenus.remove(player.getUniqueId());
        }
    }

    @Override
    public Inventory getInventory() {
        return fallbackInventory;
    }
}