package com.fanmod.powerring;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** Объёмное кольцо на правой руке. Светится только камень. */
public class SuitLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public SuitLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float age,
                       float headYaw, float headPitch) {
        Network.StateMessage state = ClientState.PLAYERS.get(player.getUUID());
        if (state == null || !state.worn() || player.isInvisible()) return;
        stack.pushPose();
        getParentModel().rightArm.translateAndRotate(stack);
        drawRing(stack, buffers, light, player, state.energy() > 0);
        stack.popPose();
    }

    private static void box(PoseStack stack, MultiBufferSource buffers, int light,
                            float x1, float y1, float z1, float x2, float y2, float z2, int color) {
        Draw.solid(stack, buffers, light, x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16, color);
    }

    /** Координаты в пикселях относительно плеча правой руки. */
    public static void drawRing(PoseStack stack, MultiBufferSource buffers, int light,
                                AbstractClientPlayer player, boolean powered) {
        float x = "slim".equals(player.getModelName()) ? -2.0F : -3.0F;
        int band = 0x1F8F4A;
        int rim = 0x4FCB78;
        // Ободок
        box(stack, buffers, light, x - 0.4F, 7.9F, -2.4F, x, 8.9F, 2.4F, band);
        box(stack, buffers, light, 1.0F, 7.9F, -2.4F, 1.4F, 8.9F, 2.4F, band);
        box(stack, buffers, light, x, 7.9F, -2.4F, 1.0F, 8.9F, -2.0F, band);
        box(stack, buffers, light, x, 7.9F, 2.0F, 1.0F, 8.9F, 2.4F, band);
        // Оправа
        box(stack, buffers, light, x - 0.9F, 7.3F, -1.2F, x - 0.4F, 9.5F, 1.2F, rim);
        box(stack, buffers, light, x - 1.1F, 7.1F, -0.7F, x - 0.4F, 7.3F, 0.7F, band);
        box(stack, buffers, light, x - 1.1F, 9.5F, -0.7F, x - 0.4F, 9.7F, 0.7F, band);
        // Камень
        box(stack, buffers, powered ? Draw.FULL_BRIGHT : light,
                x - 1.5F, 7.7F, -0.7F, x - 0.9F, 9.1F, 0.7F, powered ? 0xB8FFC8 : 0x406048);
        if (powered) {
            Draw.glow(stack, buffers, (x - 1.9F) / 16, 7.3F / 16, -1.1F / 16,
                    (x - 0.8F) / 16, 9.5F / 16, 1.1F / 16, 0x20F060, 70);
        }
    }
}
