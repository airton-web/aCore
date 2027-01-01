package com.acore.essentials;

import com.acore.ACore;
import com.acore.command.BaseCommand;
import com.acore.command.CommandManager;
import com.acore.listener.CoreListener;
import com.acore.manager.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

import java.util.*;

public class EssentialsCommand {

    private static final List<String> GAMEMODES = List.of("survival", "creative", "adventure", "spectator");

    private final ACore core;
    private final ConfigManager cfg;

    public EssentialsCommand(ACore core) {
        this.core = core;
        this.cfg = core.getConfigManager();
        CommandManager cm = core.getCommandManager();

        cm.register("acore", new AcoreCmd());
        cm.register("spawn", new SpawnCmd());
        cm.register("setspawn", new SetSpawnCmd());
        cm.register("home", new HomeCmd());
        cm.register("sethome", new SetHomeCmd());
        cm.register("delhome", new DelHomeCmd());
        cm.register("tpa", new TpaCmd());
        cm.register("tpaccept", new TpAcceptCmd());
        cm.register("tpdeny", new TpDenyCmd());
        cm.register("heal", new HealCmd());
        cm.register("feed", new FeedCmd());
        cm.register("fly", new FlyCmd());
        cm.register("gamemode", new GamemodeCmd());
        cm.register("gm0", new QuickGamemodeCmd("gm0", GameMode.SURVIVAL));
        cm.register("gm1", new QuickGamemodeCmd("gm1", GameMode.CREATIVE));
        cm.register("gm2", new QuickGamemodeCmd("gm2", GameMode.ADVENTURE));
        cm.register("gm3", new QuickGamemodeCmd("gm3", GameMode.SPECTATOR));
        cm.register("chat", new ChatCmd());
        cm.register("nick", new NickCmd());
        cm.register("ping", new PingCmd());
        cm.register("warp", new WarpCmd());
        cm.register("setwarp", new SetWarpCmd());
        cm.register("delwarp", new DelWarpCmd());
        cm.register("vanish", new VanishCmd());
        cm.register("tp", new TpCmd());
        cm.register("tphere", new TpHereCmd());
        cm.register("invsee", new InvseeCmd());
        cm.register("enderchest", new EnderChestCmd());
        cm.register("aviso", new BroadcastCmd());
        cm.register("trash", new TrashCmd());
        cm.register("craft", new CraftCmd());
        cm.register("repair", new RepairCmd());
        cm.register("kit", new KitCmd());
        cm.register("g", new GlobalChatCmd());
    }

    private Player resolveTarget(CommandSender sender, String[] args, int index) {
        if (args.length <= index) return (Player) sender;
        Player target = Bukkit.getPlayerExact(args[index]);
        if (target == null) {
            cfg.msg(sender, "messages.player-not-found");
        }
        return target;
    }

