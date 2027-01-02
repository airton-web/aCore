package com.acore.manager;

import com.acore.ACore;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public class GlobalBoosterManager implements Listener, CommandExecutor, TabCompleter {

    public record BoosterItemData(double multiplier, int minutes) {}

    private final ACore plugin;
    private final NamespacedKey multKey;
    private final NamespacedKey minutesKey;

    private double multiplier = 1.0;
    private long totalDurationMs;
    private long endsAtMs;
    private BossBar bossBar;
    private BukkitTask tickTask;

    public GlobalBoosterManager(ACore plugin) {
        this.plugin = plugin;
        this.multKey = new NamespacedKey(plugin, "global_booster_mult");
        this.minutesKey = new NamespacedKey(plugin, "global_booster_minutes");
    }

    public void start(double multiplier, int minutes, String activatedBy) {
        stop(false);
        this.multiplier = Math.max(1.1, multiplier);
        this.totalDurationMs = minutes * 60_000L;
        this.endsAtMs = System.currentTimeMillis() + totalDurationMs;

        ConfigManager cfg = plugin.getConfigManager();
        String multStr = formatMultiplier(this.multiplier);
        String msg = activatedBy != null
                ? "<gradient:#FF4E00:#FFD700><bold>BOOSTER GLOBAL</bold></gradient> &8» &f" + activatedBy + " &7ativou &e" + multStr + "x &7em todo o servidor por &f" + minutes + " min&7!"
                : "<gradient:#FF4E00:#FFD700><bold>BOOSTER GLOBAL</bold></gradient> &8» &e" + multStr + "x &7ativado em todo o servidor por &f" + minutes + " min&7!";

        Bukkit.broadcast(Component.empty());
        Bukkit.broadcast(cfg.toComponent(msg));
        Bukkit.broadcast(Component.empty());

        bossBar = BossBar.bossBar(buildBossBarTitle(), 1.0f, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS);
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showBossBar(bossBar);
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.1f);
        }

        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, this::updateBossBar, 20L, 20L);
    }

    public boolean stop(boolean announce) {
        boolean wasActive = isActive();
        double prevMult = this.multiplier;
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        if (bossBar != null) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.hideBossBar(bossBar);
            }
            bossBar = null;
        }
        multiplier = 1.0;
        totalDurationMs = 0L;
        endsAtMs = 0L;

        if (wasActive && announce) {
            ConfigManager cfg = plugin.getConfigManager();
            Component msg = cfg.toComponent("<gradient:#FF416C:#FF4B2B><bold>BOOSTER GLOBAL ENCERRADO!</bold></gradient> &7O bônus global de &f" + formatMultiplier(prevMult) + "x &7acabou.");
            Bukkit.broadcast(Component.empty());
            Bukkit.broadcast(msg);
            Bukkit.broadcast(Component.empty());
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.sendActionBar(msg);
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, 0.7f);
            }
        }
        return wasActive;
    }

    public boolean isActive() {
        return endsAtMs > System.currentTimeMillis() && multiplier > 1.0;
    }

    public double getMultiplier() {
        return isActive() ? multiplier : 1.0;
    }

    public String getStatusText() {
        if (!isActive()) return "Inativo";
        long remainingSec = Math.max(0L, (endsAtMs - System.currentTimeMillis()) / 1000L);
        return formatMultiplier(multiplier) + "x (" + String.format("%02d:%02d", remainingSec / 60, remainingSec % 60) + ")";
    }

    private void updateBossBar() {
        long remainingMs = endsAtMs - System.currentTimeMillis();
        if (remainingMs <= 0L) {
            stop(true);
            return;
        }
        if (bossBar != null) {
            float progress = totalDurationMs > 0
                    ? Math.max(0.0f, Math.min(1.0f, (float) remainingMs / (float) totalDurationMs))
                    : 0.0f;
            bossBar.progress(progress);
            bossBar.name(buildBossBarTitle());
        }
    }

    private Component buildBossBarTitle() {
        long remainingSec = Math.max(0L, (endsAtMs - System.currentTimeMillis()) / 1000L);
        String time = String.format("%02d:%02d", remainingSec / 60, remainingSec % 60);
        return plugin.getConfigManager().toComponent(
                "<gradient:#FF4E00:#FFD700><bold>BOOSTER GLOBAL</bold></gradient> &8| &e" + formatMultiplier(multiplier) + "x TUDO &8| &f" + time
        );
    }

    public ItemStack createBoosterItem(double mult, int minutes, int amount) {
        ConfigManager cfg = plugin.getConfigManager();
        ItemStack item = new ItemStack(Material.NETHER_STAR, Math.max(1, amount));
        ItemMeta meta = item.getItemMeta();
        String multStr = formatMultiplier(mult);
        meta.displayName(cfg.toComponent("<gradient:#FF4E00:#FFD700><bold>Booster Global " + multStr + "x</bold></gradient> &7(" + minutes + "m)"));
        meta.lore(List.of(
                Component.empty(),
                cfg.toComponent("<gradient:#FF4E00:#FFD700>◆ Multiplicador:</gradient> &f" + multStr + "x em TODO o servidor"),
                cfg.toComponent("&7◆ Duração: &f" + minutes + " minutos"),
                Component.empty(),
                cfg.toComponent("&a▸ Clique direito para ativar globalmente!")
        ));
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(multKey, PersistentDataType.DOUBLE, mult);
        pdc.set(minutesKey, PersistentDataType.INTEGER, minutes);
        item.setItemMeta(meta);
        return item;
    }

    public BoosterItemData readBoosterItem(ItemStack item) {
        if (item == null || item.getType() != Material.NETHER_STAR || !item.hasItemMeta()) return null;
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        Double mult = pdc.get(multKey, PersistentDataType.DOUBLE);
        Integer minutes = pdc.get(minutesKey, PersistentDataType.INTEGER);
        if (mult == null || minutes == null || mult <= 1.0 || minutes <= 0) return null;
        return new BoosterItemData(mult, minutes);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (bossBar != null && isActive()) {
            event.getPlayer().showBossBar(bossBar);
        }
    }

    @EventHandler
    public void onUseItem(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();
        BoosterItemData data = readBoosterItem(hand);
        if (data == null) return;

        event.setCancelled(true);
        ConfigManager cfg = plugin.getConfigManager();
        if (isActive()) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
            player.sendMessage(cfg.toComponent("<gradient:#FF416C:#FF4B2B>Já existe um Booster Global ativo:</gradient> &f" + getStatusText()));
            return;
        }

        if (hand.getAmount() > 1) {
            hand.setAmount(hand.getAmount() - 1);
            player.getInventory().setItemInMainHand(hand);
        } else {
            player.getInventory().setItemInMainHand(null);
        }
        start(data.multiplier(), data.minutes(), player.getName());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        ConfigManager cfg = plugin.getConfigManager();

        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            sender.sendMessage(cfg.toComponent("<gradient:#FF4E00:#FFD700><bold>Booster Global:</bold></gradient> &f" + getStatusText()));
            return true;
        }

        if (!sender.hasPermission("acore.booster")) {
            cfg.msg(sender, "messages.no-permission");
            return true;
        }

        if (args[0].equalsIgnoreCase("stop")) {
            if (!stop(true)) {
                sender.sendMessage(cfg.toComponent("<gradient:#FF416C:#FF4B2B>Não há nenhum Booster Global ativo.</gradient>"));
            }
            return true;
        }

        if (args[0].equalsIgnoreCase("item")) {
            if (args.length < 4) {
                sender.sendMessage(cfg.toComponent("&eUso: /booster item <jogador> <mult> <minutos> [qtd]"));
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                cfg.msg(sender, "messages.player-not-found");
                return true;
            }
            try {
                double mult = Double.parseDouble(args[2].replace(",", "."));
                int minutes = Integer.parseInt(args[3]);
                int amount = args.length >= 5 ? Integer.parseInt(args[4]) : 1;
                if (mult <= 1.0 || minutes <= 0 || amount <= 0 || amount > 64) throw new NumberFormatException();
                Map<Integer, ItemStack> overflow = target.getInventory().addItem(createBoosterItem(mult, minutes, amount));
                for (ItemStack drop : overflow.values()) target.getWorld().dropItemNaturally(target.getLocation(), drop);
                sender.sendMessage(cfg.toComponent("&aEnviado &f" + amount + "x Booster Global " + formatMultiplier(mult) + "x (" + minutes + "m) &apara &f" + target.getName() + "&a."));
                target.sendMessage(cfg.toComponent("&aVocê recebeu &f" + amount + "x Booster Global " + formatMultiplier(mult) + "x (" + minutes + "m)&a!"));
            } catch (NumberFormatException e) {
                sender.sendMessage(cfg.toComponent("&cValores inválidos."));
            }
            return true;
        }

        if (args.length >= 2) {
            try {
                double mult = Double.parseDouble(args[0].replace(",", "."));
                int minutes = Integer.parseInt(args[1]);
                if (mult <= 1.0 || minutes <= 0) throw new NumberFormatException();
                start(mult, minutes, null);
                return true;
            } catch (NumberFormatException e) {
                sender.sendMessage(cfg.toComponent("&cValores inválidos. Ex: /booster 2 30"));
                return true;
            }
        }

        sender.sendMessage(cfg.toComponent("&eUso: /booster <mult> <min> | stop | status | item <jogador> <mult> <min> [qtd]"));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> opts = sender.hasPermission("acore.booster")
                    ? List.of("status", "stop", "item", "1.5", "2", "3")
                    : List.of("status");
            return opts.stream().filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        if (args[0].equalsIgnoreCase("item") && sender.hasPermission("acore.booster")) {
            if (args.length == 2) return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
            if (args.length == 3) return List.of("1.5", "2", "3");
            if (args.length == 4) return List.of("15", "30", "60");
        }
        return List.of();
    }

    public static String formatMultiplier(double mult) {
        if (mult == Math.floor(mult)) return String.valueOf((int) mult);
        return String.format(Locale.US, "%.1f", mult);
    }
}
