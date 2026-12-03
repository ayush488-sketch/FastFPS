package com.ayush.fastfps.task;

import com.ayush.fastfps.FastFPS;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Item;

import java.util.List;
import java.util.Locale;

public class LagReducerTask implements Runnable {

    private final FastFPS plugin;
    private boolean reducedMode = false;

    public LagReducerTask(FastFPS plugin) {
        this.plugin = plugin;
    }

    @Override
    public void run() {
        adjustDynamicDistances();
        if (plugin.getConfig().getBoolean("auto-cleanup.enabled", true)) {
            runSafeCleanup(false);
        }
    }

    private void adjustDynamicDistances() {
        if (!plugin.getConfig().getBoolean("dynamic-distance.enabled", true)) {
            return;
        }

        double[] tps = Bukkit.getTPS();
        double currentTps = tps.length > 0 ? tps[0] : 20.0D;

        double lowThreshold = plugin.getConfig().getDouble("dynamic-distance.tps-threshold-low", 18.2D);
        double recoverThreshold = plugin.getConfig().getDouble("dynamic-distance.tps-threshold-recover", 19.5D);

        if (!reducedMode && currentTps < lowThreshold) {
            int lowView = plugin.getConfig().getInt("dynamic-distance.low-tps-view-distance", 6);
            int lowSim = plugin.getConfig().getInt("dynamic-distance.low-tps-simulation-distance", 4);
            for (World world : Bukkit.getWorlds()) {
                world.setViewDistance(lowView);
                world.setSimulationDistance(lowSim);
            }
            reducedMode = true;
            plugin.getLogger().info(String.format(Locale.ROOT,
                    "TPS dipped to %.2f -> Temporarily lowered view/sim distance to protect TPS.", currentTps));
        } else if (reducedMode && currentTps >= recoverThreshold) {
            int normalView = plugin.getConfig().getInt("dynamic-distance.normal-view-distance", 8);
            int normalSim = plugin.getConfig().getInt("dynamic-distance.normal-simulation-distance", 6);
            for (World world : Bukkit.getWorlds()) {
                world.setViewDistance(normalView);
                world.setSimulationDistance(normalSim);
            }
            reducedMode = false;
            plugin.getLogger().info(String.format(Locale.ROOT,
                    "TPS recovered to %.2f -> Restored normal view/sim distance.", currentTps));
        }
    }

    public int runSafeCleanup(boolean forceAllAge) {
        int minAgeTicks = forceAllAge ? 100 : plugin.getConfig().getInt("auto-cleanup.min-item-age-ticks", 2400);
        int removedCount = 0;

        for (World world : Bukkit.getWorlds()) {
            // Merge stray XP orbs in loaded worlds
            List<ExperienceOrb> orbs = world.getEntitiesByClass(ExperienceOrb.class).stream().toList();
            for (int i = 0; i < orbs.size(); i++) {
                ExperienceOrb base = orbs.get(i);
                if (base.isDead()) {
                    continue;
                }
                for (Entity near : base.getNearbyEntities(4.0D, 4.0D, 4.0D)) {
                    if (near instanceof ExperienceOrb other && !other.isDead() && !other.equals(base)) {
                        base.setExperience(base.getExperience() + other.getExperience());
                        other.remove();
                    }
                }
            }

            // Remove only old dropped items (never touches named items or fresh drops)
            for (Item item : world.getEntitiesByClass(Item.class)) {
                if (item.isDead()) {
                    continue;
                }
                if (item.getItemStack().getItemMeta() != null && item.getItemStack().getItemMeta().hasDisplayName()) {
                    continue;
                }
                if (item.getTicksLived() >= minAgeTicks) {
                    item.remove();
                    removedCount++;
                }
            }
        }
        return removedCount;
    }
        }
              
