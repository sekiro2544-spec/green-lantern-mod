package com.fanmod.powerring;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class PowerLanternBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 15, 13);

    public PowerLanternBlock(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        boolean holding = held.getItem() instanceof PowerRingItem;
        // На клиенте данных о надетом кольце нет, берём из синхронизации
        boolean worn = level.isClientSide
                ? ClientState.PLAYERS.containsKey(player.getUUID()) && ClientState.PLAYERS.get(player.getUUID()).worn()
                : RingData.isWearing(player);
        if (!holding && !worn) return InteractionResult.PASS;

        if (!level.isClientSide) {
            if (holding) PowerRingItem.setEnergy(held, PowerRingItem.MAX_ENERGY);
            if (worn) RingData.setEnergy(player, PowerRingItem.MAX_ENERGY);
        }

        if (level instanceof ServerLevel server) {
            server.sendParticles(PowerRingItem.GREEN, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                    40, 0.4, 0.4, 0.4, 0);
            server.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, 1.2F);
            player.displayClientMessage(Component.translatable("message.powerring.charged"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
