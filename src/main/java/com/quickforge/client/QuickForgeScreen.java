package com.quickforge.client;

import com.quickforge.network.ApplyPacket;
import com.quickforge.network.EffectPacket;
import com.quickforge.network.QuickForgeNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 快捷附魔台界面。
 * 三个页签：
 *   1. 适用附魔 —— 按主手物品筛选能附的附魔
 *   2. 全部附魔 —— 所有附魔（含不适用，灰色）
 *   3. 药水效果 —— 给指定玩家施加状态效果（等级 1~255，时间可无限，粒子可关）
 * 顶部有搜索框，列表滚动条可拖动；物品页/效果页各有一个「清除」入口。
 */
public class QuickForgeScreen extends Screen {

    private static final int MAX_LEVEL = 32767;
    private static final int MAX_EFFECT_LEVEL = 255;
    private static final int MAX_SECONDS = 1_000_000;
    private static final int ROW_H = 18;

    private static final int TAB_APPLICABLE = 0;
    private static final int TAB_ALL = 1;
    private static final int TAB_EFFECTS = 2;

    private int left;
    private int top;
    private int panelW;
    private int panelH;
    private int listTop;
    private int listBottom;
    private int visibleRows;

    private int tab = TAB_APPLICABLE;
    private int scroll = 0;

    /** 当前页签构建出的全部候选行 */
    private final List<Row> allRows = new ArrayList<>();
    /** 经搜索框过滤后的可见行 */
    private final List<Row> rows = new ArrayList<>();
    private final Map<ResourceLocation, String> levelCache = new HashMap<>();
    private final Map<ResourceLocation, String> effectCache = new HashMap<>();
    private String filter = "";
    private EditBox searchBox;

    // 物品页状态
    private boolean unbreakable = true;
    private boolean hideFlags = false;
    private boolean clearFirst = true;
    /** 特殊模式：任意物品（含可堆叠）都能附魔 */
    private boolean special = false;

    // 药水效果页状态
    private boolean infinite = false;
    private boolean particles = true;
    private String effTargetCache;
    private String effDurCache;

    private EditBox durBox;
    private int heldMaxDamage;
    private String durCache;

    private EditBox effTarget;
    private EditBox effDur;

    private Button specialBtn;
    private Button unbBtn;
    private Button hideBtn;
    private Button clearBtn;
    private Button effInfBtn;
    private Button effPartBtn;

    private boolean draggingScroll = false;

    public QuickForgeScreen() {
        super(Component.translatable("gui.quickforge.title"));
    }

    // ------------------------------------------------------------------ 布局

    @Override
    protected void init() {
        super.init();

        panelW = Math.min(430, this.width - 12);
        panelH = Math.min(300, this.height - 12);
        left = (this.width - panelW) / 2;
        top = (this.height - panelH) / 2;

        listTop = top + 56;
        listBottom = top + panelH - 74;
        visibleRows = Math.max(1, (listBottom - listTop) / ROW_H);

        // 搜索框（在构建行之前建好，responder 里只做过滤，不重建控件）
        searchBox = new EditBox(this.font, left + 10, top + 38, panelW - 20, 14,
                Component.translatable("gui.quickforge.search.hint"));
        searchBox.setMaxLength(40);
        searchBox.setValue(filter == null ? "" : filter);
        searchBox.setResponder(s -> {
            filter = s;
            applyFilter();
        });
        this.addRenderableWidget(searchBox);

        buildRows();

        // 页签
        this.addRenderableWidget(Button.builder(
                        tabLabel("gui.quickforge.tab.applicable", tab == TAB_APPLICABLE),
                        b -> switchTab(TAB_APPLICABLE))
                .bounds(left + 8, top + 20, 76, 16).build());

        this.addRenderableWidget(Button.builder(
                        tabLabel("gui.quickforge.tab.all", tab == TAB_ALL),
                        b -> switchTab(TAB_ALL))
                .bounds(left + 88, top + 20, 76, 16).build());

        this.addRenderableWidget(Button.builder(
                        tabLabel("gui.quickforge.tab.effects", tab == TAB_EFFECTS),
                        b -> switchTab(TAB_EFFECTS))
                .bounds(left + 168, top + 20, 76, 16).build());

        // 全部填满：附魔页填 999，效果页填 255
        int fillX = left + panelW - 70;
        this.addRenderableWidget(Button.builder(
                        Component.translatable(tab == TAB_EFFECTS
                                ? "gui.quickforge.fill255" : "gui.quickforge.fill999"),
                        b -> rows.forEach(r -> r.level().setValue(tab == TAB_EFFECTS ? "255" : "999")))
                .bounds(fillX, top + 20, 62, 16).build());

        if (tab == TAB_EFFECTS) {
            initEffectControls();
        } else {
            initItemControls(fillX);
        }

        // 应用 / 取消（两种页签共用）
        this.addRenderableWidget(Button.builder(Component.translatable("gui.quickforge.apply"), b -> apply())
                .bounds(left + panelW - 166, top + panelH - 26, 76, 18).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.quickforge.cancel"), b -> onClose())
                .bounds(left + panelW - 84, top + panelH - 26, 76, 18).build());
    }

