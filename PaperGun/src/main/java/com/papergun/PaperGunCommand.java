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
            sender.sendMessage("§c该命令只能由玩家执行。");
            return true;
        }
        if (args.length == 0) {
            sendUsage(player);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "setweapon" -> handleSetWeapon(player, args);
            case "setceweapon" -> handleSetCEWeapon(player, args);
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
        player.sendMessage("§7/papergun setceweapon <craftengine:id> <类型> <弹匣> §8- 注册 CraftEngine 武器");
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
        if (args.length < 4) {
            player.sendMessage("§e用法: /papergun setceweapon <craftengine:id> <类型> <弹匣>");
            return;
        }
        WeaponType type = WeaponType.fromString(args[2]);
        if (type == null) {
            player.sendMessage("§c未知类型: " + args[2]);
            return;
        }
        int magazine = parseMagazine(player, args[3]);
        if (magazine < 0) return;

        String craftEngineId = args[1];
        WeaponData.registerGunConfig(craftEngineId, type, magazine);
        player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        player.sendMessage("§a已注册 " + craftEngineId + " → " + type.getChineseName() + "，弹匣 " + magazine);
        player.sendMessage("§7玩家拿到该 CraftEngine 物品时会自动套用配置。");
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
            completions.addAll(List.of("setweapon", "setceweapon", "listguns", "delgun", "addrpg", "reload"));
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("setweapon") || sub.equals("setceweapon")) {
                addTypes(completions);
            } else if (sub.equals("delgun")) {
                for (WeaponData.GunConfig config : WeaponData.getAllGunConfigs()) {
                    completions.add(config.craftEngineId());
                }
            }
        } else if (args.length == 3) {
            if (args[0].equalsIgnoreCase("setceweapon")) addTypes(completions);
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
