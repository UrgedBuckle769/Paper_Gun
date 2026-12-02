package com.papergun;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

/**
 * 宽松的 CraftEngine 集成：不依赖 CraftEngine 的 API，
 * 只识别物品上的 PDC 键 craftengine_id，或 lore 中的 "craftengine:id:xxx" 文本。
 */
public class CraftEngineListener implements Listener {

    private static final String LORE_MARKER = "craftengine:id:";

    private final PaperGunPlugin plugin;

    public CraftEngineListener(PaperGunPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onItemHeld(PlayerItemHeldEvent event) {
        ItemStack item = event.getPlayer().getInventory().getItem(event.getNewSlot());
        tryApply(event.getPlayer(), item);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        tryApply(event.getPlayer(), event.getItem());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        tryApply(player, event.getItem().getItemStack());
    }

    private void tryApply(Player player, ItemStack item) {
        if (item == null || item.isEmpty() || !item.hasItemMeta()) return;
        if (WeaponData.isWeapon(item)) return;

        String craftEngineId = resolveCraftEngineId(item);
        if (craftEngineId == null) return;

        WeaponData.GunConfig config = WeaponData.getGunConfig(craftEngineId);
        if (config == null) return;

        if (WeaponData.applyGunConfigToItem(item, config)) {
            player.sendActionBar("§a已应用武器配置：" + config.weaponType().getChineseName());
        }
    }

    private String resolveCraftEngineId(ItemStack item) {
        String fromPdc = WeaponData.getCraftEngineId(item);
        if (fromPdc != null && !fromPdc.isBlank()) return fromPdc;

        ItemMeta meta = item.getItemMeta();
        if (meta == null || !meta.hasLore()) return null;
        List<String> lore = meta.getLore();
        if (lore == null) return null;
        for (String line : lore) {
            int index = line.indexOf(LORE_MARKER);
            if (index < 0) continue;
            String rest = line.substring(index + LORE_MARKER.length()).trim();
            if (rest.isEmpty()) continue;
            return rest.split("\\s+")[0];
        }
        return null;
    }
}
