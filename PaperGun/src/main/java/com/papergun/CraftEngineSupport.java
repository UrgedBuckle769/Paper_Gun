package com.papergun;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.util.List;

/**
 * CraftEngine 物品识别入口。
 *
 * <p>优先调用 CraftEngine 官方 API（{@code net.momirealms.craftengine.bukkit.api.CraftEngineItems}）
 * 读取物品真实的 {@code namespace:id}；当服务端没装 CraftEngine、API 版本不兼容或调用抛错时，
 * 自动回退到旧的识别方式：先看物品 PDC 里的 {@code papergun:craftengine_id}，再看 lore 中的
 * {@code craftengine:id:xxx} 标记。
 *
 * <p>CraftEngine 只声明为 plugin.yml 的 {@code softdepend}，没装时 {@link CraftEngineHook} 不会被加载。
 */
public final class CraftEngineSupport {

    private static final String LORE_MARKER = "craftengine:id:";

    private static Plugin plugin;
    private static volatile boolean apiReady;
    private static volatile boolean apiBroken;
    private static volatile int loadedItems;

    private CraftEngineSupport() {
    }

    public static void init(Plugin owner) {
        plugin = owner;
        apiReady = false;
        apiBroken = false;
        loadedItems = 0;

        Plugin craftEngine = Bukkit.getPluginManager().getPlugin("CraftEngine");
        if (craftEngine == null || !craftEngine.isEnabled()) {
            log("未检测到 CraftEngine，使用 PDC / lore 兜底识别物品。");
            return;
        }
        try {
            loadedItems = CraftEngineHook.loadedItemCount();
            apiReady = true;
            log("已接入 CraftEngine 官方 API（物品可能仍在异步加载中，当前 " + loadedItems + " 个）");
        } catch (Throwable t) {
            apiBroken = true;
            log("CraftEngine 官方 API 初始化失败，回退到 PDC / lore 识别："
                    + t.getClass().getSimpleName() + ": " + t.getMessage());
        }
    }

    public static boolean isApiReady() {
        return apiReady;
    }

    public static boolean isApiBroken() {
        return apiBroken;
    }

    /**
     * 当前已加载的自定义物品数量。CraftEngine 的物品可能异步加载，因此每次都实时查询；
     * API 不可用或调用失败时返回最后一次已知值。
     */
    public static int loadedItemCount() {
        if (!apiReady) return loadedItems;
        try {
            loadedItems = CraftEngineHook.loadedItemCount();
            return loadedItems;
        } catch (Throwable t) {
            apiReady = false;
            apiBroken = true;
            log("读取 CraftEngine 物品数量失败，回退到 PDC / lore：" + t);
            return loadedItems;
        }
    }

    public static String statusLine() {
        if (apiReady) return "官方 API（已加载 " + loadedItemCount() + " 个物品）";
        if (apiBroken) return "官方 API 调用失败，已回退 PDC / lore";
        return "未安装 CraftEngine，使用 PDC / lore";
    }

    /**
     * 解析物品对应的 CraftEngine 物品 ID（形如 {@code namespace:id}），识别不出返回 null。
     */
    public static String detectId(ItemStack item) {
        if (item == null || item.isEmpty()) return null;

        if (apiReady) {
            try {
                String id = CraftEngineHook.customItemId(item);
                if (id != null && !id.isBlank()) return id;
            } catch (Throwable t) {
                apiReady = false;
                apiBroken = true;
                log("调用 CraftEngine API 失败，本运行期内改用 PDC / lore 识别："
                        + t.getClass().getSimpleName() + ": " + t.getMessage());
            }
        }

        String fromPdc = WeaponData.getCraftEngineId(item);
        if (fromPdc != null && !fromPdc.isBlank()) return fromPdc;

        return loreId(item);
    }

    /**
     * 判断某个 CraftEngine 物品 ID 是否存在。返回 {@code null} 表示无法确认（API 不可用）。
     */
    public static Boolean itemExists(String id) {
        if (!apiReady || id == null || id.isBlank()) return null;
        try {
            return CraftEngineHook.exists(id);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 列出最多 {@code limit} 个已加载的 CraftEngine 物品 ID，用于命令提示；API 不可用时返回空列表。
     */
    public static List<String> sampleIds(int limit) {
        if (!apiReady || limit <= 0) return List.of();
        try {
            List<String> ids = CraftEngineHook.loadedIds();
            if (ids.size() <= limit) return ids;
            return ids.subList(0, limit);
        } catch (Throwable t) {
            return List.of();
        }
    }

    /**
     * 按 ID 构建一个真实的 CraftEngine 物品堆，用于诊断；失败或 API 不可用时返回 null。
     */
    public static ItemStack buildItem(String id) {
        if (!apiReady || id == null || id.isBlank()) return null;
        try {
            return CraftEngineHook.buildItem(id);
        } catch (Throwable t) {
            return null;
        }
    }

    private static String loreId(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null || !meta.hasLore()) return null;
        List<String> lore = meta.getLore();
        if (lore == null) return null;
        for (String line : lore) {
            if (line == null) continue;
            int index = line.indexOf(LORE_MARKER);
            if (index < 0) continue;
            String rest = line.substring(index + LORE_MARKER.length()).trim();
            if (rest.isEmpty()) continue;
            return rest.split("\\s+")[0];
        }
        return null;
    }

    private static void log(String message) {
        if (plugin != null) plugin.getLogger().info(message);
    }
}
