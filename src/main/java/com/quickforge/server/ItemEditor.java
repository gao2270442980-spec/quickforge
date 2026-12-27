package com.quickforge.server;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

/**
 * 物品修改层 —— 这一层是「换版本时要重写」的部分。
 * 1.20.1 用 NBT：Enchantments 列表（id 字符串 + lvl short）、Unbreakable、HideFlags。
 * 搭到 1.20.5+ / 1.21 时，这里要改成 DataComponents（enchantments / unbreakable 组件）。
 */
public final class ItemEditor {

    /** 原版把等级存在 short 里，所以上限 32767；再大也没有意义 */
    public static final int MAX_LEVEL = 32767;

    private ItemEditor() {
    }

    public static void apply(ServerPlayer player,
                             Map<ResourceLocation, Integer> enchantments,
                             boolean unbreakable,
                             boolean hideFlags,
                             boolean clearFirst,
                             boolean special,
                             int durability,
                             boolean clearEnchantsOnly) {
        if (player == null) {
            return;
        }
        if (!player.hasPermissions(2)) {
            player.displayClientMessage(
                    Component.translatable("msg.quickforge.noperm").withStyle(ChatFormatting.RED), false);
            return;
        }

        ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
        if (held.isEmpty()) {
            player.displayClientMessage(
                    Component.translatable("msg.quickforge.empty").withStyle(ChatFormatting.RED), false);
            return;
        }

        // 「清除附魔」按钮：只删附魔，不动其他东西
        if (clearEnchantsOnly) {
            ItemStack cleared = held.copy();
            CompoundTag clearedTag = cleared.getOrCreateTag();
            clearedTag.remove("Enchantments");
            clearedTag.remove("StoredEnchantments");
            cleared.setTag(clearedTag);
            player.setItemInHand(InteractionHand.MAIN_HAND, cleared);
            player.inventoryMenu.broadcastChanges();
            player.displayClientMessage(
                    Component.translatable("msg.quickforge.ench_cleared", cleared.getHoverName())
                            .withStyle(ChatFormatting.GREEN), false);
            return;
        }

        // 普通模式只允许不可堆叠物品；特殊模式放开
        if (!special && held.getMaxStackSize() > 1) {
            player.displayClientMessage(
                    Component.translatable("msg.quickforge.not_tool").withStyle(ChatFormatting.RED), false);
            return;
        }

        ItemStack edited = held.copy();
        CompoundTag tag = edited.getOrCreateTag();

        // 附魔书写的是 StoredEnchantments，写错字段在铁砧里是不生效的
        String key = edited.is(net.minecraft.world.item.Items.ENCHANTED_BOOK)
                ? "StoredEnchantments"
                : "Enchantments";

        if (clearFirst) {
            tag.remove("Enchantments");
            tag.remove("StoredEnchantments");
            tag.remove("Unbreakable");
        }

        if (!enchantments.isEmpty()) {
            ListTag list = clearFirst
                    ? new ListTag()
                    : tag.getList(key, CompoundTag.TAG_COMPOUND).copy();

            for (Map.Entry<ResourceLocation, Integer> entry : enchantments.entrySet()) {
                String id = entry.getKey().toString();
                int level = Mth.clamp(entry.getValue(), 1, MAX_LEVEL);

                // 同 id 的旧条目先删掉，避免同一个附魔出现两条
                for (int i = list.size() - 1; i >= 0; i--) {
                    if (id.equals(list.getCompound(i).getString("id"))) {
                        list.remove(i);
                    }
                }

                CompoundTag ench = new CompoundTag();
                ench.putString("id", id);
                ench.putShort("lvl", (short) level);
                list.add(ench);
            }
            tag.put(key, list);
        }

        if (unbreakable) {
            tag.putBoolean("Unbreakable", true);
        }

        if (special) {
            // 特殊模式：清掉铁砧惩罚，避免"过于昂贵"导致物品在铁砧里动不了
            tag.putInt("RepairCost", 0);
        }

        if (hideFlags) {
            // 1 = 隐藏附魔，4 = 隐藏无法破坏
            int flags = tag.getInt("HideFlags");
            tag.putInt("HideFlags", flags | 1 | 4);
        }

        edited.setTag(tag);

        // 特殊模式：改写剩余耐久（durability = 剩余值，-1 表示不改）
        if (special && durability >= 0) {
            int maxDamage = edited.getMaxDamage();
            if (maxDamage > 0) {
                int remaining = Math.max(0, Math.min(durability, maxDamage));
                edited.setDamageValue(maxDamage - remaining);
            }
        }

        player.setItemInHand(InteractionHand.MAIN_HAND, edited);
        player.inventoryMenu.broadcastChanges();

        player.displayClientMessage(
                Component.translatable("msg.quickforge.applied", edited.getHoverName())
                        .withStyle(ChatFormatting.GREEN), false);
    }
}
