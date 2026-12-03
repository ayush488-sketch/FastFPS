package com.ayush.fastfps.listener;

import com.ayush.fastfps.FastFPS;
import org.bukkit.Chunk;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Boss;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.ItemStack;

public class FarmOptimizerListener implements Listener {

    private final FastFPS plugin;

    public FarmOptimizerListener(FastFPS plugin) {
        this.plugin = plugin;
    }

    // 1. Merge nearby identical dropped items immediately to slash client FPS drops & entity ticks
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent event) {
        if (!plugin.getConfig().getBoolean("item-stacking.enabled", true)) {
            return;
        }

        Item spawned = event.getEntity();
        ItemStack stack = spawned.getItemStack();
        int maxStack = stack.getMaxStackSize();
        if (stack.getAmount() >= maxStack) {
            return;
        }

        double radius = plugin.getConfig().getDouble("item-stacking.merge-radius", 3.5D);
        for (Entity nearby : spawned.getNearbyEntities(radius, radius, radius)) {
            if (!(nearby instanceof Item other) || other.isDead() || other.equals(spawned)) {
                continue;
            }
            ItemStack otherStack = other.getItemStack();
            if (!otherStack.isSimilar(stack)) {
                continue;
            }
            int space = maxStack - otherStack.getAmount();
            if (space <= 0) {
                continue;
            }

            int move = Math.min(space, stack.getAmount());
            otherStack.setAmount(otherStack.getAmount() + move);
            other.setItemStack(otherStack);

            int remaining = stack.getAmount() - move;
            if (remaining <= 0) {
                event.setCancelled(true);
                return;
            } else {
                stack.setAmount(remaining);
                spawned.setItemStack(stack);
            }
        }
    }

    // 2. Merge XP Orbs + Prevent single-chunk mob overcrowding without touching redstone
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        Entity entity = event.getEntity();

        // XP Orb merging
        if (entity instanceof ExperienceOrb orb && plugin.getConfig().getBoolean("xp-merging.enabled", true)) {
            double radius = plugin.getConfig().getDouble("xp-merging.merge-radius", 4.0D);
            for (Entity nearby : orb.getNearbyEntities(radius, radius, radius)) {
                if (nearby instanceof ExperienceOrb other && !other.isDead() && !other.equals(orb)) {
                    other.setExperience(other.getExperience() + orb.getExperience());
                    event.setCancelled(true);
                    return;
                }
            }
            return;
        }

        // Chunk mob cap for heavy farms (never blocks player-bred/spawned eggs or named/boss/villager entities)
        if (!plugin.getConfig().getBoolean("farm-entity-limiter.enabled", true)) {
            return;
        }
        CreatureSpawnEvent.SpawnReason reason = event.getSpawnReason();
        if (reason == CreatureSpawnEvent.SpawnReason.SPAWNER_EGG
                || reason == CreatureSpawnEvent.SpawnReason.BREEDING
                || reason == CreatureSpawnEvent.SpawnReason.COMMAND
                || reason == CreatureSpawnEvent.SpawnReason.CUSTOM) {
            return;
        }

        if (!(entity instanceof Monster) && !(entity instanceof Animals)) {
            return;
        }
        if (entity instanceof Villager || entity instanceof Boss) {
            return;
        }

        int maxPerChunk = plugin.getConfig().getInt("farm-entity-limiter.max-mobs-per-chunk", 45);
        Chunk chunk = event.getLocation().getChunk();
        int count = 0;
        for (Entity e : chunk.getEntities()) {
            if (e instanceof LivingEntity le) {
                if (le instanceof Villager || le instanceof Boss) {
                    continue;
                }
                if (le.customName() != null) {
                    continue;
                }
                if (le instanceof Tameable t && t.isTamed()) {
                    continue;
                }
                if (le instanceof Monster || le instanceof Animals) {
                    count++;
                    if (count >= maxPerChunk) {
                        event.setCancelled(true);
                        return;
                    }
                }
            }
        }
    }
                  }
      
