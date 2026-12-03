package com.ayush.fastfps;

import com.ayush.fastfps.listener.FarmOptimizerListener;
import com.ayush.fastfps.task.LagReducerTask;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Locale;

public class FastFPS extends JavaPlugin implements CommandExecutor, TabCompleter {

    private BukkitTask reducerTask;
    private LagReducerTask lagReducer;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        Bukkit.getPluginManager().registerEvents(new FarmOptimizerListener(this), this);

        if (getCommand("fastfps") != null) {
            getCommand("fastfps").setExecutor(this);
            getCommand("fastfps").setTabCompleter(this);
        }

        startBackgroundTask();
        getLogger().info("FastFPS enabled! Redstone-safe TPS and FPS optimizer active.");
    }

    @Override
    public void onDisable() {
        if (reducerTask != null) {
            reducerTask.cancel();
            reducerTask = null;
        }
        getLogger().info("FastFPS disabled.");
    }

    public void startBackgroundTask() {
        if (reducerTask != null) {
            reducerTask.cancel();
        }
        lagReducer = new LagReducerTask(this);
        long intervalTicks = Math.max(200L, getConfig().getLong("auto-cleanup.interval-seconds", 180L) * 20L);
        reducerTask = Bukkit.getScheduler().runTaskTimer(this, lagReducer, 200L, intervalTicks);
    }

    public String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text == null ? "" : text);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.isOp() && !sender.hasPermission("fastfps.admin")) {
            sender.sendMessage(color("&cYou do not have permission to use this command."));
            return true;
        }

        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            double[] tps = Bukkit.getTPS();
            double currentTps = tps.length > 0 ? Math.min(20.0D, tps[0]) : 20.0D;

            Runtime rt = Runtime.getRuntime();
            long maxMb = rt.maxMemory() / (1024L * 1024L);
            long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);

            int totalEntities = 0;
            int totalItems = 0;
            for (World world : Bukkit.getWorlds()) {
                for (Entity e : world.getEntities()) {
                    totalEntities++;
                    if (e instanceof Item) {
                        totalItems++;
                    }
                }
            }

            sender.sendMessage(color("&6&l=== FastFPS Server Status ==="));
            sender.sendMessage(color(String.format(Locale.ROOT, "&eTPS (1m): &a%.2f &7/ 20.00", currentTps)));
            sender.sendMessage(color("&eRAM Usage: &f" + usedMb + " MB &7/ &f" + maxMb + " MB"));
            sender.sendMessage(color("&eLoaded Entities: &f" + totalEntities + " &7(Dropped Items: &f" + totalItems + "&7)"));
            return true;
        }

        if (args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            startBackgroundTask();
            sender.sendMessage(color("&aFastFPS configuration reloaded successfully."));
            return true;
        }

        if (args[0].equalsIgnoreCase("clean")) {
            int removed = lagReducer != null ? lagReducer.runSafeCleanup(true) : 0;
            sender.sendMessage(color("&aFastFPS cleaned &f" + removed + " &aold dropped items safely."));
            return true;
        }

        sender.sendMessage(color("&cUsage: /fastfps <status|reload|clean>"));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("status", "reload", "clean");
        }
        return List.of();
    }
  }
          
