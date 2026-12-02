package com.papergun;

import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class WeaponData {

    private static Plugin plugin;
    private static File configFile;

    private static NamespacedKey weaponTypeKey;
    private static NamespacedKey magazineSizeKey;
    private static NamespacedKey currentAmmoKey;
    private static NamespacedKey lastShotTimeKey;
    private static NamespacedKey isReloadingKey;
    private static NamespacedKey craftEngineIdKey;

    private static final Map<String, GunConfig> GUN_CONFIGS = new ConcurrentHashMap<>();

    public record GunConfig(String craftEngineId, WeaponType weaponType, int magazineSize) {}

    private WeaponData() {
    }

    public static void init(Plugin owner) {
        plugin = owner;
        weaponTypeKey = new NamespacedKey(owner, "weapon_type");
        magazineSizeKey = new NamespacedKey(owner, "magazine_size");
        currentAmmoKey = new NamespacedKey(owner, "current_ammo");
        lastShotTimeKey = new NamespacedKey(owner, "last_shot_time");
        isReloadingKey = new NamespacedKey(owner, "is_reloading");
        craftEngineIdKey = new NamespacedKey(owner, "craftengine_id");
        configFile = new File(owner.getDataFolder(), "guns.yml");
        loadAll();
    }

    // ---------- ItemStack PDC 读写 ----------

    private static void write(ItemStack item, Consumer<ItemMeta> mutator) {
        if (item == null || item.isEmpty()) return;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        mutator.accept(meta);
        item.setItemMeta(meta);
    }

    public static boolean isWeapon(ItemStack item) {
        if (item == null || item.isEmpty() || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(weaponTypeKey, PersistentDataType.STRING);
    }

    public static WeaponType getWeaponType(ItemStack item) {
        if (!isWeapon(item)) return null;
        return WeaponType.fromString(item.getItemMeta().getPersistentDataContainer().get(weaponTypeKey, PersistentDataType.STRING));
    }

    public static int getMagazineSize(ItemStack item) {
        if (!isWeapon(item)) return 0;
        Integer size = item.getItemMeta().getPersistentDataContainer().get(magazineSizeKey, PersistentDataType.INTEGER);
        return size == null ? 0 : size;
    }

    public static int getCurrentAmmo(ItemStack item) {
        if (!isWeapon(item)) return 0;
        Integer ammo = item.getItemMeta().getPersistentDataContainer().get(currentAmmoKey, PersistentDataType.INTEGER);
        return ammo == null ? 0 : ammo;
    }

    public static void setCurrentAmmo(ItemStack item, int ammo) {
        write(item, meta -> meta.getPersistentDataContainer().set(currentAmmoKey, PersistentDataType.INTEGER, Math.max(0, ammo)));
    }

    public static long getLastShotTime(ItemStack item) {
        if (!isWeapon(item)) return 0L;
        Long time = item.getItemMeta().getPersistentDataContainer().get(lastShotTimeKey, PersistentDataType.LONG);
        return time == null ? 0L : time;
    }

    public static void setLastShotTime(ItemStack item, long time) {
        write(item, meta -> meta.getPersistentDataContainer().set(lastShotTimeKey, PersistentDataType.LONG, time));
    }

    public static boolean isReloading(ItemStack item) {
        if (!isWeapon(item)) return false;
        Boolean reloading = item.getItemMeta().getPersistentDataContainer().get(isReloadingKey, PersistentDataType.BOOLEAN);
        return reloading != null && reloading;
    }

    public static void setReloading(ItemStack item, boolean reloading) {
        write(item, meta -> meta.getPersistentDataContainer().set(isReloadingKey, PersistentDataType.BOOLEAN, reloading));
    }

    public static String getCraftEngineId(ItemStack item) {
        if (item == null || item.isEmpty() || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(craftEngineIdKey, PersistentDataType.STRING);
    }

    public static void setCraftEngineId(ItemStack item, String id) {
        write(item, meta -> meta.getPersistentDataContainer().set(craftEngineIdKey, PersistentDataType.STRING, id));
    }

    // ---------- Lore ----------

    public static void refreshLore(ItemStack item) {
        if (!isWeapon(item)) return;
        WeaponType type = getWeaponType(item);
        if (type == null) return;
        int magazine = getMagazineSize(item);
        int ammo = getCurrentAmmo(item);
        boolean reloading = isReloading(item);
        write(item, meta -> meta.setLore(buildLore(type, magazine, ammo, reloading)));
    }

    public static List<String> buildLore(WeaponType type, int magazine, int ammo, boolean reloading) {
        List<String> lore = new ArrayList<>();
        lore.add("§7类型：" + type.getChineseName());
        lore.add("§7弹匣容量：§e" + magazine);
        lore.add("§7当前弹药：§e" + ammo + "/" + magazine);
        lore.add("§7冷却时间：§e" + (type.getCooldownTicks() / 20.0) + "秒");
        lore.add("§7伤害：§e" + type.getDamage() + (type.getPelletCount() > 1 ? " §7/弹丸" : ""));
        if (type.isAutoFire()) lore.add("§a自动武器");
        if (reloading) lore.add("§e正在换弹...");
        return lore;
    }

    // ---------- 武器标记 ----------

    public static boolean setWeapon(ItemStack item, WeaponType type, int magazineSize, String craftEngineId) {
        if (item == null || item.isEmpty() || type == null) return false;
        int magazine = Math.max(1, magazineSize);
        write(item, meta -> {
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(weaponTypeKey, PersistentDataType.STRING, type.name());
            pdc.set(magazineSizeKey, PersistentDataType.INTEGER, magazine);
            pdc.set(currentAmmoKey, PersistentDataType.INTEGER, magazine);
            pdc.set(lastShotTimeKey, PersistentDataType.LONG, 0L);
            pdc.set(isReloadingKey, PersistentDataType.BOOLEAN, false);
            if (craftEngineId != null && !craftEngineId.isBlank()) {
                pdc.set(craftEngineIdKey, PersistentDataType.STRING, craftEngineId);
            }
            meta.setLore(buildLore(type, magazine, magazine, false));
        });
        return true;
    }

    public static boolean setWeapon(ItemStack item, WeaponType type, int magazineSize) {
        return setWeapon(item, type, magazineSize, null);
    }

    public static boolean applyGunConfigToItem(ItemStack item, GunConfig config) {
        if (item == null || config == null) return false;
        return setWeapon(item, config.weaponType(), config.magazineSize(), config.craftEngineId());
    }

    // ---------- 配置持久化 ----------

    public static void registerGunConfig(String craftEngineId, WeaponType type, int magazineSize) {
        if (craftEngineId == null || craftEngineId.isBlank() || type == null) return;
        GUN_CONFIGS.put(craftEngineId, new GunConfig(craftEngineId, type, Math.max(1, magazineSize)));
        saveAll();
    }

    public static GunConfig removeGunConfig(String craftEngineId) {
        GunConfig removed = GUN_CONFIGS.remove(craftEngineId);
        if (removed != null) saveAll();
        return removed;
    }

    public static GunConfig getGunConfig(String craftEngineId) {
        return craftEngineId == null ? null : GUN_CONFIGS.get(craftEngineId);
    }

    public static Collection<GunConfig> getAllGunConfigs() {
        return GUN_CONFIGS.values();
    }

    public static int gunConfigCount() {
        return GUN_CONFIGS.size();
    }

    public static void saveAll() {
        if (configFile == null) return;
        YamlConfiguration yaml = new YamlConfiguration();
        List<Map<String, Object>> list = new ArrayList<>();
        for (GunConfig config : GUN_CONFIGS.values()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", config.craftEngineId());
            entry.put("type", config.weaponType().name());
            entry.put("magazine", config.magazineSize());
            list.add(entry);
        }
        yaml.set("guns", list);
        try {
            File parent = configFile.getParentFile();
            if (parent != null) parent.mkdirs();
            yaml.save(configFile);
        } catch (IOException e) {
            if (plugin != null) plugin.getLogger().warning("保存 guns.yml 失败：" + e.getMessage());
        }
    }

    public static void loadAll() {
        GUN_CONFIGS.clear();
        if (configFile == null || !configFile.exists()) {
            saveAll();
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(configFile);
        for (Map<?, ?> entry : yaml.getMapList("guns")) {
            Object id = entry.get("id");
            Object type = entry.get("type");
            Object magazine = entry.get("magazine");
            if (id == null || type == null || magazine == null) continue;
            WeaponType weaponType = WeaponType.fromString(String.valueOf(type));
            if (weaponType == null) {
                if (plugin != null) plugin.getLogger().warning("guns.yml 中存在未知武器类型：" + type + "（id=" + id + "）");
                continue;
            }
            int magazineSize;
            try {
                magazineSize = magazine instanceof Number number ? number.intValue() : Integer.parseInt(String.valueOf(magazine));
            } catch (NumberFormatException e) {
                continue;
            }
            GUN_CONFIGS.put(String.valueOf(id), new GunConfig(String.valueOf(id), weaponType, Math.max(1, magazineSize)));
        }
    }
}
