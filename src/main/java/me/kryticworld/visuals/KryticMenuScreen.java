package me.kryticworld.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

public class KryticMenuScreen extends Screen {
    private enum Tab {
        VISUALS("Visuals", VisualConfig.ModuleTab.VISUALS),
        HUD("HUD", VisualConfig.ModuleTab.HUD),
        UTILITIES("Utilities", VisualConfig.ModuleTab.UTILITIES);

        final String label;
        final VisualConfig.ModuleTab configTab;

        Tab(String label, VisualConfig.ModuleTab configTab) {
            this.label = label;
            this.configTab = configTab;
        }
    }

    enum SettingKind { TOGGLE, VALUE, COLOR, ACTION, INFO, SIZE_BAR }

    record SettingEntry(
            String key,
            String label,
            SettingKind kind,
            BooleanSupplier boolGetter,
            Supplier<String> valueGetter,
            Runnable onClick,
            Runnable rawCycle,
            VisualConfig.ModuleId sizeModule
    ) {
        int height() {
            return kind == SettingKind.SIZE_BAR ? 40 : 26;
        }

        static SettingEntry toggle(String key, String label, BooleanSupplier getter, Runnable onToggle) {
            return new SettingEntry(key, label, SettingKind.TOGGLE, getter, null, () -> {
                onToggle.run();
                VisualConfig.save();
            }, null, null);
        }

        static SettingEntry cycle(String key, String label, Supplier<String> valueGetter, Runnable onCycle) {
            return new SettingEntry(key, label, SettingKind.VALUE, null, valueGetter, () -> {
                onCycle.run();
                VisualConfig.save();
            }, onCycle, null);
        }

        static SettingEntry color(String key, String label, Supplier<String> valueGetter, Runnable onCycle) {
            return new SettingEntry(key, label, SettingKind.COLOR, null, valueGetter, () -> {
                onCycle.run();
                VisualConfig.save();
            }, onCycle, null);
        }

        static SettingEntry action(String key, String label, String badgeText, Runnable onAction) {
            return new SettingEntry(key, label, SettingKind.ACTION, null, () -> badgeText, onAction, null, null);
        }

        static SettingEntry info(String key, String label, Supplier<String> badgeGetter) {
            return new SettingEntry(key, label, SettingKind.INFO, null, badgeGetter, null, null, null);
        }

        static SettingEntry sizeBar(VisualConfig.ModuleId id) {
            return new SettingEntry("size_" + id.key, "Размер", SettingKind.SIZE_BAR, null, null, null, null, id);
        }
    }

    private record Layout(
            int px, int py, int panelW, int panelH,
            int sideX, int sideY, int sideW, int sideH, boolean sideDockedInside
    ) {
        boolean inMain(double mx, double my) {
            return mx >= px && mx <= px + panelW && my >= py && my <= py + panelH;
        }
        boolean inSide(double mx, double my) {
            return mx >= sideX && mx <= sideX + sideW && my >= sideY && my <= sideY + sideH;
        }
    }

    private Tab currentTab = Tab.VISUALS;
    private boolean searchActive = false;
    private String searchQuery = "";

    private int mainScroll = 0;
    private int sideScroll = 0;
    private boolean draggingMainScrollbar = false;
    private boolean draggingSideScrollbar = false;

    private boolean settingsOpen = false;
    private Tab settingsTabTarget = null;
    private VisualConfig.ModuleId settingsModuleTarget = null;
    private String expandedSettingKey = null;
    private List<String> expandedOptions = List.of();

    private String lastActionKey = "";
    private long lastActionTime = 0L;

    // Smooth UI animations
    private final Map<String, Float> toggleAnims = new HashMap<>();
    private float sideAnim = 0f;
    private long lastAnimNanos = System.nanoTime();

    private final Screen parent;

    public KryticMenuScreen() {
        this(null);
    }

    public KryticMenuScreen(Screen parent) {
        super(Text.literal("KryticVisuals"));
        this.parent = parent;
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }

