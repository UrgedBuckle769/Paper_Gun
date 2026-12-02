package com.papergun;

import java.util.Locale;

public enum WeaponType {
    PISTOL("手枪", 8, 100, 1, false, 4.0, 40),
    REVOLVER("左轮", 6, 200, 1, false, 6.0, 60),
    RIFLE("步枪", 10, 150, 1, false, 5.0, 50),
    ASSAULT_RIFLE("突击步枪", 30, 80, 1, true, 4.5, 70),
    SNIPER_RIFLE("狙击步枪", 5, 500, 1, false, 15.0, 80),
    SHOTGUN("霰弹枪", 8, 300, 5, false, 3.0, 90),
    RPG("火箭筒", 1, 600, 1, false, 20.0, 60);

    private final String chineseName;
    private final int defaultMagazineSize;
    private final int cooldownTicks;
    private final int pelletCount;
    private final boolean autoFire;
    private final double damage;
    private final int reloadTicks;

    WeaponType(String chineseName, int defaultMagazineSize, int cooldownTicks, int pelletCount,
               boolean autoFire, double damage, int reloadTicks) {
        this.chineseName = chineseName;
        this.defaultMagazineSize = defaultMagazineSize;
        this.cooldownTicks = cooldownTicks;
        this.pelletCount = pelletCount;
        this.autoFire = autoFire;
        this.damage = damage;
        this.reloadTicks = reloadTicks;
    }

    public String getChineseName() { return chineseName; }
    public int getDefaultMagazineSize() { return defaultMagazineSize; }
    public int getCooldownTicks() { return cooldownTicks; }
    public int getPelletCount() { return pelletCount; }
    public boolean isAutoFire() { return autoFire; }
    public double getDamage() { return damage; }
    public int getReloadTicks() { return reloadTicks; }
    public long getCooldownMillis() { return cooldownTicks * 50L; }

    /** 大小写不敏感，支持 enum 名（assault_rifle）、空格写法和中文名。 */
    public static WeaponType fromString(String input) {
        if (input == null) return null;
        String raw = input.trim();
        if (raw.isEmpty()) return null;
        String normalized = raw.toLowerCase(Locale.ROOT).replace(" ", "_").replace("-", "_");
        for (WeaponType type : values()) {
            if (type.name().toLowerCase(Locale.ROOT).equals(normalized)) return type;
            if (type.name().toLowerCase(Locale.ROOT).replace("_", "").equals(normalized.replace("_", ""))) return type;
            if (type.chineseName.equals(raw)) return type;
        }
        return null;
    }
}
