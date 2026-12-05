package me.kryticworld.visuals;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class KryticTitleScreen extends Screen {
    private record MenuButton(String label, String subtitle, boolean primary, Runnable action) {}

    private final List<MenuButton> buttons = new ArrayList<>();
    private final float[] hoverAnims = new float[5];
    private long lastNanos = System.nanoTime();

    public KryticTitleScreen() {
        super(Text.literal("KryticVisuals Menu"));
    }

    @Override
    protected void init() {
        super.init();
        buttons.clear();
        buttons.add(new MenuButton("Одиночная игра", "Создать или загрузить мир", true, () -> {
            if (this.client != null) this.client.setScreen(new SelectWorldScreen(this));
        }));
        buttons.add(new MenuButton("Сетевая игра", "Подключиться к серверу", false, () -> {
            if (this.client != null) this.client.setScreen(new MultiplayerScreen(this));
        }));
        buttons.add(new MenuButton("KryticVisuals", "Визуалы, HUD и настройки", false, () -> {
            if (this.client != null) this.client.setScreen(new KryticMenuScreen(this));
        }));
        buttons.add(new MenuButton("Настройки игры", "Графика, звук и управление", false, () -> {
            if (this.client != null) this.client.setScreen(new OptionsScreen(this, this.client.options));
        }));
        buttons.add(new MenuButton("Выйти из игры", "Закрыть Minecraft", false, () -> {
            if (this.client != null) this.client.scheduleStop();
        }));
    }

    public static void drawGta6Background(DrawContext context, int w, int h) {
        // Smooth animated GTA 6 palette color-shifting gradient
        double time = System.currentTimeMillis() * 0.0006;
        float t1 = (float) ((Math.sin(time) + 1.0) * 0.5);
        float t2 = (float) ((Math.cos(time * 0.8) + 1.0) * 0.5);

        int topCol = lerpColor(0xFF0B0816, 0xFF1D0D30, t1);
        int midCol = lerpColor(0xFF1A0D2E, 0xFF3E1348, t2);
        int botCol = lerpColor(0xFF281036, 0xFF541842, t1);

        int bands = 32;
        int bandH = Math.max(1, (h / bands) + 1);
        for (int i = 0; i < bands; i++) {
            float p = i / (float) (bands - 1);
            int col = p < 0.5f
                    ? lerpColor(topCol, midCol, p * 2.0f)
                    : lerpColor(midCol, botCol, (p - 0.5f) * 2.0f);
            context.fill(0, i * bandH, w, (i + 1) * bandH, col);
        }

        // New Year GUI Snow & Garland Lights
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.NEW_YEAR_GUI)) {
            drawGuiSnowAndGarland(context, w, h);
        }
    }

    public static void drawGuiSnowAndGarland(DrawContext context, int w, int h) {
        long ms = System.currentTimeMillis();
        for (int i = 0; i < 28; i++) {
            float sx = (i * 97 + (float) Math.sin(ms * 0.001 + i) * 22f) % w;
            if (sx < 0) sx += w;
            float sy = ((i * 53) + (ms * (0.025f + (i % 4) * 0.008f))) % h;
            int sz = (i % 3 == 0) ? 3 : 2;
            SmoothUiRenderer.drawRoundedRect(context, Math.round(sx), Math.round(sy), sz, sz, 1, 0x99F8FAFC);
        }
        int[] bulbCols = { 0xFFEF4444, 0xFFFBBF24, 0xFF22C55E, 0xFF38BDF8, 0xFFA855F7 };
        int count = Math.max(8, w / 46);
        for (int i = 0; i < count; i++) {
            int bx = 18 + i * 46;
            if (bx > w - 18) break;
            int by = 4 + (int) Math.round(Math.sin(i * 0.8) * 3.0);
            boolean bright = ((ms / 420) + i) % 3 == 0;
            int col = bulbCols[i % bulbCols.length];
            int c = bright ? col : ((col & 0x00FFFFFF) | 0x77000000);
            SmoothUiRenderer.drawRoundedRect(context, bx, by, 5, 6, 2, c);
        }
    }

    private static int lerpColor(int c1, int c2, float t) {
        int a1 = (c1 >>> 24) & 0xFF, r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int a2 = (c2 >>> 24) & 0xFF, r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        int a = Math.round(a1 + (a2 - a1) * t);
        int r = Math.round(r1 + (r2 - r1) * t);
        int g = Math.round(g1 + (g2 - g1) * t);
        int b = Math.round(b1 + (b2 - b1) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - lastNanos) / 1_000_000_000.0f);
        lastNanos = now;

        drawGta6Background(context, this.width, this.height);

        // Glassmorphic Side Card (left side)
        int cardW = Math.min(270, this.width - 40);
        int btnH = 34;
        int gap = 8;
        int headerH = 62;
        int cardH = headerH + buttons.size() * (btnH + gap) + 18;
        int cx = 28;
        int cy = Math.max(16, (this.height - cardH) / 2);

        SmoothUiRenderer.drawRoundedRect(context, cx, cy, cardW, cardH, 16, 0xCC0E0B1A);
        SmoothUiRenderer.drawRoundedOutline(context, cx, cy, cardW, cardH, 16, 0x55FF3CAC);

        // GTA 6 Palette Header
        String brand = "KRYTIC VISUALS";
        String tag = "Minecraft 1.21.11 • Fabric";
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(cx + 20, cy + 16);
        context.getMatrices().scale(1.45f, 1.45f);
        SmoothFontRenderer.drawString(context, brand, 0, 0, 0xFFFF4DA6, SmoothFontRenderer.SIZE_HEADER);
        context.getMatrices().popMatrix();

        SmoothFontRenderer.drawString(context, tag, cx + 20, cy + 38, 0xFFFDBA74, SmoothFontRenderer.SIZE_SMALL);
        context.fill(cx + 20, cy + 52, cx + cardW - 20, cy + 53, 0x44FF3CAC);

        // Buttons
        int by = cy + headerH;
        for (int i = 0; i < buttons.size(); i++) {
            MenuButton btn = buttons.get(i);
            int bx = cx + 16;
            int bw = cardW - 32;
            boolean hov = mouseX >= bx && mouseX <= bx + bw && mouseY >= by && mouseY <= by + btnH;

            hoverAnims[i] += ((hov ? 1f : 0f) - hoverAnims[i]) * Math.min(1f, dt * 16f);
            float h = hoverAnims[i];

            int bg = btn.primary
                    ? lerpColor(0xD89D174D, 0xF0EC4899, h)
                    : lerpColor(0xB8181428, 0xE6281E42, h);
            int border = btn.primary
                    ? lerpColor(0xAAFB923C, 0xFFFFFFFF, h)
                    : lerpColor(0x33FF3CAC, 0xCCFF7A18, h);

            SmoothUiRenderer.drawRoundedRect(context, bx, by, bw, btnH, 10, bg);
            SmoothUiRenderer.drawRoundedOutline(context, bx, by, bw, btnH, 10, border);

            int textX = bx + 14 + Math.round(h * 4);
            SmoothFontRenderer.drawString(context, btn.label, textX, by + 6, 0xFFF8FAFC, SmoothFontRenderer.SIZE_HEADER);
            SmoothFontRenderer.drawString(context, btn.subtitle, textX, by + 20,
                    btn.primary ? 0xFFFDE68A : 0xFFA1A1AA, SmoothFontRenderer.SIZE_SMALL);

            by += btnH + gap;
        }

        // Bottom hint
        String hint = "Right Shift — меню мода";
        float hw = SmoothFontRenderer.getWidth(hint, SmoothFontRenderer.SIZE_SMALL);
        SmoothFontRenderer.drawString(context, hint, (this.width - hw) * 0.5f, this.height - 16, 0xBBF8FAFC, SmoothFontRenderer.SIZE_SMALL);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        double mx = click.x(), my = click.y();

        int cardW = Math.min(270, this.width - 40);
        int btnH = 34;
        int gap = 8;
        int headerH = 62;
        int cardH = headerH + buttons.size() * (btnH + gap) + 18;
        int cx = 28;
        int cy = Math.max(16, (this.height - cardH) / 2);

        int by = cy + headerH;
        for (MenuButton btn : buttons) {
            int bx = cx + 16;
            int bw = cardW - 32;
            if (mx >= bx && mx <= bx + bw && my >= by && my <= by + btnH) {
                VisualState.playUiClick();
                btn.action.run();
                return true;
            }
            by += btnH + gap;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.getKeycode() == GLFW.GLFW_KEY_RIGHT_SHIFT && this.client != null) {
            this.client.setScreen(new KryticMenuScreen(this));
            return true;
        }
        return super.keyPressed(input);
    }
}
