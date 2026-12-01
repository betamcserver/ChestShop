package com.Acrobot.ChestShop.Listeners;

import com.Acrobot.ChestShop.ChestShop;
import com.Acrobot.ChestShop.Data.Shops;
import com.Acrobot.ChestShop.Data.UUIDCache;
import com.legacyminecraft.poseidon.event.profile.PlayerProfileIdChangedEvent;
import com.legacyminecraft.poseidon.event.profile.PlayerProfileNameChangedEvent;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.UUID;

/**
 * Migrates the UUID cache and shop mappings when a player's name or UUID
 * changes. On a name change, the owner line of all shop signs tracked in the
 * shop mappings is rewritten. Changes are batched and saved once on the next
 * tick.
 */
public class ProfileMigrationListener implements Listener {

    private final ChestShop plugin;

    private boolean flushScheduled;
    private int renamed;
    private int rekeyed;
    private int skipped;

    public ProfileMigrationListener(ChestShop plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onProfileNameChanged(PlayerProfileNameChangedEvent event) {
        UUID uuid = event.getProfile().getUniqueId();
        String newName = event.getNewName();
        if (newName == null) return;

        if (UUIDCache.contains(uuid)) {
            // Already up to date if the cached name did not change
            if (!UUIDCache.rename(uuid, newName)) return;
        } else if (Shops.hasShops(uuid)) {
            UUIDCache.put(uuid, newName);
        } else {
            return;
        }

        Shops.updateUsername(uuid, newName);
        renamed++;
        scheduleFlush();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onProfileIdChanged(PlayerProfileIdChangedEvent event) {
        UUID oldId = event.getOldId();
        UUID newId = event.getNewId();
        if (oldId.equals(newId) || (!UUIDCache.contains(oldId) && !Shops.hasShops(oldId))) return;

        if (UUIDCache.contains(newId) || Shops.hasShops(newId)) {
            Bukkit.getLogger().warning(ChestShop.chatPrefix + "Not migrating shops of " + event.getProfile().getName()
                    + " from " + oldId + " to " + newId + ": data already exists for the new UUID");
            skipped++;
            scheduleFlush();
            return;
        }

        UUIDCache.rekey(oldId, newId);
        Shops.rekey(oldId, newId);
        rekeyed++;
        scheduleFlush();
    }

    private void scheduleFlush() {
        if (flushScheduled) return;
        flushScheduled = true;
        Bukkit.getScheduler().scheduleSyncDelayedTask(plugin, this::flush, 1L);
    }

    private void flush() {
        flushScheduled = false;
        if (renamed > 0 || rekeyed > 0) {
            UUIDCache.saveData(false);
            Shops.saveData(false);
        }
        Bukkit.getLogger().info(ChestShop.chatPrefix + "Profile migration: " + renamed + " renamed, "
                + rekeyed + " re-keyed, " + skipped + " skipped");
        renamed = 0;
        rekeyed = 0;
        skipped = 0;
    }
}
