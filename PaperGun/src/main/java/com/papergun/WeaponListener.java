package com.papergun;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class WeaponListener implements Listener {

    private final PaperGunPlugin plugin;
    private BukkitTask actionBarTask;
    private final Map<UUID, BukkitTask> autoFireTasks = new ConcurrentHashMap<>();

    /** 最近开火的玩家，供 ProtocolLib 音效钩子使用（仅同一瞬间的同一个射手）。 */
    private static final Map<UUID, Long> RECENT_SHOOTERS = new ConcurrentHashMap<>();

    public WeaponListener(PaperGunPlugin plugin) {
        this.plugin = plugin;
        startActionBarUpdater();
        registerSoundHook();
    }

    public void shutdown() {
        if (actionBarTask != null) {
            actionBarTask.cancel();
            actionBarTask = null;
        }
        for (BukkitTask task : autoFireTasks.values()) task.cancel();
        autoFireTasks.clear();
        RECENT_SHOOTERS.clear();
        try {
            SoundPacketHook.unregister();
        } catch (Throwable ignored) {
            // ProtocolLib 未安装时的类加载错误，可安全忽略
        }
    }

    private void registerSoundHook() {
        if (!Bukkit.getPluginManager().isPluginEnabled("ProtocolLib")) {
            plugin.getLogger().info("未检测到 ProtocolLib，跳过远距离枪声效果（不影响开枪）。");
            return;
        }
        try {
            SoundPacketHook.register(plugin);
        } catch (Throwable t) {
            plugin.getLogger().warning("ProtocolLib 枪声钩子注册失败，已忽略：" + t);
        }
    }

    public static void markShooter(Player player) {
        RECENT_SHOOTERS.put(player.getUniqueId(), System.currentTimeMillis());
        long now = System.currentTimeMillis();
        RECENT_SHOOTERS.entrySet().removeIf(entry -> now - entry.getValue() > 1000L);
    }

    public static boolean wasRecentShooter(UUID playerId) {
        Long at = RECENT_SHOOTERS.get(playerId);
        return at != null && System.currentTimeMillis() - at < 500L;
    }

    // ---------- 射击 ----------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();
        if (!WeaponData.isWeapon(item)) return;
        WeaponType type = WeaponData.getWeaponType(item);
        if (type == null) return;

        Action action = event.getAction();
        if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            stopAutoFire(player.getUniqueId());
            return;
        }
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        // 枪不参与方块交互
        event.setCancelled(true);

        if (WeaponData.isReloading(item)) {
            player.sendActionBar("§c正在换弹，无法射击");
            return;
        }
        boolean fired = tryShoot(player, item, type);
        if (type.isAutoFire() && (fired || WeaponData.getCurrentAmmo(item) > 0)) {
            startAutoFire(player, type);
        }
    }

    /** 尝试开一枪，成功返回 true。 */
    private boolean tryShoot(Player player, ItemStack item, WeaponType type) {
        long now = System.currentTimeMillis();
        if (now - WeaponData.getLastShotTime(item) < type.getCooldownMillis()) return false;

        int ammo = WeaponData.getCurrentAmmo(item);
        if (ammo <= 0) {
            player.sendActionBar("§c弹药耗尽，按 F 换弹");
            player.playSound(player.getLocation(), Sound.BLOCK_STONE_BUTTON_CLICK_OFF, 1.0f, 2.0f);
            stopAutoFire(player.getUniqueId());
            return false;
        }

        markShooter(player);
        ShootingMechanic.shoot(plugin, player, type);
        WeaponData.setCurrentAmmo(item, ammo - 1);
        WeaponData.setLastShotTime(item, now);
        WeaponData.refreshLore(item);
        return true;
    }

    private void startAutoFire(Player player, WeaponType type) {
        UUID id = player.getUniqueId();
        if (autoFireTasks.containsKey(id)) return;
        long period = Math.max(1, type.getCooldownTicks());
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            Player online = Bukkit.getPlayer(id);
            if (online == null || !online.isOnline()) {
                stopAutoFire(id);
                return;
            }
            ItemStack hand = online.getInventory().getItemInMainHand();
            WeaponType handType = WeaponData.getWeaponType(hand);
            if (handType == null || !handType.isAutoFire() || WeaponData.isReloading(hand)
                    || WeaponData.getCurrentAmmo(hand) <= 0) {
                stopAutoFire(id);
                return;
            }
            tryShoot(online, hand, handType);
        }, 1L, period);
        autoFireTasks.put(id, task);
    }

    private void stopAutoFire(UUID id) {
        BukkitTask task = autoFireTasks.remove(id);
        if (task != null) task.cancel();
    }

    // ---------- 换弹 ----------

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        ItemStack mainHand = event.getMainHandItem();
        if (!WeaponData.isWeapon(mainHand)) return;
        event.setCancelled(true);
        stopAutoFire(player.getUniqueId());
        if (!WeaponData.isReloading(mainHand)) {
            ReloadingMechanic.startReload(plugin, player, mainHand);
        }
    }

    // ---------- 状态清理 ----------

    @EventHandler
    public void onItemHeld(PlayerItemHeldEvent event) {
        stopAutoFire(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        stopAutoFire(event.getPlayer().getUniqueId());
        RECENT_SHOOTERS.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        stopAutoFire(event.getEntity().getUniqueId());
    }

    // ---------- 动作栏 ----------

    private void startActionBarUpdater() {
        actionBarTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                ItemStack item = player.getInventory().getItemInMainHand();
                if (!WeaponData.isWeapon(item)) continue;
                WeaponType type = WeaponData.getWeaponType(item);
                if (type == null) continue;
                int ammo = WeaponData.getCurrentAmmo(item);
                int magazine = WeaponData.getMagazineSize(item);
                String state = WeaponData.isReloading(item) ? " §e换弹中" : "";
                player.sendActionBar("§eAMMO §c[" + ammo + "/" + magazine + "] §7" + type.getChineseName() + state);
            }
        }, 0L, 5L);
    }
}
