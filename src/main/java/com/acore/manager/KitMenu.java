package com.acore.manager;

import com.acore.ACore;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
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
    private static final int EDITOR_SIZE = 54;
    private static final int EDITOR_CONTENT_LIMIT = 45;
    private static final int SLOT_CANCEL = 45;
    private static final int SLOT_CLEAR = 48;
    private static final int SLOT_ICON = 49;
    private static final int SLOT_SAVE = 53;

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

        fill(inv, Material.GRAY_STAINED_GLASS_PANE);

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

    public void openEditor(Player player, String kitKey) {
        ConfigManager cfg = plugin.getConfigManager();
        KitManager.KitData kit = kitManager.getKit(kitKey);
        if (kit == null) {
            cfg.msg(player, "messages.kit-not-found", "kit", kitKey);
            return;
        }

        KitEditorHolder holder = new KitEditorHolder(kit.key(), kit.icon());
        Inventory inv = Bukkit.createInventory(
                holder,
                EDITOR_SIZE,
                cfg.getComponent("messages.kit-editor-title", "kit", kit.key())
        );
        holder.inventory = inv;

        // Preenche os itens atuais do kit nos slots 0..44
        List<ItemStack> items = kit.items();
        for (int i = 0; i < Math.min(items.size(), EDITOR_CONTENT_LIMIT); i++) {
            inv.setItem(i, items.get(i).clone());
        }

        // Barra inferior de controles (slots 45..53)
        ItemStack barPane = buildButton(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
        for (int slot = EDITOR_CONTENT_LIMIT; slot < EDITOR_SIZE; slot++) {
            inv.setItem(slot, barPane);
        }

        inv.setItem(SLOT_CANCEL, buildButton(
                Material.RED_WOOL,
                "&c&lCancelar",
                List.of("&7Descarta as alterações e volta ao menu.")
        ));

        inv.setItem(SLOT_CLEAR, buildButton(
                Material.ORANGE_DYE,
                "&e&lLimpar Itens",
                List.of("&7Remove todos os itens da grade.", "&8(Só aplica ao clicar em Salvar)")
        ));

        inv.setItem(SLOT_ICON, buildEditorIconButton(kit, holder.selectedIcon));

        inv.setItem(SLOT_SAVE, buildButton(
                Material.LIME_WOOL,
                "&a&lSalvar Kit",
                List.of("&7Salva todos os itens colocados acima", "&7direto na configuração do kit.")
        ));

        player.openInventory(inv);
    }

    private ItemStack buildEditorIconButton(KitManager.KitData kit, Material currentIcon) {
        return buildButton(
                currentIcon,
                kit.name(),
                List.of(
                        "&7ID: &f" + kit.key(),
                        "&7Cooldown: &f" + KitManager.formatDuration(kit.cooldownSeconds()),
                        "&7Permissão: &f" + (kit.permission().isEmpty() ? "Nenhuma" : kit.permission()),
                        "",
                        "&eClique com um item no cursor",
                        "&epara trocar o ícone do kit!"
                )
        );
    }

    private ItemStack buildButton(Material mat, String title, List<String> loreLines) {
        ConfigManager cfg = plugin.getConfigManager();
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(title.equals(" ") ? Component.text(" ") : cfg.toComponent(title));
        if (!loreLines.isEmpty()) {
            List<Component> lore = new ArrayList<>();
            for (String line : loreLines) {
                lore.add(line.isEmpty() ? Component.empty() : cfg.toComponent(line));
            }
            meta.lore(lore);
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        item.setItemMeta(meta);
        return item;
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

        if (player.hasPermission("acore.admin")) {
            lore.add(cfg.getComponent("messages.kit-menu-admin-edit"));
        }

        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getInventory();
        if (top.getHolder() instanceof KitMenuHolder holder) {
            handleKitMenuClick(event, holder);
            return;
        }
        if (top.getHolder() instanceof KitEditorHolder holder) {
            handleEditorClick(event, holder);
        }
    }

    private void handleKitMenuClick(InventoryClickEvent event, KitMenuHolder holder) {
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() != event.getInventory()) return;

        String kitKey = holder.slotToKit.get(event.getSlot());
        if (kitKey == null) return;

        if ((event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT)
                && player.hasPermission("acore.admin")) {
            openEditor(player, kitKey);
            return;
        }

        player.closeInventory();
        kitManager.claim(player, kitKey);
    }

    private void handleEditorClick(InventoryClickEvent event, KitEditorHolder holder) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        int rawSlot = event.getRawSlot();
        // Slots 0..44 da grade superior e todo o inventário do jogador ficam livres para colocar/retirar itens
        if (rawSlot < EDITOR_CONTENT_LIMIT || rawSlot >= EDITOR_SIZE) {
            return;
        }

        // Barra inferior (slots 45..53) é bloqueada
        event.setCancelled(true);

        if (rawSlot == SLOT_CANCEL) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 0.9f);
            open(player);
            return;
        }

        if (rawSlot == SLOT_CLEAR) {
            for (int i = 0; i < EDITOR_CONTENT_LIMIT; i++) {
                event.getInventory().setItem(i, null);
            }
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.7f, 1.0f);
            return;
        }

        if (rawSlot == SLOT_ICON) {
            ItemStack cursor = event.getCursor();
            if (cursor != null && !cursor.getType().isAir() && cursor.getType().isItem()) {
                holder.selectedIcon = cursor.getType();
                KitManager.KitData kit = kitManager.getKit(holder.kitKey);
                if (kit != null) {
                    event.getInventory().setItem(SLOT_ICON, buildEditorIconButton(kit, holder.selectedIcon));
                }
                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f);
            }
            return;
        }

        if (rawSlot == SLOT_SAVE) {
            List<ItemStack> items = new ArrayList<>();
            for (int i = 0; i < EDITOR_CONTENT_LIMIT; i++) {
                ItemStack stack = event.getInventory().getItem(i);
                if (stack != null && !stack.getType().isAir()) {
                    items.add(stack.clone());
                }
            }

            if (kitManager.saveKit(holder.kitKey, items, holder.selectedIcon)) {
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.3f);
                plugin.getConfigManager().msg(
                        player,
                        "messages.kit-saved",
                        "kit", holder.kitKey,
                        "count", String.valueOf(items.size())
                );
            }
            player.closeInventory();
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof KitMenuHolder) {
            event.setCancelled(true);
            return;
        }
        if (event.getInventory().getHolder() instanceof KitEditorHolder) {
            for (int rawSlot : event.getRawSlots()) {
                if (rawSlot >= EDITOR_CONTENT_LIMIT && rawSlot < EDITOR_SIZE) {
                    event.setCancelled(true);
                    return;
                }
            }
        }
    }

    private void fill(Inventory inv, Material paneMaterial) {
        ItemStack pane = buildButton(paneMaterial, " ", List.of());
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

    private static final class KitEditorHolder implements InventoryHolder {
        private final String kitKey;
        private Material selectedIcon;
        private Inventory inventory;

        private KitEditorHolder(String kitKey, Material selectedIcon) {
            this.kitKey = kitKey;
            this.selectedIcon = selectedIcon;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
