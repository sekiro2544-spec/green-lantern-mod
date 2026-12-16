package com.fanmod.powerring;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class Abilities {
    private static final String COOLDOWN = "powerring_cooldown";

    private static class Grab {
        final UUID target;
        int ticks;

        Grab(UUID target) {
            this.target = target;
        }
    }

    private static final Map<UUID, Grab> GRABS = new HashMap<>();

    public static void use(ServerPlayer player) {
        if (!RingData.isWearing(player) || player.isSpectator()) return;
        ServerLevel level = player.serverLevel();

        // Повторное нажатие бросает того, кого держим
        if (GRABS.containsKey(player.getUUID())) {
            throwTarget(player);
            return;
        }

        long now = level.getGameTime();
        if (now < player.getPersistentData().getLong(COOLDOWN)) return;

        Ability ability = RingData.getAbility(player);
        boolean free = player.getAbilities().instabuild;
        if (!free && RingData.getEnergy(player) < ability.cost) {
            player.displayClientMessage(Component.translatable("message.powerring.no_energy"), true);
            return;
        }

        boolean done = true;
        switch (ability) {
            case BEAM -> beam(player, level);
            case HAMMER -> hammer(player, level);
            case GRAB -> done = grab(player, level);
            case WALL -> done = wall(player, level);
            case SHIELD -> shield(player, level);
            case DASH -> dash(player, level);
        }
        if (!done) return;

        if (!free) RingData.setEnergy(player, RingData.getEnergy(player) - ability.cost);
        player.getPersistentData().putLong(COOLDOWN, now + ability.cooldown);
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float pitch) {
        player.serverLevel().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 1.0F, pitch);
    }

    private static Vec3 aim(ServerPlayer player, double range) {
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(range));
        BlockHitResult hit = player.serverLevel().clip(new ClipContext(start, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
    }

    private static LivingEntity aimEntity(ServerPlayer player, double range) {
        Vec3 start = player.getEyePosition();
        Vec3 end = aim(player, range);
        AABB area = player.getBoundingBox().expandTowards(end.subtract(start)).inflate(1.0D);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.serverLevel(), player, start, end, area,
                entity -> entity instanceof LivingEntity && entity.isAlive() && !entity.isSpectator());
        return hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
    }

    private static void line(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 path = to.subtract(from);
        int steps = (int) (path.length() * 4);
        for (int i = 1; i <= steps; i++) {
            Vec3 p = from.add(path.scale((double) i / steps));
            level.sendParticles(PowerRingItem.GREEN, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }

    private static void beam(ServerPlayer player, ServerLevel level) {
        LivingEntity target = aimEntity(player, 32.0D);
        Vec3 end = target != null ? target.getBoundingBox().getCenter() : aim(player, 32.0D);
        if (target != null && target.hurt(level.damageSources().indirectMagic(player, player), 8.0F)) {
            Vec3 look = player.getLookAngle();
            target.knockback(0.6D, -look.x, -look.z);
        }
        line(level, player.getEyePosition().add(player.getLookAngle()).add(0, -0.3D, 0), end);
        sound(player, SoundEvents.BEACON_POWER_SELECT, 1.8F);
    }

    // Огромный зелёный молот падает туда, куда смотрит игрок
    private static void hammer(ServerPlayer player, ServerLevel level) {
        LivingEntity target = aimEntity(player, 24.0D);
        Vec3 c = target != null ? target.position() : aim(player, 24.0D);

        for (double y = 2.0D; y <= 6.0D; y += 0.25D) {
            level.sendParticles(PowerRingItem.GREEN, c.x, c.y + y, c.z, 3, 0.1, 0, 0.1, 0);
        }
        level.sendParticles(PowerRingItem.GREEN, c.x, c.y + 1.2D, c.z, 250, 0.9, 0.5, 0.6, 0);
        for (int i = 0; i < 48; i++) {
            double angle = Math.PI * 2 * i / 48;
            level.sendParticles(PowerRingItem.GREEN,
                    c.x + 3.5D * Math.cos(angle), c.y + 0.1D, c.z + 3.5D * Math.sin(angle), 1, 0, 0, 0, 0);
        }

        AABB area = new AABB(c, c).inflate(3.5D, 2.0D, 3.5D);
        for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (mob == player || mob instanceof Player) continue;
            if (mob.hurt(level.damageSources().indirectMagic(player, player), 12.0F)) {
                mob.setDeltaMovement(mob.getDeltaMovement().add(0, 0.6D, 0));
                mob.hurtMarked = true;
            }
        }
        sound(player, SoundEvents.ANVIL_LAND, 0.6F);
    }

    private static boolean grab(ServerPlayer player, ServerLevel level) {
        LivingEntity target = aimEntity(player, 16.0D);
        // Игроков и боссов схватить нельзя
        if (target == null || target instanceof Player || target.getMaxHealth() > 100.0F) return false;
        GRABS.put(player.getUUID(), new Grab(target.getUUID()));
        sound(player, SoundEvents.BEACON_POWER_SELECT, 0.8F);
        return true;
    }

    private static void throwTarget(ServerPlayer player) {
        Grab grab = GRABS.remove(player.getUUID());
        Entity entity = player.serverLevel().getEntity(grab.target);
        if (!(entity instanceof LivingEntity target)) return;
        target.hurt(player.serverLevel().damageSources().indirectMagic(player, player), 4.0F);
        target.setDeltaMovement(player.getLookAngle().scale(2.2D));
        target.hurtMarked = true;
        sound(player, SoundEvents.BEACON_DEACTIVATE, 1.8F);
    }

    /** Вызывается каждый тик: держит схваченного моба перед игроком. */
    public static void tickGrab(ServerPlayer player) {
        Grab grab = GRABS.get(player.getUUID());
        if (grab == null) return;
        Entity entity = player.serverLevel().getEntity(grab.target);
        boolean powered = RingData.getEnergy(player) > 0 || player.getAbilities().instabuild;
        if (entity == null || !entity.isAlive() || !powered || !player.isAlive()
                || entity.distanceTo(player) > 24.0F || ++grab.ticks > 200) {
            GRABS.remove(player.getUUID());
            return;
        }
        Vec3 goal = player.getEyePosition().add(player.getLookAngle().scale(5.0D))
                .add(0, -entity.getBbHeight() / 2, 0);
        entity.setDeltaMovement(goal.subtract(entity.position()).scale(0.4D));
        entity.hurtMarked = true;
        entity.fallDistance = 0;
        if (grab.ticks % 3 == 0) {
            line(player.serverLevel(), player.getEyePosition().add(0, -0.4D, 0),
                    entity.getBoundingBox().getCenter());
        }
        if (grab.ticks % 10 == 0 && !player.getAbilities().instabuild) {
            RingData.setEnergy(player, RingData.getEnergy(player) - 3);
        }
    }

    public static void forget(UUID player) {
        GRABS.remove(player);
    }

    // Временная стена 5x3 перед игроком
    private static boolean wall(ServerPlayer player, ServerLevel level) {
        if (!player.mayBuild()) return false;
        Direction forward = player.getDirection();
        Direction side = forward.getClockWise();
        BlockPos center = player.blockPosition().relative(forward, 3);
        boolean placed = false;
        for (int w = -2; w <= 2; w++) {
            for (int h = 0; h < 3; h++) {
                BlockPos pos = center.relative(side, w).above(h);
                if (level.getBlockState(pos).isAir() && level.mayInteract(player, pos)) {
                    level.setBlockAndUpdate(pos, PowerRingMod.CONSTRUCT.get().defaultBlockState());
                    placed = true;
                }
            }
        }
        if (placed) sound(player, SoundEvents.BEACON_ACTIVATE, 1.2F);
        return placed;
    }

    private static void shield(ServerPlayer player, ServerLevel level) {
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 1));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1));
        for (Monster mob : level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(5.0D))) {
            mob.knockback(1.5D, player.getX() - mob.getX(), player.getZ() - mob.getZ());
        }
        for (int ring = 1; ring < 8; ring++) {
            double v = Math.PI * ring / 8;
            for (int i = 0; i < 24; i++) {
                double a = Math.PI * 2 * i / 24;
                level.sendParticles(PowerRingItem.GREEN,
                        player.getX() + 1.6D * Math.sin(v) * Math.cos(a),
                        player.getY() + 1.0D + 1.6D * Math.cos(v),
                        player.getZ() + 1.6D * Math.sin(v) * Math.sin(a), 1, 0, 0, 0, 0);
            }
        }
        sound(player, SoundEvents.BEACON_ACTIVATE, 1.5F);
    }

    private static void dash(ServerPlayer player, ServerLevel level) {
        level.sendParticles(PowerRingItem.GREEN, player.getX(), player.getY() + 1.0D, player.getZ(),
                60, 0.4, 0.6, 0.4, 0);
        player.setDeltaMovement(player.getLookAngle().scale(2.5D));
        player.hurtMarked = true;
        sound(player, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.0F);
    }
}
