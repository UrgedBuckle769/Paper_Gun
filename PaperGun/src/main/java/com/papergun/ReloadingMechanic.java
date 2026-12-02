package com.papergun;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

public final class ReloadingMechanic {

    private ReloadingMechanic() {
    }

    public static void startReload(PaperGunPlugin plugin, Player player, ItemStack weapon) {
        if (!WeaponData.isWeapon(weapon)) return;
        WeaponType type = WeaponData.getWeaponType(weapon);
        if (type == null) return;
        int magazine = WeaponData.getMagazineSize(weapon);
        if (WeaponData.getCurrentAmmo(weapon) >= magazine) {
            player.sendActionBar("§a弹匣已满");
            return;
        }

        int reloadTicks = Math.max(1, type.getReloadTicks());
        WeaponData.setReloading(weapon, true);
        WeaponData.refreshLore(weapon);
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, reloadTicks + 10, 1, false, false, false));
        player.sendActionBar("§e换弹中... §7" + (reloadTicks / 20.0) + "s");

        new BukkitRunnable() {
            @Override
            public void run() {
                finish(player, type, magazine);
            }
        }.runTaskLater(plugin, reloadTicks);
    }

    private static void finish(Player player, WeaponType type, int magazine) {
        if (!player.isOnline()) return;

        ItemStack weapon = findWeapon(player, type);
        if (weapon == null || !WeaponData.isReloading(weapon)) {
            player.removePotionEffect(PotionEffectType.SLOWNESS);
            player.sendActionBar("§c换弹已取消");
            return;
        }

        WeaponData.setCurrentAmmo(weapon, magazine);
        WeaponData.setReloading(weapon, false);
        WeaponData.refreshLore(weapon);
        player.removePotionEffect(PotionEffectType.SLOWNESS);
        player.sendActionBar("§a换弹完成 §e" + magazine + "/" + magazine);
        player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_GENERIC, 1.0f, 1.0f);
        player.getWorld().spawnParticle(Particle.HAPPY_VILLAGER,
                player.getLocation().add(0, 1.5, 0), 10, 0.4, 0.4, 0.4, 0.1);
    }

    private static ItemStack findWeapon(Player player, WeaponType type) {
        ItemStack main = player.getInventory().getItemInMainHand();
        if (WeaponData.getWeaponType(main) == type) return main;
        ItemStack off = player.getInventory().getItemInOffHand();
        if (WeaponData.getWeaponType(off) == type) return off;
        return null;
    }
}