    /** 物品页：特殊模式 + 耐久 + 三个开关 + 清除附魔 */
    private void initItemControls(int fillX) {
        effTarget = null;
        effDur = null;
        effInfBtn = null;
        effPartBtn = null;

        this.specialBtn = this.addRenderableWidget(Button.builder(
                        toggleLabel("gui.quickforge.special", special),
                        b -> {
                            special = !special;
                            refreshToggles();
                            if (durBox != null) {
                                durBox.setEditable(special);
                            }
                        })
                .bounds(fillX - 100, top + 20, 96, 16).build());

        // 耐久行
        ItemStack heldNow = heldStack();
        heldMaxDamage = heldNow.getMaxDamage();
        if (heldMaxDamage > 0) {
            durBox = new EditBox(this.font, left + 34, top + panelH - 70, 56, 16, Component.empty());
            durBox.setMaxLength(6);
            durBox.setFilter(s -> s.isEmpty() || s.matches("\\d{0,6}"));
            String initVal = durCache != null
                    ? durCache
                    : String.valueOf(heldMaxDamage - heldNow.getDamageValue());
            durBox.setValue(initVal);
            durBox.setEditable(special);
            this.addRenderableWidget(durBox);
        } else {
            durBox = null;
        }

        // 清除附魔按钮（右侧，避开耐久文字）
        this.addRenderableWidget(Button.builder(Component.translatable("gui.quickforge.clear_ench"),
                        b -> confirmClearEnchants())
                .bounds(left + panelW - 92, top + panelH - 70, 82, 16).build());

        // 三个开关
        int bw = Math.max(64, (panelW - 20 - 16) / 3);
        int by = top + panelH - 50;
        this.unbBtn = this.addRenderableWidget(Button.builder(
                        toggleLabel("gui.quickforge.unbreakable", unbreakable),
                        b -> {
                            unbreakable = !unbreakable;
                            refreshToggles();
                        })
                .bounds(left + 10, by, bw, 16).build());
        this.hideBtn = this.addRenderableWidget(Button.builder(
                        toggleLabel("gui.quickforge.hide", hideFlags),
                        b -> {
                            hideFlags = !hideFlags;
                            refreshToggles();
                        })
                .bounds(left + 10 + bw + 8, by, bw, 16).build());
        this.clearBtn = this.addRenderableWidget(Button.builder(
                        toggleLabel("gui.quickforge.clear", clearFirst),
                        b -> {
                            clearFirst = !clearFirst;
                            refreshToggles();
                        })
                .bounds(left + 10 + (bw + 8) * 2, by, bw, 16).build());
    }

    /** 药水效果页：目标玩家 + 持续时间 + 无限/粒子开关 + 清除效果 */
    private void initEffectControls() {
        specialBtn = null;
        unbBtn = null;
        hideBtn = null;
        clearBtn = null;
        durBox = null;

        // 目标玩家（留空 = 自己）
        effTarget = new EditBox(this.font, left + 34, top + panelH - 70, 110, 16, Component.empty());
        effTarget.setMaxLength(16);
        effTarget.setValue(effTargetCache == null ? "" : effTargetCache);
        this.addRenderableWidget(effTarget);

        // 清除效果按钮
        this.addRenderableWidget(Button.builder(Component.translatable("gui.quickforge.clear_eff"),
                        b -> confirmClearEffects())
                .bounds(left + panelW - 92, top + panelH - 70, 82, 16).build());

        // 持续时间（秒）
        effDur = new EditBox(this.font, left + 56, top + panelH - 48, 40, 16, Component.empty());
        effDur.setMaxLength(7);
        effDur.setFilter(s -> s.isEmpty() || s.matches("\\d{0,7}"));
        effDur.setValue(effDurCache != null ? effDurCache : "30");
        effDur.setEditable(!infinite);
        this.addRenderableWidget(effDur);

        this.effInfBtn = this.addRenderableWidget(Button.builder(
                        toggleLabel("gui.quickforge.effects.infinite", infinite),
                        b -> {
                            infinite = !infinite;
                            if (effDur != null) {
                                effDur.setEditable(!infinite);
                            }
                            refreshToggles();
                        })
                .bounds(left + 100, top + panelH - 48, 58, 16).build());

        this.effPartBtn = this.addRenderableWidget(Button.builder(
                        toggleLabel("gui.quickforge.effects.particles", particles),
                        b -> {
                            particles = !particles;
                            refreshToggles();
                        })
                .bounds(left + 162, top + panelH - 48, 86, 16).build());
    }

