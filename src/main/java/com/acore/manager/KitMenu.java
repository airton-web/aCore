package com.acore.manager;

import com.acore.ACore;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class KitMenu implements Listener {

    private static final int[] KIT_SLOTS = {10, 11, 12, 13, 14, 15, 16};

    private final ACore plugin;
    private final KitManager kitManager;

    public KitMenu(ACore plugin, KitManager kitManager) {
        this.plugin = plugin;
        this.kitManager = kitManager;
    }

    public void open(Player player) {
        ConfigManager cfg = plugin.getConfigManager();
        KitMenuHolder holder = new KitMenuHolder();
        Inventory inv = Bukkit.createInventory(holder, 27, cfg.getComponent("messages.kit-menu-title"));
        holder.inventory = inv;

        fill(inv);

        List<KitManager.KitData> list = new ArrayList<>(kitManager.getKits());
        int count = Math.min(list.size(), KIT_SLOTS.length);
        int startOffset = (KIT_SLOTS.length - count) / 2;

        for (int i = 0; i < count; i++) {
            KitManager.KitData kit = list.get(i);
            int slot = KIT_SLOTS[startOffset + i];
            inv.setItem(slot, buildIcon(player, kit));
            holder.slotToKit.put(slot, kit.key());
        }

        player.openInventory(inv);
    }

    private ItemStack buildIcon(Player player, KitManager.KitData kit) {
        ConfigManager cfg = plugin.getConfigManager();
        ItemStack item = new ItemStack(kit.icon());
        ItemMeta meta = item.getItemMeta();
        meta.displayName(cfg.toComponent(kit.name()));

        List<Component> lore = new ArrayList<>();
        lore.add(Component.empty());
        lore.add(cfg.getComponent("messages.kit-menu-items", "count", String.valueOf(kit.items().size())));
        lore.add(cfg.getComponent("messages.kit-menu-cooldown", "cooldown", KitManager.formatDuration(kit.cooldownSeconds())));
        lore.add(Component.empty());

        if (!kitManager.hasPermission(player, kit)) {
            lore.add(cfg.getComponent("messages.kit-menu-locked"));
        } else {
            long remaining = kitManager.getRemainingSeconds(player, kit);
            if (remaining > 0) {
                lore.add(cfg.getComponent("messages.kit-menu-wait", "time", KitManager.formatDuration(remaining)));
            } else {
                lore.add(cfg.getComponent("messages.kit-menu-available"));
            }
        }

        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof KitMenuHolder holder)) return;
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() != event.getInventory()) return;

        String kitKey = holder.slotToKit.get(event.getSlot());
        if (kitKey == null) return;

        player.closeInventory();
        kitManager.claim(player, kitKey);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof KitMenuHolder) {
            event.setCancelled(true);
        }
    }

    private void fill(Inventory inv) {
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        meta.displayName(Component.text(" "));
        pane.setItemMeta(meta);
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, pane);
        }
    }

    private static final class KitMenuHolder implements InventoryHolder {
        private final Map<Integer, String> slotToKit = new HashMap<>();
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
