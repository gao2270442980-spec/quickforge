package com.quickforge.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 通用二次确认弹窗（清除附魔 / 清除效果时用）。
 * 取消会返回调用它的界面，界面状态由调用方自己保持。
 */
public class ConfirmActionScreen extends Screen {

    private final Screen parent;
    private final Component message;
    private final Runnable onConfirm;

    private int left;
    private int top;
    private int panelW;
    private int panelH;

    public ConfirmActionScreen(Screen parent, Component title, Component message, Runnable onConfirm) {
        super(title);
        this.parent = parent;
        this.message = message;
        this.onConfirm = onConfirm;
    }

    @Override
    protected void init() {
        super.init();
        panelW = Math.min(320, this.width - 20);
        panelH = Math.min(140, this.height - 20);
        left = (this.width - panelW) / 2;
        top = (this.height - panelH) / 2;

        int bw = Math.max(80, (panelW - 40) / 2);
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.quickforge.confirm.yes"),
                        b -> onConfirm.run())
                .bounds(left + 12, top + panelH - 30, bw, 20).build());

        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.quickforge.cancel"),
                        b -> this.minecraft.setScreen(this.parent))
                .bounds(left + panelW - 12 - bw, top + panelH - 30, bw, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        g.fill(left - 4, top - 4, left + panelW + 4, top + panelH + 4, 0xF0161212);
        g.fill(left - 4, top - 4, left + panelW + 4, top - 2, 0xFFD9A441);

        super.render(g, mouseX, mouseY, partialTick);

        g.drawCenteredString(this.font, this.title, left + panelW / 2, top + 8, 0xFFFFFFFF);

        int y = top + 26;
        for (var line : this.font.split(this.message, panelW - 24)) {
            g.drawString(this.font, line, left + 12, y, 0xFFCCCCCC, false);
            y += 11;
        }
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
