package com.fanmod.powerring;

import java.util.List;
import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public class PowerRingItem extends Item {
    // Настройки баланса: меняйте числа под себя
    public static final int MAX_ENERGY = 1000;
    private static final int BEAM_COST = 20;
    private static final int SHIELD_COST = 100;
    private static final float BEAM_DAMAGE = 8.0F;
    private static final double BEAM_RANGE = 32.0D;

    public static final DustParticleOptions GREEN =
            new DustParticleOptions(new Vector3f(0.1F, 1.0F, 0.25F), 1.0F);

    public PowerRingItem(Properties properties) {
        super(properties);
    }

    public static int getEnergy(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains("Energy") ? tag.getInt("Energy") : MAX_ENERGY;
    }

    public static void setEnergy(ItemStack stack, int value) {
        stack.getOrCreateTag().putInt("Energy", Mth.clamp(value, 0, MAX_ENERGY));
    }

    /** Кольцо в любой руке. Заряженное имеет приоритет. */
    public static ItemStack findHeld(Player player) {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        boolean mainIsRing = main.getItem() instanceof PowerRingItem;
        boolean offIsRing = off.getItem() instanceof PowerRingItem;
        if (mainIsRing && getEnergy(main) > 0) return main;
        if (offIsRing && getEnergy(off) > 0) return off;
        if (mainIsRing) return main;
        return offIsRing ? off : ItemStack.EMPTY;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean shield = player.isShiftKeyDown();
        int cost = shield ? SHIELD_COST : BEAM_COST;
        boolean free = player.getAbilities().instabuild;

        if (!free && getEnergy(stack) < cost) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.powerring.no_energy"), true);
            }
            return InteractionResultHolder.fail(stack);
        }

        if (level instanceof ServerLevel server) {
            if (shield) {
                shield(server, player);
            } else {
                beam(server, player);
            }
            if (!free) setEnergy(stack, getEnergy(stack) - cost);
            player.getCooldowns().addCooldown(this, shield ? 40 : 10);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private void beam(ServerLevel level, Player player) {
        Vec3 start = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = start.add(look.scale(BEAM_RANGE));

        BlockHitResult blockHit = level.clip(new ClipContext(start, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (blockHit.getType() != HitResult.Type.MISS) end = blockHit.getLocation();

        AABB area = player.getBoundingBox().expandTowards(end.subtract(start)).inflate(1.0D);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(level, player, start, end, area,
                entity -> entity instanceof LivingEntity && entity.isAlive() && !entity.isSpectator());

        if (entityHit != null && entityHit.getEntity() instanceof LivingEntity target) {
            end = target.getBoundingBox().getCenter();
            if (target.hurt(level.damageSources().indirectMagic(player, player), BEAM_DAMAGE)) {
                target.knockback(0.6D, -look.x, -look.z);
            }
        }

        Vec3 path = end.subtract(start);
        int steps = (int) (path.length() * 4);
        for (int i = 3; i <= steps; i++) {
            Vec3 point = start.add(path.scale((double) i / steps));
            level.sendParticles(GREEN, point.x, point.y - 0.2D, point.z, 1, 0, 0, 0, 0);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT,
                SoundSource.PLAYERS, 0.7F, 1.8F);
    }

    private void shield(ServerLevel level, Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 1));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1));

        for (Monster mob : level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(5.0D))) {
            mob.knockback(1.5D, player.getX() - mob.getX(), player.getZ() - mob.getZ());
        }

        // Зелёная сфера из частиц
        for (int ring = 1; ring < 8; ring++) {
            double vertical = Math.PI * ring / 8;
            for (int i = 0; i < 24; i++) {
                double around = Math.PI * 2 * i / 24;
                level.sendParticles(GREEN,
                        player.getX() + 1.6D * Math.sin(vertical) * Math.cos(around),
                        player.getY() + 1.0D + 1.6D * Math.cos(vertical),
                        player.getZ() + 1.6D * Math.sin(vertical) * Math.sin(around),
                        1, 0, 0, 0, 0);
            }
        }
        level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE,
                SoundSource.PLAYERS, 1.0F, 1.5F);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * getEnergy(stack) / MAX_ENERGY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x33FF55;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.powerring.energy", getEnergy(stack), MAX_ENERGY)
                .withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("tooltip.powerring.help").withStyle(ChatFormatting.GRAY));
    }

    // Чтобы кольцо не "дёргалось" в руке, когда тратится энергия
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }
}
