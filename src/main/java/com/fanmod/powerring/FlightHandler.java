package com.fanmod.powerring;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PowerRingMod.MODID)
public class FlightHandler {
    // Метка: полёт выдан именно кольцом, а не другим модом
    private static final String FLAG = "powerring_flight";
    private static final int FLIGHT_COST_PER_SECOND = 2;

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;

        CompoundTag data = player.getPersistentData();
        if (player.isCreative() || player.isSpectator()) {
            data.remove(FLAG);
            return;
        }

        ItemStack ring = PowerRingItem.findHeld(player);
        boolean powered = !ring.isEmpty() && PowerRingItem.getEnergy(ring) > 0;
        Abilities abilities = player.getAbilities();

        if (powered) {
            if (!abilities.mayfly) {
                abilities.mayfly = true;
                data.putBoolean(FLAG, true);
                player.onUpdateAbilities();
            }
            if (abilities.flying && data.getBoolean(FLAG)) {
                player.fallDistance = 0;
                if (player.tickCount % 20 == 0) {
                    PowerRingItem.setEnergy(ring, PowerRingItem.getEnergy(ring) - FLIGHT_COST_PER_SECOND);
                }
                if (player.tickCount % 3 == 0) {
                    player.serverLevel().sendParticles(PowerRingItem.GREEN,
                            player.getX(), player.getY() + 0.2, player.getZ(), 4, 0.2, 0.1, 0.2, 0);
                }
            }
        } else if (data.getBoolean(FLAG)) {
            boolean wasFlying = abilities.flying;
            abilities.mayfly = false;
            abilities.flying = false;
            data.remove(FLAG);
            player.onUpdateAbilities();
            // Мягкое падение, чтобы не разбиться, когда кончился заряд
            if (wasFlying) player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0));
        }
    }

    // Если вышли из игры в воздухе, после входа полёт продолжается
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.getPersistentData().getBoolean(FLAG) && !player.onGround()) {
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
    }
}
