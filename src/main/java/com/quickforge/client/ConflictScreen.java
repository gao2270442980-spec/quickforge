package com.quickforge.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.List;

/**
 * 冲突确认弹窗。
 * 原版规则里互斥的附魔同时存在时（例如三叉戟上的忠诚 + 激流），
 * 物品行为会变得不可预测，所以这里拦一道确认。
 */
public class ConflictScreen extends Screen {

    private static final int MAX_LINES = 6;

    private final QuickForgeScreen parent;
    private final List<Enchantment[]> conflicts;
    private final Runnable onConfirm;

    private int left;
    private int top;
    private int panelW;
    private int panelH;

    public ConflictScreen(QuickForgeScreen parent, List<Enchantment[]> conflicts, Runnable onConfirm) {
        super(Component.translatable("gui.quickforge.conflict.title"));
        this.parent = parent;
        this.conflicts = conflicts;
        this.onConfirm = onConfirm;
    }

    @Override
    protected void init() {
        super.init();
        panelW = Math.min(360, this.width - 20);
        panelH = Math.min(180, this.height - 20);
        left = (this.width - panelW) / 2;
        top = (this.height - panelH) / 2;

        int bw = Math.max(80, (panelW - 40) / 2);
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.quickforge.conflict.continue"),
                        b -> {
                            this.onConfirm.run();
                        })
                .bounds(left + 12, top + panelH - 30, bw, 20).build());

        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.quickforge.conflict.back"),
                        b -> this.minecraft.setScreen(this.parent))
                .bounds(left + panelW - 12 - bw, top + panelH - 30, bw, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);

        g.fill(left - 4, top - 4, left + panelW + 4, top + panelH + 4, 0xF0181010);
        g.fill(left - 4, top - 4, left + panelW + 4, top - 2, 0xFFD9534F);

        super.render(g, mouseX, mouseY, partialTick);

        g.drawCenteredString(this.font, this.title, left + panelW / 2, top + 8, 0xFFFF6666);

        // 说明文字（自动换行）
        Component desc = Component.translatable("gui.quickforge.conflict.desc");
        int y = top + 24;
        for (var line : this.font.split(desc, panelW - 24)) {
            g.drawString(this.font, line, left + 12, y, 0xFFBBBBBB, false);
            y += 11;
        }

        y += 4;
        int shown = 0;
        for (Enchantment[] pair : conflicts) {
            if (shown >= MAX_LINES) break;
            Component line = Component.translatable(pair[0].getDescriptionId())
                    .append("  ×  ")
                    .append(Component.translatable(pair[1].getDescriptionId()))
                    .withStyle(net.minecraft.ChatFormatting.YELLOW);
            g.drawString(this.font, line, left + 16, y, 0xFFFFFF00, false);
            y += 12;
            shown++;
        }

        if (conflicts.size() > MAX_LINES) {
            g.drawString(this.font,
                    Component.translatable("gui.quickforge.conflict.more", conflicts.size() - MAX_LINES),
                    left + 16, y, 0xFF999999, false);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }
}
