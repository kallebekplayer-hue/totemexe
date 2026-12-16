package com.nahidwin.network;

import com.nahidwin.NahIdWin;
import com.nahidwin.client.ClientFx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

public final class Net {
    private static SimpleChannel channel;

    public static void register() {
        channel = ChannelBuilder.named(NahIdWin.id("main")).networkProtocolVersion(2).simpleChannel();
        channel.messageBuilder(FxPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FxPacket::encode)
                .decoder(FxPacket::decode)
                .consumerMainThread((packet, context) -> {
                    if (FMLEnvironment.dist.isClient()) ClientFx.handle(packet);
                })
                .add();
    }

    public static void send(ServerPlayer player, FxPacket packet) {
        channel.send(packet, PacketDistributor.PLAYER.with(player));
    }

    public static void sendNearby(ServerLevel level, Vec3 pos, double radius, FxPacket packet) {
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(pos) <= radius * radius) send(player, packet);
        }
    }

    public static void sound(ServerLevel level, Vec3 pos, SoundEvent sound, float pitch) {
        sendNearby(level, pos, 48, FxPacket.sound(sound.getLocation(), pos.x, pos.y, pos.z, pitch));
    }

    private Net() {}
}
