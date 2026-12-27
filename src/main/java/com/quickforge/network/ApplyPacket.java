package com.quickforge.network;

import com.quickforge.server.ItemEditor;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 客户端点击「应用」时发出的数据包。
 * 只传「要写什么」，真正的物品修改在服务端完成，避免客户端伪造物品。
 */
public class ApplyPacket {

    private final Map<ResourceLocation, Integer> enchantments;
    private final boolean unbreakable;
    private final boolean hideFlags;
    private final boolean clearFirst;
    /** 特殊模式：允许给可堆叠物品、任意物品附魔 */
    private final boolean special;
    /** 要设置的剩余耐久，-1 表示不改 */
    private final int durability;
    /** 只清空附魔（「清除附魔」按钮用），其他字段全部忽略 */
    private final boolean clearEnchantsOnly;

    public ApplyPacket(Map<ResourceLocation, Integer> enchantments,
                       boolean unbreakable, boolean hideFlags, boolean clearFirst,
                       boolean special, int durability, boolean clearEnchantsOnly) {
        this.enchantments = enchantments;
        this.unbreakable = unbreakable;
        this.hideFlags = hideFlags;
        this.clearFirst = clearFirst;
        this.special = special;
        this.durability = durability;
        this.clearEnchantsOnly = clearEnchantsOnly;
    }

    /** 构造一个「只清空附魔」的请求 */
    public static ApplyPacket clearEnchants() {
        return new ApplyPacket(Collections.emptyMap(), false, false, false, false, -1, true);
    }

    public ApplyPacket(FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        this.enchantments = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) {
            ResourceLocation id = buf.readResourceLocation();
            int level = buf.readVarInt();
            this.enchantments.put(id, level);
        }
        this.unbreakable = buf.readBoolean();
        this.hideFlags = buf.readBoolean();
        this.clearFirst = buf.readBoolean();
        this.special = buf.readBoolean();
        this.durability = buf.readVarInt();
        this.clearEnchantsOnly = buf.readBoolean();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(enchantments.size());
        for (Map.Entry<ResourceLocation, Integer> e : enchantments.entrySet()) {
            buf.writeResourceLocation(e.getKey());
            buf.writeVarInt(e.getValue());
        }
        buf.writeBoolean(unbreakable);
        buf.writeBoolean(hideFlags);
        buf.writeBoolean(clearFirst);
        buf.writeBoolean(special);
        buf.writeVarInt(durability);
        buf.writeBoolean(clearEnchantsOnly);
    }

    public void handle(Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ServerPlayer player = ctx.getSender();
        ctx.enqueueWork(() -> ItemEditor.apply(player, enchantments, unbreakable, hideFlags,
                clearFirst, special, durability, clearEnchantsOnly));
        ctx.setPacketHandled(true);
    }
}
