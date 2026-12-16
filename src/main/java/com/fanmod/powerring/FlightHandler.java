package com.fanmod.powerring;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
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

        Abilities.tickGrab(player);
        if (player.tickCount % 4 == 0) Network.sync(player);

        CompoundTag data = player.getPersistentData();
        boolean worn = RingData.isWearing(player);
        boolean powered = worn && RingData.getEnergy(player) > 0;

        // Защита от утопления, пока есть заряд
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
                if (player.tickCount % 2 == 0) {
                    player.serverLevel().sendParticles(PowerRingItem.GREEN,
                            player.getX(), player.getY() + 0.3, player.getZ(), 3, 0.15, 0.1, 0.15, 0);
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

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && RingData.getEnergy(player) > 0) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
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
