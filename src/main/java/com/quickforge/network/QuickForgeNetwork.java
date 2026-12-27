package com.quickforge.network;

import com.quickforge.QuickForge;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class QuickForgeNetwork {

    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(QuickForge.MODID, "main"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(PROTOCOL::equals)
            .serverAcceptedVersions(PROTOCOL::equals)
            .simpleChannel();

    private QuickForgeNetwork() {
    }

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(ApplyPacket.class, id++, net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER)
                .encoder(ApplyPacket::encode)
                .decoder(ApplyPacket::new)
                .consumerMainThread(ApplyPacket::handle)
                .add();

        CHANNEL.messageBuilder(EffectPacket.class, id++, net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER)
                .encoder(EffectPacket::encode)
                .decoder(EffectPacket::new)
                .consumerMainThread(EffectPacket::handle)
                .add();
    }

    /** 客户端 -> 服务端：提交一次物品修改请求 */
    public static void sendToServer(ApplyPacket packet) {
        CHANNEL.sendToServer(packet);
    }

    /** 客户端 -> 服务端：提交一次药水效果请求 */
    public static void sendToServer(EffectPacket packet) {
        CHANNEL.sendToServer(packet);
    }
}
