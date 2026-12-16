package com.fanmod.powerring;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Клавиши и анимация полёта. */
@Mod.EventBusSubscriber(modid = PowerRingMod.MODID, value = Dist.CLIENT)
public class ClientEvents {
    private static final float MAX_TILT = 80.0F;
    // Наклон тела каждого игрока: {прошлый тик, текущий тик}
    private static final Map<UUID, float[]> TILT = new HashMap<>();

    private static final HumanoidModel.ArmPose FLY =
            HumanoidModel.ArmPose.create("POWERRING_FLY", false, ClientEvents::pose);

    private static boolean isFlying(Player player) {
        Network.StateMessage state = ClientState.PLAYERS.get(player.getUUID());
        if (state == null || !state.worn()) return false;
        // Свой полёт клиент знает сразу, чужой приходит с сервера
        return player == Minecraft.getInstance().player ? player.getAbilities().flying : state.flying();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        while (ClientSetup.USE.consumeClick()) send(Network.USE);
        while (ClientSetup.NEXT.consumeClick()) {
            send(mc.player.isShiftKeyDown() ? Network.PREVIOUS : Network.NEXT);
        }
        while (ClientSetup.REMOVE.consumeClick()) send(Network.REMOVE);

        if (mc.isPaused()) return;
        for (AbstractClientPlayer player : mc.level.players()) {
            float[] tilt = TILT.computeIfAbsent(player.getUUID(), id -> new float[2]);
            double dx = player.getX() - player.xo;
            double dz = player.getZ() - player.zo;
            float goal = isFlying(player)
                    ? Math.min(MAX_TILT, (float) Math.sqrt(dx * dx + dz * dz) * 140.0F) : 0.0F;
            tilt[0] = tilt[1];
            tilt[1] += (goal - tilt[1]) * 0.25F;
        }
    }

    private static void send(int action) {
        Network.CHANNEL.sendToServer(new Network.KeyMessage(action));
    }

    private static float tilt(UUID id, float partialTick) {
        float[] tilt = TILT.get(id);
        return tilt == null ? 0.0F : Mth.lerp(partialTick, tilt[0], tilt[1]);
    }

    private static void pose(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        float tilt = tilt(entity.getUUID(), Minecraft.getInstance().getFrameTime());
        float amount = Mth.clamp(tilt / 50.0F, 0.0F, 1.0F);

        if (arm == HumanoidArm.RIGHT) {
            // Правая рука с кольцом вытягивается вперёд
            model.rightArm.xRot = Mth.lerp(amount, 0.0F, -3.05F);
            model.rightArm.yRot = 0.0F;
            model.rightArm.zRot = Mth.lerp(amount, 0.35F, 0.0F);
            model.rightLeg.xRot = 0.05F;
            model.leftLeg.xRot = Mth.lerp(amount, 0.3F, 0.1F);
            model.head.xRot -= (float) Math.toRadians(tilt) * 0.8F;
        } else {
            model.leftArm.xRot = 0.1F;
            model.leftArm.yRot = 0.0F;
            model.leftArm.zRot = Mth.lerp(amount, -0.35F, -0.1F);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeRender(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        PoseStack stack = event.getPoseStack();
        stack.pushPose();
        if (!isFlying(player)) return;

        PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();
        model.rightArmPose = FLY;
        model.leftArmPose = FLY;

        float partial = event.getPartialTick();
        float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
        float hover = Mth.sin((player.tickCount + partial) * 0.12F) * 0.06F;

        stack.translate(0.0D, 0.9D + hover, 0.0D);
        stack.mulPose(Axis.YP.rotationDegrees(-yaw));
        stack.mulPose(Axis.XP.rotationDegrees(tilt(player.getUUID(), partial)));
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.translate(0.0D, -0.9D, 0.0D);
    }

    @SubscribeEvent
    public static void afterRender(RenderPlayerEvent.Post event) {
        event.getPoseStack().popPose();
    }

    @SubscribeEvent
    public static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientState.PLAYERS.clear();
        TILT.clear();
    }
}
