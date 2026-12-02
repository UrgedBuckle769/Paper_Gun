package com.papergun;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PaperGunCommand implements CommandExecutor, TabCompleter {

    private final PaperGunPlugin plugin;

    public PaperGunCommand(PaperGunPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            if (args.length > 0 && args[0].equalsIgnoreCase("ceinfo")) {
                handleCeInfo(sender, args.length > 1 ? args[1] : null);
            } else {
                sender.sendMessage("§c该命令只能由玩家执行。");
            }
            return true;
        }
        if (args.length == 0) {
            sendUsage(player);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "setweapon" -> handleSetWeapon(player, args);
            case "setceweapon" -> handleSetCEWeapon(player, args);
            case "ceinfo" -> handleCeInfo(player, args.length > 1 ? args[1] : null);
            case "listguns" -> handleListGuns(player);
            case "delgun" -> handleDelGun(player, args);
            case "addrpg" -> handleAddRPG(player, args);
            case "reload" -> handleReload(player);
            default -> player.sendMessage("§c未知子命令，输入 /papergun 查看帮助。");
        }
        return true;
    }

    private void sendUsage(Player player) {
        player.sendMessage("§6PaperGun §7v" + plugin.getDescription().getVersion());
        player.sendMessage("§7/papergun setweapon <类型> <弹匣> §8- 给手持物品配置武器");
        player.sendMessage("§7/papergun setceweapon <类型> <弹匣> §8- 把手持的 CraftEngine 物品设为武器");
        player.sendMessage("§7/papergun setceweapon <craftengine:id> <类型> <弹匣> §8- 手动指定 ID 注册");
        player.sendMessage("§7/papergun ceinfo [id] §8- 查看 CraftEngine 接入状态（可验证某个物品 ID）");
        player.sendMessage("§7/papergun listguns §8- 列出配置");
        player.sendMessage("§7/papergun delgun <id> §8- 删除配置");
        player.sendMessage("§7/papergun addrpg <弹匣> §8- 把手持物品设为火箭筒");
        player.sendMessage("§7/papergun reload §8- 重新读取 guns.yml");
        player.sendMessage("§7类型: §epistol, revolver, rifle, assault_rifle, sniper_rifle, shotgun, rpg §7(也支持中文)");
    }

    private void handleSetWeapon(Player player, String[] args) {
        if (args.length < 3) {
            player.sendMessage("§e用法: /papergun setweapon <类型> <弹匣>");
            return;
        }
        WeaponType type = WeaponType.fromString(args[1]);
        if (type == null) {
            player.sendMessage("§c未知类型: " + args[1]);
            return;
        }
        int magazine = parseMagazine(player, args[2]);
        if (magazine < 0) return;

        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.isEmpty()) {
            player.sendMessage("§c请手持一个物品。");
            return;
        }
        if (WeaponData.setWeapon(item, type, magazine)) {
            player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
            player.sendMessage("§a已设置为 " + type.getChineseName() + "，弹匣 " + magazine);
        }
    }

    private void handleSetCEWeapon(Player player, String[] args) {
        if (args.length < 3 || args.length > 4) {
            player.sendMessage("§e用法: /papergun setceweapon <类型> <弹匣>");
            player.sendMessage("§e或: /papergun setceweapon <craftengine:id> <类型> <弹匣>");
            return;
        }

        String craftEngineId;
        WeaponType type;
        int magazine;
        if (args.length == 3) {
            // 省略 ID：从手持物品用 CraftEngine 官方 API 读取
            ItemStack item = player.getInventory().getItemInMainHand();
            if (item.isEmpty()) {
                player.sendMessage("§c请手持一个 CraftEngine 物品，或手动指定 ID。");
                return;
            }
            craftEngineId = CraftEngineSupport.detectId(item);
            if (craftEngineId == null) {
                player.sendMessage("§c识别不出这个物品的 CraftEngine ID。");
                player.sendMessage("§7请确认它是 CraftEngine 自定义物品，或用 §e/papergun setceweapon <id> <类型> <弹匣> §7手动指定。");
                player.sendMessage("§7当前识别方式: " + CraftEngineSupport.statusLine());
                return;
            }
            type = WeaponType.fromString(args[1]);
            if (type == null) {
                player.sendMessage("§c未知类型: " + args[1]);
                return;
            }
            magazine = parseMagazine(player, args[2]);
            if (magazine < 0) return;
        } else {
            craftEngineId = args[1];
            type = WeaponType.fromString(args[2]);
            if (type == null) {
                player.sendMessage("§c未知类型: " + args[2]);
                return;
            }
            magazine = parseMagazine(player, args[3]);
            if (magazine < 0) return;
        }

        Boolean exists = CraftEngineSupport.itemExists(craftEngineId);
        if (Boolean.FALSE.equals(exists)) {
            player.sendMessage("§e警告: CraftEngine 里没有找到物品 §f" + craftEngineId + "§e，配置仍已保存。");
            player.sendMessage("§7请检查 ID 拼写；CraftEngine 物品 ID 形如 §fnamespace:id§7。");
        }

        WeaponData.registerGunConfig(craftEngineId, type, magazine);
        player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        player.sendMessage("§a已注册 " + craftEngineId + " → " + type.getChineseName() + "，弹匣 " + magazine);
        player.sendMessage("§7玩家拿到该 CraftEngine 物品时会自动套用配置。");
    }

    private void handleCeInfo(CommandSender sender, String probeId) {
        sender.sendMessage("§6=== CraftEngine 接入状态 ===");
        sender.sendMessage("§7识别方式: §f" + CraftEngineSupport.statusLine());
        sender.sendMessage("§7官方 API: " + (CraftEngineSupport.isApiReady() ? "§a已启用" : "§c不可用"));
        if (CraftEngineSupport.isApiBroken()) {
            sender.sendMessage("§7提示: API 调用抛过异常，本运行期已回退到 PDC / lore。重启服务器可重试。");
        }
        sender.sendMessage("§7已加载物品数: §f" + CraftEngineSupport.loadedItemCount());
        List<String> samples = CraftEngineSupport.sampleIds(5);
        if (!samples.isEmpty()) {
            sender.sendMessage("§7示例 ID: §f" + String.join("§7, §f", samples));
        }

        if (probeId != null && !probeId.isBlank()) {
            ItemStack built = CraftEngineSupport.buildItem(probeId);
            if (built == null) {
                sender.sendMessage("§7ID 探测: §c无法构建物品 " + probeId + "（不存在或 API 不可用）");
            } else {
                String detected = CraftEngineSupport.detectId(built);
                sender.sendMessage("§7ID 探测: §f" + probeId + " §7→ 构建成功，识别为 "
                        + (detected == null ? "§c未识别" : (detected.equals(probeId) ? "§a" + detected + "（一致）" : "§e" + detected)));
            }
        }

        if (!(sender instanceof Player player)) {
            // 控制台：用一张纸做探测，验证 CraftEngine API 调用链不会抛异常
            String probe = CraftEngineSupport.detectId(new ItemStack(org.bukkit.Material.PAPER));
            sender.sendMessage("§7普通物品探测: " + (probe == null ? "§a未识别（符合预期，未抛异常）" : "§e识别为 " + probe));
            return;
        }
        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.isEmpty()) {
            player.sendMessage("§7手持物品: §8（空）");
            return;
        }
        String id = CraftEngineSupport.detectId(item);
        player.sendMessage("§7手持物品 ID: " + (id == null ? "§8未识别" : "§f" + id));
        if (id != null) {
            WeaponData.GunConfig config = WeaponData.getGunConfig(id);
            player.sendMessage("§7枪械配置: " + (config == null ? "§8无" :
                    "§e" + config.weaponType().getChineseName() + " §7弹匣 §e" + config.magazineSize()));
        }
    }

    private void handleAddRPG(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§e用法: /papergun addrpg <弹匣>");
            return;
        }
        int magazine = parseMagazine(player, args[1]);
        if (magazine < 0) return;
        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.isEmpty()) {
            player.sendMessage("§c请手持一个物品。");
            return;
        }
        if (WeaponData.setWeapon(item, WeaponType.RPG, magazine)) {
            player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
            player.sendMessage("§a已设置为火箭筒，弹匣 " + magazine + "（爆炸不破坏方块）");
        }
    }

    private void handleListGuns(Player player) {
        if (WeaponData.gunConfigCount() == 0) {
            player.sendMessage("§c还没有注册任何枪械配置。");
            return;
        }
        player.sendMessage("§a=== PaperGun 配置 (" + WeaponData.gunConfigCount() + ") ===");
        for (WeaponData.GunConfig config : WeaponData.getAllGunConfigs()) {
            player.sendMessage("§7- §e" + config.craftEngineId() + " §7→ §6"
                    + config.weaponType().getChineseName() + " §7弹匣 §e" + config.magazineSize());
        }
    }

    private void handleDelGun(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§e用法: /papergun delgun <craftengine:id>");
            return;
        }
        WeaponData.GunConfig removed = WeaponData.removeGunConfig(args[1]);
        if (removed == null) {
            player.sendMessage("§c没有找到该配置: " + args[1]);
            return;
        }
        player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.0f);
        player.sendMessage("§a已删除配置: " + args[1]);
    }

    private void handleReload(Player player) {
        WeaponData.loadAll();
        player.sendMessage("§a已重新读取 guns.yml，共 " + WeaponData.gunConfigCount() + " 条配置。");
    }

    private int parseMagazine(Player player, String raw) {
        try {
            int value = Integer.parseInt(raw);
            if (value <= 0) {
                player.sendMessage("§c弹匣容量必须大于 0。");
                return -1;
            }
            return value;
        } catch (NumberFormatException e) {
            player.sendMessage("§c弹匣容量必须是数字: " + raw);
            return -1;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        List<String> completions = new ArrayList<>();
        if (args.length == 1) {
            completions.addAll(List.of("setweapon", "setceweapon", "ceinfo", "listguns", "delgun", "addrpg", "reload"));
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("setweapon") || sub.equals("setceweapon")) {
                addTypes(completions);
            } else if (sub.equals("ceinfo")) {
                completions.addAll(CraftEngineSupport.sampleIds(20));
            } else if (sub.equals("delgun")) {
                for (WeaponData.GunConfig config : WeaponData.getAllGunConfigs()) {
                    completions.add(config.craftEngineId());
                }
            }
        } else if (args.length == 3) {
            if (args[0].equalsIgnoreCase("setceweapon")) {
                addTypes(completions);
                completions.addAll(List.of("1", "5", "8", "10", "15", "30"));
            }
        } else if (args.length == 4 && args[0].equalsIgnoreCase("setceweapon")) {
            completions.addAll(List.of("1", "5", "8", "10", "15", "30"));
        }
        return completions;
    }

    private void addTypes(List<String> completions) {
        for (WeaponType type : WeaponType.values()) {
            completions.add(type.name().toLowerCase(Locale.ROOT));
        }
    }
}
