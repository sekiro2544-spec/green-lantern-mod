package com.fanmod.powerring;

import java.util.UUID;
import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Network {
    private static final String VERSION = "2";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(PowerRingMod.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public static final int USE = 0;
    public static final int NEXT = 1;
    public static final int PREVIOUS = 2;
    public static final int REMOVE = 3;

    public static void register() {
        CHANNEL.messageBuilder(KeyMessage.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(KeyMessage::encode).decoder(KeyMessage::decode)
                .consumerMainThread(KeyMessage::handle).add();
        CHANNEL.messageBuilder(StateMessage.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StateMessage::encode).decoder(StateMessage::decode)
                .consumerMainThread(StateMessage::handle).add();
    }

    public static void sync(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), new StateMessage(
                player.getUUID(), RingData.isWearing(player), player.getAbilities().flying,
                RingData.getEnergy(player), RingData.getAbility(player).ordinal()));
    }

    public record KeyMessage(int action) {
        static void encode(KeyMessage message, FriendlyByteBuf buffer) {
            buffer.writeByte(message.action);
        }

        static KeyMessage decode(FriendlyByteBuf buffer) {
            return new KeyMessage(buffer.readByte());
        }

        static void handle(KeyMessage message, Supplier<NetworkEvent.Context> context) {
            ServerPlayer player = context.get().getSender();
            if (player == null || !RingData.isWearing(player)) return;

            if (message.action == USE) {
                Abilities.use(player);
            } else if (message.action == NEXT || message.action == PREVIOUS) {
                int step = message.action == NEXT ? 1 : -1;
                Ability ability = Ability.byIndex(RingData.getAbility(player).ordinal() + step);
                RingData.setAbility(player, ability);
                player.displayClientMessage(Component.translatable(ability.key()), true);
            } else if (message.action == REMOVE) {
                ItemStack ring = RingData.getRing(player);
                RingData.setRing(player, ItemStack.EMPTY);
                Abilities.forget(player.getUUID());
                if (!player.getInventory().add(ring)) player.drop(ring, false);
                player.displayClientMessage(Component.translatable("message.powerring.removed"), true);
            }
            sync(player);
        }
    }

    public record StateMessage(UUID id, boolean worn, boolean flying, int energy, int ability) {
        static void encode(StateMessage message, FriendlyByteBuf buffer) {
            buffer.writeUUID(message.id);
            buffer.writeBoolean(message.worn);
            buffer.writeBoolean(message.flying);
            buffer.writeVarInt(message.energy);
            buffer.writeVarInt(message.ability);
        }

        static StateMessage decode(FriendlyByteBuf buffer) {
            return new StateMessage(buffer.readUUID(), buffer.readBoolean(), buffer.readBoolean(),
                    buffer.readVarInt(), buffer.readVarInt());
        }

        static void handle(StateMessage message, Supplier<NetworkEvent.Context> context) {
            ClientState.PLAYERS.put(message.id, message);
        }
    }
}
