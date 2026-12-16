package com.fanmod.powerring;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PowerRingMod.MODID)
public class FlightHandler {
    private static final String FLAG = "powerring_flight";
    private static final int FLIGHT_COST_PER_SECOND = 2;

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;

        Abilities.tick(player);
        if (player.tickCount % 2 == 0) Network.sync(player);

        CompoundTag data = player.getPersistentData();
        boolean powered = RingData.isWearing(player) && RingData.getEnergy(player) > 0;
        if (powered && player.isUnderWater()) player.setAirSupply(player.getMaxAirSupply());

        net.minecraft.world.entity.player.Abilities abilities = player.getAbilities();
        if (player.isCreative() || player.isSpectator()) {
            data.remove(FLAG);
            return;
        }

        if (powered) {
            if (!abilities.mayfly) {
                abilities.mayfly = true;
                data.putBoolean(FLAG, true);
                player.onUpdateAbilities();
            }
            if (abilities.flying && data.getBoolean(FLAG)) {
                player.fallDistance = 0;
                if (player.tickCount % 20 == 0) {
                    RingData.setEnergy(player, RingData.getEnergy(player) - FLIGHT_COST_PER_SECOND);
                }
            }
        } else if (data.getBoolean(FLAG)) {
            boolean wasFlying = abilities.flying;
            abilities.mayfly = false;
            abilities.flying = false;
            data.remove(FLAG);
            player.onUpdateAbilities();
            if (wasFlying) player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0));
        }
    }

    // Щит блокирует удары спереди, купол со всех сторон
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Vec3 from = event.getSource().getSourcePosition();
        if (from == null) return;
        Abilities.Session s = Abilities.session(player);
        boolean dome = s.domeUntil > player.serverLevel().getGameTime();
        boolean front = s.shield
                && from.subtract(player.position()).normalize().dot(player.getLookAngle()) > 0.3D;
        if (dome || front) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (event.getSource().getEntity() instanceof Player player
                && event.getSource().getDirectEntity() == player
                && player.getMainHandItem().getItem() instanceof ConstructItems.Sword) {
            event.setAmount(Ability.SWORD.damage());
        }
    }

    // Конструкции нельзя выбросить
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof ItemEntity item
                && item.getItem().getItem() instanceof ConstructItems.Construct) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && RingData.getEnergy(player) > 0) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Network.sendConfig(player);
        if (player.getPersistentData().getBoolean(FLAG) && !player.onGround()) {
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Abilities.forget(event.getEntity().getUUID());
    }
}
