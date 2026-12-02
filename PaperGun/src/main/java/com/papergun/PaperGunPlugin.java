package com.papergun;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public class PaperGunPlugin extends JavaPlugin {

    private static PaperGunPlugin instance;
    private WeaponListener weaponListener;

    @Override
    public void onEnable() {
        instance = this;

        WeaponData.init(this);

        PaperGunCommand command = new PaperGunCommand(this);
        PluginCommand papergun = getCommand("papergun");
        if (papergun != null) {
            papergun.setExecutor(command);
            papergun.setTabCompleter(command);
        } else {
            getLogger().severe("plugin.yml 中缺少 papergun 命令定义，命令不可用！");
        }

        weaponListener = new WeaponListener(this);
        getServer().getPluginManager().registerEvents(weaponListener, this);
        getServer().getPluginManager().registerEvents(new CraftEngineListener(this), this);

        getLogger().info("PaperGun 已启用（Paper/Purpur 1.21.x）");
        getLogger().info("使用 /papergun setweapon <类型> <弹匣容量> 给手持物品配置武器");
        getLogger().info("使用 /papergun setceweapon <craftengine:id:xxx> <类型> <弹匣容量> 注册 CraftEngine 武器");
        getLogger().info("支持类型: pistol, revolver, rifle, assault_rifle, sniper_rifle, shotgun, rpg");
    }

    @Override
    public void onDisable() {
        if (weaponListener != null) {
            weaponListener.shutdown();
        }
        WeaponData.saveAll();
        getLogger().info("PaperGun 已禁用。");
    }

    public static PaperGunPlugin getInstance() {
        return instance;
    }
}