    private List<String> filterPrefix(Collection<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String opt : options) {
            if (opt.toLowerCase(Locale.ROOT).startsWith(lower)) result.add(opt);
        }
        return result;
    }

    private List<String> onlineNames(String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getName().toLowerCase(Locale.ROOT).startsWith(lower)) result.add(p.getName());
        }
        return result;
    }

    private GameMode parseGameMode(String input) {
        return switch (input.toLowerCase(Locale.ROOT)) {
            case "survival", "s", "0" -> GameMode.SURVIVAL;
            case "creative", "c", "1" -> GameMode.CREATIVE;
            case "adventure", "a", "2" -> GameMode.ADVENTURE;
            case "spectator", "sp", "3" -> GameMode.SPECTATOR;
            default -> null;
        };
    }

    private void applyGameMode(Player player, GameMode mode, String[] args, int targetIndex) {
        Player target = resolveTarget(player, args, targetIndex);
        if (target == null) return;
        target.setGameMode(mode);
        String modeName = mode.name().toLowerCase(Locale.ROOT);
        cfg.msg(player, "messages.gamemode-changed", "target", target.getName(), "mode", modeName);
        if (!target.equals(player)) {
            cfg.msg(target, "messages.gamemode-changed-by", "player", player.getName(), "mode", modeName);
        }
    }

    private class AcoreCmd extends BaseCommand implements TabCompleter {
        AcoreCmd() { super(core, "acore", "acore.admin"); }

        @Override protected boolean requiresPlayer() { return false; }

        @Override
        protected boolean execute(CommandSender sender, String[] args) {
            if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
                cfg.reload();
                plugin.getWarpManager().loadAll();
                plugin.getNametagManager().reload();
                plugin.getAutoMessageManager().reload();
                plugin.getKitManager().reload();
                cfg.msg(sender, "messages.acore-reloaded");
                return true;
            }
            sender.sendMessage(cfg.toComponent(cfg.getRawPrefix() + "&eUso: /acore reload"));
            return true;
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
            return args.length == 1 ? filterPrefix(List.of("reload"), args[0]) : List.of();
        }
    }

    private class SpawnCmd extends BaseCommand {
        SpawnCmd() { super(core, "spawn", "essentials.spawn"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            Location spawn = cfg.getSpawnLocation();
            player.teleport(spawn != null ? spawn : player.getWorld().getSpawnLocation());
            cfg.msg(player, "messages.spawn-teleported");
            return true;
        }
    }

    private class SetSpawnCmd extends BaseCommand {
        SetSpawnCmd() { super(core, "setspawn", "essentials.setspawn"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            cfg.setSpawnLocation(player.getLocation());
            cfg.msg(player, "messages.spawn-set");
            return true;
        }
    }

    private class HomeCmd extends BaseCommand implements TabCompleter {
        HomeCmd() { super(core, "home", "essentials.home"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            String name = args.length > 0 ? args[0] : "home";
            Location loc = plugin.getHomeManager().getHome(player.getUniqueId(), name);
            if (loc == null) {
                cfg.msg(player, "messages.home-not-found", "home", name);
                return true;
            }
            player.teleport(loc);
            cfg.msg(player, "messages.home-teleported", "home", name);
            return true;
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
            if (sender instanceof Player player && args.length == 1) {
                return filterPrefix(plugin.getHomeManager().getHomeNames(player.getUniqueId()), args[0]);
            }
            return List.of();
        }
    }

    private class SetHomeCmd extends BaseCommand {
        SetHomeCmd() { super(core, "sethome", "essentials.sethome"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            String name = args.length > 0 ? args[0] : "home";
            plugin.getHomeManager().setHome(player.getUniqueId(), name, player.getLocation());
            cfg.msg(player, "messages.home-set", "home", name);
            return true;
        }
    }

    private class DelHomeCmd extends BaseCommand implements TabCompleter {
        DelHomeCmd() { super(core, "delhome", "essentials.delhome"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            if (args.length < 1) {
                cfg.msg(player, "messages.usage-delhome");
                return true;
            }
            String name = args[0];
            if (!plugin.getHomeManager().hasHome(player.getUniqueId(), name)) {
                cfg.msg(player, "messages.home-not-found", "home", name);
                return true;
            }
            plugin.getHomeManager().removeHome(player.getUniqueId(), name);
            cfg.msg(player, "messages.home-removed", "home", name);
            return true;
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
            if (sender instanceof Player player && args.length == 1) {
                return filterPrefix(plugin.getHomeManager().getHomeNames(player.getUniqueId()), args[0]);
            }
            return List.of();
        }
    }

    private class TpaCmd extends BaseCommand implements TabCompleter {
        TpaCmd() { super(core, "tpa", "essentials.tpa"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            if (args.length < 1) {
                cfg.msg(player, "messages.usage-tpa");
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[0]);
            if (target == null) {
                cfg.msg(player, "messages.player-not-found");
                return true;
            }
            if (target.equals(player)) {
                cfg.msg(player, "messages.tpa-self");
                return true;
            }
            long remaining = plugin.getTpaManager().getRemainingCooldownSeconds(player.getUniqueId());
            if (remaining > 0) {
                cfg.msg(player, "messages.tpa-cooldown", "time", String.valueOf(remaining));
                return true;
            }
            plugin.getTpaManager().sendRequest(player.getUniqueId(), target.getUniqueId());
            cfg.msg(player, "messages.tpa-request-sent", "target", target.getName());
            cfg.msg(target, "messages.tpa-request-received", "player", player.getName());
            return true;
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
            return args.length == 1 ? onlineNames(args[0]) : List.of();
        }
    }

    private class TpAcceptCmd extends BaseCommand {
        TpAcceptCmd() { super(core, "tpaccept", "essentials.tpaccept"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            UUID requesterId = plugin.getTpaManager().consumeRequest(player.getUniqueId());
            if (requesterId == null) {
                cfg.msg(player, "messages.tpa-no-request");
                return true;
            }
            Player requester = Bukkit.getPlayer(requesterId);
            if (requester == null) {
                cfg.msg(player, "messages.player-not-found");
                return true;
            }
            requester.teleport(player.getLocation());
            cfg.msg(player, "messages.tpa-accepted", "player", requester.getName());
            cfg.msg(requester, "messages.tpa-teleporting", "target", player.getName());
            return true;
        }
    }

    private class TpDenyCmd extends BaseCommand {
        TpDenyCmd() { super(core, "tpdeny", "essentials.tpdeny"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            UUID requesterId = plugin.getTpaManager().consumeRequest(player.getUniqueId());
            if (requesterId == null) {
                cfg.msg(player, "messages.tpa-no-request");
                return true;
            }
            cfg.msg(player, "messages.tpa-denied");
            Player requester = Bukkit.getPlayer(requesterId);
            if (requester != null) {
                cfg.msg(requester, "messages.tpa-denied-by", "target", player.getName());
            }
            return true;
        }
    }

    private class HealCmd extends BaseCommand implements TabCompleter {
        HealCmd() { super(core, "heal", "essentials.heal"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            Player target = resolveTarget(player, args, 0);
            if (target == null) return true;
            AttributeInstance maxHealth = target.getAttribute(Attribute.GENERIC_MAX_HEALTH);
            target.setHealth(maxHealth != null ? maxHealth.getValue() : 20.0);
            target.setFoodLevel(20);
            target.setSaturation(20f);
            target.setFireTicks(0);
            cfg.msg(player, "messages.healed", "target", target.getName());
            if (!target.equals(player)) {
                cfg.msg(target, "messages.healed-by", "player", player.getName());
            }
            return true;
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
            return args.length == 1 ? onlineNames(args[0]) : List.of();
        }
    }

    private class FeedCmd extends BaseCommand implements TabCompleter {
        FeedCmd() { super(core, "feed", "essentials.feed"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            Player target = resolveTarget(player, args, 0);
            if (target == null) return true;
            target.setFoodLevel(20);
            target.setSaturation(20f);
            cfg.msg(player, "messages.fed", "target", target.getName());
            if (!target.equals(player)) {
                cfg.msg(target, "messages.fed-by", "player", player.getName());
            }
            return true;
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
            return args.length == 1 ? onlineNames(args[0]) : List.of();
        }
    }

    private class FlyCmd extends BaseCommand implements TabCompleter {
        FlyCmd() { super(core, "fly", "essentials.fly"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            Player target = resolveTarget(player, args, 0);
            if (target == null) return true;
            boolean enable = !target.getAllowFlight();
            target.setAllowFlight(enable);
            if (!enable) target.setFlying(false);
            cfg.msg(player, enable ? "messages.fly-on" : "messages.fly-off", "target", target.getName());
            if (!target.equals(player)) {
                cfg.msg(target, enable ? "messages.fly-on-by" : "messages.fly-off-by", "player", player.getName());
            }
            return true;
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
            return args.length == 1 ? onlineNames(args[0]) : List.of();
        }
    }

    private class GamemodeCmd extends BaseCommand implements TabCompleter {
        GamemodeCmd() { super(core, "gamemode", "essentials.gamemode"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            if (args.length < 1) {
                cfg.msg(player, "messages.usage-gamemode");
                return true;
            }
            GameMode mode = parseGameMode(args[0]);
            if (mode == null) {
                cfg.msg(player, "messages.gamemode-invalid");
                return true;
            }
            applyGameMode(player, mode, args, 1);
            return true;
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
            if (args.length == 1) return filterPrefix(GAMEMODES, args[0]);
            if (args.length == 2) return onlineNames(args[1]);
            return List.of();
        }
    }

    private class QuickGamemodeCmd extends BaseCommand implements TabCompleter {
        private final GameMode mode;

        QuickGamemodeCmd(String name, GameMode mode) {
            super(core, name, "essentials.gamemode");
            this.mode = mode;
        }

        @Override
        protected boolean execute(Player player, String[] args) {
            applyGameMode(player, mode, args, 0);
            return true;
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
            return args.length == 1 ? onlineNames(args[0]) : List.of();
        }
    }

    private class ChatCmd extends BaseCommand {
        private static final String CLEAR_LINES = "\n".repeat(100);

        ChatCmd() { super(core, "chat", "essentials.chat"); }

        @Override protected boolean requiresPlayer() { return false; }

        @Override
        protected boolean execute(CommandSender sender, String[] args) {
            var cleared = cfg.getComponent("messages.chat-cleared", "player", sender.getName());
            for (Player online : Bukkit.getOnlinePlayers()) {
                online.sendMessage(CLEAR_LINES);
                online.sendMessage(cleared);
            }
            sender.sendMessage(cleared);
            return true;
        }
    }

    private class NickCmd extends BaseCommand {
        NickCmd() { super(core, "nick", "essentials.nick"); }

        @Override
        @SuppressWarnings("deprecation")
        protected boolean execute(Player player, String[] args) {
            if (args.length < 1) {
                cfg.msg(player, "messages.usage-nick");
                return true;
            }
            String rawNick = args[0];
            String colored = cfg.translate(rawNick);
            player.setDisplayName(colored);
            plugin.getDatabaseManager().setNickAsync(player.getUniqueId(), rawNick);
            cfg.msg(player, "messages.nick-changed", "nick", colored);
            return true;
        }
    }

    private class PingCmd extends BaseCommand {
        PingCmd() { super(core, "ping", "essentials.ping"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            cfg.msg(player, "messages.ping", "ping", String.valueOf(player.getPing()));
            return true;
        }
    }

    private class WarpCmd extends BaseCommand implements TabCompleter {
        WarpCmd() { super(core, "warp", "essentials.warp"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            if (args.length < 1) {
                cfg.msg(player, "messages.usage-warp");
                return true;
            }
            String name = args[0];
            Location loc = plugin.getWarpManager().getWarp(name);
            if (loc == null) {
                cfg.msg(player, "messages.warp-not-found", "warp", name);
                return true;
            }
            player.teleport(loc);
            cfg.msg(player, "messages.warp-teleported", "warp", name);
            return true;
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
            return args.length == 1 ? filterPrefix(plugin.getWarpManager().getWarpNames(), args[0]) : List.of();
        }
    }

    private class SetWarpCmd extends BaseCommand {
        SetWarpCmd() { super(core, "setwarp", "essentials.setwarp"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            if (args.length < 1) {
                cfg.msg(player, "messages.usage-setwarp");
                return true;
            }
            String name = args[0];
            plugin.getWarpManager().setWarp(name, player.getLocation());
            cfg.msg(player, "messages.warp-set", "warp", name);
            return true;
        }
    }

    private class DelWarpCmd extends BaseCommand implements TabCompleter {
        DelWarpCmd() { super(core, "delwarp", "essentials.delwarp"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            if (args.length < 1) {
                cfg.msg(player, "messages.usage-delwarp");
                return true;
            }
            String name = args[0];
            if (!plugin.getWarpManager().hasWarp(name)) {
                cfg.msg(player, "messages.warp-not-found", "warp", name);
                return true;
            }
            plugin.getWarpManager().removeWarp(name);
            cfg.msg(player, "messages.warp-removed", "warp", name);
            return true;
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
            return args.length == 1 ? filterPrefix(plugin.getWarpManager().getWarpNames(), args[0]) : List.of();
        }
    }

    private class VanishCmd extends BaseCommand {
        VanishCmd() { super(core, "vanish", "essentials.vanish"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            boolean nowVanished = plugin.getVanishManager().toggle(player);
            cfg.msg(player, nowVanished ? "messages.vanish-on" : "messages.vanish-off");
            return true;
        }
    }

    private class TpCmd extends BaseCommand implements TabCompleter {
        TpCmd() { super(core, "tp", "essentials.tp"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            if (args.length < 1 || args.length > 2) {
                cfg.msg(player, "messages.usage-tp");
                return true;
            }
            if (args.length == 1) {
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) {
                    cfg.msg(player, "messages.player-not-found");
                    return true;
                }
                player.teleport(target.getLocation());
                cfg.msg(player, "messages.tp-self", "target", target.getName());
                return true;
            }
            Player from = Bukkit.getPlayerExact(args[0]);
            Player to = Bukkit.getPlayerExact(args[1]);
            if (from == null || to == null) {
                cfg.msg(player, "messages.player-not-found");
                return true;
            }
            from.teleport(to.getLocation());
            cfg.msg(player, "messages.tp-other", "player", from.getName(), "target", to.getName());
            return true;
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
            return (args.length == 1 || args.length == 2) ? onlineNames(args[args.length - 1]) : List.of();
        }
    }

    private class TpHereCmd extends BaseCommand implements TabCompleter {
        TpHereCmd() { super(core, "tphere", "essentials.tphere"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            if (args.length != 1) {
                cfg.msg(player, "messages.usage-tphere");
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[0]);
            if (target == null) {
                cfg.msg(player, "messages.player-not-found");
                return true;
            }
            target.teleport(player.getLocation());
            cfg.msg(player, "messages.tphere-done", "target", target.getName());
            return true;
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
            return args.length == 1 ? onlineNames(args[0]) : List.of();
        }
    }

    private class InvseeCmd extends BaseCommand implements TabCompleter {
        InvseeCmd() { super(core, "invsee", "essentials.invsee"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            if (args.length != 1) {
                cfg.msg(player, "messages.usage-invsee");
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[0]);
            if (target == null) {
                cfg.msg(player, "messages.player-not-found");
                return true;
            }
            player.openInventory(target.getInventory());
            return true;
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
            return args.length == 1 ? onlineNames(args[0]) : List.of();
        }
    }

    private class EnderChestCmd extends BaseCommand implements TabCompleter {
        EnderChestCmd() { super(core, "enderchest", "essentials.enderchest"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            Player target = player;
            if (args.length == 1) {
                if (!player.hasPermission("essentials.enderchest.others")) {
                    cfg.msg(player, "commands.no-permission");
                    return true;
                }
                target = Bukkit.getPlayerExact(args[0]);
                if (target == null) {
                    cfg.msg(player, "messages.player-not-found");
                    return true;
                }
            }
            player.openInventory(target.getEnderChest());
            return true;
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
            if (args.length == 1 && sender.hasPermission("essentials.enderchest.others")) {
                return onlineNames(args[0]);
            }
            return List.of();
        }
    }

    private class BroadcastCmd extends BaseCommand {
        BroadcastCmd() { super(core, "aviso", "essentials.broadcast"); }

        @Override protected boolean requiresPlayer() { return false; }

        @Override
        protected boolean execute(CommandSender sender, String[] args) {
            if (args.length == 0) {
                cfg.msg(sender, "messages.usage-broadcast");
                return true;
            }
            String text = String.join(" ", args);
            Bukkit.broadcast(cfg.getComponent("messages.broadcast-format", "message", text));
            for (Player online : Bukkit.getOnlinePlayers()) {
                online.playSound(online.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, 1.2f);
            }
            return true;
        }
    }

    private class TrashCmd extends BaseCommand {
        TrashCmd() { super(core, "trash", "essentials.trash"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            player.openInventory(Bukkit.createInventory(null, 27, cfg.getComponent("messages.trash-title")));
            return true;
        }
    }

    private class CraftCmd extends BaseCommand {
        CraftCmd() { super(core, "craft", "essentials.craft"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            player.openWorkbench(null, true);
            return true;
        }
    }

    private class RepairCmd extends BaseCommand implements TabCompleter {
        RepairCmd() { super(core, "repair", "essentials.repair"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            if (args.length == 1 && args[0].equalsIgnoreCase("all")) {
                if (!player.hasPermission("essentials.repair.all")) {
                    cfg.msg(player, "commands.no-permission");
                    return true;
                }
                int repaired = 0;
                for (ItemStack item : player.getInventory().getContents()) {
                    if (repairItem(item)) repaired++;
                }
                if (repaired == 0) {
                    cfg.msg(player, "messages.repair-none");
                } else {
                    cfg.msg(player, "messages.repair-all", "count", String.valueOf(repaired));
                }
                return true;
            }

            ItemStack hand = player.getInventory().getItemInMainHand();
            if (!repairItem(hand)) {
                cfg.msg(player, "messages.repair-invalid");
                return true;
            }
            cfg.msg(player, "messages.repair-hand");
            return true;
        }

        private boolean repairItem(ItemStack item) {
            if (item == null || item.getType().isAir() || !item.hasItemMeta()) return false;
            if (item.getItemMeta() instanceof Damageable damageable && damageable.hasDamage()) {
                damageable.setDamage(0);
                item.setItemMeta(damageable);
                return true;
            }
            return false;
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
            if (args.length == 1 && sender.hasPermission("essentials.repair.all")
                    && "all".startsWith(args[0].toLowerCase(Locale.ROOT))) {
                return List.of("all");
            }
            return List.of();
        }
    }

    private class KitCmd extends BaseCommand implements TabCompleter {
        KitCmd() { super(core, "kit", "essentials.kit"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            if (args.length == 0) {
                plugin.getKitMenu().open(player);
                return true;
            }

            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("editar") || sub.equals("edit")) {
                if (!player.hasPermission("acore.admin")) {
                    cfg.msg(player, "commands.no-permission");
                    return true;
                }
                if (args.length < 2) {
                    cfg.msg(player, "messages.kit-usage-admin");
                    return true;
                }
                plugin.getKitMenu().openEditor(player, args[1]);
                return true;
            }

            if (sub.equals("criar") || sub.equals("create")) {
                if (!player.hasPermission("acore.admin")) {
                    cfg.msg(player, "commands.no-permission");
                    return true;
                }
                if (args.length < 2) {
                    cfg.msg(player, "messages.kit-usage-admin");
                    return true;
                }
                long cooldown = 3600L;
                if (args.length >= 3) {
                    try {
                        cooldown = Math.max(0L, Long.parseLong(args[2]));
                    } catch (NumberFormatException ignored) {
                    }
                }
                ItemStack hand = player.getInventory().getItemInMainHand();
                var icon = (hand != null && !hand.getType().isAir()) ? hand.getType() : org.bukkit.Material.CHEST;
                if (!plugin.getKitManager().createKit(args[1], icon, cooldown)) {
                    cfg.msg(player, "messages.kit-already-exists", "kit", args[1]);
                    return true;
                }
                cfg.msg(player, "messages.kit-created", "kit", args[1]);
                plugin.getKitMenu().openEditor(player, args[1]);
                return true;
            }

            if (sub.equals("deletar") || sub.equals("delete") || sub.equals("remover")) {
                if (!player.hasPermission("acore.admin")) {
                    cfg.msg(player, "commands.no-permission");
                    return true;
                }
                if (args.length < 2) {
                    cfg.msg(player, "messages.kit-usage-admin");
                    return true;
                }
                if (!plugin.getKitManager().deleteKit(args[1])) {
                    cfg.msg(player, "messages.kit-not-found", "kit", args[1]);
                    return true;
                }
                cfg.msg(player, "messages.kit-deleted", "kit", args[1]);
                return true;
            }

            plugin.getKitManager().claim(player, args[0]);
            return true;
        }

        @Override
        public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
            if (args.length == 1) {
                List<String> options = new ArrayList<>(plugin.getKitManager().getKitKeys());
                if (sender.hasPermission("acore.admin")) {
                    options.add("editar");
                    options.add("criar");
                    options.add("deletar");
                }
                return filterPrefix(options, args[0]);
            }
            if (args.length == 2 && sender.hasPermission("acore.admin")) {
                String sub = args[0].toLowerCase(Locale.ROOT);
                if (sub.equals("editar") || sub.equals("edit") || sub.equals("deletar") || sub.equals("delete") || sub.equals("remover")) {
                    return filterPrefix(plugin.getKitManager().getKitKeys(), args[1]);
                }
            }
            return List.of();
        }
    }

    private class GlobalChatCmd extends BaseCommand {
        GlobalChatCmd() { super(core, "g", "essentials.chat.global"); }

        @Override
        protected boolean execute(Player player, String[] args) {
            if (args.length == 0) {
                cfg.msg(player, "messages.usage-global");
                return true;
            }
            String text = String.join(" ", args);
            String format = plugin.getConfig().getString(
                    "chat.global-format",
                    "&8[&7G&8] %tag%%player% &8» &f%message%"
            );
            Bukkit.broadcast(CoreListener.buildChatMessage(plugin, player, format, text));
            return true;
        }
    }
}
