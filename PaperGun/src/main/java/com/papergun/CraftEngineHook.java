package com.papergun;

import net.momirealms.craftengine.bukkit.api.CraftEngineItems;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.inventory.ItemStack;

/**
 * CraftEngine 官方 API 的薄封装。
 * <p>
 * 该类持有对 CraftEngine 类的静态引用，<b>只能在确认 CraftEngine 已安装并被加载时</b>首次触碰，
 * 否则 JVM 会抛 {@link NoClassDefFoundError}。所有调用点都经过 {@link CraftEngineSupport} 的
 * try/catch 保护。
 */
final class CraftEngineHook {

    private CraftEngineHook() {
    }

    static int loadedItemCount() {
        return CraftEngineItems.loadedItems().size();
    }

    static String customItemId(ItemStack item) {
        Key key = CraftEngineItems.getCustomItemId(item);
        return key == null ? null : key.toString();
    }

    static boolean exists(String id) {
        return CraftEngineItems.byId(id) != null;
    }

    static org.bukkit.inventory.ItemStack buildItem(String id) {
        net.momirealms.craftengine.bukkit.item.BukkitItemDefinition definition = CraftEngineItems.byId(id);
        return definition == null ? null : definition.buildBukkitItem();
    }

    static java.util.List<String> loadedIds() {
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (Key key : CraftEngineItems.loadedItems().keySet()) {
            ids.add(String.valueOf(key));
        }
        return ids;
    }
}
