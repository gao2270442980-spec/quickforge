package com.quickforge.server;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;

/**
 * 药水效果施加层（服务端）。
 * 对应 /effect give 的原版行为：等级 1 = 放大系数 0，持续时间 -1 = 无限。
 */
public final class EffectEditor {

    /** 界面允许的最高等级：255 → 放大系数 254 */
    public static final int MAX_EFFECT_LEVEL = 255;
    /** 非无限时的最大秒数，防止 *20 后溢出 int */
    public static final int MAX_SECONDS = 1_000_000;

    private EffectEditor() {
    }

    public static void apply(ServerPlayer sender,
                             String targetName,
                             Map<ResourceLocation, Integer> effects,
                             int seconds,
                             boolean infinite,
                             boolean particles,
                             boolean clearAll) {
        if (sender == null) {
            return;
        }
        if (!sender.hasPermissions(2)) {
            sender.displayClientMessage(
                    Component.translatable("msg.quickforge.noperm").withStyle(ChatFormatting.RED), false);
            return;
        }

        // 选择目标：留空 = 自己，否则按玩家名查找在线玩家
        ServerPlayer target = sender;
        if (targetName != null && !targetName.isBlank()) {
            String name = targetName.trim();
            ServerPlayer found = sender.getServer() == null
                    ? null
                    : sender.getServer().getPlayerList().getPlayerByName(name);
            if (found == null) {
                sender.displayClientMessage(
                        Component.translatable("msg.quickforge.effects.noplayer", name)
                                .withStyle(ChatFormatting.RED), false);
                return;
            }
            target = found;
        }

        // 「清除效果」按钮：清空目标身上所有状态效果
        if (clearAll) {
            target.removeAllEffects();
            sender.displayClientMessage(
                    Component.translatable("msg.quickforge.effects.cleared", target.getDisplayName())
                            .withStyle(ChatFormatting.GREEN), false);
            return;
        }

        if (effects.isEmpty()) {
            sender.displayClientMessage(
                    Component.translatable("msg.quickforge.effects.none").withStyle(ChatFormatting.RED), false);
            return;
        }

        int durationTicks = infinite
                ? -1
                : Math.max(1, Math.min(seconds, MAX_SECONDS)) * 20;

        int applied = 0;
        for (Map.Entry<ResourceLocation, Integer> entry : effects.entrySet()) {
            MobEffect effect = ForgeRegistries.MOB_EFFECTS.getValue(entry.getKey());
            if (effect == null) {
                continue;
            }
            int level = Math.max(1, Math.min(entry.getValue(), MAX_EFFECT_LEVEL));
            int amplifier = level - 1; // 等级 1 = 效果 I

            // ambient=false，可见性由粒子开关决定，显示图标
            target.addEffect(new MobEffectInstance(effect, durationTicks, amplifier, false, particles, true));
            applied++;
        }

        if (applied == 0) {
            sender.displayClientMessage(
                    Component.translatable("msg.quickforge.effects.none").withStyle(ChatFormatting.RED), false);
            return;
        }

        String timeText = infinite
                ? Component.translatable("gui.quickforge.effects.infinite").getString()
                : (Math.max(1, Math.min(seconds, MAX_SECONDS)) + Component.translatable("gui.quickforge.effects.seconds").getString());

        sender.displayClientMessage(
                Component.translatable("msg.quickforge.effects.applied",
                        target.getDisplayName(), applied, timeText).withStyle(ChatFormatting.GREEN), false);
    }
}
