package me.kryticworld.visuals;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

public class SmoothUiRenderer {
    private static final Map<Integer, Identifier> FILL_CORNERS = new HashMap<>();
    private static final Map<Integer, Identifier> RING_CORNERS = new HashMap<>();
    private static final Map<String, Identifier> VECTOR_ICONS = new HashMap<>();

    private static class LinearTexture extends NativeImageBackedTexture {
        LinearTexture(String name, NativeImage img) {
            super(() -> name, img);
            this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        }
    }

    private static int getScaleFactor() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) return 1;
        return Math.max(1, client.getWindow().getScaleFactor());
    }

    /**
     * Draws a smooth anti-aliased rounded rectangle at physical framebuffer pixel resolution (1:1 screen pixels).
     */
    public static void drawRoundedRect(DrawContext context, int x, int y, int w, int h, int r, int color) {
        if ((color >>> 24) == 0 || w <= 0 || h <= 0) return;

        int sf = getScaleFactor();
        int px = x * sf;
        int py = y * sf;
        int pw = w * sf;
        int ph = h * sf;
        int pr = Math.max(0, Math.min(r * sf, Math.min(pw / 2, ph / 2)));

        context.getMatrices().pushMatrix();
        context.getMatrices().scale(1.0f / sf, 1.0f / sf);

        if (pr == 0) {
            context.fill(px, py, px + pw, py + ph, color);
            context.getMatrices().popMatrix();
            return;
        }

        Identifier tex = getFillCornerTexture(pr);
        if (tex == null) {
            context.fill(px, py, px + pw, py + ph, color);
            context.getMatrices().popMatrix();
            return;
        }

        int texSize = pr * 2;
        drawCorner(context, tex, px, py, 0, 0, pr, texSize, color);
        drawCorner(context, tex, px + pw - pr, py, pr, 0, pr, texSize, color);
        drawCorner(context, tex, px, py + ph - pr, 0, pr, pr, texSize, color);
        drawCorner(context, tex, px + pw - pr, py + ph - pr, pr, pr, pr, texSize, color);

        if (pw > 2 * pr) {
            context.fill(px + pr, py, px + pw - pr, py + pr, color);
            context.fill(px + pr, py + ph - pr, px + pw - pr, py + ph, color);
        }
        if (ph > 2 * pr) {
            context.fill(px, py + pr, px + pw, py + ph - pr, color);
        }

        context.getMatrices().popMatrix();
    }

    /**
     * Draws a razor-thin 1 physical pixel rounded border at native screen resolution.
     */
    public static void drawRoundedOutline(DrawContext context, int x, int y, int w, int h, int r, int color) {
        if ((color >>> 24) == 0 || w <= 1 || h <= 1) return;

        int sf = getScaleFactor();
        int px = x * sf;
        int py = y * sf;
        int pw = w * sf;
        int ph = h * sf;
        int pr = Math.max(0, Math.min(r * sf, Math.min(pw / 2, ph / 2)));

        context.getMatrices().pushMatrix();
        context.getMatrices().scale(1.0f / sf, 1.0f / sf);

        if (pr == 0) {
            context.fill(px, py, px + pw, py + 1, color);
            context.fill(px, py + ph - 1, px + pw, py + ph, color);
            context.fill(px, py + 1, px + 1, py + ph - 1, color);
            context.fill(px + pw - 1, py + 1, px + pw, py + ph - 1, color);
            context.getMatrices().popMatrix();
            return;
        }

        Identifier tex = getRingCornerTexture(pr);
        if (tex == null) {
            context.getMatrices().popMatrix();
            return;
        }

        int texSize = pr * 2;
        drawCorner(context, tex, px, py, 0, 0, pr, texSize, color);
        drawCorner(context, tex, px + pw - pr, py, pr, 0, pr, texSize, color);
        drawCorner(context, tex, px, py + ph - pr, 0, pr, pr, texSize, color);
        drawCorner(context, tex, px + pw - pr, py + ph - pr, pr, pr, pr, texSize, color);

        if (pw > 2 * pr) {
            context.fill(px + pr, py, px + pw - pr, py + 1, color);
            context.fill(px + pr, py + ph - 1, px + pw - pr, py + ph, color);
        }
        if (ph > 2 * pr) {
            context.fill(px, py + pr, px + 1, py + ph - pr, color);
            context.fill(px + pw - 1, py + pr, px + pw, py + ph - pr, color);
        }

        context.getMatrices().popMatrix();
    }

    // ─── Pulse Visuals Glassmorphism & Gradients ────────────────────────

    public static int lerpArgb(int c0, int c1, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int a0 = (c0 >>> 24) & 0xFF, r0 = (c0 >> 16) & 0xFF, g0 = (c0 >> 8) & 0xFF, b0 = c0 & 0xFF;
        int a1 = (c1 >>> 24) & 0xFF, r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        return (Math.round(a0 + (a1 - a0) * t) << 24)
                | (Math.round(r0 + (r1 - r0) * t) << 16)
                | (Math.round(g0 + (g1 - g0) * t) << 8)
                | Math.round(b0 + (b1 - b0) * t);
    }

    public static void drawHorizontalGradient(DrawContext context, int x, int y, int w, int h, int colLeft, int colRight) {
        if (w <= 0 || h <= 0) return;
        int steps = Math.min(w, 20);
        for (int i = 0; i < steps; i++) {
            int sx = x + (i * w) / steps;
            int ex = x + ((i + 1) * w) / steps;
            if (ex <= sx) continue;
            float t = steps <= 1 ? 0f : i / (float) (steps - 1);
            context.fill(sx, y, ex, y + h, lerpArgb(colLeft, colRight, t));
        }
    }

    public static void drawPulseGlassCard(DrawContext context, int x, int y, int w, int h, int r, int baseAlpha, int accentRgb, int style) {
        accentRgb &= 0x00FFFFFF;
        if (style == 3) { // Прозрачн
            drawRoundedRect(context, x, y, w, h, r, (Math.min(0x36, baseAlpha) << 24) | 0x0A0D16);
            drawRoundedOutline(context, x, y, w, h, r, 0x24FFFFFF);
            return;
        }
        if (baseAlpha > 8) {
            drawRoundedRect(context, x - 1, y + 1, w + 2, h + 1, r + 1, Math.min(0x2E, baseAlpha / 3) << 24);
        }
        int bodyAlpha = style == 0 ? Math.max(0x40, Math.min(0xCC, baseAlpha + 12)) : baseAlpha;
        drawRoundedRect(context, x, y, w, h, r, (bodyAlpha << 24) | 0x090C14);

        // Frosted inner glass sheen (top specular reflection)
        if (bodyAlpha > 10 && w > 6 && h > 6) {
            int pad = Math.max(2, r / 2);
            context.fillGradient(x + pad, y + 1, x + w - pad, y + Math.max(4, h / 2), 0x16FFFFFF, 0x00FFFFFF);
        }

        if (style == 1) { // Неон
            drawRoundedOutline(context, x - 1, y - 1, w + 2, h + 2, r + 1, (0x24 << 24) | accentRgb);
            drawRoundedOutline(context, x, y, w, h, r, (0xB0 << 24) | accentRgb);
        } else if (style == 2) { // Стекло (классическое)
            drawRoundedOutline(context, x, y, w, h, r, 0x2CFFFFFF);
        } else { // 0: Pulse Visuals (1px матовая рамка + мягкий акцентный кант)
            drawRoundedOutline(context, x, y, w, h, r, 0x2CFFFFFF);
            drawRoundedOutline(context, x, y, w, h, r, (0x44 << 24) | accentRgb);
        }
    }

    // ─── Crisp Vector Icons (rendered with Java2D AA) ───────────────────

    public static void drawSearchIcon(DrawContext context, int x, int y, int guiSize, int color) {
        drawVectorIcon(context, "search", x, y, guiSize, color, (g, s) -> {
            g.setStroke(new BasicStroke(s * 0.11f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            float r = s * 0.48f;
            g.draw(new Ellipse2D.Float(s * 0.14f, s * 0.14f, r, r));
            g.draw(new Line2D.Float(s * 0.56f, s * 0.56f, s * 0.86f, s * 0.86f));
        });
    }

    public static void drawGearIcon(DrawContext context, int x, int y, int guiSize, int color) {
        drawVectorIcon(context, "gear", x, y, guiSize, color, (g, s) -> {
            float cx = s * 0.5f, cy = s * 0.5f;
            g.setStroke(new BasicStroke(s * 0.105f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            float innerR = s * 0.22f;
            g.draw(new Ellipse2D.Float(cx - innerR, cy - innerR, innerR * 2, innerR * 2));
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4.0;
                float x1 = cx + (float) Math.cos(a) * (s * 0.28f);
                float y1 = cy + (float) Math.sin(a) * (s * 0.28f);
                float x2 = cx + (float) Math.cos(a) * (s * 0.42f);
                float y2 = cy + (float) Math.sin(a) * (s * 0.42f);
                g.draw(new Line2D.Float(x1, y1, x2, y2));
            }
        });
    }

    public static void drawCloseIcon(DrawContext context, int x, int y, int guiSize, int color) {
        drawVectorIcon(context, "close", x, y, guiSize, color, (g, s) -> {
            g.setStroke(new BasicStroke(s * 0.13f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Float(s * 0.24f, s * 0.24f, s * 0.76f, s * 0.76f));
            g.draw(new Line2D.Float(s * 0.76f, s * 0.24f, s * 0.24f, s * 0.76f));
        });
    }

    public static void drawDotsIcon(DrawContext context, int x, int y, int guiW, int guiH, int color) {
        drawVectorIcon(context, "dots", x, y, guiW, guiH, color, (g, s) -> {
            float r = s * 0.085f;
            float cy = (guiH / (float) guiW) * s * 0.5f;
            float[] xs = { s * 0.22f, s * 0.50f, s * 0.78f };
            for (float cx : xs) {
                g.fill(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
            }
        });
    }

    @FunctionalInterface
    private interface IconPainter {
        void paint(Graphics2D g, int texSize);
    }

    private static void drawVectorIcon(DrawContext context, String name, int x, int y, int guiSize, int color, IconPainter painter) {
        drawVectorIcon(context, name, x, y, guiSize, guiSize, color, painter);
    }

    private static void drawVectorIcon(DrawContext context, String name, int x, int y, int guiW, int guiH, int color, IconPainter painter) {
        int sf = getScaleFactor();
        int texW = Math.max(16, guiW * sf * 2);
        int texH = Math.max(16, guiH * sf * 2);
        String key = name + "_" + texW + "x" + texH;
        Identifier tex = VECTOR_ICONS.get(key);
        if (tex == null) {
            tex = buildVectorTexture(key, texW, texH, painter);
            if (tex == null) return;
        }
        context.drawTexture(
                RenderPipelines.GUI_TEXTURED, tex,
                x, y, 0, 0,
                guiW, guiH,
                texW, texH,
                texW, texH,
                color
        );
    }

    private static Identifier buildVectorTexture(String key, int w, int h, IconPainter painter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getTextureManager() == null) return null;

        BufferedImage buf = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = buf.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(Color.WHITE);
        painter.paint(g, w);
        g.dispose();

        NativeImage img = new NativeImage(w, h, false);
        for (int py = 0; py < h; py++) {
            for (int px = 0; px < w; px++) {
                int a = (buf.getRGB(px, py) >>> 24) & 0xFF;
                img.setColorArgb(px, py, (a << 24) | 0x00FFFFFF);
            }
        }

        Identifier id = Identifier.of("kryticvisuals", "vec_" + key);
        client.getTextureManager().registerTexture(id, new LinearTexture("vec_" + key, img));
        VECTOR_ICONS.put(key, id);
        return id;
    }

    private static void drawCorner(DrawContext context, Identifier tex, int x, int y,
                                   float u, float v, int radius, int texSize, int color) {
        context.drawTexture(
                RenderPipelines.GUI_TEXTURED, tex,
                x, y, u, v,
                radius, radius,
                radius, radius,
                texSize, texSize,
                color
        );
    }

    private static Identifier getFillCornerTexture(int radiusPx) {
        Identifier cached = FILL_CORNERS.get(radiusPx);
        if (cached != null) return cached;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getTextureManager() == null) return null;

        int size = radiusPx * 2;
        double center = radiusPx;

        NativeImage img = new NativeImage(size, size, false);
        for (int py = 0; py < size; py++) {
            for (int px = 0; px < size; px++) {
                double dx = (px + 0.5) - center;
                double dy = (py + 0.5) - center;
                double dist = Math.hypot(dx, dy) - radiusPx;
                double cov = Math.max(0.0, Math.min(1.0, 0.5 - dist));
                int a = (int) Math.round(cov * 255.0);
                img.setColorArgb(px, py, (a << 24) | 0x00FFFFFF);
            }
        }

        Identifier id = Identifier.of("kryticvisuals", "px_fill_r" + radiusPx);
        client.getTextureManager().registerTexture(id, new LinearTexture("px_fill_r" + radiusPx, img));
        FILL_CORNERS.put(radiusPx, id);
        return id;
    }

    private static Identifier getRingCornerTexture(int radiusPx) {
        Identifier cached = RING_CORNERS.get(radiusPx);
        if (cached != null) return cached;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getTextureManager() == null) return null;

        int size = radiusPx * 2;
        double center = radiusPx;
        double outerRad = radiusPx;
        double innerRad = Math.max(0.0, outerRad - 1.1);

        NativeImage img = new NativeImage(size, size, false);
        for (int py = 0; py < size; py++) {
            for (int px = 0; px < size; px++) {
                double dx = (px + 0.5) - center;
                double dy = (py + 0.5) - center;
                double r = Math.hypot(dx, dy);
                double outerCov = Math.max(0.0, Math.min(1.0, 0.5 - (r - outerRad)));
                double innerCov = Math.max(0.0, Math.min(1.0, 0.5 + (r - innerRad)));
                int a = (int) Math.round(outerCov * innerCov * 255.0);
                img.setColorArgb(px, py, (a << 24) | 0x00FFFFFF);
            }
        }

        Identifier id = Identifier.of("kryticvisuals", "px_ring_r" + radiusPx);
        client.getTextureManager().registerTexture(id, new LinearTexture("px_ring_r" + radiusPx, img));
        RING_CORNERS.put(radiusPx, id);
        return id;
    }
}
