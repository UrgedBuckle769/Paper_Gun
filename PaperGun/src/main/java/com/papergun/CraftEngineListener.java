package com.papergun;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.ItemStack;

/**
 * 把 CraftEngine 物品自动套用成枪械：
 * 玩家切换手持、右键、拾取时，解析物品的 CraftEngine ID，
 * 命中 guns.yml 里的配置就给物品打上武器标记。
 *
 * <p>ID 识别优先走 CraftEngine 官方 API，见 {@link CraftEngineSupport}。
 */
public class CraftEngineListener implements Listener {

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

        String craftEngineId = CraftEngineSupport.detectId(item);
        if (craftEngineId == null) return;

        WeaponData.GunConfig config = WeaponData.getGunConfig(craftEngineId);
        if (config == null) return;

        if (WeaponData.applyGunConfigToItem(item, config)) {
            player.sendActionBar("§a已应用武器配置：" + config.weaponType().getChineseName());
        }
    }
}
