package com.quickforge.network;

import com.quickforge.server.EffectEditor;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 「药水效果」页签的请求包：给目标玩家施加若干状态效果，
 * 或（clearAll=true 时）清空目标身上的全部状态效果。
 * 只传参数，真正的施加在服务端做（权限校验也在服务端）。
 */
public class EffectPacket {

    private final String targetName;
    private final Map<ResourceLocation, Integer> effects;
    private final int seconds;
    private final boolean infinite;
    private final boolean particles;
    /** 只清除全部效果（「清除效果」按钮用） */
    private final boolean clearAll;

    public EffectPacket(String targetName, Map<ResourceLocation, Integer> effects,
                        int seconds, boolean infinite, boolean particles, boolean clearAll) {
        this.targetName = targetName == null ? "" : targetName;
        this.effects = effects;
        this.seconds = seconds;
        this.infinite = infinite;
        this.particles = particles;
        this.clearAll = clearAll;
    }

    /** 构造一个「只清除全部效果」的请求 */
    public static EffectPacket clearEffects(String targetName) {
        return new EffectPacket(targetName, Collections.emptyMap(), 0, false, true, true);
    }

    public EffectPacket(FriendlyByteBuf buf) {
        this.targetName = buf.readUtf(64);
        int size = buf.readVarInt();
        this.effects = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) {
            ResourceLocation id = buf.readResourceLocation();
            int level = buf.readVarInt();
            this.effects.put(id, level);
        }
        this.seconds = buf.readVarInt();
        this.infinite = buf.readBoolean();
        this.particles = buf.readBoolean();
        this.clearAll = buf.readBoolean();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(targetName, 64);
        buf.writeVarInt(effects.size());
        for (Map.Entry<ResourceLocation, Integer> e : effects.entrySet()) {
            buf.writeResourceLocation(e.getKey());
            buf.writeVarInt(e.getValue());
        }
        buf.writeVarInt(seconds);
        buf.writeBoolean(infinite);
        buf.writeBoolean(particles);
        buf.writeBoolean(clearAll);
    }

    public void handle(Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ServerPlayer sender = ctx.getSender();
        ctx.enqueueWork(() -> EffectEditor.apply(sender, targetName, effects, seconds, infinite, particles, clearAll));
        ctx.setPacketHandled(true);
    }
}