    private float updateFrameDt() {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, Math.max(0.001f, (now - lastAnimNanos) / 1_000_000_000.0f));
        lastAnimNanos = now;
        float targetSide = settingsOpen ? 1.0f : 0.0f;
        sideAnim += (targetSide - sideAnim) * Math.min(1.0f, dt * 16.0f);
        return dt;
    }

    private void drawAnimatedToggle(DrawContext context, String animKey, int x, int y, int w, int h,
                                    boolean enabled, int accent, float dt) {
        float target = enabled ? 1.0f : 0.0f;
        float cur = toggleAnims.getOrDefault(animKey, target);
        cur += (target - cur) * Math.min(1.0f, dt * 18.0f);
        if (Math.abs(target - cur) < 0.01f) cur = target;
        toggleAnims.put(animKey, cur);

        int bg = lerpArgb(0xFF33333D, accent, cur);
        SmoothUiRenderer.drawRoundedRect(context, x, y, w, h, h / 2, bg);
        int knobSize = h - 4;
        int travel = w - knobSize - 4;
        int knobX = Math.round(x + 2 + travel * cur);
        SmoothUiRenderer.drawRoundedRect(context, knobX, y + 2, knobSize, knobSize, knobSize / 2, 0xFFFFFFFF);
    }

    private static int lerpArgb(int c0, int c1, float t) {
        int a = Math.round(((c0 >>> 24) & 0xFF) + (((c1 >>> 24) & 0xFF) - ((c0 >>> 24) & 0xFF)) * t);
        int r = Math.round(((c0 >> 16) & 0xFF) + (((c1 >> 16) & 0xFF) - ((c0 >> 16) & 0xFF)) * t);
        int g = Math.round(((c0 >> 8) & 0xFF) + (((c1 >> 8) & 0xFF) - ((c0 >> 8) & 0xFF)) * t);
        int b = Math.round((c0 & 0xFF) + ((c1 & 0xFF) - (c0 & 0xFF)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private Layout computeLayout() {
        int panelH = Math.min(280, this.height - 24);
        int py = (this.height - panelH) / 2;

        if (!settingsOpen) {
            int panelW = Math.min(430, this.width - 24);
            int px = (this.width - panelW) / 2;
            return new Layout(px, py, panelW, panelH, 0, 0, 0, 0, false);
        }

        int sideW = Math.min(208, Math.max(170, (int) (this.width * 0.30)));
        int gap = 8;

        if (this.width >= 360 + gap + sideW + 16) {
            int panelW = Math.min(430, this.width - sideW - gap - 20);
            int totalW = panelW + gap + sideW;
            int px = (this.width - totalW) / 2;
            int sideX = px + panelW + gap;
            return new Layout(px, py, panelW, panelH, sideX, py, sideW, panelH, false);
        } else {
            int panelW = Math.min(430, this.width - 16);
            int px = (this.width - panelW) / 2;
            int dockedW = Math.min(200, panelW - 20);
            int sideX = px + panelW - dockedW - 8;
            int sideY = py + 38;
            int sideH = panelH - 46;
            return new Layout(px, py, panelW, panelH, sideX, sideY, dockedW, sideH, true);
        }
    }

    // ─── Rendering ──────────────────────────────────────────────────────

    private float currentFrameDt = 0.016f;

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        currentFrameDt = updateFrameDt();
        if (VisualConfig.menuDimBackground) {
            context.fill(0, 0, this.width, this.height, 0x66000000);
        }
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.NEW_YEAR_GUI)) {
            KryticTitleScreen.drawGuiSnowAndGarland(context, this.width, this.height);
        }

        Layout L = computeLayout();
        int accent = VisualConfig.getAccentColor();

        SmoothUiRenderer.drawRoundedRect(context, L.px - 2, L.py + 2, L.panelW + 4, L.panelH + 4, 14, 0x55000000);
        SmoothUiRenderer.drawRoundedRect(context, L.px, L.py, L.panelW, L.panelH, 12, 0xF2111218);
        SmoothUiRenderer.drawRoundedOutline(context, L.px, L.py, L.panelW, L.panelH, 12, 0x24FFFFFF);
        SmoothUiRenderer.drawRoundedOutline(context, L.px, L.py, L.panelW, L.panelH, 12, (accent & 0x00FFFFFF) | 0x1E000000);
        renderTopBar(context, L, mouseX, mouseY, accent);
        context.fill(L.px + 14, L.py + 34, L.px + L.panelW - 14, L.py + 35, 0x1AFFFFFF);

        renderModuleGrid(context, L, mouseX, mouseY, accent);

        if (settingsOpen && (settingsTabTarget != null || settingsModuleTarget != null)) {
            int slideOffset = Math.round((1.0f - sideAnim) * 18.0f);
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(slideOffset, 0);
            renderSettingsPanel(context, L, mouseX - slideOffset, mouseY, accent);
            context.getMatrices().popMatrix();
        }

        super.render(context, mouseX, mouseY, delta);
    }

    private void renderTopBar(DrawContext context, Layout L, int mouseX, int mouseY, int accent) {
        context.drawTexture(RenderPipelines.GUI_TEXTURED, HudRenderer.KV_ICON, L.px + 14, L.py + 9, 0f, 0f, 16, 16, 16, 16);

        float tx = L.px + 42;
        Tab hoveredTab = null;
        for (Tab tab : Tab.values()) {
            boolean active = (tab == currentTab);
            boolean target = (settingsOpen && settingsModuleTarget == null && settingsTabTarget == tab);
            float tw = SmoothFontRenderer.getWidth(tab.label, SmoothFontRenderer.SIZE_REGULAR);
            boolean hovered = mouseX >= tx - 6 && mouseX <= tx + tw + 6 && mouseY >= L.py + 3 && mouseY <= L.py + 32;
            if (hovered) hoveredTab = tab;

            int col = active ? 0xFFF8FAFC : (target ? accent : (hovered ? 0xFFE2E8F0 : 0xFF64748B));
            if (active) {
                SmoothUiRenderer.drawRoundedRect(context, Math.round(tx) - 6, L.py + 7, Math.round(tw) + 12, 20, 6, (accent & 0x00FFFFFF) | 0x22000000);
            } else if (hovered) {
                SmoothUiRenderer.drawRoundedRect(context, Math.round(tx) - 6, L.py + 7, Math.round(tw) + 12, 20, 6, 0x12FFFFFF);
            }
            SmoothFontRenderer.drawCenteredY(context, tab.label, tx, L.py + 4, 28, col, SmoothFontRenderer.SIZE_REGULAR);

            if (active) {
                SmoothUiRenderer.drawRoundedRect(context, Math.round(tx), L.py + 25, Math.max(10, Math.round(tw)), 2, 1, accent);
            }
            if (target) {
                SmoothUiRenderer.drawRoundedRect(context, Math.round(tx + tw + 2), L.py + 11, 3, 3, 1, accent);
            }
            tx += tw + 18;
        }

        int badgeX = L.px + L.panelW - 34;
        int badgeY = L.py + 7;
        SmoothUiRenderer.drawRoundedRect(context, badgeX, badgeY, 20, 20, 5, 0xFF1E1E26);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, HudRenderer.KV_ICON, badgeX + 2, badgeY + 2, 0f, 0f, 16, 16, 16, 16);
        SmoothUiRenderer.drawRoundedRect(context, badgeX + 14, badgeY + 14, 5, 5, 2, 0xFF22C55E);

        int gearBtnX = badgeX - 22;
        boolean gearActive = settingsOpen && settingsModuleTarget == null && settingsTabTarget == currentTab;
        boolean gearHover = mouseX >= gearBtnX - 2 && mouseX <= gearBtnX + 13 && mouseY >= L.py + 8 && mouseY <= L.py + 26;
        SmoothUiRenderer.drawGearIcon(context, gearBtnX, L.py + 12, 10, gearActive ? accent : (gearHover ? 0xFFF8FAFC : 0xFF94A3B8));

        int searchBtnX = gearBtnX - 20;
        if (searchActive) {
            int boxW = Math.min(96, Math.round(gearBtnX - tx - 10));
            if (boxW >= 44) {
                int boxX = gearBtnX - boxW - 6;
                SmoothUiRenderer.drawRoundedRect(context, boxX, L.py + 8, boxW, 18, 5, 0xFF1E1E26);
                String q = searchQuery.isEmpty() ? "Поиск..." : searchQuery;
                int qCol = searchQuery.isEmpty() ? 0xFF64748B : 0xFFF8FAFC;
                String trimmed = SmoothFontRenderer.trimToWidth(q, boxW - 20, SmoothFontRenderer.SIZE_SMALL);
                SmoothFontRenderer.drawCenteredY(context, trimmed, boxX + 6, L.py + 8, 18, qCol, SmoothFontRenderer.SIZE_SMALL);

                int clrX = boxX + boxW - 13;
                boolean clrHover = mouseX >= clrX - 2 && mouseX <= boxX + boxW && mouseY >= L.py + 8 && mouseY <= L.py + 26;
                SmoothUiRenderer.drawCloseIcon(context, clrX, L.py + 13, 8, clrHover ? 0xFFEF4444 : 0xFF64748B);
            }
        } else {
            boolean sHover = mouseX >= searchBtnX - 2 && mouseX <= searchBtnX + 13 && mouseY >= L.py + 8 && mouseY <= L.py + 26;
            SmoothUiRenderer.drawSearchIcon(context, searchBtnX, L.py + 12, 10, sHover ? 0xFFF8FAFC : 0xFF94A3B8);
        }

        if ((hoveredTab != null || gearHover) && !searchActive) {
            String tip = hoveredTab != null ? "ПКМ: настройки" : "Настройки";
            float tipW = SmoothFontRenderer.getWidth(tip, SmoothFontRenderer.SIZE_SMALL);
            float tipX = searchBtnX - tipW - 10;
            if (tipX > tx + 6) {
                SmoothFontRenderer.drawCenteredY(context, tip, tipX, L.py + 4, 28, 0xFF64748B, SmoothFontRenderer.SIZE_SMALL);
            }
        }
    }

    // ─── Scrollable 2-Column Module Grid ────────────────────────────────

    private void renderModuleGrid(DrawContext context, Layout L, int mouseX, int mouseY, int accent) {
        List<VisualConfig.ModuleId> list = getFilteredModules();
        int colGap = 10;
        int cardW = (L.panelW - 28 - colGap) / 2;
        int cardH = 30;
        int rowGap = 8;
        int startX = L.px + 14;
        int gridTop = L.py + 44;
        int bottomReserve = VisualConfig.showMenuHints ? 26 : 12;
        int gridBottom = L.py + L.panelH - bottomReserve;
        int visibleH = Math.max(30, gridBottom - gridTop);

        int rows = (list.size() + 1) / 2;
        int totalH = rows > 0 ? (rows * (cardH + rowGap) - rowGap) : 0;
        int maxScroll = Math.max(0, totalH - visibleH);
        mainScroll = clampInt(mainScroll, 0, maxScroll);

        context.enableScissor(L.px + 6, gridTop, L.px + L.panelW - 6, gridBottom);

        if (list.isEmpty()) {
            String empty = "Ничего не найдено";
            float ew = SmoothFontRenderer.getWidth(empty, SmoothFontRenderer.SIZE_REGULAR);
            SmoothFontRenderer.drawString(context, empty, L.px + (L.panelW - ew) * 0.5f, gridTop + 30, 0xFF64748B, SmoothFontRenderer.SIZE_REGULAR);
        } else {
            for (int i = 0; i < list.size(); i++) {
                VisualConfig.ModuleId id = list.get(i);
                VisualConfig.ModuleSettings cfg = VisualConfig.get(id);

                int col = i % 2;
                int row = i / 2;
                int cx = startX + col * (cardW + colGap);
                int cy = gridTop + row * (cardH + rowGap) - mainScroll;

                if (cy + cardH < gridTop || cy > gridBottom) continue;

                boolean blockByDocked = L.sideDockedInside && settingsOpen && L.inSide(mouseX, mouseY);
                boolean hovered = !blockByDocked
                        && mouseX >= cx && mouseX <= cx + cardW
                        && mouseY >= cy && mouseY <= cy + cardH
                        && mouseY >= gridTop && mouseY <= gridBottom;
                boolean selected = settingsOpen && settingsModuleTarget == id;

                int cardBg = hovered ? 0xFF232431 : (cfg.enabled ? 0xFF1B1C26 : 0xFF16161D);
                SmoothUiRenderer.drawRoundedRect(context, cx, cy, cardW, cardH, 7, cardBg);
                if (selected) {
                    SmoothUiRenderer.drawRoundedOutline(context, cx, cy, cardW, cardH, 7, accent);
                } else if (hovered) {
                    SmoothUiRenderer.drawRoundedOutline(context, cx, cy, cardW, cardH, 7, (accent & 0x00FFFFFF) | 0x45000000);
                } else if (cfg.enabled) {
                    SmoothUiRenderer.drawRoundedOutline(context, cx, cy, cardW, cardH, 7, (accent & 0x00FFFFFF) | 0x28000000);
                } else {
                    SmoothUiRenderer.drawRoundedOutline(context, cx, cy, cardW, cardH, 7, 0x10FFFFFF);
                }
                if (cfg.enabled) {
                    SmoothUiRenderer.drawRoundedRect(context, cx + 3, cy + 7, 2, cardH - 14, 1, accent);
                }

                boolean isProfileCard = (id == VisualConfig.ModuleId.PROFILES);
                int profW = isProfileCard ? (int) Math.ceil(SmoothFontRenderer.getWidth(VisualConfig.getProfileName(), SmoothFontRenderer.SIZE_SMALL)) + 14 : 34;
                int dotsX = cx + cardW - profW - 22;

                int maxTextW = Math.max(40, dotsX - (cx + 10) - 4);
                String name = SmoothFontRenderer.trimToWidth(id.displayName, maxTextW, SmoothFontRenderer.SIZE_REGULAR);
                int nameCol = (isProfileCard || cfg.enabled) ? 0xFFF8FAFC : 0xFF94A3B8;
                SmoothFontRenderer.drawCenteredY(context, name, cx + 10, cy, cardH, nameCol, SmoothFontRenderer.SIZE_REGULAR);

                if (isProfileCard) {
                    String prof = VisualConfig.getProfileName();
                    int bw = (int) Math.ceil(SmoothFontRenderer.getWidth(prof, SmoothFontRenderer.SIZE_SMALL)) + 10;
                    int bx = cx + cardW - bw - 8;
                    int by = cy + 8;
                    SmoothUiRenderer.drawRoundedRect(context, bx, by, bw, 14, 4, 0xFF272733);
                    SmoothFontRenderer.drawCenteredY(context, prof, bx + 5, by, 14, accent, SmoothFontRenderer.SIZE_SMALL);
                } else {
                    int swW = 24;
                    int swH = 12;
                    int swX = cx + cardW - swW - 10;
                    int swY = cy + (cardH - swH) / 2;
                    drawAnimatedToggle(context, "card_" + id.key, swX, swY, swW, swH, cfg.enabled, accent, currentFrameDt);
                }

                boolean dotsHover = hovered && mouseX >= dotsX && mouseX <= dotsX + 16 && mouseY >= cy + 6 && mouseY <= cy + cardH - 6;
                SmoothUiRenderer.drawDotsIcon(context, dotsX + 2, cy + 11, 12, 8, (selected || dotsHover) ? accent : 0xFF64748B);
            }
        }

        context.disableScissor();

        if (maxScroll > 0) {
            drawScrollbar(context, L.px + L.panelW - 7, gridTop, visibleH, totalH, mainScroll, maxScroll, accent, draggingMainScrollbar);
        }

        if (VisualConfig.showMenuHints) {
            String hint = "ЛКМ — вкл/выкл  •  ПКМ или ••• — настройки  •  В чате — перетаскивание";
            if (SmoothFontRenderer.getWidth(hint, SmoothFontRenderer.SIZE_SMALL) > L.panelW - 28) {
                hint = "ЛКМ — вкл  •  ПКМ или ••• — настройки";
            }
            SmoothFontRenderer.drawCenteredY(context, hint, L.px + 14, L.py + L.panelH - 22, 18, 0xFF64748B, SmoothFontRenderer.SIZE_SMALL);
        }
    }

    // ─── Right-Side Scrollable Settings Panel ───────────────────────────

    private void renderSettingsPanel(DrawContext context, Layout L, int mouseX, int mouseY, int accent) {
        int sx = L.sideX;
        int sy = L.sideY;
        int sw = L.sideW;
        int sh = L.sideH;

        if (L.sideDockedInside) {
            SmoothUiRenderer.drawRoundedRect(context, sx - 3, sy - 2, sw + 6, sh + 5, 12, 0xAA000000);
        } else {
            SmoothUiRenderer.drawRoundedRect(context, sx - 2, sy + 2, sw + 4, sh + 4, 14, 0x55000000);
        }
        SmoothUiRenderer.drawRoundedRect(context, sx, sy, sw, sh, 12, L.sideDockedInside ? 0xFA15161E : 0xF2111218);
        SmoothUiRenderer.drawRoundedOutline(context, sx, sy, sw, sh, 12, 0x24FFFFFF);
        SmoothUiRenderer.drawRoundedOutline(context, sx, sy, sw, sh, 12, (accent & 0x00FFFFFF) | 0x22000000);

        String rawTitle = settingsModuleTarget != null
                ? settingsModuleTarget.displayName
                : ("Настройки: " + settingsTabTarget.label);
        String title = SmoothFontRenderer.trimToWidth(rawTitle, sw - 38, SmoothFontRenderer.SIZE_HEADER);
        SmoothFontRenderer.drawCenteredY(context, title, sx + 12, sy + 4, 28, accent, SmoothFontRenderer.SIZE_HEADER);

        int closeX = sx + sw - 20;
        int closeY = sy + 12;
        boolean closeHover = mouseX >= closeX - 2 && mouseX <= closeX + 12 && mouseY >= closeY - 2 && mouseY <= closeY + 12;
        SmoothUiRenderer.drawCloseIcon(context, closeX, closeY, 9, closeHover ? 0xFFEF4444 : 0xFF94A3B8);

        context.fill(sx + 10, sy + 32, sx + sw - 10, sy + 33, 0x16FFFFFF);

        List<SettingEntry> items = getActiveSettingsList();
        int listTop = sy + 38;
        int listBottom = sy + sh - 22;
        int visibleH = Math.max(28, listBottom - listTop);
        int gap = 4;
        int totalH = computeSettingsTotalHeight(items, gap);
        int maxScroll = Math.max(0, totalH - visibleH);
        sideScroll = clampInt(sideScroll, 0, maxScroll);

        int contentW = sw - 16 - (maxScroll > 0 ? 7 : 0);

        context.enableScissor(sx + 4, listTop, sx + sw - 4, listBottom);

        long now = System.currentTimeMillis();
        int yCursor = listTop - sideScroll;
        for (SettingEntry entry : items) {
            int itemH = entry.height();
            boolean isExpanded = expandedSettingKey != null && entry.key.equals(expandedSettingKey) && !expandedOptions.isEmpty();
            int dropH = isExpanded ? (expandedOptions.size() * 19 + 8) : 0;
            int totalEntryH = itemH + (isExpanded ? dropH + 3 : 0);

            int rx = sx + 8;
            int ry = yCursor;
            yCursor += totalEntryH + gap;

            if (ry + totalEntryH < listTop || ry > listBottom) continue;

            if (entry.kind == SettingKind.SIZE_BAR) {
                renderSizeBarRow(context, entry.sizeModule, rx, ry, contentW, itemH, listTop, listBottom, mouseX, mouseY, accent);
                continue;
            }

            boolean interactive = entry.kind != SettingKind.INFO;
            boolean hovered = interactive
                    && mouseX >= rx && mouseX <= rx + contentW
                    && mouseY >= ry && mouseY <= ry + itemH
                    && mouseY >= listTop && mouseY <= listBottom;

            SmoothUiRenderer.drawRoundedRect(context, rx, ry, contentW, itemH, 6, hovered || isExpanded ? 0xFF23232F : 0xFF191920);
            if (isExpanded) {
                SmoothUiRenderer.drawRoundedOutline(context, rx, ry, contentW, itemH, 6, (accent & 0x00FFFFFF) | 0x66000000);
            }

            String chev = isExpanded ? " ▴" : " ▾";
            int rightCtrlW = switch (entry.kind) {
                case TOGGLE -> 26;
                case COLOR -> 16 + (int) Math.ceil(SmoothFontRenderer.getWidth(entry.valueGetter.get() + chev, SmoothFontRenderer.SIZE_SMALL)) + 10;
                case VALUE -> (int) Math.ceil(SmoothFontRenderer.getWidth(entry.valueGetter.get() + chev, SmoothFontRenderer.SIZE_SMALL)) + 12;
                case ACTION, INFO -> (int) Math.ceil(SmoothFontRenderer.getWidth(entry.valueGetter.get(), SmoothFontRenderer.SIZE_SMALL)) + 12;
                case SIZE_BAR -> 0;
            };

            int maxLabelW = Math.max(36, contentW - rightCtrlW - 14);
            String label = SmoothFontRenderer.trimToWidth(entry.label, maxLabelW, SmoothFontRenderer.SIZE_REGULAR);
            int labelCol = interactive ? 0xFFF8FAFC : 0xFF94A3B8;
            SmoothFontRenderer.drawCenteredY(context, label, rx + 8, ry, itemH, labelCol, SmoothFontRenderer.SIZE_REGULAR);

            switch (entry.kind) {
                case TOGGLE -> {
                    boolean on = entry.boolGetter.getAsBoolean();
                    int pillW = 22, pillH = 12;
                    int pillX = rx + contentW - pillW - 6;
                    int pillY = ry + (itemH - pillH) / 2;
                    drawAnimatedToggle(context, "set_" + entry.key, pillX, pillY, pillW, pillH, on, accent, currentFrameDt);
                }
                case VALUE -> {
                    String val = entry.valueGetter.get() + chev;
                    int bw = (int) Math.ceil(SmoothFontRenderer.getWidth(val, SmoothFontRenderer.SIZE_SMALL)) + 10;
                    int bx = rx + contentW - bw - 6;
                    int by = ry + 6;
                    SmoothUiRenderer.drawRoundedRect(context, bx, by, bw, 14, 4, 0xFF272733);
                    SmoothFontRenderer.drawCenteredY(context, val, bx + 5, by, 14, accent, SmoothFontRenderer.SIZE_SMALL);
                }
                case COLOR -> {
                    String rawVal = entry.valueGetter.get();
                    String val = rawVal + chev;
                    int tw = (int) Math.ceil(SmoothFontRenderer.getWidth(val, SmoothFontRenderer.SIZE_SMALL));
                    int bw = tw + 19;
                    int bx = rx + contentW - bw - 6;
                    int by = ry + 6;
                    SmoothUiRenderer.drawRoundedRect(context, bx, by, bw, 14, 4, 0xFF272733);
                    SmoothUiRenderer.drawRoundedRect(context, bx + 4, by + 3, 8, 8, 3, colorForLabel(rawVal, accent));
                    SmoothFontRenderer.drawCenteredY(context, val, bx + 15, by, 14, 0xFFF8FAFC, SmoothFontRenderer.SIZE_SMALL);
                }
                case ACTION -> {
                    boolean flashed = entry.key.equals(lastActionKey) && (now - lastActionTime < 1200L);
                    String txt = flashed ? "ОК!" : entry.valueGetter.get();
                    int bw = (int) Math.ceil(SmoothFontRenderer.getWidth(txt, SmoothFontRenderer.SIZE_SMALL)) + 10;
                    int bx = rx + contentW - bw - 6;
                    int by = ry + 6;
                    SmoothUiRenderer.drawRoundedRect(context, bx, by, bw, 14, 4, flashed ? 0xFF16A34A : 0xFF2A2A35);
                    SmoothFontRenderer.drawCenteredY(context, txt, bx + 5, by, 14, 0xFFF8FAFC, SmoothFontRenderer.SIZE_SMALL);
                }
                case INFO -> {
                    String txt = entry.valueGetter.get();
                    int bw = (int) Math.ceil(SmoothFontRenderer.getWidth(txt, SmoothFontRenderer.SIZE_SMALL)) + 10;
                    int bx = rx + contentW - bw - 6;
                    int by = ry + 6;
                    SmoothUiRenderer.drawRoundedRect(context, bx, by, bw, 14, 4, 0xFF1F1F27);
                    SmoothFontRenderer.drawCenteredY(context, txt, bx + 5, by, 14, 0xFFCBD5E1, SmoothFontRenderer.SIZE_SMALL);
                }
                case SIZE_BAR -> {
                    // handled above
                }
            }

            // Android-style expanded dropdown menu
            if (isExpanded) {
                int dx = rx + 4;
                int dy = ry + itemH + 3;
                int dw = contentW - 8;
                SmoothUiRenderer.drawRoundedRect(context, dx, dy, dw, dropH, 8, 0xFF121219);
                SmoothUiRenderer.drawRoundedOutline(context, dx, dy, dw, dropH, 8, 0x26FFFFFF);

                String curVal = entry.valueGetter.get();
                int oy = dy + 4;
                for (String opt : expandedOptions) {
                    int rowH = 19;
                    boolean sel = opt.equals(curVal);
                    boolean oHover = mouseX >= dx + 3 && mouseX <= dx + dw - 3
                            && mouseY >= oy && mouseY <= oy + rowH
                            && mouseY >= listTop && mouseY <= listBottom;
                    if (sel) {
                        SmoothUiRenderer.drawRoundedRect(context, dx + 3, oy, dw - 6, rowH, 5, (accent & 0x00FFFFFF) | 0x26000000);
                    } else if (oHover) {
                        SmoothUiRenderer.drawRoundedRect(context, dx + 3, oy, dw - 6, rowH, 5, 0xFF22222E);
                    }

                    int textX = dx + 10;
                    if (entry.kind == SettingKind.COLOR) {
                        SmoothUiRenderer.drawRoundedRect(context, dx + 9, oy + 5, 8, 8, 3, colorForLabel(opt, accent));
                        textX = dx + 22;
                    }
                    String optTxt = SmoothFontRenderer.trimToWidth(opt, dw - (textX - dx) - 24, SmoothFontRenderer.SIZE_SMALL);
                    SmoothFontRenderer.drawCenteredY(context, optTxt, textX, oy, rowH, sel ? 0xFFF8FAFC : 0xFFCBD5E1, SmoothFontRenderer.SIZE_SMALL);

                    // Android radio button on right
                    int radX = dx + dw - 16;
                    int radY = oy + 5;
                    SmoothUiRenderer.drawRoundedOutline(context, radX, radY, 9, 9, 4, sel ? accent : 0xFF64748B);
                    if (sel) {
                        SmoothUiRenderer.drawRoundedRect(context, radX + 2, radY + 2, 5, 5, 2, accent);
                    }

                    oy += rowH;
                }
            }
        }

        context.disableScissor();

        if (maxScroll > 0) {
            drawScrollbar(context, sx + sw - 7, listTop, visibleH, totalH, sideScroll, maxScroll, accent, draggingSideScrollbar);
        }

        String footer = "ЛКМ: изм. • ПКМ: список • Колесо";
        SmoothFontRenderer.drawCenteredY(context, footer, sx + 10, sy + sh - 19, 15, 0xFF64748B, SmoothFontRenderer.SIZE_SMALL);
    }

    private void renderSizeBarRow(DrawContext context, VisualConfig.ModuleId id, int rx, int ry, int contentW, int itemH,
                                  int clipTop, int clipBottom, int mouseX, int mouseY, int accent) {
        SmoothUiRenderer.drawRoundedRect(context, rx, ry, contentW, itemH, 6, 0xFF191920);

        VisualConfig.ModuleSettings cfg = VisualConfig.get(id);
        String header = "Размер (" + String.format("%.2fx", cfg.getScale()) + ")";
        SmoothFontRenderer.drawString(context, header, rx + 8, ry + 4, 0xFFF8FAFC, SmoothFontRenderer.SIZE_SMALL);

        int btnGap = 4;
        int btnW = (contentW - 14 - 4 * btnGap) / 5;
        int btnH = 16;
        int btnY = ry + 18;
        int startX = rx + 7;

        for (int lvl = 1; lvl <= 5; lvl++) {
            int bx = startX + (lvl - 1) * (btnW + btnGap);
            boolean active = cfg.sizeLevel == lvl;
            boolean hovered = mouseX >= bx && mouseX <= bx + btnW
                    && mouseY >= btnY && mouseY <= btnY + btnH
                    && mouseY >= clipTop && mouseY <= clipBottom;
            int bg = active ? accent : (hovered ? 0xFF333340 : 0xFF23232D);
            SmoothUiRenderer.drawRoundedRect(context, bx, btnY, btnW, btnH, 4, bg);
            String s = String.valueOf(lvl);
            float lw = SmoothFontRenderer.getWidth(s, SmoothFontRenderer.SIZE_SMALL);
            SmoothFontRenderer.drawCenteredY(context, s, bx + (btnW - lw) * 0.5f, btnY, btnH, 0xFFFFFFFF, SmoothFontRenderer.SIZE_SMALL);
        }
    }

    private void drawScrollbar(DrawContext context, int barX, int top, int visibleH, int totalH,
                               int scroll, int maxScroll, int accent, boolean dragging) {
        SmoothUiRenderer.drawRoundedRect(context, barX, top, 3, visibleH, 1, 0x22FFFFFF);
        int thumbH = Math.max(16, (visibleH * visibleH) / Math.max(1, totalH));
        int trackH = Math.max(1, visibleH - thumbH);
        int thumbY = top + (maxScroll > 0 ? (scroll * trackH / maxScroll) : 0);
        SmoothUiRenderer.drawRoundedRect(context, barX, thumbY, 3, thumbH, 1, dragging ? accent : 0x88FFFFFF);
    }

    // ─── Settings Lists ─────────────────────────────────────────────────

    private List<SettingEntry> getActiveSettingsList() {
        if (settingsModuleTarget != null) {
            return getSettingsForModule(settingsModuleTarget);
        }
        return getSettingsForTab(settingsTabTarget != null ? settingsTabTarget : currentTab);
    }

    private List<SettingEntry> getSettingsForModule(VisualConfig.ModuleId id) {
        List<SettingEntry> list = new ArrayList<>();
        if (id != VisualConfig.ModuleId.PROFILES) {
            list.add(SettingEntry.toggle("mod_enabled", "Включён", () -> VisualConfig.get(id).enabled,
                    () -> VisualConfig.get(id).enabled = !VisualConfig.get(id).enabled));
        }

        if (id.tab == VisualConfig.ModuleTab.HUD) {
            list.add(SettingEntry.sizeBar(id));
            switch (id) {
                case ISLAND -> {
                    list.add(SettingEntry.cycle("hud_isl_st", "Стиль Island", VisualConfig::getIslandStyleLabel,
                            () -> VisualConfig.islandStyle = (VisualConfig.islandStyle + 1) % 3));
                    list.add(SettingEntry.toggle("hud_nick", "Ник и скин", () -> VisualConfig.islandShowNick,
                            () -> VisualConfig.islandShowNick = !VisualConfig.islandShowNick));
                    list.add(SettingEntry.toggle("hud_ping", "Показывать пинг", () -> VisualConfig.islandShowPing,
                            () -> VisualConfig.islandShowPing = !VisualConfig.islandShowPing));
                    list.add(SettingEntry.toggle("hud_fps", "Показывать FPS", () -> VisualConfig.islandShowFps,
                            () -> VisualConfig.islandShowFps = !VisualConfig.islandShowFps));
                    list.add(SettingEntry.toggle("hud_compact_island", "Компактный вид", () -> VisualConfig.islandCompact,
                            () -> VisualConfig.islandCompact = !VisualConfig.islandCompact));
                }
                case COORDS -> {
                    list.add(SettingEntry.toggle("hud_dir", "Сторона света", () -> VisualConfig.coordsShowDirection,
                            () -> VisualConfig.coordsShowDirection = !VisualConfig.coordsShowDirection));
                    list.add(SettingEntry.toggle("hud_compact_xyz", "Компакт. XYZ", () -> VisualConfig.coordsCompact,
                            () -> VisualConfig.coordsCompact = !VisualConfig.coordsCompact));
                    list.add(SettingEntry.toggle("hud_xyz_y", "Показывать Y", () -> VisualConfig.coordsShowY,
                            () -> VisualConfig.coordsShowY = !VisualConfig.coordsShowY));
                    list.add(SettingEntry.toggle("hud_xyz_neth", "Ад/Верх (/8)", () -> VisualConfig.coordsShowNether,
                            () -> VisualConfig.coordsShowNether = !VisualConfig.coordsShowNether));
                }
                case ARMOR -> {
                    list.add(SettingEntry.toggle("hud_arm_horiz", "Горизонт. (Pulse)", () -> VisualConfig.armorHorizontal,
                            () -> VisualConfig.armorHorizontal = !VisualConfig.armorHorizontal));
                    list.add(SettingEntry.toggle("hud_arm_bar", "Полоса прочности", () -> VisualConfig.armorShowDurabilityBar,
                            () -> VisualConfig.armorShowDurabilityBar = !VisualConfig.armorShowDurabilityBar));
                    list.add(SettingEntry.toggle("hud_armor_ex", "Точная прочность", () -> VisualConfig.armorShowExact,
                            () -> VisualConfig.armorShowExact = !VisualConfig.armorShowExact));
                }
                case KEYSTROKES -> {
                    list.add(SettingEntry.toggle("hud_ks_fade", "Плавное затухание", () -> VisualConfig.keystrokesSmoothFade,
                            () -> VisualConfig.keystrokesSmoothFade = !VisualConfig.keystrokesSmoothFade));
                    list.add(SettingEntry.toggle("hud_clicks", "Клик LMB / RMB", () -> VisualConfig.keystrokesShowClicks,
                            () -> VisualConfig.keystrokesShowClicks = !VisualConfig.keystrokesShowClicks));
                    list.add(SettingEntry.toggle("hud_ks_cps", "CPS на кнопках", () -> VisualConfig.keystrokesShowCps,
                            () -> VisualConfig.keystrokesShowCps = !VisualConfig.keystrokesShowCps));
                    list.add(SettingEntry.toggle("hud_ks_sp", "Полоса SPACE", () -> VisualConfig.keystrokesShowSpace,
                            () -> VisualConfig.keystrokesShowSpace = !VisualConfig.keystrokesShowSpace));
                }
                case SCOREBOARD -> list.add(SettingEntry.toggle("hud_sb_num", "Скрыть числа", () -> VisualConfig.scoreboardHideNumbers,
                        () -> VisualConfig.scoreboardHideNumbers = !VisualConfig.scoreboardHideNumbers));
                case BOSSBAR -> {
                    list.add(SettingEntry.cycle("hud_bb_st", "Стиль полосы",
                            () -> VisualConfig.bossbarStyle == 0 ? "Градиент" : (VisualConfig.bossbarStyle == 1 ? "Стекло" : "Неон"),
                            () -> VisualConfig.bossbarStyle = (VisualConfig.bossbarStyle + 1) % 3));
                    list.add(SettingEntry.cycle("hud_bb_cnt", "Макс. боссбаров",
                            () -> String.valueOf(VisualConfig.bossbarMaxCount),
                            () -> VisualConfig.bossbarMaxCount = (VisualConfig.bossbarMaxCount % 3) + 1));
                }
                case POTIONS -> {
                    list.add(SettingEntry.toggle("hud_potions", "Всегда виден", () -> VisualConfig.potionsAlwaysShow,
                            () -> VisualConfig.potionsAlwaysShow = !VisualConfig.potionsAlwaysShow));
                    list.add(SettingEntry.toggle("hud_potions_bars", "Полосы длительности", () -> VisualConfig.potionsShowBars,
                            () -> VisualConfig.potionsShowBars = !VisualConfig.potionsShowBars));
                    list.add(SettingEntry.toggle("hud_potions_ico", "Цветные точки", () -> VisualConfig.potionsShowIcons,
                            () -> VisualConfig.potionsShowIcons = !VisualConfig.potionsShowIcons));
                }
                case TARGET_HUD -> {
                    list.add(SettingEntry.toggle("hud_tgt_hp", "Цифры HP", () -> VisualConfig.targetShowHpNumbers,
                            () -> VisualConfig.targetShowHpNumbers = !VisualConfig.targetShowHpNumbers));
                    list.add(SettingEntry.toggle("hud_tgt_win", "Бейдж WIN / LOSE", () -> VisualConfig.targetShowWinBadge,
                            () -> VisualConfig.targetShowWinBadge = !VisualConfig.targetShowWinBadge));
                    list.add(SettingEntry.toggle("hud_tgt_arm", "Броня цели", () -> VisualConfig.targetShowArmor,
                            () -> VisualConfig.targetShowArmor = !VisualConfig.targetShowArmor));
                    list.add(SettingEntry.toggle("hud_tgt_chat", "Превью в чате", () -> VisualConfig.targetAlwaysInChat,
                            () -> VisualConfig.targetAlwaysInChat = !VisualConfig.targetAlwaysInChat));
                }
                case CPS_COUNTER -> list.add(SettingEntry.cycle("hud_cps_fmt", "Формат",
                        () -> VisualConfig.cpsFormatPreset == 0 ? "L | R" : (VisualConfig.cpsFormatPreset == 1 ? "Только LMB" : "Сумма"),
                        () -> VisualConfig.cpsFormatPreset = (VisualConfig.cpsFormatPreset + 1) % 3));
                case SERVER_INFO -> list.add(SettingEntry.toggle("hud_srv_ses", "Таймер сессии", () -> VisualConfig.serverInfoShowSession,
                        () -> VisualConfig.serverInfoShowSession = !VisualConfig.serverInfoShowSession));
                case COOLDOWNS -> list.add(SettingEntry.toggle("hud_cd_bar", "Полоса прогресса", () -> VisualConfig.cooldownsShowBars,
                        () -> VisualConfig.cooldownsShowBars = !VisualConfig.cooldownsShowBars));
                case TPS_PING -> {
                    list.add(SettingEntry.toggle("hud_tp_ms", "Показывать Пинг", () -> VisualConfig.tpsPingShowMs,
                            () -> VisualConfig.tpsPingShowMs = !VisualConfig.tpsPingShowMs));
                    list.add(SettingEntry.toggle("hud_tp_tps", "Показывать TPS", () -> VisualConfig.tpsPingShowTps,
                            () -> VisualConfig.tpsPingShowTps = !VisualConfig.tpsPingShowTps));
                }
                case COMBO_HUD -> list.add(SettingEntry.cycle("hud_cmb_lbl", "Заголовок",
                        () -> VisualConfig.comboLabelPreset == 1 ? "Hits" : (VisualConfig.comboLabelPreset == 2 ? "Streak" : "Combo"),
                        () -> VisualConfig.comboLabelPreset = (VisualConfig.comboLabelPreset + 1) % 3));
                case INVENTORY -> {
                    list.add(SettingEntry.toggle("hud_inv_grid", "Сетка слотов", () -> VisualConfig.inventoryShowGrid,
                            () -> VisualConfig.inventoryShowGrid = !VisualConfig.inventoryShowGrid));
                    list.add(SettingEntry.toggle("hud_inv_ttl", "Заголовок HUD", () -> VisualConfig.inventoryShowTitle,
                            () -> VisualConfig.inventoryShowTitle = !VisualConfig.inventoryShowTitle));
                }
                case COMPASS -> list.add(SettingEntry.toggle("hud_cmp_deg", "Градусы", () -> VisualConfig.compassShowDegrees,
                        () -> VisualConfig.compassShowDegrees = !VisualConfig.compassShowDegrees));
                case CLOCK -> {
                    list.add(SettingEntry.toggle("hud_clk_24", "Формат 24ч", () -> VisualConfig.clock24h,
                            () -> VisualConfig.clock24h = !VisualConfig.clock24h));
                    list.add(SettingEntry.toggle("hud_clk_mc", "Время в мире MC", () -> VisualConfig.clockShowMcTime,
                            () -> VisualConfig.clockShowMcTime = !VisualConfig.clockShowMcTime));
                }
                case BIOME -> list.add(SettingEntry.toggle("hud_bio_y", "Высота (Y)", () -> VisualConfig.biomeShowHeight,
                        () -> VisualConfig.biomeShowHeight = !VisualConfig.biomeShowHeight));
                case FPS_GRAPH -> {
                    list.add(SettingEntry.toggle("hud_fg_fill", "Заливка градиент", () -> VisualConfig.fpsGraphFill,
                            () -> VisualConfig.fpsGraphFill = !VisualConfig.fpsGraphFill));
                    list.add(SettingEntry.toggle("hud_fg_avg", "Средний FPS", () -> VisualConfig.fpsGraphShowAvg,
                            () -> VisualConfig.fpsGraphShowAvg = !VisualConfig.fpsGraphShowAvg));
                }
                case SPEEDOMETER -> {
                    list.add(SettingEntry.cycle("hud_spd_unit", "Единицы",
                            () -> VisualConfig.speedUnitPreset == 1 ? "Км/ч" : (VisualConfig.speedUnitPreset == 2 ? "m/s" : "BPS"),
                            () -> VisualConfig.speedUnitPreset = (VisualConfig.speedUnitPreset + 1) % 3));
                    list.add(SettingEntry.toggle("hud_spd_y", "Учитывать Y", () -> VisualConfig.speedIncludeY,
                            () -> VisualConfig.speedIncludeY = !VisualConfig.speedIncludeY));
                }
                case SESSION_STATS -> {
                    list.add(SettingEntry.toggle("hud_ses_kd", "Показывать K/D", () -> VisualConfig.sessionShowKd,
                            () -> VisualConfig.sessionShowKd = !VisualConfig.sessionShowKd));
                    list.add(SettingEntry.action("hud_ses_rst", "Сбросить сессию", "Сброс", VisualState::resetSessionStats));
                }
                case HELD_ITEM -> {
                    list.add(SettingEntry.toggle("hud_hi_num", "Точное число", () -> VisualConfig.heldItemExactNum,
                            () -> VisualConfig.heldItemExactNum = !VisualConfig.heldItemExactNum));
                    list.add(SettingEntry.toggle("hud_hi_bar", "Полоса прочности", () -> VisualConfig.heldItemShowBar,
                            () -> VisualConfig.heldItemShowBar = !VisualConfig.heldItemShowBar));
                }
                case PING_GRAPH -> list.add(SettingEntry.toggle("hud_pg_col", "Цвет по пингу", () -> VisualConfig.pingGraphColorCoded,
                        () -> VisualConfig.pingGraphColorCoded = !VisualConfig.pingGraphColorCoded));
                case MEDIA_HUD -> {
                    list.add(SettingEntry.toggle("hud_med_tm", "Время трека", () -> VisualConfig.mediaHudShowTime,
                            () -> VisualConfig.mediaHudShowTime = !VisualConfig.mediaHudShowTime));
                    list.add(SettingEntry.action("hud_med_play", "Пауза / Плей", "F8", () -> VisualState.sendMediaKey(0xB3, "⏯ Пауза / Старт")));
                    list.add(SettingEntry.action("hud_med_next", "След. трек", "F9", () -> VisualState.sendMediaKey(0xB0, "⏭ Следующий трек")));
                }
                case ARMOR_ALERT -> {
                    list.add(SettingEntry.cycle("hud_aa_thr", "Порог брони",
                            () -> VisualConfig.alertArmorPctPreset == 0 ? "< 10%" : (VisualConfig.alertArmorPctPreset == 2 ? "< 25%" : "< 15%"),
                            () -> VisualConfig.alertArmorPctPreset = (VisualConfig.alertArmorPctPreset + 1) % 3));
                    list.add(SettingEntry.toggle("hud_aa_pls", "Мигание алертов", () -> VisualConfig.alertPulseAnim,
                            () -> VisualConfig.alertPulseAnim = !VisualConfig.alertPulseAnim));
                }
                case HIT_DISTANCE -> list.add(SettingEntry.action("hud_hd_tst", "Макет дистанции", "Тест", () -> VisualState.showToast("Reach HUD активен")));
                case CHUNK_HUD -> list.add(SettingEntry.toggle("hud_ch_dir", "Направление", () -> VisualConfig.coordsShowDirection,
                        () -> VisualConfig.coordsShowDirection = !VisualConfig.coordsShowDirection));
                case POTION_ALERT -> list.add(SettingEntry.cycle("hud_pa_thr", "Порог времени",
                        () -> VisualConfig.alertPotionSecPreset == 0 ? "< 5с" : (VisualConfig.alertPotionSecPreset == 2 ? "< 15с" : "< 10с"),
                        () -> VisualConfig.alertPotionSecPreset = (VisualConfig.alertPotionSecPreset + 1) % 3));
                case PICKUP_LOGGER -> list.add(SettingEntry.cycle("hud_pl_lim", "Макс. строк",
                        () -> String.valueOf(VisualConfig.pickupLoggerLimit),
                        () -> VisualConfig.pickupLoggerLimit = VisualConfig.pickupLoggerLimit >= 6 ? 2 : VisualConfig.pickupLoggerLimit + 1));
                case TOTEM_ALERT -> list.add(SettingEntry.toggle("hud_ta_pls", "Мигание алерта", () -> VisualConfig.alertPulseAnim,
                        () -> VisualConfig.alertPulseAnim = !VisualConfig.alertPulseAnim));
                case ELYTRA_ALERT -> list.add(SettingEntry.cycle("hud_ea_thr", "Порог элитр",
                        () -> VisualConfig.alertArmorPctPreset == 0 ? "< 10%" : (VisualConfig.alertArmorPctPreset == 2 ? "< 25%" : "< 15%"),
                        () -> VisualConfig.alertArmorPctPreset = (VisualConfig.alertArmorPctPreset + 1) % 3));
                case LAG_ALERT -> list.add(SettingEntry.cycle("hud_la_thr", "Порог пинга",
                        () -> VisualConfig.alertLagPingPreset == 0 ? "> 140ms" : (VisualConfig.alertLagPingPreset == 2 ? "> 250ms" : "> 180ms"),
                        () -> VisualConfig.alertLagPingPreset = (VisualConfig.alertLagPingPreset + 1) % 3));
                case COMBAT_LOG_HUD -> list.add(SettingEntry.cycle("hud_cl_lim", "Макс. строк",
                        () -> String.valueOf(VisualConfig.combatLogLimit),
                        () -> VisualConfig.combatLogLimit = VisualConfig.combatLogLimit >= 6 ? 2 : VisualConfig.combatLogLimit + 1));
                case KILL_COUNTER -> {
                    list.add(SettingEntry.toggle("hud_kc_kd", "Показывать K/D", () -> VisualConfig.killCounterShowKd,
                            () -> VisualConfig.killCounterShowKd = !VisualConfig.killCounterShowKd));
                    list.add(SettingEntry.action("hud_kc_rst", "Сбросить счётчик", "Сброс", VisualState::resetSessionStats));
                }
                case LOW_HP_ALERT -> list.add(SettingEntry.cycle("hud_lhp_thr", "Порог HP",
                        () -> VisualConfig.alertLowHpPreset == 0 ? "<= 4 HP" : (VisualConfig.alertLowHpPreset == 2 ? "<= 8 HP" : "<= 6 HP"),
                        () -> VisualConfig.alertLowHpPreset = (VisualConfig.alertLowHpPreset + 1) % 3));
                case PVP_SUPPLIES -> list.add(SettingEntry.toggle("hud_ps_cmp", "Компакт (3 икон.)", () -> VisualConfig.pvpSuppliesCompact,
                        () -> VisualConfig.pvpSuppliesCompact = !VisualConfig.pvpSuppliesCompact));
                case OFFHAND_HUD -> list.add(SettingEntry.toggle("hud_oh_tot", "Всего в инв.", () -> VisualConfig.offhandShowTotal,
                        () -> VisualConfig.offhandShowTotal = !VisualConfig.offhandShowTotal));
                case FALL_ALERT -> list.add(SettingEntry.cycle("hud_fa_thr", "Порог высоты",
                        () -> VisualConfig.alertFallDistPreset == 1 ? "> 6м" : (VisualConfig.alertFallDistPreset == 2 ? "> 8м" : "> 4.5м"),
                        () -> VisualConfig.alertFallDistPreset = (VisualConfig.alertFallDistPreset + 1) % 3));
                case FIREWORK_ALERT -> list.add(SettingEntry.cycle("hud_fw_thr", "Мин. фейерв.",
                        () -> VisualConfig.alertFireworkMinPreset == 0 ? "< 2" : (VisualConfig.alertFireworkMinPreset == 2 ? "< 8" : "< 4"),
                        () -> VisualConfig.alertFireworkMinPreset = (VisualConfig.alertFireworkMinPreset + 1) % 3));
                case HUNGER_ALERT -> list.add(SettingEntry.cycle("hud_ha_thr", "Мин. голод",
                        () -> VisualConfig.alertHungerMinPreset == 0 ? "<= 4" : (VisualConfig.alertHungerMinPreset == 2 ? "<= 8" : "<= 6"),
                        () -> VisualConfig.alertHungerMinPreset = (VisualConfig.alertHungerMinPreset + 1) % 3));
                case MOUSESTROKES -> {
                    list.add(SettingEntry.cycle("hud_ms_sns", "Чувствительность",
                            () -> VisualConfig.mousestrokesSensPreset == 0 ? "Низк" : (VisualConfig.mousestrokesSensPreset == 2 ? "Высок" : "Норм"),
                            () -> VisualConfig.mousestrokesSensPreset = (VisualConfig.mousestrokesSensPreset + 1) % 3));
                    list.add(SettingEntry.toggle("hud_ms_clk", "Полосы LMB/RMB", () -> VisualConfig.mousestrokesClicks,
                            () -> VisualConfig.mousestrokesClicks = !VisualConfig.mousestrokesClicks));
                    list.add(SettingEntry.toggle("hud_ms_trl", "Шлейф точки", () -> VisualConfig.mousestrokesTrail,
                            () -> VisualConfig.mousestrokesTrail = !VisualConfig.mousestrokesTrail));
                }
                case SATURATION_HUD -> {
                    list.add(SettingEntry.toggle("hud_sat_prv", "Превью еды", () -> VisualConfig.saturationFoodPreview,
                            () -> VisualConfig.saturationFoodPreview = !VisualConfig.saturationFoodPreview));
                    list.add(SettingEntry.toggle("hud_sat_bar", "Полоса насыщ.", () -> VisualConfig.saturationShowBar,
                            () -> VisualConfig.saturationShowBar = !VisualConfig.saturationShowBar));
                    list.add(SettingEntry.toggle("hud_sat_cmp", "Компактный вид", () -> VisualConfig.saturationCompact,
                            () -> VisualConfig.saturationCompact = !VisualConfig.saturationCompact));
                }
                case ARMOR_PROTECTION -> {
                    list.add(SettingEntry.cycle("hud_ap_dmg", "Эталон удара",
                            () -> VisualConfig.armorProtRefDmgPreset == 1 ? "Крит (12)" : (VisualConfig.armorProtRefDmgPreset == 2 ? "Крист (20)" : "Меч (8)"),
                            () -> VisualConfig.armorProtRefDmgPreset = (VisualConfig.armorProtRefDmgPreset + 1) % 3));
                    list.add(SettingEntry.toggle("hud_ap_epf", "Показывать EPF", () -> VisualConfig.armorProtShowEpf,
                            () -> VisualConfig.armorProtShowEpf = !VisualConfig.armorProtShowEpf));
                    list.add(SettingEntry.toggle("hud_ap_bar", "Полоса защиты", () -> VisualConfig.armorProtShowBar,
                            () -> VisualConfig.armorProtShowBar = !VisualConfig.armorProtShowBar));
                }
                case STOPWATCH_HUD -> {
                    list.add(SettingEntry.action("hud_sw_tog", "Секундомер",
                            VisualState.isStopwatchRunning() ? "Пауза" : "Старт", VisualState::toggleStopwatch));
                    list.add(SettingEntry.action("hud_sw_rst", "Сбросить таймер", "00:00.0", VisualState::resetStopwatch));
                    list.add(SettingEntry.toggle("hud_sw_ms", "Десятые (.0)", () -> VisualConfig.stopwatchShowTenths,
                            () -> VisualConfig.stopwatchShowTenths = !VisualConfig.stopwatchShowTenths));
                }
                case RESOURCE_PACK_HUD -> {
                    list.add(SettingEntry.toggle("hud_rp_cnt", "Кол-во паков", () -> VisualConfig.resourcePackShowCount,
                            () -> VisualConfig.resourcePackShowCount = !VisualConfig.resourcePackShowCount));
                    list.add(SettingEntry.toggle("hud_rp_def", "Default как Default", () -> VisualConfig.resourcePackShowDef,
                            () -> VisualConfig.resourcePackShowDef = !VisualConfig.resourcePackShowDef));
                }
                default -> ExtraSettingsProvider.addHudSettings(id, list);
            }
            list.add(SettingEntry.cycle("hud_style", "Стиль HUD", VisualConfig::getHudStyleLabel,
                    () -> VisualConfig.hudStyle = (VisualConfig.hudStyle + 1) % 4));
            list.add(SettingEntry.cycle("hud_alpha", "Фон карточек", VisualConfig::getBgAlphaLabel, VisualConfig::cycleBgAlpha));
            list.add(SettingEntry.color("hud_accent", "Цвет акцента", VisualConfig::getAccentLabel, VisualConfig::cycleAccentColor));
            list.add(SettingEntry.cycle("hud_corners", "Углы HUD", VisualConfig::getCornerStyleLabel, VisualConfig::cycleCornerStyle));
            list.add(SettingEntry.toggle("hud_shadow", "Тень текста", () -> VisualConfig.textShadow,
                    () -> VisualConfig.textShadow = !VisualConfig.textShadow));
            list.add(SettingEntry.action("mod_drag", "Переместить (Чат)", "Чат", this::openChatScreen));
            list.add(SettingEntry.action("mod_reset_pos", "Сброс позиции", "Сброс", () -> VisualConfig.resetModulePosition(id)));
            list.add(SettingEntry.action("mod_reset_size", "Сброс размера", "3/5", () -> VisualConfig.resetModuleSize(id)));
            return list;
        }

        switch (id) {
            case LOW_FIRE -> list.add(SettingEntry.cycle("vis_fire_h", "Высота огня", VisualConfig::getLowFireLabel,
                    () -> VisualConfig.lowFirePreset = (VisualConfig.lowFirePreset + 1) % 3));
            case CROSSHAIR -> {
                list.add(SettingEntry.cycle("vis_ch_style", "Стиль прицела", VisualConfig::getCrosshairStyleLabel,
                        () -> VisualConfig.crosshairStyle = (VisualConfig.crosshairStyle + 1) % 3));
                list.add(SettingEntry.cycle("vis_ch_size", "Размер прицела", VisualConfig::getCrosshairSizeLabel,
                        () -> VisualConfig.crosshairSizePreset = (VisualConfig.crosshairSizePreset + 1) % 3));
                list.add(SettingEntry.cycle("vis_ch_col", "Цвет прицела", VisualConfig::getCrosshairColorLabel,
                        () -> VisualConfig.crosshairColorIndex = (VisualConfig.crosshairColorIndex + 1) % 7));
                list.add(SettingEntry.toggle("vis_ch_tgt", "Цвет на цели", () -> VisualConfig.crosshairTargetTint,
                        () -> VisualConfig.crosshairTargetTint = !VisualConfig.crosshairTargetTint));
            }
            case HIT_BLUR -> {
                list.add(SettingEntry.cycle("vis_hb_int", "Сила эффекта", VisualConfig::getHitBlurIntensityLabel,
                        () -> VisualConfig.hitBlurIntensity = (VisualConfig.hitBlurIntensity + 1) % 3));
                list.add(SettingEntry.cycle("vis_hb_col", "Цвет виньетки", VisualConfig::getHitBlurColorLabel,
                        () -> VisualConfig.hitBlurColorIndex = (VisualConfig.hitBlurColorIndex + 1) % 6));
            }
            case VIEWMODEL -> {
                list.add(SettingEntry.cycle("vis_vm_x", "Сдвиг X", () -> String.valueOf(VisualConfig.handOffsetX),
                        () -> VisualConfig.handOffsetX = cycleSigned(VisualConfig.handOffsetX, -4, 4)));
                list.add(SettingEntry.cycle("vis_vm_y", "Сдвиг Y", () -> String.valueOf(VisualConfig.handOffsetY),
                        () -> VisualConfig.handOffsetY = cycleSigned(VisualConfig.handOffsetY, -4, 4)));
                list.add(SettingEntry.cycle("vis_vm_z", "Сдвиг Z", () -> String.valueOf(VisualConfig.handOffsetZ),
                        () -> VisualConfig.handOffsetZ = cycleSigned(VisualConfig.handOffsetZ, -4, 4)));
                list.add(SettingEntry.cycle("vis_vm_sc", "Масштаб рук", () -> String.format("%.2fx", VisualConfig.getHandScale()),
                        () -> VisualConfig.handScalePreset = (VisualConfig.handScalePreset + 1) % 4));
            }
            case SWING_ANIM -> {
                list.add(SettingEntry.cycle("vis_sw_st", "Стиль взмаха", VisualConfig::getSwingStyleLabel,
                        () -> VisualConfig.swingStyle = (VisualConfig.swingStyle + 1) % 7));
                list.add(SettingEntry.cycle("vis_sw_sp", "Скорость удара", VisualConfig::getSwingSpeedLabel,
                        () -> VisualConfig.swingSpeedPreset = (VisualConfig.swingSpeedPreset + 1) % 3));
                list.add(SettingEntry.cycle("vis_sw_tx", "Наклон X", () -> (VisualConfig.swingTiltX * 10) + "°",
                        () -> VisualConfig.swingTiltX = cycleSigned(VisualConfig.swingTiltX, -6, 6)));
                list.add(SettingEntry.cycle("vis_sw_ty", "Наклон Y", () -> (VisualConfig.swingTiltY * 10) + "°",
                        () -> VisualConfig.swingTiltY = cycleSigned(VisualConfig.swingTiltY, -6, 6)));
                list.add(SettingEntry.cycle("vis_sw_tz", "Поворот Z", () -> (VisualConfig.swingTiltZ * 10) + "°",
                        () -> VisualConfig.swingTiltZ = cycleSigned(VisualConfig.swingTiltZ, -6, 6)));
                list.add(SettingEntry.action("vis_sw_rst", "Сброс наклона", "0°", () -> {
                    VisualConfig.swingTiltX = 0;
                    VisualConfig.swingTiltY = 0;
                    VisualConfig.swingTiltZ = 0;
                    VisualConfig.save();
                }));
            }
            case ATMOSPHERE -> {
                list.add(SettingEntry.cycle("vis_atm_t", "Время суток", VisualConfig::getAtmosphereTimeLabel,
                        () -> VisualConfig.atmosphereTimeMode = (VisualConfig.atmosphereTimeMode + 1) % 5));
                list.add(SettingEntry.cycle("vis_atm_w", "Погода", VisualConfig::getAtmosphereWeatherLabel,
                        () -> VisualConfig.atmosphereWeatherMode = (VisualConfig.atmosphereWeatherMode + 1) % 3));
                list.add(SettingEntry.cycle("vis_fog_c", "Цвет тумана", VisualConfig::getFogColorLabel,
                        () -> VisualConfig.fogColorPreset = (VisualConfig.fogColorPreset + 1) % 5));
                list.add(SettingEntry.cycle("vis_fog_d", "Дальность тумана", VisualConfig::getFogDistanceLabel,
                        () -> VisualConfig.fogDistancePreset = (VisualConfig.fogDistancePreset + 1) % 3));
            }
            case BLOCK_OVERLAY -> {
                list.add(SettingEntry.color("vis_bo_c", "Цвет обводки", VisualConfig::getBlockOverlayColorLabel,
                        () -> VisualConfig.blockOverlayColorIndex = (VisualConfig.blockOverlayColorIndex + 1) % 7));
                list.add(SettingEntry.cycle("vis_bo_w", "Толщина линий", VisualConfig::getBlockOverlayWidthLabel,
                        () -> VisualConfig.blockOverlayWidthPreset = (VisualConfig.blockOverlayWidthPreset + 1) % 3));
            }
            case CUSTOM_GLINT -> list.add(SettingEntry.color("vis_glint_c", "Цвет свечения", VisualConfig::getCustomGlintLabel,
                    () -> VisualConfig.customGlintColorIndex = (VisualConfig.customGlintColorIndex + 1) % 7));
            case NO_HURT_CAM -> list.add(SettingEntry.cycle("vis_nhc_str", "Сила тряски",
                    () -> VisualConfig.noHurtCamStrengthPreset == 0 ? "0% Выкл" : (VisualConfig.noHurtCamStrengthPreset == 1 ? "25%" : "50%"),
                    () -> VisualConfig.noHurtCamStrengthPreset = (VisualConfig.noHurtCamStrengthPreset + 1) % 3));
            case PARTICLES -> {
                list.add(SettingEntry.cycle("vis_pt_t", "Тип частиц", VisualConfig::getParticleTypeLabel,
                        () -> VisualConfig.particleTypePreset = (VisualConfig.particleTypePreset + 1) % 4));
                list.add(SettingEntry.cycle("vis_pt_c", "Количество", () -> "x" + VisualConfig.getParticleCount(),
                        () -> VisualConfig.particleCountPreset = (VisualConfig.particleCountPreset + 1) % 3));
            }
            case TNT_TIMER -> list.add(SettingEntry.toggle("vis_tnt_bar", "Шкала времени", () -> VisualConfig.tntTimerBar,
                    () -> VisualConfig.tntTimerBar = !VisualConfig.tntTimerBar));
            case ITEM_PHYSICS -> list.add(SettingEntry.toggle("vis_ip_sp", "Вращение", () -> VisualConfig.itemPhysicsSpin,
                    () -> VisualConfig.itemPhysicsSpin = !VisualConfig.itemPhysicsSpin));
            case CHINA_HAT -> list.add(SettingEntry.color("vis_ch_hat", "Цвет нимба", VisualConfig::getChinaHatColorLabel,
                    () -> VisualConfig.chinaHatColorIndex = (VisualConfig.chinaHatColorIndex + 1) % 6));
            case TRAILS -> {
                list.add(SettingEntry.cycle("vis_tr_st", "Стиль шлейфа", VisualConfig::getTrailsStyleLabel,
                        () -> VisualConfig.trailsStyle = (VisualConfig.trailsStyle + 1) % 4));
                list.add(SettingEntry.color("vis_tr_col", "Цвет шлейфа", VisualConfig::getTrailsColorLabel,
                        () -> VisualConfig.trailsColorIndex = (VisualConfig.trailsColorIndex + 1) % 7));
                list.add(SettingEntry.cycle("vis_tr_len", "Длина шлейфа", VisualConfig::getTrailsLengthLabel,
                        () -> VisualConfig.trailsLengthPreset = (VisualConfig.trailsLengthPreset + 1) % 3));
            }
            case AUTO_SPRINT -> list.add(SettingEntry.toggle("ut_as_wat", "Включать в воде", () -> VisualConfig.autoSprintInWater,
                    () -> VisualConfig.autoSprintInWater = !VisualConfig.autoSprintInWater));
            case FREELOOK -> list.add(SettingEntry.toggle("ut_fl_inv", "Инверсия Y", () -> VisualConfig.freelookInvertY,
                    () -> VisualConfig.freelookInvertY = !VisualConfig.freelookInvertY));
            case JUMP_CIRCLES -> {
                list.add(SettingEntry.cycle("vis_jc_st", "Стиль кругов", VisualConfig::getJumpCirclesStyleLabel,
                        () -> VisualConfig.jumpCirclesStyle = (VisualConfig.jumpCirclesStyle + 1) % 4));
                list.add(SettingEntry.color("vis_jc_col", "Цвет кругов", VisualConfig::getJumpCircleColorLabel,
                        () -> VisualConfig.jumpCirclesColorIndex = (VisualConfig.jumpCirclesColorIndex + 1) % 7));
            }
            case HIT_COLOR -> list.add(SettingEntry.color("vis_hc_col", "Цвет урона", VisualConfig::getHitColorLabel,
                    () -> VisualConfig.hitColorIndex = (VisualConfig.hitColorIndex + 1) % 6));
            case NO_RENDER -> {
                list.add(SettingEntry.toggle("vis_nr_vig", "Убрать виньетку", () -> VisualConfig.noRenderVignette,
                        () -> VisualConfig.noRenderVignette = !VisualConfig.noRenderVignette));
                list.add(SettingEntry.toggle("vis_nr_pmp", "Убрать тыкву", () -> VisualConfig.noRenderPumpkin,
                        () -> VisualConfig.noRenderPumpkin = !VisualConfig.noRenderPumpkin));
                list.add(SettingEntry.toggle("vis_nr_prt", "Убрать портал", () -> VisualConfig.noRenderPortal,
                        () -> VisualConfig.noRenderPortal = !VisualConfig.noRenderPortal));
                list.add(SettingEntry.toggle("vis_nr_nau", "Убрать тошноту", () -> VisualConfig.noRenderNausea,
                        () -> VisualConfig.noRenderNausea = !VisualConfig.noRenderNausea));
            }
            case WINGS -> list.add(SettingEntry.color("vis_wg_col", "Цвет крыльев", VisualConfig::getWingsColorLabel,
                    () -> VisualConfig.wingsColorIndex = (VisualConfig.wingsColorIndex + 1) % 6));
            case HIT_SOUND -> list.add(SettingEntry.cycle("ut_hs_snd", "Звук удара", VisualConfig::getHitSoundLabel,
                    () -> VisualConfig.hitSoundPreset = (VisualConfig.hitSoundPreset + 1) % 3));
            case SOUND_MUFFLER -> {
                list.add(SettingEntry.toggle("ut_sm_wth", "Тише погода", () -> VisualConfig.muffleWeather,
                        () -> VisualConfig.muffleWeather = !VisualConfig.muffleWeather));
                list.add(SettingEntry.toggle("ut_sm_prt", "Тише портал", () -> VisualConfig.mufflePortal,
                        () -> VisualConfig.mufflePortal = !VisualConfig.mufflePortal));
                list.add(SettingEntry.toggle("ut_sm_mnc", "Тише вагонетка", () -> VisualConfig.muffleMinecart,
                        () -> VisualConfig.muffleMinecart = !VisualConfig.muffleMinecart));
            }
            case BORDERLESS -> list.add(SettingEntry.action("ut_bl_ref", "Обновить окно", "Прим.", () -> VisualState.updateBorderless(MinecraftClient.getInstance())));
            case THROWABLES -> {
                list.add(SettingEntry.color("vis_th_col", "Цвет дуги",
                        () -> VisualConfig.getExtraColorLabel(VisualConfig.throwablesColorIndex),
                        () -> VisualConfig.throwablesColorIndex = (VisualConfig.throwablesColorIndex + 1) % 7));
                list.add(SettingEntry.toggle("vis_th_lnd", "Кольцо падения", () -> VisualConfig.throwablesLanding,
                        () -> VisualConfig.throwablesLanding = !VisualConfig.throwablesLanding));
            }
            case NAMETAGS -> {
                list.add(SettingEntry.toggle("vis_nt_png", "Показывать пинг", () -> VisualConfig.nametagsShowPing,
                        () -> VisualConfig.nametagsShowPing = !VisualConfig.nametagsShowPing));
                list.add(SettingEntry.toggle("vis_nt_hp", "Показывать HP", () -> VisualConfig.nametagsShowHp,
                        () -> VisualConfig.nametagsShowHp = !VisualConfig.nametagsShowHp));
            }
            case PARTICLE_LIMITER -> list.add(SettingEntry.toggle("vis_pl_exp", "Скрывать взрывы", () -> VisualConfig.particleLimiterExplosions,
                    () -> VisualConfig.particleLimiterExplosions = !VisualConfig.particleLimiterExplosions));
            case SCREENSHOT_PREVIEW -> list.add(SettingEntry.toggle("ut_sc_cp2", "Копировать в буфер", () -> VisualConfig.get(VisualConfig.ModuleId.SCREENSHOT_COPY).enabled,
                    () -> VisualConfig.get(VisualConfig.ModuleId.SCREENSHOT_COPY).enabled = !VisualConfig.get(VisualConfig.ModuleId.SCREENSHOT_COPY).enabled));
            case TOGGLE_SNEAK -> list.add(SettingEntry.toggle("ut_ts_tog", "Присесть сейчас", VisualState::isSneakToggled, VisualState::toggleSneakManual));
            case AUTO_GG -> list.add(SettingEntry.cycle("ut_gg_phr", "Фраза AutoGG",
                    () -> VisualConfig.autoGgPhrasePreset == 1 ? "gg wp!" : (VisualConfig.autoGgPhrasePreset == 2 ? "удачи!" : "gg"),
                    () -> VisualConfig.autoGgPhrasePreset = (VisualConfig.autoGgPhrasePreset + 1) % 3));
            case LYRICS_ORBIT -> list.add(SettingEntry.cycle("vis_ly_spd", "Скорость орбиты",
                    () -> VisualConfig.lyricsOrbitSpeedPreset == 0 ? "Медл" : (VisualConfig.lyricsOrbitSpeedPreset == 2 ? "Быстр" : "Сред"),
                    () -> VisualConfig.lyricsOrbitSpeedPreset = (VisualConfig.lyricsOrbitSpeedPreset + 1) % 3));
            case CUSTOM_SKY -> list.add(SettingEntry.color("vis_sky_col", "Цвет неба", VisualConfig::getCustomSkyColorLabel,
                    () -> VisualConfig.customSkyColorIndex = (VisualConfig.customSkyColorIndex + 1) % 6));
            case WAYPOINTS -> {
                list.add(SettingEntry.action("ut_wp_home", "Метка: Дом", "Поставить", VisualState::addHomeWaypoint));
                list.add(SettingEntry.action("ut_wp_clr", "Очистить метки", "Сброс", VisualState::clearWaypoints));
            }
            case CUSTOM_MENU -> list.add(SettingEntry.toggle("ut_cm_dim", "Затемнение меню", () -> VisualConfig.menuDimBackground,
                    () -> VisualConfig.menuDimBackground = !VisualConfig.menuDimBackground));
            case HITMARKER -> {
                list.add(SettingEntry.cycle("vis_hm_sz", "Размер креста",
                        () -> VisualConfig.hitmarkerSizePreset == 0 ? "Мал" : (VisualConfig.hitmarkerSizePreset == 2 ? "Бол" : "Сред"),
                        () -> VisualConfig.hitmarkerSizePreset = (VisualConfig.hitmarkerSizePreset + 1) % 3));
                list.add(SettingEntry.color("vis_hm_col", "Цвет креста",
                        () -> VisualConfig.hitmarkerColorIndex == 6 ? "Белый" : VisualConfig.getExtraColorLabel(VisualConfig.hitmarkerColorIndex),
                        () -> VisualConfig.hitmarkerColorIndex = (VisualConfig.hitmarkerColorIndex + 1) % 7));
            }
            case BLOCK_FILL -> list.add(SettingEntry.cycle("vis_bf_alp", "Яркость заливки",
                    () -> VisualConfig.blockFillAlphaPreset == 0 ? "12%" : (VisualConfig.blockFillAlphaPreset == 2 ? "35%" : "22%"),
                    () -> VisualConfig.blockFillAlphaPreset = (VisualConfig.blockFillAlphaPreset + 1) % 3));
            case AMBIENT_PARTS -> {
                list.add(SettingEntry.cycle("vis_ap_typ", "Тип частиц",
                        () -> VisualConfig.ambientPartsType == 1 ? "Снег" : (VisualConfig.ambientPartsType == 2 ? "Искры" : "Микс"),
                        () -> VisualConfig.ambientPartsType = (VisualConfig.ambientPartsType + 1) % 3));
                list.add(SettingEntry.cycle("vis_ap_den", "Плотность",
                        () -> VisualConfig.ambientPartsDensity == 0 ? "Мало" : (VisualConfig.ambientPartsDensity == 2 ? "Много" : "Норм"),
                        () -> VisualConfig.ambientPartsDensity = (VisualConfig.ambientPartsDensity + 1) % 3));
            }
            case SCREENSHOT_COPY -> list.add(SettingEntry.action("ut_sc_fldr", "Тест буфера", "Тост", () -> VisualState.showToast("Скриншоты F2 -> Буфер вкл")));
            case UI_SOUNDS -> list.add(SettingEntry.cycle("ut_ui_vol", "Громкость клика",
                    () -> VisualConfig.uiSoundsVolumePreset == 0 ? "Тихо" : (VisualConfig.uiSoundsVolumePreset == 2 ? "Громко" : "Норм"),
                    () -> VisualConfig.uiSoundsVolumePreset = (VisualConfig.uiSoundsVolumePreset + 1) % 3));
            case SANTA_HAT -> list.add(SettingEntry.cycle("vis_sh_col", "Цвет колпака",
                    () -> VisualConfig.santaHatColorPreset == 1 ? "Голуб" : (VisualConfig.santaHatColorPreset == 2 ? "Фиол" : (VisualConfig.santaHatColorPreset == 3 ? "Акцент" : "Красн")),
                    () -> VisualConfig.santaHatColorPreset = (VisualConfig.santaHatColorPreset + 1) % 4));
            case LOW_SHIELD -> list.add(SettingEntry.cycle("vis_ls_pos", "Высота щита",
                    () -> VisualConfig.lowShieldOffsetPreset == 0 ? "Станд" : (VisualConfig.lowShieldOffsetPreset == 2 ? "Мини" : "Ниже"),
                    () -> VisualConfig.lowShieldOffsetPreset = (VisualConfig.lowShieldOffsetPreset + 1) % 3));
            case DAMAGE_POPUPS -> list.add(SettingEntry.cycle("vis_dp_sc", "Масштаб цифр",
                    () -> VisualConfig.damagePopupsScalePreset == 0 ? "Мал" : (VisualConfig.damagePopupsScalePreset == 2 ? "Бол" : "Сред"),
                    () -> VisualConfig.damagePopupsScalePreset = (VisualConfig.damagePopupsScalePreset + 1) % 3));
            case KILL_EFFECT -> {
                list.add(SettingEntry.cycle("vis_ke_st", "Стиль эффекта", VisualConfig::getKillEffectStyleLabel,
                        () -> VisualConfig.killEffectStyle = (VisualConfig.killEffectStyle + 1) % 6));
                list.add(SettingEntry.toggle("vis_ke_snd", "Звук эффекта", () -> VisualConfig.killEffectSound,
                        () -> VisualConfig.killEffectSound = !VisualConfig.killEffectSound));
            }
            case TARGET_ESP -> {
                list.add(SettingEntry.cycle("vis_tesp_st", "Стиль ESP", VisualConfig::getTargetEspStyleLabel,
                        () -> VisualConfig.targetEspStyle = (VisualConfig.targetEspStyle + 1) % 3));
                list.add(SettingEntry.color("vis_tesp_col", "Цвет ESP",
                        () -> VisualConfig.getExtraColorLabel(VisualConfig.targetEspColorIndex),
                        () -> VisualConfig.targetEspColorIndex = (VisualConfig.targetEspColorIndex + 1) % 7));
            }
            case HIT_SHOCKWAVE -> list.add(SettingEntry.color("vis_hsw_col", "Цвет волны",
                    () -> VisualConfig.getExtraColorLabel(VisualConfig.hitShockwaveColorIndex),
                    () -> VisualConfig.hitShockwaveColorIndex = (VisualConfig.hitShockwaveColorIndex + 1) % 7));
            case PROJECTILE_TRAILS -> list.add(SettingEntry.color("vis_pt_col", "Цвет шлейфа",
                    () -> VisualConfig.getExtraColorLabel(VisualConfig.projectileTrailsColorIndex),
                    () -> VisualConfig.projectileTrailsColorIndex = (VisualConfig.projectileTrailsColorIndex + 1) % 7));
            case AURA_3D -> {
                list.add(SettingEntry.cycle("vis_a3d_st", "Стиль ауры", VisualConfig::getAura3dStyleLabel,
                        () -> VisualConfig.aura3dStyle = (VisualConfig.aura3dStyle + 1) % 3));
                list.add(SettingEntry.color("vis_a3d_col", "Цвет ауры",
                        () -> VisualConfig.getExtraColorLabel(VisualConfig.aura3dColorIndex),
                        () -> VisualConfig.aura3dColorIndex = (VisualConfig.aura3dColorIndex + 1) % 7));
            }
            case HITBOX_3D -> list.add(SettingEntry.color("vis_hb3_col", "Цвет рамок",
                    () -> VisualConfig.getExtraColorLabel(VisualConfig.hitbox3dColorIndex),
                    () -> VisualConfig.hitbox3dColorIndex = (VisualConfig.hitbox3dColorIndex + 1) % 7));
            case CAMERA_NOCLIP -> list.add(SettingEntry.cycle("ut_cam_dst", "Дистанция 3-го лица",
                    () -> VisualConfig.cameraNoClipDistPreset == 0 ? "Станд" : (VisualConfig.cameraNoClipDistPreset == 2 ? "Далёк (1.6x)" : "Средн (1.25x)"),
                    () -> VisualConfig.cameraNoClipDistPreset = (VisualConfig.cameraNoClipDistPreset + 1) % 3));
            case STREAMER_MODE -> {
                list.add(SettingEntry.cycle("ut_sm_al", "Подмена ника",
                        () -> VisualConfig.streamerAliasPreset == 1 ? "Player_***" : (VisualConfig.streamerAliasPreset == 2 ? "Аноним" : "KryticUser"),
                        () -> VisualConfig.streamerAliasPreset = (VisualConfig.streamerAliasPreset + 1) % 3));
                list.add(SettingEntry.toggle("ut_sm_srv", "Скрыть IP сервера", () -> VisualConfig.streamerHideServer,
                        () -> VisualConfig.streamerHideServer = !VisualConfig.streamerHideServer));
            }
            case TOTEM_TRACKER -> {
                list.add(SettingEntry.toggle("ut_tt_tst", "Тост при попе", () -> VisualConfig.totemTrackerToast,
                        () -> VisualConfig.totemTrackerToast = !VisualConfig.totemTrackerToast));
                list.add(SettingEntry.action("ut_tt_clr", "Сбросить счётчик", "Сброс", VisualState::clearTotemTracker));
            }
            case AUTO_RECONNECT -> list.add(SettingEntry.cycle("ut_ar_del", "Задержка реконнекта",
                    () -> VisualConfig.autoReconnectDelayPreset == 0 ? "3 сек" : (VisualConfig.autoReconnectDelayPreset == 2 ? "10 сек" : "5 сек"),
                    () -> VisualConfig.autoReconnectDelayPreset = (VisualConfig.autoReconnectDelayPreset + 1) % 3));
            case AUTO_RESPAWN -> list.add(SettingEntry.cycle("ut_aresp_del", "Режим респавна",
                    () -> VisualConfig.autoRespawnDelayPreset == 0 ? "Мгновенно" : (VisualConfig.autoRespawnDelayPreset == 1 ? "0.5 сек" : "1.5 сек"),
                    () -> VisualConfig.autoRespawnDelayPreset = (VisualConfig.autoRespawnDelayPreset + 1) % 3));
            case COOLDOWN_ALERT -> list.add(SettingEntry.toggle("ut_cdal_snd", "Звук готовности", () -> VisualConfig.cooldownAlertSound,
                    () -> VisualConfig.cooldownAlertSound = !VisualConfig.cooldownAlertSound));
            case CHAT_COORDS -> {
                list.add(SettingEntry.cycle("ut_cc_fmt", "Формат текста",
                        () -> VisualConfig.chatCoordsFormatPreset == 1 ? "Подробно+Мир" : "Краткий XYZ",
                        () -> VisualConfig.chatCoordsFormatPreset = (VisualConfig.chatCoordsFormatPreset + 1) % 2));
                list.add(SettingEntry.action("ut_cc_send", "Отправить XYZ в чат", "Отпр.", VisualState::sendCoordsToChat));
            }
            case KW_HELPER -> {
                list.add(SettingEntry.action("ut_kw_spawn", "Телепорт: /spawn", "Выполн.", () -> VisualState.runServerCommand("spawn")));
                list.add(SettingEntry.action("ut_kw_home", "Дом: /home", "Выполн.", () -> VisualState.runServerCommand("home")));
                list.add(SettingEntry.action("ut_kw_rtp", "Рандом ТП: /rtp", "Выполн.", () -> VisualState.runServerCommand("rtp")));
                list.add(SettingEntry.action("ut_kw_ah", "Аукцион: /ah", "Выполн.", () -> VisualState.runServerCommand("ah")));
                list.add(SettingEntry.action("ut_kw_warp", "Варпы: /warp", "Выполн.", () -> VisualState.runServerCommand("warp")));
            }
            case TOTEM_POP_3D -> list.add(SettingEntry.color("vis_tp3_col", "Цвет колец",
                    () -> VisualConfig.getExtraColorLabel(VisualConfig.totemPopColorIndex),
                    () -> VisualConfig.totemPopColorIndex = (VisualConfig.totemPopColorIndex + 1) % 7));
            case BLOCK_PLACE_ANIM -> list.add(SettingEntry.color("vis_bpa_col", "Цвет куба",
                    () -> VisualConfig.getExtraColorLabel(VisualConfig.blockPlaceColorIndex),
                    () -> VisualConfig.blockPlaceColorIndex = (VisualConfig.blockPlaceColorIndex + 1) % 7));
            case ENTITY_CULLING -> list.add(SettingEntry.cycle("vis_ec_dst", "Дальность рендера",
                    () -> VisualConfig.entityCullingDistPreset == 0 ? "20 бл." : (VisualConfig.entityCullingDistPreset == 2 ? "40 бл." : "28 бл."),
                    () -> VisualConfig.entityCullingDistPreset = (VisualConfig.entityCullingDistPreset + 1) % 3));
            case CUSTOM_FOV -> list.add(SettingEntry.cycle("vis_cfov_val", "Сдвиг FOV", VisualConfig::getCustomFovLabel,
                    () -> VisualConfig.customFovPreset = (VisualConfig.customFovPreset + 1) % 5));
            case AUTO_DEATH_WP -> list.add(SettingEntry.action("ut_dwp_clr", "Метка смерти", "Удалить", () -> {
                VisualState.getWaypoints().removeIf(w -> "Смерть".equals(w.name()));
                VisualState.showToast("Метка смерти удалена");
            }));
            case QUICK_RECONNECT -> list.add(SettingEntry.toggle("ut_qr_btn", "Переподкл. по Esc", () -> VisualConfig.get(VisualConfig.ModuleId.QUICK_RECONNECT).enabled,
                    () -> VisualConfig.get(VisualConfig.ModuleId.QUICK_RECONNECT).enabled = !VisualConfig.get(VisualConfig.ModuleId.QUICK_RECONNECT).enabled));
            case SHULKER_PREVIEW -> list.add(SettingEntry.toggle("ut_sp_cmp", "Компакт (4 строки)", () -> VisualConfig.shulkerCompact,
                    () -> VisualConfig.shulkerCompact = !VisualConfig.shulkerCompact));
            case EXACT_DURABILITY -> list.add(SettingEntry.toggle("ut_ed_col", "Цвет по %", () -> VisualConfig.exactDurabilityColor,
                    () -> VisualConfig.exactDurabilityColor = !VisualConfig.exactDurabilityColor));
            case CHAT_MENTION -> list.add(SettingEntry.cycle("ut_cmn_snd", "Звук упоминания",
                    () -> VisualConfig.chatMentionSoundPreset == 1 ? "Клик" : (VisualConfig.chatMentionSoundPreset == 2 ? "Сфера" : "Колокол"),
                    () -> VisualConfig.chatMentionSoundPreset = (VisualConfig.chatMentionSoundPreset + 1) % 3));
            case CHAT_ANTISPAM -> list.add(SettingEntry.cycle("ut_cas_win", "Окно дублей",
                    () -> VisualConfig.chatAntiSpamWindowPreset == 0 ? "4 сек" : (VisualConfig.chatAntiSpamWindowPreset == 2 ? "10 сек" : "6 сек"),
                    () -> VisualConfig.chatAntiSpamWindowPreset = (VisualConfig.chatAntiSpamWindowPreset + 1) % 3));
            case TAB_PING -> list.add(SettingEntry.toggle("ut_tp_col", "Цвет по качеству", () -> VisualConfig.tabPingColorCoded,
                    () -> VisualConfig.tabPingColorCoded = !VisualConfig.tabPingColorCoded));
            case NEW_YEAR_GUI -> list.add(SettingEntry.toggle("ut_ny_dim", "Фоновое затемнение", () -> VisualConfig.menuDimBackground,
                    () -> VisualConfig.menuDimBackground = !VisualConfig.menuDimBackground));
            case MEDIA_CONTROLS -> {
                list.add(SettingEntry.action("ut_mc_prev", "Предыдущий трек", "F7", () -> VisualState.sendMediaKey(0xB1, "⏮ Предыдущий трек")));
                list.add(SettingEntry.action("ut_mc_play", "Пауза / Плей", "F8", () -> VisualState.sendMediaKey(0xB3, "⏯ Пауза / Старт")));
                list.add(SettingEntry.action("ut_mc_next", "Следующий трек", "F9", () -> VisualState.sendMediaKey(0xB0, "⏭ Следующий трек")));
            }
            case TOASTS -> {
                list.add(SettingEntry.cycle("ut_tst_dur", "Время показа",
                        () -> VisualConfig.toastsDurationPreset == 0 ? "2.2 сек" : (VisualConfig.toastsDurationPreset == 2 ? "5.5 сек" : "3.6 сек"),
                        () -> VisualConfig.toastsDurationPreset = (VisualConfig.toastsDurationPreset + 1) % 3));
                list.add(SettingEntry.toggle("ut_tst_snd", "Звук тоста", () -> VisualConfig.toastsPlaySound,
                        () -> VisualConfig.toastsPlaySound = !VisualConfig.toastsPlaySound));
                list.add(SettingEntry.action("ut_tst_test", "Тест уведомления", "Показ.", () -> VisualState.showToast("Проверка Pulse-уведомлений!")));
            }
            case PROFILE_BIND -> {
                list.add(SettingEntry.action("ut_pb_0", "Профиль: Основной", VisualConfig.activeProfileIndex == 0 ? "Актив" : "Выбр.",
                        () -> VisualConfig.switchProfile(0)));
                list.add(SettingEntry.action("ut_pb_1", "Профиль: PvP", VisualConfig.activeProfileIndex == 1 ? "Актив" : "Выбр.",
                        () -> VisualConfig.switchProfile(1)));
                list.add(SettingEntry.action("ut_pb_2", "Профиль: Стройка", VisualConfig.activeProfileIndex == 2 ? "Актив" : "Выбр.",
                        () -> VisualConfig.switchProfile(2)));
            }
            case ZOOM -> {
                list.add(SettingEntry.cycle("ut_zm_lvl", "Приближение", VisualConfig::getZoomPresetLabel,
                        () -> VisualConfig.zoomPreset = (VisualConfig.zoomPreset + 1) % 4));
                list.add(SettingEntry.toggle("ut_zm_sm", "Плавный зум", () -> VisualConfig.zoomSmooth,
                        () -> VisualConfig.zoomSmooth = !VisualConfig.zoomSmooth));
            }
            case FULLBRIGHT -> list.add(SettingEntry.cycle("ut_fb_lvl", "Слайдер яркости",
                    () -> VisualConfig.gammaNightLevelPreset == 0 ? "+50%" : (VisualConfig.gammaNightLevelPreset == 1 ? "+100%" : (VisualConfig.gammaNightLevelPreset == 2 ? "+150%" : "Макс")),
                    () -> VisualConfig.gammaNightLevelPreset = (VisualConfig.gammaNightLevelPreset + 1) % 4));
            case CLEAR_WATER -> list.add(SettingEntry.toggle("ut_lava", "Прозрачн. лава", () -> VisualConfig.clearLavaFog,
                    () -> VisualConfig.clearLavaFog = !VisualConfig.clearLavaFog));
            case DEATH_COORDS -> list.add(SettingEntry.action("ut_dc_copy", "Координаты сейчас", "Копир.", VisualState::sendCoordsToChat));
            case CHAT_TWEAKS -> {
                list.add(SettingEntry.toggle("ut_ch_hist", "Хранить историю", () -> VisualConfig.chatPreserveHistory,
                        () -> VisualConfig.chatPreserveHistory = !VisualConfig.chatPreserveHistory));
                list.add(SettingEntry.toggle("ut_ch_dupe", "Счётчик [xN]", () -> VisualConfig.chatCompactDupes,
                        () -> VisualConfig.chatCompactDupes = !VisualConfig.chatCompactDupes));
            }
            case PROFILES -> {
                list.add(SettingEntry.cycle("ut_prof_cyc", "Активный профиль", VisualConfig::getProfileName,
                        () -> VisualConfig.switchProfile((VisualConfig.activeProfileIndex + 1) % 3)));
                list.add(SettingEntry.action("ut_prof_0", "Профиль: Основной", VisualConfig.activeProfileIndex == 0 ? "Актив" : "Выбр.",
                        () -> VisualConfig.switchProfile(0)));
                list.add(SettingEntry.action("ut_prof_1", "Профиль: PvP", VisualConfig.activeProfileIndex == 1 ? "Актив" : "Выбр.",
                        () -> VisualConfig.switchProfile(1)));
                list.add(SettingEntry.action("ut_prof_2", "Профиль: Стройка", VisualConfig.activeProfileIndex == 2 ? "Актив" : "Выбр.",
                        () -> VisualConfig.switchProfile(2)));
            }
            case ITEM_SWAY -> {
                list.add(SettingEntry.cycle("vis_is_str", "Сила инерции",
                        () -> VisualConfig.itemSwayStrengthPreset == 0 ? "Слабо" : (VisualConfig.itemSwayStrengthPreset == 2 ? "Сильно" : "Норм"),
                        () -> VisualConfig.itemSwayStrengthPreset = (VisualConfig.itemSwayStrengthPreset + 1) % 3));
                list.add(SettingEntry.cycle("vis_is_sm", "Плавность",
                        () -> VisualConfig.itemSwaySmoothPreset == 0 ? "Быстрая" : (VisualConfig.itemSwaySmoothPreset == 2 ? "Плавная" : "Средняя"),
                        () -> VisualConfig.itemSwaySmoothPreset = (VisualConfig.itemSwaySmoothPreset + 1) % 3));
            }
            case CAMERA_OVERHAUL -> {
                list.add(SettingEntry.cycle("vis_co_str", "Сила наклона",
                        () -> VisualConfig.cameraRollStrengthPreset == 0 ? "0.6x" : (VisualConfig.cameraRollStrengthPreset == 2 ? "1.55x" : "1.0x"),
                        () -> VisualConfig.cameraRollStrengthPreset = (VisualConfig.cameraRollStrengthPreset + 1) % 3));
                list.add(SettingEntry.toggle("vis_co_trn", "Наклон от мыши", () -> VisualConfig.cameraRollOnTurn,
                        () -> VisualConfig.cameraRollOnTurn = !VisualConfig.cameraRollOnTurn));
            }
            case GLOWING_LOOT -> {
                list.add(SettingEntry.color("vis_gl_col", "Цвет контура",
                        () -> VisualConfig.getExtraColorLabel(VisualConfig.glowingLootColorIndex),
                        () -> VisualConfig.glowingLootColorIndex = (VisualConfig.glowingLootColorIndex + 1) % 7));
                list.add(SettingEntry.toggle("vis_gl_rar", "Только ценный лут", () -> VisualConfig.glowingLootRareOnly,
                        () -> VisualConfig.glowingLootRareOnly = !VisualConfig.glowingLootRareOnly));
                list.add(SettingEntry.cycle("vis_gl_dst", "Дистанция (LoS)",
                        () -> VisualConfig.glowingLootDistPreset == 0 ? "14 бл." : (VisualConfig.glowingLootDistPreset == 2 ? "36 бл." : "24 бл."),
                        () -> VisualConfig.glowingLootDistPreset = (VisualConfig.glowingLootDistPreset + 1) % 3));
            }
            case FALLING_LEAVES -> {
                list.add(SettingEntry.cycle("vis_fl_den", "Плотность",
                        () -> VisualConfig.fallingLeavesDensity == 0 ? "Редко" : (VisualConfig.fallingLeavesDensity == 2 ? "Много" : "Норм"),
                        () -> VisualConfig.fallingLeavesDensity = (VisualConfig.fallingLeavesDensity + 1) % 3));
                list.add(SettingEntry.cycle("vis_fl_st", "Стиль листвы",
                        () -> VisualConfig.fallingLeavesStyle == 1 ? "Сакура" : (VisualConfig.fallingLeavesStyle == 2 ? "Бледн." : "По биому"),
                        () -> VisualConfig.fallingLeavesStyle = (VisualConfig.fallingLeavesStyle + 1) % 3));
                list.add(SettingEntry.toggle("vis_fl_dst", "Пыль при падении", () -> VisualConfig.fallingLeavesDust,
                        () -> VisualConfig.fallingLeavesDust = !VisualConfig.fallingLeavesDust));
            }
            case SUBTLE_PARTICLES -> {
                list.add(SettingEntry.toggle("vis_sp_fir", "Искры факела/костра", () -> VisualConfig.subtleFireSparks,
                        () -> VisualConfig.subtleFireSparks = !VisualConfig.subtleFireSparks));
                list.add(SettingEntry.toggle("vis_sp_lnt", "Сияние фонарей", () -> VisualConfig.subtleLanternGlow,
                        () -> VisualConfig.subtleLanternGlow = !VisualConfig.subtleLanternGlow));
            }
            case CHUNK_BORDERS_3D -> {
                list.add(SettingEntry.color("vis_cb_col", "Цвет сетки",
                        () -> VisualConfig.getExtraColorLabel(VisualConfig.chunkBordersColorIndex),
                        () -> VisualConfig.chunkBordersColorIndex = (VisualConfig.chunkBordersColorIndex + 1) % 7));
                list.add(SettingEntry.toggle("vis_cb_sub", "Сетка по высоте", () -> VisualConfig.chunkBordersSubchunks,
                        () -> VisualConfig.chunkBordersSubchunks = !VisualConfig.chunkBordersSubchunks));
                list.add(SettingEntry.cycle("vis_cb_h", "Высота границ",
                        () -> VisualConfig.chunkBordersHeightPreset == 0 ? "±12 бл." : (VisualConfig.chunkBordersHeightPreset == 2 ? "±32 бл." : "±20 бл."),
                        () -> VisualConfig.chunkBordersHeightPreset = (VisualConfig.chunkBordersHeightPreset + 1) % 3));
            }
            case LIGHT_OVERLAY -> {
                list.add(SettingEntry.cycle("vis_lo_md", "Уровень света",
                        () -> VisualConfig.lightOverlayMode == 1 ? "<= 7 (Мобы)" : "Только 0",
                        () -> VisualConfig.lightOverlayMode = (VisualConfig.lightOverlayMode + 1) % 2));
                list.add(SettingEntry.cycle("vis_lo_rd", "Радиус сетки",
                        () -> VisualConfig.lightOverlayRadiusPreset == 0 ? "5 бл." : (VisualConfig.lightOverlayRadiusPreset == 2 ? "9 бл." : "7 бл."),
                        () -> VisualConfig.lightOverlayRadiusPreset = (VisualConfig.lightOverlayRadiusPreset + 1) % 3));
                list.add(SettingEntry.color("vis_lo_col", "Цвет меток",
                        () -> VisualConfig.getExtraColorLabel(VisualConfig.lightOverlayColorIndex),
                        () -> VisualConfig.lightOverlayColorIndex = (VisualConfig.lightOverlayColorIndex + 1) % 7));
            }
            case GRAFFITI_3D -> {
                list.add(SettingEntry.cycle("vis_gr_st", "Стиль граффити", VisualConfig::getGraffitiLabel,
                        () -> VisualConfig.graffitiStyle = (VisualConfig.graffitiStyle + 1) % 6));
                list.add(SettingEntry.color("vis_gr_col", "Цвет граффити",
                        () -> VisualConfig.getExtraColorLabel(VisualConfig.graffitiColorIndex),
                        () -> VisualConfig.graffitiColorIndex = (VisualConfig.graffitiColorIndex + 1) % 7));
                list.add(SettingEntry.cycle("vis_gr_sc", "Размер в мире",
                        () -> VisualConfig.graffitiScalePreset == 0 ? "Мал" : (VisualConfig.graffitiScalePreset == 2 ? "Бол" : "Сред"),
                        () -> VisualConfig.graffitiScalePreset = (VisualConfig.graffitiScalePreset + 1) % 3));
                list.add(SettingEntry.action("vis_gr_pl", "Поставить в мире", "Метка", VisualState::placeGraffiti));
                list.add(SettingEntry.action("vis_gr_clr", "Очистить все", "Очист.", VisualState::clearGraffitis));
            }
            case BUILDING_SHAPES -> {
                list.add(SettingEntry.cycle("vis_bs_tp", "3D Фигура", VisualConfig::getBuildingShapeLabel,
                        () -> VisualConfig.buildingShapeType = (VisualConfig.buildingShapeType + 1) % 3));
                list.add(SettingEntry.cycle("vis_bs_rad", "Радиус", VisualConfig::getBuildingRadiusLabel,
                        () -> VisualConfig.buildingRadiusPreset = (VisualConfig.buildingRadiusPreset + 1) % 4));
                list.add(SettingEntry.color("vis_bs_col", "Цвет сетки",
                        () -> VisualConfig.getExtraColorLabel(VisualConfig.buildingShapeColorIndex),
                        () -> VisualConfig.buildingShapeColorIndex = (VisualConfig.buildingShapeColorIndex + 1) % 7));
                list.add(SettingEntry.action("vis_bs_set", "Центр фигуры", "На себя", VisualState::setBuildingCenterToPlayer));
                list.add(SettingEntry.action("vis_bs_clr", "Сбросить фигуру", "Сброс", VisualState::clearBuildingCenter));
            }
            case TIER_TEAM_TAG -> {
                list.add(SettingEntry.cycle("vis_tt_txt", "Префикс тега", () -> VisualConfig.getTierTagText().trim(),
                        () -> VisualConfig.tierTagPreset = (VisualConfig.tierTagPreset + 1) % 4));
                list.add(SettingEntry.color("vis_tt_col", "Цвет тега",
                        () -> VisualConfig.getExtraColorLabel(VisualConfig.tierTagColorIndex),
                        () -> VisualConfig.tierTagColorIndex = (VisualConfig.tierTagColorIndex + 1) % 7));
                list.add(SettingEntry.toggle("vis_tt_slf", "Только себе", () -> VisualConfig.tierTagSelfOnly,
                        () -> VisualConfig.tierTagSelfOnly = !VisualConfig.tierTagSelfOnly));
            }
            case WAVEY_CAPES -> {
                list.add(SettingEntry.color("vis_wc_col", "Цвет плаща",
                        () -> VisualConfig.getExtraColorLabel(VisualConfig.capeColorIndex),
                        () -> VisualConfig.capeColorIndex = (VisualConfig.capeColorIndex + 1) % 7));
                list.add(SettingEntry.cycle("vis_wc_st", "Стиль волны",
                        () -> VisualConfig.capeStylePreset == 1 ? "Шёлк" : (VisualConfig.capeStylePreset == 2 ? "Пульс" : "Ветер"),
                        () -> VisualConfig.capeStylePreset = (VisualConfig.capeStylePreset + 1) % 3));
                list.add(SettingEntry.toggle("vis_wc_str", "Белая полоса", () -> VisualConfig.capeShowStripe,
                        () -> VisualConfig.capeShowStripe = !VisualConfig.capeShowStripe));
            }
            case LOW_HP_HEARTBEAT -> {
                list.add(SettingEntry.cycle("ut_hb_thr", "Порог HP",
                        () -> VisualConfig.lowHpHeartbeatThresh == 0 ? "<= 4 HP" : (VisualConfig.lowHpHeartbeatThresh == 2 ? "<= 8 HP" : "<= 6 HP"),
                        () -> VisualConfig.lowHpHeartbeatThresh = (VisualConfig.lowHpHeartbeatThresh + 1) % 3));
                list.add(SettingEntry.cycle("ut_hb_vol", "Громкость",
                        () -> VisualConfig.lowHpHeartbeatVol == 0 ? "Тихо" : (VisualConfig.lowHpHeartbeatVol == 2 ? "Громко" : "Норм"),
                        () -> VisualConfig.lowHpHeartbeatVol = (VisualConfig.lowHpHeartbeatVol + 1) % 3));
                list.add(SettingEntry.toggle("ut_hb_hng", "Звук голода (<=4)", () -> VisualConfig.lowHpHungerCue,
                        () -> VisualConfig.lowHpHungerCue = !VisualConfig.lowHpHungerCue));
            }
            case CHAT_HEADS -> {
                list.add(SettingEntry.cycle("ut_chh_st", "Значок",
                        () -> VisualConfig.chatHeadsStylePreset == 1 ? "● Точка" : (VisualConfig.chatHeadsStylePreset == 2 ? "★ Звезда" : "▪ Квадрат"),
                        () -> VisualConfig.chatHeadsStylePreset = (VisualConfig.chatHeadsStylePreset + 1) % 3));
                list.add(SettingEntry.cycle("ut_chh_cm", "Режим цвета",
                        () -> VisualConfig.chatHeadsColorMode == 1 ? "Акцент" : (VisualConfig.chatHeadsColorMode == 2 ? "Голубой" : "По нику"),
                        () -> VisualConfig.chatHeadsColorMode = (VisualConfig.chatHeadsColorMode + 1) % 3));
            }
            case GAMMA_NIGHT -> {
                list.add(SettingEntry.cycle("ut_gn_lvl", "Уровень яркости",
                        () -> VisualConfig.gammaNightLevelPreset == 0 ? "+50%" : (VisualConfig.gammaNightLevelPreset == 1 ? "+100%" : (VisualConfig.gammaNightLevelPreset == 2 ? "+150%" : "Макс")),
                        () -> VisualConfig.gammaNightLevelPreset = (VisualConfig.gammaNightLevelPreset + 1) % 4));
                list.add(SettingEntry.toggle("ut_gn_cav", "Только в пещерах", () -> VisualConfig.gammaNightCavesOnly,
                        () -> VisualConfig.gammaNightCavesOnly = !VisualConfig.gammaNightCavesOnly));
            }
            case CHAT_TIMESTAMPS -> {
                list.add(SettingEntry.cycle("ut_cts_fmt", "Формат",
                        () -> VisualConfig.chatTimestampFormat == 1 ? "[HH:mm:ss]" : "[HH:mm]",
                        () -> VisualConfig.chatTimestampFormat = (VisualConfig.chatTimestampFormat + 1) % 2));
                list.add(SettingEntry.color("ut_cts_col", "Цвет времени",
                        () -> VisualConfig.getExtraColorLabel(VisualConfig.chatTimestampColorIndex),
                        () -> VisualConfig.chatTimestampColorIndex = (VisualConfig.chatTimestampColorIndex + 1) % 7));
            }
            case DROP_CONFIRM -> {
                list.add(SettingEntry.toggle("ut_dc_rar", "Только ценное", () -> VisualConfig.dropConfirmRareOnly,
                        () -> VisualConfig.dropConfirmRareOnly = !VisualConfig.dropConfirmRareOnly));
                list.add(SettingEntry.cycle("ut_dc_win", "Окно подтвержд.",
                        () -> VisualConfig.dropConfirmWindowPreset == 0 ? "1.2 сек" : (VisualConfig.dropConfirmWindowPreset == 2 ? "2.5 сек" : "1.8 сек"),
                        () -> VisualConfig.dropConfirmWindowPreset = (VisualConfig.dropConfirmWindowPreset + 1) % 3));
            }
            case SIGN_COPY -> {
                list.add(SettingEntry.toggle("ut_sg_crd", "Добавлять XYZ", () -> VisualConfig.signCopyIncludeCoords,
                        () -> VisualConfig.signCopyIncludeCoords = !VisualConfig.signCopyIncludeCoords));
                list.add(SettingEntry.action("ut_sg_how", "Как копировать", "Shift+ПКМ", () -> VisualState.showToast("Нажми Shift+ПКМ по табличке!")));
            }
            case LOW_DURABILITY_SOUND -> {
                list.add(SettingEntry.cycle("ut_lds_pct", "Порог прочности",
                        () -> VisualConfig.lowDurabilityPctPreset == 0 ? "< 10%" : (VisualConfig.lowDurabilityPctPreset == 2 ? "< 25%" : "< 15%"),
                        () -> VisualConfig.lowDurabilityPctPreset = (VisualConfig.lowDurabilityPctPreset + 1) % 3));
                list.add(SettingEntry.toggle("ut_lds_arm", "Только броня", () -> VisualConfig.lowDurabilityArmorOnly,
                        () -> VisualConfig.lowDurabilityArmorOnly = !VisualConfig.lowDurabilityArmorOnly));
            }
            case FPS_BOOST -> {
                list.add(SettingEntry.cycle("ut_fb_md", "Режим буста",
                        () -> VisualConfig.fpsBoostModePreset == 1 ? "Макс FPS" : "Баланс",
                        () -> VisualConfig.fpsBoostModePreset = (VisualConfig.fpsBoostModePreset + 1) % 2));
                list.add(SettingEntry.toggle("ut_fb_frm", "Скрыть дальн. рамки", () -> VisualConfig.fpsBoostHideFrames,
                        () -> VisualConfig.fpsBoostHideFrames = !VisualConfig.fpsBoostHideFrames));
            }
            case SCREEN_BORDER_PULSE -> {
                list.add(SettingEntry.cycle("ut_sbp_md", "Триггер пульса",
                        () -> VisualConfig.screenBorderPulseMode == 0 ? "Низк. HP" : (VisualConfig.screenBorderPulseMode == 2 ? "Всегда" : "Удар + HP"),
                        () -> VisualConfig.screenBorderPulseMode = (VisualConfig.screenBorderPulseMode + 1) % 3));
                list.add(SettingEntry.color("ut_sbp_col", "Цвет рамки",
                        () -> VisualConfig.getExtraColorLabel(VisualConfig.screenBorderColorIndex),
                        () -> VisualConfig.screenBorderColorIndex = (VisualConfig.screenBorderColorIndex + 1) % 7));
            }
            case AUTO_TIPS_REMINDER -> {
                list.add(SettingEntry.cycle("ut_atr_int", "Интервал",
                        () -> VisualConfig.autoTipsIntervalPreset == 0 ? "2 мин" : (VisualConfig.autoTipsIntervalPreset == 2 ? "10 мин" : "5 мин"),
                        () -> VisualConfig.autoTipsIntervalPreset = (VisualConfig.autoTipsIntervalPreset + 1) % 3));
                list.add(SettingEntry.toggle("ut_atr_snd", "Звук сигнала", () -> VisualConfig.autoTipsSound,
                        () -> VisualConfig.autoTipsSound = !VisualConfig.autoTipsSound));
                list.add(SettingEntry.action("ut_atr_tst", "Напомнить сейчас", "Тест", VisualState::triggerTipsReminderNow));
            }
            case STATUS_VIBE -> {
                list.add(SettingEntry.cycle("ut_sv_pr", "Статус игрока", VisualConfig::getStatusVibeText,
                        () -> VisualConfig.statusVibePreset = (VisualConfig.statusVibePreset + 1) % 5));
                list.add(SettingEntry.toggle("ut_sv_isl", "Показ в Island", () -> VisualConfig.statusVibeInIsland,
                        () -> VisualConfig.statusVibeInIsland = !VisualConfig.statusVibeInIsland));
            }
            case HOTBAR_ANIMATOR -> {
                list.add(SettingEntry.cycle("ut_ha_spd", "Скорость слота",
                        () -> VisualConfig.hotbarAnimSpeedPreset == 0 ? "Быстрая" : (VisualConfig.hotbarAnimSpeedPreset == 2 ? "Плавная" : "Норм"),
                        () -> VisualConfig.hotbarAnimSpeedPreset = (VisualConfig.hotbarAnimSpeedPreset + 1) % 3));
                list.add(SettingEntry.toggle("ut_ha_glw", "Неоновая заливка", () -> VisualConfig.hotbarAnimGlow,
                        () -> VisualConfig.hotbarAnimGlow = !VisualConfig.hotbarAnimGlow));
            }
            default -> ExtraSettingsProvider.addModuleSettings(id, list);
        }

        return list;
    }

    private List<SettingEntry> getSettingsForTab(Tab tab) {
        List<SettingEntry> list = new ArrayList<>();
        switch (tab) {
            case HUD -> {
                list.add(SettingEntry.toggle("hud_nick", "Ник в Island", () -> VisualConfig.islandShowNick,
                        () -> VisualConfig.islandShowNick = !VisualConfig.islandShowNick));
                list.add(SettingEntry.toggle("hud_ping", "Пинг в Island", () -> VisualConfig.islandShowPing,
                        () -> VisualConfig.islandShowPing = !VisualConfig.islandShowPing));
                list.add(SettingEntry.toggle("hud_fps", "FPS в Island", () -> VisualConfig.islandShowFps,
                        () -> VisualConfig.islandShowFps = !VisualConfig.islandShowFps));
                list.add(SettingEntry.toggle("hud_compact_island", "Компакт. Island", () -> VisualConfig.islandCompact,
                        () -> VisualConfig.islandCompact = !VisualConfig.islandCompact));
                list.add(SettingEntry.toggle("hud_dir", "Сторона света", () -> VisualConfig.coordsShowDirection,
                        () -> VisualConfig.coordsShowDirection = !VisualConfig.coordsShowDirection));
                list.add(SettingEntry.toggle("hud_compact_xyz", "Компакт. XYZ", () -> VisualConfig.coordsCompact,
                        () -> VisualConfig.coordsCompact = !VisualConfig.coordsCompact));
                list.add(SettingEntry.toggle("hud_clicks", "Клик LMB / RMB", () -> VisualConfig.keystrokesShowClicks,
                        () -> VisualConfig.keystrokesShowClicks = !VisualConfig.keystrokesShowClicks));
                list.add(SettingEntry.toggle("hud_ks_cps", "CPS на кнопках", () -> VisualConfig.keystrokesShowCps,
                        () -> VisualConfig.keystrokesShowCps = !VisualConfig.keystrokesShowCps));
                list.add(SettingEntry.toggle("hud_potions", "Зелья всегда", () -> VisualConfig.potionsAlwaysShow,
                        () -> VisualConfig.potionsAlwaysShow = !VisualConfig.potionsAlwaysShow));
                list.add(SettingEntry.toggle("hud_tgt_hp", "Target цифр. HP", () -> VisualConfig.targetShowHpNumbers,
                        () -> VisualConfig.targetShowHpNumbers = !VisualConfig.targetShowHpNumbers));
                list.add(SettingEntry.toggle("hud_outlines", "Контуры в чате", () -> VisualConfig.showChatOutlines,
                        () -> VisualConfig.showChatOutlines = !VisualConfig.showChatOutlines));
                list.add(SettingEntry.toggle("hud_f3", "Скрывать в F3", () -> VisualConfig.hideInDebug,
                        () -> VisualConfig.hideInDebug = !VisualConfig.hideInDebug));
                list.add(SettingEntry.toggle("hud_f1", "Скрывать в F1", () -> VisualConfig.hideOnF1,
                        () -> VisualConfig.hideOnF1 = !VisualConfig.hideOnF1));
                list.add(SettingEntry.toggle("hud_shadow", "Тень текста", () -> VisualConfig.textShadow,
                        () -> VisualConfig.textShadow = !VisualConfig.textShadow));
                list.add(SettingEntry.cycle("hud_alpha", "Фон карточек", VisualConfig::getBgAlphaLabel, VisualConfig::cycleBgAlpha));
                list.add(SettingEntry.cycle("hud_style", "Стиль HUD", VisualConfig::getHudStyleLabel,
                        () -> VisualConfig.hudStyle = (VisualConfig.hudStyle + 1) % 4));
                list.add(SettingEntry.color("hud_accent", "Цвет акцента", VisualConfig::getAccentLabel, VisualConfig::cycleAccentColor));
                list.add(SettingEntry.cycle("hud_corners", "Углы HUD", VisualConfig::getCornerStyleLabel, VisualConfig::cycleCornerStyle));
                list.add(SettingEntry.action("hud_all_on", "Включить все HUD", "Вкл",
                        () -> VisualConfig.setTabEnabled(VisualConfig.ModuleTab.HUD, true)));
                list.add(SettingEntry.action("hud_all_off", "Выключить все HUD", "Выкл",
                        () -> VisualConfig.setTabEnabled(VisualConfig.ModuleTab.HUD, false)));
                list.add(SettingEntry.action("hud_reset_pos", "Сбросить позиции", "Сброс", VisualConfig::resetHudPositions));
                list.add(SettingEntry.action("hud_reset_size", "Сбросить размеры", "3/5", VisualConfig::resetHudSizes));
            }
            case VISUALS -> {
                list.add(SettingEntry.color("vis_accent", "Цвет интерфейса", VisualConfig::getAccentLabel, VisualConfig::cycleAccentColor));
                list.add(SettingEntry.cycle("vis_fire", "Высота огня", VisualConfig::getLowFireLabel,
                        () -> VisualConfig.lowFirePreset = (VisualConfig.lowFirePreset + 1) % 3));
                list.add(SettingEntry.cycle("vis_ch", "Прицел", VisualConfig::getCrosshairStyleLabel,
                        () -> VisualConfig.crosshairStyle = (VisualConfig.crosshairStyle + 1) % 3));
                list.add(SettingEntry.cycle("vis_sw", "Анимация удара", VisualConfig::getSwingStyleLabel,
                        () -> VisualConfig.swingStyle = (VisualConfig.swingStyle + 1) % 7));
                list.add(SettingEntry.cycle("vis_ch_hat", "Цвет China Hat", VisualConfig::getChinaHatColorLabel,
                        () -> VisualConfig.chinaHatColorIndex = (VisualConfig.chinaHatColorIndex + 1) % 6));
                list.add(SettingEntry.cycle("vis_time", "Время суток", VisualConfig::getAtmosphereTimeLabel,
                        () -> VisualConfig.atmosphereTimeMode = (VisualConfig.atmosphereTimeMode + 1) % 5));
                list.add(SettingEntry.cycle("vis_weath", "Погода", VisualConfig::getAtmosphereWeatherLabel,
                        () -> VisualConfig.atmosphereWeatherMode = (VisualConfig.atmosphereWeatherMode + 1) % 3));
                list.add(SettingEntry.cycle("vis_fog", "Цвет тумана", VisualConfig::getFogColorLabel,
                        () -> VisualConfig.fogColorPreset = (VisualConfig.fogColorPreset + 1) % 5));
                list.add(SettingEntry.cycle("vis_bo", "Обводка блока", VisualConfig::getBlockOverlayColorLabel,
                        () -> VisualConfig.blockOverlayColorIndex = (VisualConfig.blockOverlayColorIndex + 1) % 7));
                list.add(SettingEntry.cycle("vis_glint", "Цвет чар", VisualConfig::getCustomGlintLabel,
                        () -> VisualConfig.customGlintColorIndex = (VisualConfig.customGlintColorIndex + 1) % 7));
                list.add(SettingEntry.cycle("vis_part", "Частицы ударов", VisualConfig::getParticleTypeLabel,
                        () -> VisualConfig.particleTypePreset = (VisualConfig.particleTypePreset + 1) % 4));
                list.add(SettingEntry.toggle("vis_dim", "Затемнение меню", () -> VisualConfig.menuDimBackground,
                        () -> VisualConfig.menuDimBackground = !VisualConfig.menuDimBackground));
                list.add(SettingEntry.toggle("vis_hints", "Подсказки в меню", () -> VisualConfig.showMenuHints,
                        () -> VisualConfig.showMenuHints = !VisualConfig.showMenuHints));
                list.add(SettingEntry.action("vis_all_on", "Включить все", "Вкл",
                        () -> VisualConfig.setTabEnabled(VisualConfig.ModuleTab.VISUALS, true)));
                list.add(SettingEntry.action("vis_all_off", "Выключить все", "Выкл",
                        () -> VisualConfig.setTabEnabled(VisualConfig.ModuleTab.VISUALS, false)));
            }
            case UTILITIES -> {
                list.add(SettingEntry.action("util_chat_drag", "Перетащить HUD", "Чат", this::openChatScreen));
                list.add(SettingEntry.cycle("util_vibe", "Статус игрока", VisualConfig::getStatusVibeText,
                        () -> VisualConfig.statusVibePreset = (VisualConfig.statusVibePreset + 1) % 5));
                list.add(SettingEntry.cycle("util_hud_st", "Стиль HUD", VisualConfig::getHudStyleLabel,
                        () -> VisualConfig.hudStyle = (VisualConfig.hudStyle + 1) % 4));
                list.add(SettingEntry.cycle("util_zm", "Кратность Zoom", VisualConfig::getZoomPresetLabel,
                        () -> VisualConfig.zoomPreset = (VisualConfig.zoomPreset + 1) % 4));
                list.add(SettingEntry.toggle("util_zm_sm", "Плавный Zoom", () -> VisualConfig.zoomSmooth,
                        () -> VisualConfig.zoomSmooth = !VisualConfig.zoomSmooth));
                list.add(SettingEntry.toggle("util_lava", "Прозрачн. лава", () -> VisualConfig.clearLavaFog,
                        () -> VisualConfig.clearLavaFog = !VisualConfig.clearLavaFog));
                list.add(SettingEntry.toggle("util_hist", "История чата", () -> VisualConfig.chatPreserveHistory,
                        () -> VisualConfig.chatPreserveHistory = !VisualConfig.chatPreserveHistory));
                list.add(SettingEntry.toggle("util_dupe", "Счётчик [xN]", () -> VisualConfig.chatCompactDupes,
                        () -> VisualConfig.chatCompactDupes = !VisualConfig.chatCompactDupes));
                list.add(SettingEntry.action("util_p0", "Профиль: Основной", VisualConfig.activeProfileIndex == 0 ? "Актив" : "Выбр.",
                        () -> VisualConfig.switchProfile(0)));
                list.add(SettingEntry.action("util_p1", "Профиль: PvP", VisualConfig.activeProfileIndex == 1 ? "Актив" : "Выбр.",
                        () -> VisualConfig.switchProfile(1)));
                list.add(SettingEntry.action("util_p2", "Профиль: Стройка", VisualConfig.activeProfileIndex == 2 ? "Актив" : "Выбр.",
                        () -> VisualConfig.switchProfile(2)));
                list.add(SettingEntry.action("util_save", "Сохранить конфиг", "Сохр.", VisualConfig::save));
                list.add(SettingEntry.action("util_reload", "Загрузить конфиг", "Обнов.", VisualConfig::load));
                list.add(SettingEntry.action("util_reset_pos", "Сброс позиций", "Сброс", VisualConfig::resetHudPositions));
            }
        }
        return list;
    }

    private void openChatScreen() {
        if (this.client != null) {
            this.client.setScreen(new ChatScreen("", false));
        }
    }

    private static int cycleSigned(int v, int min, int max) {
        return v >= max ? min : v + 1;
    }

    private int computeSettingsTotalHeight(List<SettingEntry> items, int gap) {
        if (items.isEmpty()) return 0;
        int sum = 0;
        for (int i = 0; i < items.size(); i++) {
            SettingEntry e = items.get(i);
            sum += e.height();
            if (expandedSettingKey != null && e.key.equals(expandedSettingKey) && !expandedOptions.isEmpty()) {
                sum += expandedOptions.size() * 19 + 8 + 3;
            }
            if (i + 1 < items.size()) sum += gap;
        }
        return sum;
    }

    // ─── Module list & Scroll bounds ────────────────────────────────────

    private List<VisualConfig.ModuleId> getFilteredModules() {
        List<VisualConfig.ModuleId> out = new ArrayList<>();
        String q = searchQuery.trim().toLowerCase();
        for (VisualConfig.ModuleId id : VisualConfig.ModuleId.values()) {
            if (id.tab != currentTab.configTab) continue;
            if (q.isEmpty() || id.displayName.toLowerCase().contains(q) || id.key.toLowerCase().contains(q)) {
                out.add(id);
            }
        }
        return out;
    }

    private int getMaxMainScroll(Layout L) {
        List<VisualConfig.ModuleId> list = getFilteredModules();
        int cardH = 30, rowGap = 8;
        int gridTop = L.py + 44;
        int bottomReserve = VisualConfig.showMenuHints ? 26 : 12;
        int visibleH = Math.max(30, (L.py + L.panelH - bottomReserve) - gridTop);
        int rows = (list.size() + 1) / 2;
        int totalH = rows > 0 ? (rows * (cardH + rowGap) - rowGap) : 0;
        return Math.max(0, totalH - visibleH);
    }

    private int getMaxSideScroll(Layout L) {
        if (!settingsOpen) return 0;
        List<SettingEntry> items = getActiveSettingsList();
        int listTop = L.sideY + 38;
        int listBottom = L.sideY + L.sideH - 22;
        int visibleH = Math.max(28, listBottom - listTop);
        int totalH = computeSettingsTotalHeight(items, 4);
        return Math.max(0, totalH - visibleH);
    }

    // ─── Input Handling ─────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        VisualState.playUiClick();
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.button();

        Layout L = computeLayout();

        if (settingsOpen && L.inSide(mouseX, mouseY)) {
            int closeX = L.sideX + L.sideW - 22;
            int closeY = L.sideY + 10;
            if (mouseX >= closeX && mouseX <= closeX + 16 && mouseY >= closeY && mouseY <= closeY + 16) {
                closeSettingsPanel();
                return true;
            }

            int listTop = L.sideY + 38;
            int listBottom = L.sideY + L.sideH - 22;
            int maxScroll = getMaxSideScroll(L);

            if (button == 0 && maxScroll > 0 && mouseX >= L.sideX + L.sideW - 10 && mouseY >= listTop && mouseY <= listBottom) {
                draggingSideScrollbar = true;
                updateScrollFromMouse(mouseY, listTop, listBottom - listTop, maxScroll, true);
                return true;
            }

            if ((button == 0 || button == 1) && mouseY >= listTop && mouseY <= listBottom) {
                List<SettingEntry> items = getActiveSettingsList();
                int gap = 4;
                int contentW = L.sideW - 16 - (maxScroll > 0 ? 7 : 0);
                int rx = L.sideX + 8;
                int yCursor = listTop - sideScroll;

                for (SettingEntry entry : items) {
                    int itemH = entry.height();
                    boolean isExpanded = expandedSettingKey != null && entry.key.equals(expandedSettingKey) && !expandedOptions.isEmpty();
                    int dropH = isExpanded ? (expandedOptions.size() * 19 + 8) : 0;
                    int totalEntryH = itemH + (isExpanded ? dropH + 3 : 0);

                    int ry = yCursor;
                    yCursor += totalEntryH + gap;

                    if (ry + totalEntryH < listTop || ry > listBottom) continue;

                    // Click on header row
                    if (mouseX >= rx && mouseX <= rx + contentW && mouseY >= ry && mouseY <= ry + itemH) {
                        if (button == 1 && (entry.kind == SettingKind.VALUE || entry.kind == SettingKind.COLOR) && entry.rawCycle != null) {
                            if (isExpanded) {
                                expandedSettingKey = null;
                                expandedOptions = List.of();
                            } else {
                                expandedSettingKey = entry.key;
                                expandedOptions = discoverOptions(entry);
                            }
                            return true;
                        }
                        if (button == 0) {
                            if (entry.kind == SettingKind.SIZE_BAR) {
                                handleSizeBarClick(entry.sizeModule, rx, ry, contentW, mouseX, mouseY);
                            } else if (isExpanded) {
                                expandedSettingKey = null;
                                expandedOptions = List.of();
                            } else if (entry.onClick != null) {
                                entry.onClick.run();
                                if (entry.kind == SettingKind.ACTION) {
                                    lastActionKey = entry.key;
                                    lastActionTime = System.currentTimeMillis();
                                }
                            }
                            return true;
                        }
                    }

                    // Click on an option inside the expanded Android-style dropdown
                    if (isExpanded && button == 0) {
                        int dx = rx + 4;
                        int dy = ry + itemH + 3;
                        int dw = contentW - 8;
                        if (mouseX >= dx && mouseX <= dx + dw && mouseY >= dy + 4 && mouseY <= dy + dropH - 4) {
                            int idx = (int) ((mouseY - (dy + 4)) / 19);
                            if (idx >= 0 && idx < expandedOptions.size()) {
                                selectOption(entry, expandedOptions.get(idx));
                                return true;
                            }
                        }
                    }
                }
            }
            return true;
        }

        if (mouseY >= L.py + 2 && mouseY <= L.py + 34 && L.inMain(mouseX, mouseY)) {
            float tx = L.px + 42;
            for (Tab tab : Tab.values()) {
                float tw = SmoothFontRenderer.getWidth(tab.label, SmoothFontRenderer.SIZE_REGULAR);
                if (mouseX >= tx - 6 && mouseX <= tx + tw + 6) {
                    if (button == 1) {
                        toggleTabSettings(tab);
                        return true;
                    } else if (button == 0) {
                        currentTab = tab;
                        mainScroll = 0;
                        return true;
                    }
                }
                tx += tw + 18;
            }

            int badgeX = L.px + L.panelW - 34;
            int gearBtnX = badgeX - 22;
            int searchBtnX = gearBtnX - 20;

            if (button == 0) {
                if (mouseX >= gearBtnX - 2 && mouseX <= gearBtnX + 13) {
                    toggleTabSettings(currentTab);
                    return true;
                }
                if (searchActive) {
                    int boxW = Math.min(96, Math.round(gearBtnX - tx - 10));
                    int boxX = gearBtnX - boxW - 6;
                    int clrX = boxX + boxW - 15;
                    if (mouseX >= clrX && mouseX <= boxX + boxW) {
                        searchQuery = "";
                        searchActive = false;
                        mainScroll = 0;
                        return true;
                    }
                } else if (mouseX >= searchBtnX - 2 && mouseX <= searchBtnX + 13) {
                    searchActive = true;
                    return true;
                }
            }
        }

        if (L.inMain(mouseX, mouseY)) {
            int gridTop = L.py + 44;
            int bottomReserve = VisualConfig.showMenuHints ? 26 : 12;
            int gridBottom = L.py + L.panelH - bottomReserve;
            int maxMain = getMaxMainScroll(L);

            if (button == 0 && maxMain > 0 && mouseX >= L.px + L.panelW - 10 && mouseY >= gridTop && mouseY <= gridBottom) {
                draggingMainScrollbar = true;
                updateScrollFromMouse(mouseY, gridTop, gridBottom - gridTop, maxMain, false);
                return true;
            }

            if (mouseY >= gridTop && mouseY <= gridBottom) {
                List<VisualConfig.ModuleId> list = getFilteredModules();
                int colGap = 10;
                int cardW = (L.panelW - 28 - colGap) / 2;
                int cardH = 30;
                int rowGap = 8;
                int startX = L.px + 14;

                for (int i = 0; i < list.size(); i++) {
                    VisualConfig.ModuleId id = list.get(i);
                    int col = i % 2;
                    int row = i / 2;
                    int cx = startX + col * (cardW + colGap);
                    int cy = gridTop + row * (cardH + rowGap) - mainScroll;

                    if (cy + cardH < gridTop || cy > gridBottom) continue;

                    if (mouseX >= cx && mouseX <= cx + cardW && mouseY >= cy && mouseY <= cy + cardH) {
                        boolean isProfileCard = (id == VisualConfig.ModuleId.PROFILES);
                        int profW = isProfileCard ? (int) Math.ceil(SmoothFontRenderer.getWidth(VisualConfig.getProfileName(), SmoothFontRenderer.SIZE_SMALL)) + 14 : 34;
                        int dotsX = cx + cardW - profW - 22;
                        boolean clickedDots = (button == 0 && mouseX >= dotsX && mouseX <= dotsX + 16);

                        if (button == 1 || clickedDots) {
                            toggleModuleSettings(id);
                            return true;
                        } else if (button == 0) {
                            if (isProfileCard) {
                                VisualConfig.switchProfile((VisualConfig.activeProfileIndex + 1) % 3);
                            } else {
                                VisualConfig.ModuleSettings cfg = VisualConfig.get(id);
                                cfg.enabled = !cfg.enabled;
                                VisualConfig.save();
                            }
                            return true;
                        }
                    }
                }
            }
        }

        if (settingsOpen && !L.inMain(mouseX, mouseY) && !L.inSide(mouseX, mouseY)) {
            closeSettingsPanel();
            return true;
        }

        return super.mouseClicked(click, doubled);
    }

    private void handleSizeBarClick(VisualConfig.ModuleId id, int rx, int ry, int contentW, double mouseX, double mouseY) {
        int btnGap = 4;
        int btnW = (contentW - 14 - 4 * btnGap) / 5;
        int btnH = 16;
        int btnY = ry + 18;
        int startX = rx + 7;

        if (mouseY < btnY || mouseY > btnY + btnH) return;
        for (int lvl = 1; lvl <= 5; lvl++) {
            int bx = startX + (lvl - 1) * (btnW + btnGap);
            if (mouseX >= bx && mouseX <= bx + btnW) {
                VisualConfig.get(id).sizeLevel = lvl;
                VisualConfig.save();
                return;
            }
        }
    }

    private void toggleTabSettings(Tab tab) {
        if (settingsOpen && settingsModuleTarget == null && settingsTabTarget == tab) {
            closeSettingsPanel();
        } else {
            settingsOpen = true;
            settingsTabTarget = tab;
            settingsModuleTarget = null;
            sideScroll = 0;
            expandedSettingKey = null;
            expandedOptions = List.of();
        }
    }

    private void toggleModuleSettings(VisualConfig.ModuleId id) {
        if (settingsOpen && settingsModuleTarget == id) {
            closeSettingsPanel();
        } else {
            settingsOpen = true;
            settingsModuleTarget = id;
            settingsTabTarget = null;
            sideScroll = 0;
            expandedSettingKey = null;
            expandedOptions = List.of();
        }
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (draggingSideScrollbar || draggingMainScrollbar) {
            Layout L = computeLayout();
            if (draggingSideScrollbar && settingsOpen) {
                int listTop = L.sideY + 38;
                int listBottom = L.sideY + L.sideH - 22;
                updateScrollFromMouse(click.y(), listTop, listBottom - listTop, getMaxSideScroll(L), true);
                return true;
            }
            if (draggingMainScrollbar) {
                int gridTop = L.py + 44;
                int bottomReserve = VisualConfig.showMenuHints ? 26 : 12;
                int gridBottom = L.py + L.panelH - bottomReserve;
                updateScrollFromMouse(click.y(), gridTop, gridBottom - gridTop, getMaxMainScroll(L), false);
                return true;
            }
        }
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        draggingMainScrollbar = false;
        draggingSideScrollbar = false;
        return super.mouseReleased(click);
    }

    private void updateScrollFromMouse(double mouseY, int top, int visibleH, int maxScroll, boolean isSide) {
        if (maxScroll <= 0 || visibleH <= 0) return;
        double ratio = Math.max(0.0, Math.min(1.0, (mouseY - top) / (double) visibleH));
        int next = (int) Math.round(ratio * maxScroll);
        if (isSide) {
            sideScroll = clampInt(next, 0, maxScroll);
        } else {
            mainScroll = clampInt(next, 0, maxScroll);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        Layout L = computeLayout();
        int step = (int) Math.round(verticalAmount * 22.0);

        if (settingsOpen) {
            int maxSide = getMaxSideScroll(L);
            int maxMain = getMaxMainScroll(L);
            if (L.inSide(mouseX, mouseY) || maxMain == 0) {
                sideScroll = clampInt(sideScroll - step, 0, maxSide);
                return true;
            }
        }

        int maxMain = getMaxMainScroll(L);
        if (maxMain > 0 && L.inMain(mouseX, mouseY)) {
            mainScroll = clampInt(mainScroll - step, 0, maxMain);
            return true;
        }

        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (searchActive && input.isValidChar()) {
            searchQuery += input.asString();
            mainScroll = 0;
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int keyCode = input.getKeycode();
        if (searchActive) {
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !searchQuery.isEmpty()) {
                searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
                mainScroll = 0;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                searchActive = false;
                searchQuery = "";
                mainScroll = 0;
                return true;
            }
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && settingsOpen) {
            closeSettingsPanel();
            return true;
        }
        return super.keyPressed(input);
    }

    private void closeSettingsPanel() {
        settingsOpen = false;
        settingsTabTarget = null;
        settingsModuleTarget = null;
        sideScroll = 0;
        draggingSideScrollbar = false;
        expandedSettingKey = null;
        expandedOptions = List.of();
    }

    private static List<String> discoverOptions(SettingEntry entry) {
        if (entry.rawCycle == null || entry.valueGetter == null) return List.of();
        List<String> opts = new ArrayList<>();
        String start = entry.valueGetter.get();
        opts.add(start);
        for (int i = 0; i < 24; i++) {
            entry.rawCycle.run();
            String cur = entry.valueGetter.get();
            if (cur.equals(start)) break;
            if (!opts.contains(cur)) opts.add(cur);
        }
        if (!entry.valueGetter.get().equals(start)) {
            for (int i = 0; i < 24; i++) {
                entry.rawCycle.run();
                if (entry.valueGetter.get().equals(start)) break;
            }
        }
        return opts;
    }

    private static void selectOption(SettingEntry entry, String target) {
        if (entry.rawCycle == null || entry.valueGetter == null) return;
        for (int i = 0; i < 28; i++) {
            if (target.equals(entry.valueGetter.get())) {
                VisualConfig.save();
                return;
            }
            entry.rawCycle.run();
        }
        VisualConfig.save();
    }

    private static int colorForLabel(String label, int fallbackAccent) {
        if (label == null) return fallbackAccent;
        if ("Радуга".equals(label)) {
            float hue = (System.currentTimeMillis() % 3000L) / 3000.0f;
            return java.awt.Color.HSBtoRGB(hue, 0.85f, 1.0f);
        }
        if ("Пульс".equals(label)) {
            double t = (Math.sin(System.currentTimeMillis() * 0.004) + 1.0) * 0.5;
            int r = (int) (0xEA + (0xEC - 0xEA) * t);
            int g = (int) (0x58 + (0x48 - 0x58) * t);
            int b = (int) (0x0C + (0x99 - 0x0C) * t);
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        }
        return switch (label) {
            case "Оранж" -> 0xFFEA580C;
            case "Розов" -> 0xFFEC4899;
            case "Голуб" -> 0xFF38BDF8;
            case "Зелён" -> 0xFF22C55E;
            case "Фиол" -> 0xFFA855F7;
            case "Красн" -> 0xFFEF4444;
            case "Золот", "Золото" -> 0xFFF59E0B;
            case "Белый" -> 0xFFF8FAFC;
            case "Светл" -> 0xFFE2E8F0;
            case "Сервер" -> 0xFF64748B;
            default -> fallbackAccent;
        };
    }

    private static int clampInt(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    public static void open() {
        MinecraftClient.getInstance().setScreen(new KryticMenuScreen());
    }
}
