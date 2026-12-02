package com.papergun;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class ShootingMechanic {

    private static final double MAX_RANGE = 100.0;
    private static final double RPG_RADIUS = 6.0;
    private static final double RPG_DAMAGE = 20.0;
    private static final int RPG_MAX_STEPS = 200;

    private ShootingMechanic() {
    }

    public static void shoot(PaperGunPlugin plugin, Player player, WeaponType type) {
        World world = player.getWorld();
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection();

        world.playSound(eye, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.0f, 1.0f);

        if (type == WeaponType.RPG) {
            launchRPG(plugin, player, eye.clone(), direction.clone());
            return;
        }

        world.spawnParticle(Particle.FLAME, eye.clone().add(direction.clone().multiply(1.2)),
                8, 0.08, 0.08, 0.08, 0.02);

        int pellets = Math.max(1, type.getPelletCount());
        for (int i = 0; i < pellets; i++) {
            Vector ray = pellets > 1 ? spread(direction, 0.08) : direction.clone();
            fireRay(world, player, type, eye.clone(), ray);
        }
    }

    private static Vector spread(Vector direction, double amount) {
        return direction.clone().add(new Vector(
                (Math.random() - 0.5) * amount,
                (Math.random() - 0.5) * amount,
                (Math.random() - 0.5) * amount
        )).normalize();
    }

    private static void fireRay(World world, Player shooter, WeaponType type, Location eye, Vector direction) {
        RayTraceResult entityHit = world.rayTraceEntities(eye, direction, MAX_RANGE, 0.4,
                entity -> !entity.equals(shooter) && entity instanceof LivingEntity);
        RayTraceResult blockHit = world.rayTraceBlocks(eye, direction, MAX_RANGE,
                org.bukkit.FluidCollisionMode.NEVER, true);

        double entityDistance = Double.MAX_VALUE;
        if (entityHit != null && entityHit.getHitEntity() != null) {
            entityDistance = eye.distance(entityHit.getHitPosition().toLocation(world));
        }
        double blockDistance = Double.MAX_VALUE;
        if (blockHit != null && blockHit.getHitBlock() != null) {
            blockDistance = eye.distance(blockHit.getHitPosition().toLocation(world));
        }

        if (entityHit != null && entityHit.getHitEntity() instanceof LivingEntity target && entityDistance <= blockDistance) {
            double damage = type.getDamage();
            if (type == WeaponType.SNIPER_RIFLE && isHeadshot(entityHit.getHitPosition(), target)) {
                damage *= 2.5;
            }
            DamageSource source = DamageSource.builder(DamageType.PLAYER_ATTACK)
                    .withCausingEntity(shooter)
                    .withDirectEntity(shooter)
                    .withDamageLocation(entityHit.getHitPosition().toLocation(world))
                    .build();
            target.damage(damage, source);
            world.spawnParticle(Particle.DAMAGE_INDICATOR, target.getLocation().add(0, 1, 0),
                    5, 0.3, 0.3, 0.3, 0.1);
        } else if (blockHit != null && blockHit.getHitBlock() != null) {
            Location hit = blockHit.getHitPosition().toLocation(world);
            world.spawnParticle(Particle.BLOCK, hit, 12, 0.15, 0.15, 0.15, 0.05,
                    blockHit.getHitBlock().getBlockData());
        }
    }

    /** 命中点高于目标身体 70% 高度视为头部。 */
    private static boolean isHeadshot(Vector hitPosition, LivingEntity target) {
        return hitPosition.getY() >= target.getLocation().getY() + target.getHeight() * 0.7;
    }

    private static void launchRPG(PaperGunPlugin plugin, Player shooter, Location start, Vector direction) {
        Location location = start.add(direction.clone().multiply(2));
        new BukkitRunnable() {
            private int steps = 0;

            @Override
            public void run() {
                if (!shooter.isOnline() || ++steps > RPG_MAX_STEPS) {
                    cancel();
                    return;
                }
                location.add(direction.clone().multiply(1.5));
                World world = location.getWorld();
                if (world == null || location.getBlock().getType().isSolid()) {
                    explode(location, shooter);
                    cancel();
                    return;
                }
                for (Entity entity : world.getNearbyEntities(location, 1.0, 1.0, 1.0)) {
                    if (entity instanceof LivingEntity && !entity.equals(shooter)) {
                        explode(location, shooter);
                        cancel();
                        return;
                    }
                }
                world.spawnParticle(Particle.SMOKE, location, 2, 0.05, 0.05, 0.05, 0.01);
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private static void explode(Location location, Player shooter) {
        World world = location.getWorld();
        if (world == null) return;
        world.spawnParticle(Particle.EXPLOSION_EMITTER, location, 1, 0, 0, 0, 0);
        world.playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 1.0f);

        DamageSource source = DamageSource.builder(DamageType.PLAYER_EXPLOSION)
                .withCausingEntity(shooter)
                .withDirectEntity(shooter)
                .withDamageLocation(location)
                .build();

        for (Entity entity : world.getNearbyEntities(location, RPG_RADIUS, RPG_RADIUS, RPG_RADIUS)) {
            if (!(entity instanceof LivingEntity living) || entity.equals(shooter)) continue;
            double distance = location.distance(entity.getLocation());
            if (distance > RPG_RADIUS) continue;
            living.damage(RPG_DAMAGE * (1.0 - distance / RPG_RADIUS), source);
            Vector knockback = entity.getLocation().toVector().subtract(location.toVector());
            if (knockback.lengthSquared() > 1.0E-6) {
                entity.setVelocity(entity.getVelocity().add(knockback.normalize().multiply(1.5)));
            }
        }
        world.spawnParticle(Particle.FLAME, location, 40, 2, 2, 2, 0.1);
    }
}