    // ------------------------------------------------------------------ 行构建与过滤

    private void buildRows() {
        allRows.clear();
        rows.clear();

        if (tab == TAB_EFFECTS) {
            List<MobEffect> list = new ArrayList<>(ForgeRegistries.MOB_EFFECTS.getValues());
            list.sort(Comparator.comparing(MobEffect::getDescriptionId));
            for (MobEffect eff : list) {
                ResourceLocation id = ForgeRegistries.MOB_EFFECTS.getKey(eff);
                if (id == null) {
                    continue;
                }
                EditBox box = new EditBox(this.font, 0, 0, 46, 15, Component.empty());
                box.setMaxLength(3);
                box.setFilter(s -> s.isEmpty() || s.matches("\\d{0,3}"));
                String cached = effectCache.get(id);
                if (cached != null && !cached.isEmpty()) {
                    box.setValue(cached);
                }
                this.addRenderableWidget(box);

                Component label = Component.translatable(eff.getDescriptionId());
                String search = (label.getString() + " " + id).toLowerCase(Locale.ROOT);
                allRows.add(new Row(id, label, search, box, true, null));
            }
        } else {
            ItemStack held = heldStack();
            List<Enchantment> list = collect(held, tab);
            for (Enchantment ench : list) {
                ResourceLocation id = ForgeRegistries.ENCHANTMENTS.getKey(ench);
                if (id == null) {
                    continue;
                }
                EditBox box = new EditBox(this.font, 0, 0, 46, 15, Component.empty());
                box.setMaxLength(5);
                box.setFilter(s -> s.isEmpty() || s.matches("\\d{0,5}"));
                String cached = levelCache.get(id);
                if (cached != null && !cached.isEmpty()) {
                    box.setValue(cached);
                }
                this.addRenderableWidget(box);

                Component label = Component.translatable(ench.getDescriptionId());
                String search = (label.getString() + " " + id).toLowerCase(Locale.ROOT);
                allRows.add(new Row(id, label, search, box, false, ench));
            }
        }

        applyFilter();
    }

    /** 按当前搜索词重建 rows，并隐藏所有随后重新定位 */
    private void applyFilter() {
        String q = filter == null ? "" : filter.trim().toLowerCase(Locale.ROOT);
        rows.clear();
        for (Row r : allRows) {
            boolean match = q.isEmpty() || r.search().contains(q);
            if (match) {
                rows.add(r);
            }
        }
        for (Row r : allRows) {
            r.level().setVisible(false);
        }
        int maxS = maxScroll();
        if (scroll > maxS) {
            scroll = maxS;
        }
        if (scroll < 0) {
            scroll = 0;
        }
        layoutRows();
    }

    private List<Enchantment> collect(ItemStack held, int which) {
        List<Enchantment> out = new ArrayList<>();
        boolean book = !held.isEmpty()
                && (held.is(Items.BOOK) || held.is(Items.ENCHANTED_BOOK));

        for (Enchantment ench : ForgeRegistries.ENCHANTMENTS.getValues()) {
            if (which == TAB_APPLICABLE) {
                if (held.isEmpty()) {
                    continue;
                }
                boolean ok = book ? ench.isAllowedOnBooks() : ench.canEnchant(held);
                if (!ok) {
                    continue;
                }
            }
            out.add(ench);
        }
        out.sort(Comparator.comparing(Enchantment::getDescriptionId));
        return out;
    }

