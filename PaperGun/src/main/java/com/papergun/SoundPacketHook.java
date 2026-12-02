package com.papergun;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * 可选的 ProtocolLib 音效钩子：把火箭筒的爆炸声对其他玩家替换成 "远处" 版本。
 * 只有服务器装了 ProtocolLib 才会加载本类，缺失时由 WeaponListener 捕获类加载错误。
 */
public final class SoundPacketHook {

    private static PacketAdapter adapter;

    private SoundPacketHook() {
    }

    public static synchronized void register(PaperGunPlugin plugin) {
        if (adapter != null) return;
        adapter = new PacketAdapter(plugin, ListenerPriority.NORMAL, PacketType.Play.Server.NAMED_SOUND_EFFECT) {
            @Override
            public void onPacketSending(PacketEvent event) {
                try {
                    String sound = event.getPacket().getStrings().read(0);
                    if (!"minecraft:entity.firework_rocket.blast".equals(sound)) return;
                    Player receiver = event.getPlayer();
                    Player shooter = null;
                    for (Player online : Bukkit.getOnlinePlayers()) {
                        if (WeaponListener.wasRecentShooter(online.getUniqueId())) {
                            shooter = online;
                            break;
                        }
                    }
                    if (shooter == null || receiver.getUniqueId().equals(shooter.getUniqueId())) return;
                    event.getPacket().getStrings().write(0, "minecraft:entity.firework_rocket.blast_far");
                } catch (Throwable ignored) {
                    // 协议结构变化时不影响主流程
                }
            }
        };
        ProtocolLibrary.getProtocolManager().addPacketListener(adapter);
    }

    public static synchronized void unregister() {
        if (adapter == null) return;
        ProtocolLibrary.getProtocolManager().removePacketListener(adapter);
        adapter = null;
    }
}
