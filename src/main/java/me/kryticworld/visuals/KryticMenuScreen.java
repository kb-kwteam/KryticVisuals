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

    private enum SettingKind { TOGGLE, VALUE, COLOR, ACTION, INFO, SIZE_BAR }

    private record SettingEntry(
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

        String footer = "Колёсико — пролистать";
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
                }
                case ARMOR -> list.add(SettingEntry.toggle("hud_armor_ex", "Точная прочность", () -> VisualConfig.armorShowExact,
                        () -> VisualConfig.armorShowExact = !VisualConfig.armorShowExact));
                case KEYSTROKES -> {
                    list.add(SettingEntry.toggle("hud_clicks", "Клик LMB / RMB", () -> VisualConfig.keystrokesShowClicks,
                            () -> VisualConfig.keystrokesShowClicks = !VisualConfig.keystrokesShowClicks));
                    list.add(SettingEntry.toggle("hud_ks_cps", "CPS на кнопках", () -> VisualConfig.keystrokesShowCps,
                            () -> VisualConfig.keystrokesShowCps = !VisualConfig.keystrokesShowCps));
                    list.add(SettingEntry.toggle("hud_ks_sp", "Полоса SPACE", () -> VisualConfig.keystrokesShowSpace,
                            () -> VisualConfig.keystrokesShowSpace = !VisualConfig.keystrokesShowSpace));
                }
                case SCOREBOARD -> list.add(SettingEntry.toggle("hud_sb_num", "Скрыть числа", () -> VisualConfig.scoreboardHideNumbers,
                        () -> VisualConfig.scoreboardHideNumbers = !VisualConfig.scoreboardHideNumbers));
                case BOSSBAR -> list.add(SettingEntry.info("hud_bb_info", "Стиль", () -> "Krytic"));
                case POTIONS -> {
                    list.add(SettingEntry.toggle("hud_potions", "Всегда виден", () -> VisualConfig.potionsAlwaysShow,
                            () -> VisualConfig.potionsAlwaysShow = !VisualConfig.potionsAlwaysShow));
                    list.add(SettingEntry.toggle("hud_potions_bars", "Полосы длительности", () -> VisualConfig.potionsShowBars,
                            () -> VisualConfig.potionsShowBars = !VisualConfig.potionsShowBars));
                }
                case TARGET_HUD -> {
                    list.add(SettingEntry.toggle("hud_tgt_hp", "Цифры HP", () -> VisualConfig.targetShowHpNumbers,
                            () -> VisualConfig.targetShowHpNumbers = !VisualConfig.targetShowHpNumbers));
                    list.add(SettingEntry.toggle("hud_tgt_chat", "Превью в чате", () -> VisualConfig.targetAlwaysInChat,
                            () -> VisualConfig.targetAlwaysInChat = !VisualConfig.targetAlwaysInChat));
                }
                default -> {
                    // shared HUD appearance below
                }
            }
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
                list.add(SettingEntry.cycle("vis_bo_c", "Цвет обводки", VisualConfig::getBlockOverlayColorLabel,
                        () -> VisualConfig.blockOverlayColorIndex = (VisualConfig.blockOverlayColorIndex + 1) % 7));
                list.add(SettingEntry.cycle("vis_bo_w", "Толщина линий", VisualConfig::getBlockOverlayWidthLabel,
                        () -> VisualConfig.blockOverlayWidthPreset = (VisualConfig.blockOverlayWidthPreset + 1) % 3));
            }
            case CUSTOM_GLINT -> list.add(SettingEntry.cycle("vis_glint_c", "Цвет свечения", VisualConfig::getCustomGlintLabel,
                    () -> VisualConfig.customGlintColorIndex = (VisualConfig.customGlintColorIndex + 1) % 7));
            case NO_HURT_CAM -> list.add(SettingEntry.info("vis_nhc_info", "Тряска экрана", () -> "Откл"));
            case PARTICLES -> {
                list.add(SettingEntry.cycle("vis_pt_t", "Тип частиц", VisualConfig::getParticleTypeLabel,
                        () -> VisualConfig.particleTypePreset = (VisualConfig.particleTypePreset + 1) % 4));
                list.add(SettingEntry.cycle("vis_pt_c", "Количество", () -> "x" + VisualConfig.getParticleCount(),
                        () -> VisualConfig.particleCountPreset = (VisualConfig.particleCountPreset + 1) % 3));
            }
            case TNT_TIMER -> list.add(SettingEntry.info("vis_tnt_info", "Отсчёт до взрыва", () -> "Вкл"));
            case ITEM_PHYSICS -> list.add(SettingEntry.info("vis_ip_info", "На земле", () -> "Лёжа"));
            case CHINA_HAT -> list.add(SettingEntry.cycle("vis_ch_hat", "Цвет нимба", VisualConfig::getChinaHatColorLabel,
                    () -> VisualConfig.chinaHatColorIndex = (VisualConfig.chinaHatColorIndex + 1) % 6));
            case TRAILS -> {
                list.add(SettingEntry.cycle("vis_tr_st", "Стиль шлейфа", VisualConfig::getTrailsStyleLabel,
                        () -> VisualConfig.trailsStyle = (VisualConfig.trailsStyle + 1) % 4));
                list.add(SettingEntry.cycle("vis_tr_col", "Цвет шлейфа", VisualConfig::getTrailsColorLabel,
                        () -> VisualConfig.trailsColorIndex = (VisualConfig.trailsColorIndex + 1) % 7));
                list.add(SettingEntry.cycle("vis_tr_len", "Длина шлейфа", VisualConfig::getTrailsLengthLabel,
                        () -> VisualConfig.trailsLengthPreset = (VisualConfig.trailsLengthPreset + 1) % 3));
            }
            case AUTO_SPRINT -> list.add(SettingEntry.info("ut_as_info", "Режим", () -> "Легитный"));
            case FREELOOK -> list.add(SettingEntry.info("ut_fl_info", "Клавиша", () -> "V (Удерж.)"));
            case JUMP_CIRCLES -> {
                list.add(SettingEntry.cycle("vis_jc_st", "Стиль кругов", VisualConfig::getJumpCirclesStyleLabel,
                        () -> VisualConfig.jumpCirclesStyle = (VisualConfig.jumpCirclesStyle + 1) % 4));
                list.add(SettingEntry.cycle("vis_jc_col", "Цвет кругов", VisualConfig::getJumpCircleColorLabel,
                        () -> VisualConfig.jumpCirclesColorIndex = (VisualConfig.jumpCirclesColorIndex + 1) % 7));
            }
            case HIT_COLOR -> list.add(SettingEntry.cycle("vis_hc_col", "Цвет урона", VisualConfig::getHitColorLabel,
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
            case WINGS -> list.add(SettingEntry.cycle("vis_wg_col", "Цвет крыльев", VisualConfig::getWingsColorLabel,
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
            case BORDERLESS -> list.add(SettingEntry.info("ut_bl_info", "Режим", () -> "Без рамок"));
            case THROWABLES -> list.add(SettingEntry.info("vis_th_info", "Предметы", () -> "Перл/Зелья"));
            case NAMETAGS -> list.add(SettingEntry.info("vis_nt_info", "Инфо", () -> "Пинг + HP"));
            case PARTICLE_LIMITER -> list.add(SettingEntry.info("vis_pl_info", "Оптимиз.", () -> "Дым/Взрыв"));
            case SCREENSHOT_PREVIEW -> list.add(SettingEntry.info("ut_sc_info", "При F2", () -> "Toast"));
            case TOGGLE_SNEAK -> list.add(SettingEntry.info("ut_ts_info", "Shift", () -> "Перекл."));
            case AUTO_GG -> list.add(SettingEntry.info("ut_gg_info", "Триггер", () -> "Победа"));
            case LYRICS_ORBIT -> list.add(SettingEntry.info("vis_ly_info", "Источник", () -> "Плеер + LRC"));
            case CUSTOM_SKY -> list.add(SettingEntry.cycle("vis_sky_col", "Цвет неба", VisualConfig::getCustomSkyColorLabel,
                    () -> VisualConfig.customSkyColorIndex = (VisualConfig.customSkyColorIndex + 1) % 6));
            case WAYPOINTS -> {
                list.add(SettingEntry.action("ut_wp_home", "Метка: Дом", "Поставить", VisualState::addHomeWaypoint));
                list.add(SettingEntry.action("ut_wp_clr", "Очистить метки", "Сброс", VisualState::clearWaypoints));
            }
            case MEDIA_HUD -> list.add(SettingEntry.info("hud_med_info", "Плеер", () -> "Windows Media"));
            case ARMOR_ALERT -> list.add(SettingEntry.info("hud_aa_info", "Порог", () -> "< 15%"));
            case CUSTOM_MENU -> list.add(SettingEntry.info("ut_cm_info", "Стиль", () -> "GTA 6"));
            case HITMARKER -> list.add(SettingEntry.info("vis_hm_info", "Прицел", () -> "Крест X"));
            case BLOCK_FILL -> list.add(SettingEntry.info("vis_bf_info", "Цвет", () -> "Как обводка"));
            case AMBIENT_PARTS -> list.add(SettingEntry.info("vis_ap_info", "Режим", () -> "Снег/Искры"));
            case SCREENSHOT_COPY -> list.add(SettingEntry.info("ut_sc_cp", "При F2", () -> "В буфер"));
            case UI_SOUNDS -> list.add(SettingEntry.info("ut_ui_snd", "Клик", () -> "Вкл"));
            case SANTA_HAT -> list.add(SettingEntry.info("vis_sh_info", "Модель", () -> "3D Колпак"));
            case LOW_SHIELD -> list.add(SettingEntry.info("vis_ls_info", "Позиция", () -> "Компакт"));
            case DAMAGE_POPUPS -> list.add(SettingEntry.info("vis_dp_info", "Формат", () -> "3D Цифры"));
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
            case CAMERA_NOCLIP -> list.add(SettingEntry.info("ut_cam_nc", "3-е лицо", () -> "Сквозь стены"));
            case PICKUP_LOGGER -> list.add(SettingEntry.info("hud_pl_info", "Лог", () -> "Подобрано"));
            case STREAMER_MODE -> list.add(SettingEntry.info("ut_sm_info", "Ник в HUD", () -> "Скрыт"));
            case TOTEM_TRACKER -> list.add(SettingEntry.info("ut_tt_info", "Счётчик", () -> "Тост + HUD"));
            case AUTO_RECONNECT -> list.add(SettingEntry.info("ut_ar_info", "Таймер", () -> "5 сек"));
            case AUTO_RESPAWN -> list.add(SettingEntry.info("ut_aresp_info", "Экран смерти", () -> "Мгновенно"));
            case COOLDOWN_ALERT -> list.add(SettingEntry.info("ut_cdal_info", "Событие", () -> "Звук + Тост"));
            case CHAT_COORDS -> list.add(SettingEntry.action("ut_cc_send", "Отправить XYZ в чат", "Отпр.", VisualState::sendCoordsToChat));
            case KW_HELPER -> {
                list.add(SettingEntry.action("ut_kw_spawn", "Телепорт: /spawn", "Выполн.", () -> VisualState.runServerCommand("spawn")));
                list.add(SettingEntry.action("ut_kw_home", "Дом: /home", "Выполн.", () -> VisualState.runServerCommand("home")));
                list.add(SettingEntry.action("ut_kw_rtp", "Рандом ТП: /rtp", "Выполн.", () -> VisualState.runServerCommand("rtp")));
                list.add(SettingEntry.action("ut_kw_ah", "Аукцион: /ah", "Выполн.", () -> VisualState.runServerCommand("ah")));
                list.add(SettingEntry.action("ut_kw_warp", "Варпы: /warp", "Выполн.", () -> VisualState.runServerCommand("warp")));
            }
            case TOTEM_ALERT -> list.add(SettingEntry.info("hud_ta_info", "Порог", () -> "Нет в руке"));
            case ELYTRA_ALERT -> list.add(SettingEntry.info("hud_ea_info", "Порог", () -> "< 15%"));
            case LAG_ALERT -> list.add(SettingEntry.info("hud_la_info", "Порог", () -> "TPS<16 / >180ms"));
            case COMBAT_LOG_HUD -> list.add(SettingEntry.info("hud_cl_info", "События", () -> "Удары/Тотемы"));
            case KILL_COUNTER -> list.add(SettingEntry.info("hud_kc_info", "Статистика", () -> "Убийства + K/D"));
            case LOW_HP_ALERT -> list.add(SettingEntry.info("hud_lhp_info", "Порог", () -> "< 6 HP"));
            case PVP_SUPPLIES -> list.add(SettingEntry.info("hud_ps_info", "Ресурсы", () -> "Тотем/Ябл/Пёрл"));
            case OFFHAND_HUD -> list.add(SettingEntry.info("hud_oh_info", "Слот", () -> "Вторая рука"));
            case FALL_ALERT -> list.add(SettingEntry.info("hud_fa_info", "Порог", () -> "Падение > 4.5м"));
            case FIREWORK_ALERT -> list.add(SettingEntry.info("hud_fw_info", "Порог", () -> "< 4 в полёте"));
            case HUNGER_ALERT -> list.add(SettingEntry.info("hud_ha_info", "Порог", () -> "Голод <= 6"));
            case TOTEM_POP_3D -> list.add(SettingEntry.info("vis_tp3_info", "Эффект", () -> "3D Кольца"));
            case BLOCK_PLACE_ANIM -> list.add(SettingEntry.info("vis_bpa_info", "Анимация", () -> "3D Куб"));
            case ENTITY_CULLING -> list.add(SettingEntry.info("vis_ec_info", "Дальность", () -> "> 28 блоков"));
            case CUSTOM_FOV -> list.add(SettingEntry.cycle("vis_cfov_val", "Сдвиг FOV", VisualConfig::getCustomFovLabel,
                    () -> VisualConfig.customFovPreset = (VisualConfig.customFovPreset + 1) % 5));
            case AUTO_DEATH_WP -> list.add(SettingEntry.action("ut_dwp_clr", "Метка смерти", "Удалить", () -> {
                VisualState.getWaypoints().removeIf(w -> "Смерть".equals(w.name()));
                VisualState.showToast("Метка смерти удалена");
            }));
            case QUICK_RECONNECT -> list.add(SettingEntry.info("ut_qr_info", "Меню Esc", () -> "Перезайти"));
            case SHULKER_PREVIEW -> list.add(SettingEntry.info("ut_sp_info", "Инвентарь", () -> "В описании"));
            case EXACT_DURABILITY -> list.add(SettingEntry.info("ut_ed_info", "Инструменты", () -> "Точно + %"));
            case CHAT_MENTION -> list.add(SettingEntry.info("ut_cmn_info", "Упоминание", () -> "Звук + Тост"));
            case CHAT_ANTISPAM -> list.add(SettingEntry.info("ut_cas_info", "Фильтр", () -> "Дубли < 6с"));
            case TAB_PING -> list.add(SettingEntry.info("ut_tp_info", "TAB лист", () -> "Цифры ms"));
            case POTION_ALERT -> list.add(SettingEntry.info("hud_pa_info", "Порог", () -> "< 10 сек"));
            case NEW_YEAR_GUI -> list.add(SettingEntry.info("ut_ny_gui", "Меню", () -> "Снег+Огни"));
            case MEDIA_CONTROLS -> list.add(SettingEntry.info("ut_mc_info", "Клавиши", () -> "F7 / F8 / F9"));
            case TOASTS -> list.add(SettingEntry.info("ut_tst_info", "Стиль", () -> "Остров"));
            case PROFILE_BIND -> list.add(SettingEntry.info("ut_pbind_info", "Клавиша", () -> "P (Настр.)"));
            case ZOOM -> {
                list.add(SettingEntry.cycle("ut_zm_lvl", "Приближение", VisualConfig::getZoomPresetLabel,
                        () -> VisualConfig.zoomPreset = (VisualConfig.zoomPreset + 1) % 4));
                list.add(SettingEntry.toggle("ut_zm_sm", "Плавный зум", () -> VisualConfig.zoomSmooth,
                        () -> VisualConfig.zoomSmooth = !VisualConfig.zoomSmooth));
                list.add(SettingEntry.info("ut_zm_key", "Клавиша зума", () -> "C (Настр.)"));
            }
            case FULLBRIGHT -> list.add(SettingEntry.info("ut_fb_info", "Яркость пещер", () -> "Макс"));
            case CLEAR_WATER -> list.add(SettingEntry.toggle("ut_lava", "Прозрачн. лава", () -> VisualConfig.clearLavaFog,
                    () -> VisualConfig.clearLavaFog = !VisualConfig.clearLavaFog));
            case DEATH_COORDS -> list.add(SettingEntry.info("ut_dc_info", "Вывод в чат", () -> "Локально"));
            case CHAT_TWEAKS -> {
                list.add(SettingEntry.toggle("ut_ch_hist", "Хранить историю", () -> VisualConfig.chatPreserveHistory,
                        () -> VisualConfig.chatPreserveHistory = !VisualConfig.chatPreserveHistory));
                list.add(SettingEntry.toggle("ut_ch_dupe", "Счётчик [xN]", () -> VisualConfig.chatCompactDupes,
                        () -> VisualConfig.chatCompactDupes = !VisualConfig.chatCompactDupes));
            }
            case PROFILES -> {
                list.add(SettingEntry.info("ut_prof_cur", "Активный", VisualConfig::getProfileName));
                list.add(SettingEntry.action("ut_prof_0", "Профиль: Основной", VisualConfig.activeProfileIndex == 0 ? "Актив" : "Выбр.",
                        () -> VisualConfig.switchProfile(0)));
                list.add(SettingEntry.action("ut_prof_1", "Профиль: PvP", VisualConfig.activeProfileIndex == 1 ? "Актив" : "Выбр.",
                        () -> VisualConfig.switchProfile(1)));
                list.add(SettingEntry.action("ut_prof_2", "Профиль: Стройка", VisualConfig.activeProfileIndex == 2 ? "Актив" : "Выбр.",
                        () -> VisualConfig.switchProfile(2)));
            }
            case MOUSESTROKES -> list.add(SettingEntry.info("hud_ms_info", "Режим", () -> "Трекинг + LMB/RMB"));
            case SATURATION_HUD -> list.add(SettingEntry.info("hud_sat_info", "Превью еды", () -> "В руке (+Еда/+Сат)"));
            case ARMOR_PROTECTION -> list.add(SettingEntry.info("hud_ap_info", "Расчёт", () -> "Броня + EPF %"));
            case STOPWATCH_HUD -> {
                list.add(SettingEntry.action("hud_sw_tog", "Секундомер",
                        VisualState.isStopwatchRunning() ? "Пауза" : "Старт", VisualState::toggleStopwatch));
                list.add(SettingEntry.action("hud_sw_rst", "Сбросить таймер", "00:00.0", VisualState::resetStopwatch));
            }
            case RESOURCE_PACK_HUD -> list.add(SettingEntry.info("hud_rp_info", "Отображение", () -> "Активный ресурспак"));
            case ITEM_SWAY -> list.add(SettingEntry.info("vis_is_info", "Плавность", () -> "Инерция руки"));
            case CAMERA_OVERHAUL -> list.add(SettingEntry.info("vis_co_info", "Наклон", () -> "В движении (Roll)"));
            case GLOWING_LOOT -> list.add(SettingEntry.info("vis_gl_info", "Проверка", () -> "Только в видимости"));
            case FALLING_LEAVES -> list.add(SettingEntry.info("vis_fl_info", "Частицы", () -> "Листва + Пыль"));
            case SUBTLE_PARTICLES -> list.add(SettingEntry.info("vis_sp_info", "Детали", () -> "Костёр / Фонари / Факел"));
            case CHUNK_BORDERS_3D -> list.add(SettingEntry.info("vis_cb_info", "Сетка 16x16", () -> "Вокруг игрока"));
            case LIGHT_OVERLAY -> list.add(SettingEntry.info("vis_lo_info", "Метки", () -> "Блочный свет = 0"));
            case GRAFFITI_3D -> {
                list.add(SettingEntry.cycle("vis_gr_st", "Стиль граффити", VisualConfig::getGraffitiLabel,
                        () -> VisualConfig.graffitiStyle = (VisualConfig.graffitiStyle + 1) % 4));
                list.add(SettingEntry.action("vis_gr_pl", "Поставить в мире", "Метка", VisualState::placeGraffiti));
            }
            case BUILDING_SHAPES -> {
                list.add(SettingEntry.cycle("vis_bs_rad", "Радиус сферы", VisualConfig::getBuildingRadiusLabel,
                        () -> VisualConfig.buildingRadiusPreset = (VisualConfig.buildingRadiusPreset + 1) % 4));
                list.add(SettingEntry.action("vis_bs_set", "Центр сферы", "На себя", VisualState::setBuildingCenterToPlayer));
                list.add(SettingEntry.action("vis_bs_clr", "Сбросить сферу", "Сброс", VisualState::clearBuildingCenter));
            }
            case TIER_TEAM_TAG -> list.add(SettingEntry.info("vis_tt_info", "Префикс", () -> "[KW] над игроком"));
            case WAVEY_CAPES -> list.add(SettingEntry.color("vis_wc_col", "Цвет плаща",
                    () -> VisualConfig.getExtraColorLabel(VisualConfig.capeColorIndex),
                    () -> VisualConfig.capeColorIndex = (VisualConfig.capeColorIndex + 1) % 7));
            case LOW_HP_HEARTBEAT -> list.add(SettingEntry.info("ut_hb_info", "Триггер", () -> "<= 6 HP и <= 4 Еды"));
            case CHAT_HEADS -> list.add(SettingEntry.info("ut_chh_info", "В чате", () -> "Цветной значок ▪"));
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
            case "Золот" -> 0xFFF59E0B;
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
