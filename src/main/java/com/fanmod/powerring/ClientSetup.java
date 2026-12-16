package com.fanmod.powerring;

import org.lwjgl.glfw.GLFW;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PowerRingMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    private static final String CATEGORY = "key.categories.powerring";
    public static final KeyMapping USE = new KeyMapping("key.powerring.use", GLFW.GLFW_KEY_R, CATEGORY);
    public static final KeyMapping NEXT = new KeyMapping("key.powerring.next", GLFW.GLFW_KEY_G, CATEGORY);
    public static final KeyMapping REMOVE = new KeyMapping("key.powerring.remove", GLFW.GLFW_KEY_V, CATEGORY);

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        event.register(USE);
        event.register(NEXT);
        event.register(REMOVE);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            PlayerRenderer renderer = event.getSkin(skin);
            if (renderer != null) renderer.addLayer(new SuitLayer(renderer));
        }
    }

    // Полоска энергии и выбранная способность слева сверху
    @SubscribeEvent
    public static void overlay(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("ring_hud", (gui, graphics, partialTick, width, height) -> draw(graphics));
    }

    private static void draw(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        Network.StateMessage state = ClientState.PLAYERS.get(mc.player.getUUID());
        if (state == null || !state.worn()) return;

        graphics.fill(7, 7, 109, 15, 0xAA000000);
        graphics.fill(8, 8, 8 + 100 * state.energy() / PowerRingItem.MAX_ENERGY, 14, 0xFF33FF55);
        graphics.drawString(mc.font, Component.translatable(Ability.byIndex(state.ability()).key()),
                8, 19, 0x66FF88);
        graphics.drawString(mc.font, Component.translatable("hud.powerring.keys",
                USE.getTranslatedKeyMessage(), NEXT.getTranslatedKeyMessage(),
                REMOVE.getTranslatedKeyMessage()), 8, 30, 0xAAAAAA);
    }
}