    private void layoutRows() {
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int y = listTop + (i - scroll) * ROW_H;
            boolean visible = i >= scroll && i < scroll + visibleRows;
            r.level().setX(left + panelW - 58);
            r.level().setY(y);
            r.level().setVisible(visible);
        }
    }

    private int maxScroll() {
        return Math.max(0, rows.size() - visibleRows);
    }

    private void switchTab(int newTab) {
        if (newTab == tab) {
            return;
        }
        stashLevels();
        tab = newTab;
        scroll = 0;
        filter = "";
        this.rebuildWidgets();
    }

    private void stashLevels() {
        for (Row r : rows) {
            String v = r.level().getValue();
            Map<ResourceLocation, String> cache = r.effect() ? effectCache : levelCache;
            if (v == null || v.isBlank()) {
                cache.remove(r.id());
            } else {
                cache.put(r.id(), v.trim());
            }
        }
        // 被过滤掉的旧行也要保留已填的值：用 allRows 再扫一遍更保险
        for (Row r : allRows) {
            String v = r.level().getValue();
            if (v == null) {
                continue;
            }
            Map<ResourceLocation, String> cache = r.effect() ? effectCache : levelCache;
            if (v.isBlank()) {
                cache.remove(r.id());
            } else {
                cache.put(r.id(), v.trim());
            }
        }
        if (tab == TAB_EFFECTS) {
            if (effTarget != null) {
                effTargetCache = effTarget.getValue();
            }
            if (effDur != null) {
                effDurCache = effDur.getValue();
            }
        } else if (durBox != null) {
            durCache = durBox.getValue();
        }
    }

    private void refreshToggles() {
        if (specialBtn != null) {
            specialBtn.setMessage(toggleLabel("gui.quickforge.special", special));
        }
        if (unbBtn != null) {
            unbBtn.setMessage(toggleLabel("gui.quickforge.unbreakable", unbreakable));
        }
        if (hideBtn != null) {
            hideBtn.setMessage(toggleLabel("gui.quickforge.hide", hideFlags));
        }
        if (clearBtn != null) {
            clearBtn.setMessage(toggleLabel("gui.quickforge.clear", clearFirst));
        }
        if (effInfBtn != null) {
            effInfBtn.setMessage(toggleLabel("gui.quickforge.effects.infinite", infinite));
        }
        if (effPartBtn != null) {
            effPartBtn.setMessage(toggleLabel("gui.quickforge.effects.particles", particles));
        }
    }

    private Component tabLabel(String key, boolean active) {
        return Component.literal(active ? "> " : "  ").append(Component.translatable(key));
    }

    private Component toggleLabel(String key, boolean on) {
        return Component.translatable(on ? "gui.quickforge.on" : "gui.quickforge.off")
                .append(" ")
                .append(Component.translatable(key));
    }

    private ItemStack heldStack() {
        return this.minecraft != null && this.minecraft.player != null
                ? this.minecraft.player.getMainHandItem()
                : ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ 清除操作

    private void confirmClearEnchants() {
        stashLevels();
        ItemStack held = heldStack();
        Component who = held.isEmpty()
                ? Component.translatable("gui.quickforge.no_item_short")
                : held.getHoverName();

        this.minecraft.setScreen(new ConfirmActionScreen(
                this,
                Component.translatable("gui.quickforge.clear_ench.confirm.title"),
                Component.translatable("gui.quickforge.clear_ench.confirm.desc", who),
                () -> {
                    QuickForgeNetwork.sendToServer(ApplyPacket.clearEnchants());
                    this.minecraft.setScreen(null);
                }));
    }

    private void confirmClearEffects() {
        stashLevels();
        String name = effTarget != null ? effTarget.getValue().trim() : "";
        Component who = name.isEmpty()
                ? Component.translatable("gui.quickforge.effects.self")
                : Component.literal(name);

        this.minecraft.setScreen(new ConfirmActionScreen(
                this,
                Component.translatable("gui.quickforge.clear_eff.confirm.title"),
                Component.translatable("gui.quickforge.clear_eff.confirm.desc", who),
                () -> {
                    QuickForgeNetwork.sendToServer(EffectPacket.clearEffects(name));
                    this.minecraft.setScreen(null);
                }));
    }

    // ------------------------------------------------------------------ 渲染

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);

        g.fill(left - 4, top - 4, left + panelW + 4, top + panelH + 4, 0xF0121212);
        g.fill(left - 4, top - 4, left + panelW + 4, top - 2, 0xFF4AA3DF);

        super.render(g, mouseX, mouseY, partialTick);

        g.drawCenteredString(this.font, this.title, left + panelW / 2, top + 6, 0xFFFFFFFF);

        ItemStack held = heldStack();
        if (!held.isEmpty()) {
            String name = held.getHoverName().getString();
            int x = left + panelW - 8 - this.font.width(name);
            if (x > left + 110) {
                g.drawString(this.font, name, x, top + 7, 0xFFAAAAAA, false);
            }
        }

        if (rows.isEmpty()) {
            Component hint;
            if (!filter.isBlank()) {
                hint = Component.translatable("gui.quickforge.no_match");
            } else if (tab == TAB_APPLICABLE) {
                hint = Component.translatable(held.isEmpty()
                        ? "gui.quickforge.no_item" : "gui.quickforge.no_applicable");
            } else {
                hint = Component.translatable("gui.quickforge.empty_list");
            }
            g.drawString(this.font, hint, left + 14, listTop + 6, 0xFF909090, false);
        } else {
            g.enableScissor(left + 4, listTop - 2, left + panelW - 4, listBottom + 2);
            int y = listTop;
            for (int i = scroll; i < Math.min(rows.size(), scroll + visibleRows); i++) {
                Row r = rows.get(i);
                int color;
                if (r.effect()) {
                    color = 0xFFDDDDDD;
                } else {
                    boolean fits = !held.isEmpty() && r.ench() != null && r.ench().canEnchant(held);
                    color = (tab == TAB_ALL && !fits) ? 0xFF7A7A7A : 0xFFDDDDDD;
                }
                g.drawString(this.font, r.label(), left + 14, y + 4, color, false);
                y += ROW_H;
            }
            g.disableScissor();
        }

        // 滚动条（可视区域加宽到 5px，热区 12px，支持拖动）
        if (rows.size() > visibleRows) {
            int trackH = listBottom - listTop;
            int barH = Math.max(12, trackH * visibleRows / rows.size());
            int barY = listTop + (trackH - barH) * scroll / Math.max(1, maxScroll());
            int bx0 = left + panelW - 7;
            int bx1 = left + panelW - 2;
            g.fill(bx0, listTop, bx1, listBottom, 0x40FFFFFF);
            g.fill(bx0, barY, bx1, barY + barH, draggingScroll ? 0xFF7FD4FF : 0xFF4AA3DF);
        }

        // 底部信息行
        if (tab == TAB_EFFECTS) {
            int y1 = top + panelH - 66;
            g.drawString(this.font, Component.translatable("gui.quickforge.effects.target"),
                    left + 10, y1, 0xFFDDDDDD, false);
            g.drawString(this.font, Component.translatable("gui.quickforge.effects.hint"),
                    left + 150, y1, 0xFF909090, false);

            int y2 = top + panelH - 44;
            g.drawString(this.font, Component.translatable("gui.quickforge.effects.duration"),
                    left + 10, y2, 0xFFDDDDDD, false);
        } else {
            int dy = top + panelH - 66;
            if (durBox != null) {
                g.drawString(this.font, Component.translatable("gui.quickforge.dur.remaining"),
                        left + 10, dy + 3, 0xFFDDDDDD, false);

                int remain = parseLevel(durBox.getValue());
                int remainClamped = Math.max(0, Math.min(remain, heldMaxDamage));
                int used = heldMaxDamage - remainClamped;

                g.drawString(this.font,
                        Component.translatable("gui.quickforge.dur.detail", heldMaxDamage, used),
                        left + 96, dy + 3, 0xFFAAAAAA, false);
            } else {
                g.drawString(this.font, Component.translatable("gui.quickforge.dur.none"),
                        left + 10, dy + 3, 0xFF909090, false);
            }
        }
    }

    // ------------------------------------------------------------------ 交互

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (rows.size() > visibleRows) {
            int next = Math.max(0, Math.min(scroll - (int) Math.signum(delta), maxScroll()));
            if (next != scroll) {
                scroll = next;
                layoutRows();
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && canDragScrollbar() && overScrollbar(mouseX, mouseY)) {
            draggingScroll = true;
            scrollToMouse(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingScroll && button == 0) {
            scrollToMouse(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingScroll && button == 0) {
            draggingScroll = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private boolean canDragScrollbar() {
        return rows.size() > visibleRows;
    }

    private boolean overScrollbar(double mouseX, double mouseY) {
        return mouseX >= left + panelW - 12 && mouseX <= left + panelW
                && mouseY >= listTop && mouseY <= listBottom;
    }

    private void scrollToMouse(double mouseY) {
        int maxS = maxScroll();
        if (maxS <= 0) {
            return;
        }
        int trackH = listBottom - listTop;
        int barH = Math.max(12, trackH * visibleRows / rows.size());
        double usable = Math.max(1, trackH - barH);
        double frac = (mouseY - listTop - barH / 2.0) / usable;
        frac = Math.max(0.0, Math.min(1.0, frac));
        int newScroll = (int) Math.round(frac * maxS);
        if (newScroll != scroll) {
            scroll = newScroll;
            layoutRows();
        }
    }

    // ------------------------------------------------------------------ 应用

    private void apply() {
        stashLevels();

        if (tab == TAB_EFFECTS) {
            applyEffects();
            return;
        }

        Map<ResourceLocation, Integer> enchants = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, String> e : levelCache.entrySet()) {
            int lvl = parseLevel(e.getValue());
            if (lvl > 0) {
                enchants.put(e.getKey(), lvl);
            }
        }
        for (Row r : rows) {
            int lvl = parseLevel(r.level().getValue());
            if (lvl > 0) {
                enchants.put(r.id(), lvl);
            }
        }

        // 特殊模式才允许改耐久，-1 表示不改
        int durability = -1;
        if (special && durBox != null) {
            String dv = durBox.getValue();
            if (dv != null && !dv.isBlank()) {
                try {
                    durability = Math.max(0, Math.min(Integer.parseInt(dv.trim()), heldMaxDamage));
                } catch (NumberFormatException ignored) {
                    durability = -1;
                }
            }
        }

        // 先查冲突，冲突则弹二次确认
        List<Enchantment[]> conflicts = findConflicts(enchants);
        if (!conflicts.isEmpty()) {
            final int finalDurability = durability;
            this.minecraft.setScreen(new ConflictScreen(this, conflicts, () -> {
                QuickForgeNetwork.sendToServer(new ApplyPacket(enchants, unbreakable, hideFlags,
                        clearFirst, special, finalDurability, false));
                this.minecraft.setScreen(null);
            }));
            return;
        }

        QuickForgeNetwork.sendToServer(new ApplyPacket(enchants, unbreakable, hideFlags, clearFirst,
                special, durability, false));
        this.onClose();
    }

    private void applyEffects() {
        Map<ResourceLocation, Integer> chosen = new LinkedHashMap<>();
        for (Row r : rows) {
            int lvl = parseEffectLevel(r.level().getValue());
            if (lvl > 0) {
                chosen.put(r.id(), lvl);
            }
        }
        for (Map.Entry<ResourceLocation, String> e : effectCache.entrySet()) {
            int lvl = parseEffectLevel(e.getValue());
            if (lvl > 0) {
                chosen.putIfAbsent(e.getKey(), lvl);
            }
        }

        String target = effTarget != null ? effTarget.getValue().trim() : "";
        int seconds = 30;
        if (effDur != null && effDur.getValue() != null && !effDur.getValue().isBlank()) {
            try {
                seconds = Math.max(1, Math.min(Integer.parseInt(effDur.getValue().trim()), MAX_SECONDS));
            } catch (NumberFormatException ignored) {
                seconds = 30;
            }
        }

        QuickForgeNetwork.sendToServer(new EffectPacket(target, chosen, seconds, infinite, particles, false));
        this.onClose();
    }

    /**
     * 找出最终会同时存在于物品上的互斥附魔。
     * 「清空原有」关掉时，物品上已有的附魔也要算进来，因为它们会保留。
     */
    private List<Enchantment[]> findConflicts(Map<ResourceLocation, Integer> selected) {
        LinkedHashSet<Enchantment> all = new LinkedHashSet<>();
        ItemStack held = heldStack();
        if (!clearFirst && !held.isEmpty()) {
            all.addAll(EnchantmentHelper.getEnchantments(held).keySet());
        }
        for (ResourceLocation id : selected.keySet()) {
            Enchantment ench = ForgeRegistries.ENCHANTMENTS.getValue(id);
            if (ench != null) {
                all.add(ench);
            }
        }

        List<Enchantment> list = new ArrayList<>(all);
        List<Enchantment[]> pairs = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            for (int j = i + 1; j < list.size(); j++) {
                if (!list.get(i).isCompatibleWith(list.get(j))) {
                    pairs.add(new Enchantment[]{list.get(i), list.get(j)});
                }
            }
        }
        return pairs;
    }

    private static int parseLevel(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        try {
            int v = Integer.parseInt(text.trim());
            return Math.max(0, Math.min(v, MAX_LEVEL));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static int parseEffectLevel(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        try {
            int v = Integer.parseInt(text.trim());
            return Math.max(0, Math.min(v, MAX_EFFECT_LEVEL));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record Row(ResourceLocation id, Component label, String search, EditBox level,
                       boolean effect, Enchantment ench) {
    }
}
