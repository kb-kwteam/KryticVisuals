package me.kryticworld.visuals;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class SmoothFontRenderer {
    public static final int SIZE_SMALL = 0;   // ~7.5 GUI pt
    public static final int SIZE_REGULAR = 1; // ~8.5 GUI pt
    public static final int SIZE_HEADER = 2;  // ~9.5 GUI pt

    private static final int ATLAS_SIZE = 1024;
    private static final int PAD_X = 2;

    private record GlyphKey(int bucket, char ch) {}
    private record Glyph(int u, int v, int w, int h, int advance, int lineHeight) {}

    private static class AtlasTexture extends NativeImageBackedTexture {
        AtlasTexture(NativeImage img) {
            super(() -> "kryticvisuals_smooth_font", img);
            this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        }
    }

    private static final Map<GlyphKey, Glyph> GLYPHS = new HashMap<>();
    private static NativeImage atlasImage;
    private static AtlasTexture atlasTexture;
    private static final Identifier ATLAS_ID = Identifier.of("kryticvisuals", "smooth_font_atlas");

    private static int cachedScaleFactor = -1;
    private static String chosenFamily = null;
    private static final Font[] FONTS = new Font[3];
    private static final int[] LINE_HEIGHTS = new int[3];
    private static int curX = 2;
    private static int curY = 2;
    private static int rowMaxH = 0;
    private static boolean awtBroken = false;

    public static boolean isAvailable() {
        return !awtBroken;
    }

    private static int getScaleFactor() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) return 1;
        return Math.max(1, client.getWindow().getScaleFactor());
    }

    private static void ensureInit() {
        if (awtBroken) return;
        int sf = getScaleFactor();
        if (atlasImage != null && cachedScaleFactor == sf) return;

        try {
            if (chosenFamily == null) {
                chosenFamily = pickFontFamily();
            }
            cachedScaleFactor = sf;
            GLYPHS.clear();
            curX = 2;
            curY = 2;
            rowMaxH = 0;

            float[] guiSizes = { 7.2f, 8.4f, 9.4f };
            int[] styles = { Font.PLAIN, Font.PLAIN, Font.BOLD };

            BufferedImage probe = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);
            Graphics2D pg = probe.createGraphics();
            for (int i = 0; i < 3; i++) {
                int pxSize = Math.max(10, Math.round(guiSizes[i] * sf));
                FONTS[i] = new Font(chosenFamily, styles[i], pxSize);
                pg.setFont(FONTS[i]);
                FontMetrics fm = pg.getFontMetrics();
                LINE_HEIGHTS[i] = fm.getAscent() + fm.getDescent() + 2;
            }
            pg.dispose();

            atlasImage = new NativeImage(ATLAS_SIZE, ATLAS_SIZE, false);
            for (int y = 0; y < ATLAS_SIZE; y++) {
                for (int x = 0; x < ATLAS_SIZE; x++) {
                    atlasImage.setColorArgb(x, y, 0);
                }
            }
            atlasTexture = new AtlasTexture(atlasImage);
            MinecraftClient.getInstance().getTextureManager().registerTexture(ATLAS_ID, atlasTexture);
        } catch (Throwable t) {
            awtBroken = true;
        }
    }

    private static String pickFontFamily() {
        String[] preferred = { "Segoe UI", "Inter", "Roboto", "Arial", Font.SANS_SERIF };
        Set<String> available = Set.of(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        for (String name : preferred) {
            if (available.contains(name)) return name;
        }
        return Font.SANS_SERIF;
    }

    private static void ensureStringBaked(String text, int bucket) {
        if (awtBroken || text == null || text.isEmpty()) return;
        ensureInit();
        if (awtBroken) return;

        boolean uploadedNeeded = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            GlyphKey key = new GlyphKey(bucket, ch);
            if (!GLYPHS.containsKey(key)) {
                bakeGlyph(bucket, ch);
                uploadedNeeded = true;
            }
        }
        if (uploadedNeeded && atlasTexture != null) {
            atlasTexture.upload();
        }
    }

    private static void bakeGlyph(int bucket, char ch) {
        Font font = FONTS[bucket];
        BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D pg = probe.createGraphics();
        pg.setFont(font);
        FontMetrics fm = pg.getFontMetrics();
        int adv = Math.max(1, fm.charWidth(ch));
        int ascent = fm.getAscent();
        int h = LINE_HEIGHTS[bucket];
        int w = adv + PAD_X * 2 + 2;
        pg.dispose();

        if (curX + w + 2 >= ATLAS_SIZE) {
            curX = 2;
            curY += rowMaxH + 2;
            rowMaxH = 0;
        }
        if (curY + h + 2 >= ATLAS_SIZE) {
            // Reset atlas if completely full
            curX = 2;
            curY = 2;
            rowMaxH = 0;
            GLYPHS.clear();
        }

        BufferedImage cell = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = cell.createGraphics();
        g.setFont(font);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        g.setColor(Color.WHITE);
        g.drawString(String.valueOf(ch), PAD_X, ascent + 1);
        g.dispose();

        for (int py = 0; py < h; py++) {
            for (int px = 0; px < w; px++) {
                int argb = cell.getRGB(px, py);
                int a = (argb >>> 24) & 0xFF;
                atlasImage.setColorArgb(curX + px, curY + py, (a << 24) | 0x00FFFFFF);
            }
        }

        GLYPHS.put(new GlyphKey(bucket, ch), new Glyph(curX, curY, w, h, adv, h));
        curX += w + 2;
        if (h > rowMaxH) rowMaxH = h;
    }

    public static void drawString(DrawContext context, String text, float guiX, float guiY, int color, int sizeBucket) {
        if (text == null || text.isEmpty()) return;
        ensureStringBaked(text, sizeBucket);
        if (awtBroken) {
            MinecraftClient mc = MinecraftClient.getInstance();
            context.drawText(mc.textRenderer, text, Math.round(guiX), Math.round(guiY), color, false);
            return;
        }

        int sf = getScaleFactor();
        int penX = Math.round(guiX * sf);
        int drawY = Math.round(guiY * sf);

        context.getMatrices().pushMatrix();
        context.getMatrices().scale(1.0f / sf, 1.0f / sf);

        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            Glyph g = GLYPHS.get(new GlyphKey(sizeBucket, ch));
            if (g == null) continue;
            if (ch != ' ') {
                context.drawTexture(
                        RenderPipelines.GUI_TEXTURED, ATLAS_ID,
                        penX - PAD_X, drawY,
                        g.u, g.v,
                        g.w, g.h,
                        g.w, g.h,
                        ATLAS_SIZE, ATLAS_SIZE,
                        color
                );
            }
            penX += g.advance;
        }

        context.getMatrices().popMatrix();
    }

    public static float getWidth(String text, int sizeBucket) {
        if (text == null || text.isEmpty()) return 0f;
        ensureStringBaked(text, sizeBucket);
        if (awtBroken) {
            return MinecraftClient.getInstance().textRenderer.getWidth(text);
        }
        int sf = getScaleFactor();
        int totalAdv = 0;
        for (int i = 0; i < text.length(); i++) {
            Glyph g = GLYPHS.get(new GlyphKey(sizeBucket, text.charAt(i)));
            if (g != null) totalAdv += g.advance;
        }
        return totalAdv / (float) sf;
    }

    public static float getLineHeight(int sizeBucket) {
        ensureInit();
        if (awtBroken) return 9.0f;
        return LINE_HEIGHTS[sizeBucket] / (float) getScaleFactor();
    }

    public static void drawCenteredY(DrawContext context, String text, float x, float boxY, float boxH, int color, int sizeBucket) {
        float lh = getLineHeight(sizeBucket);
        float y = boxY + (boxH - lh) * 0.5f;
        drawString(context, text, x, y, color, sizeBucket);
    }

    public static String trimToWidth(String text, float maxGuiWidth, int sizeBucket) {
        if (text == null || text.isEmpty()) return "";
        if (getWidth(text, sizeBucket) <= maxGuiWidth) return text;
        float ellW = getWidth("...", sizeBucket);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            String next = sb.toString() + text.charAt(i);
            if (getWidth(next, sizeBucket) + ellW > maxGuiWidth) {
                return sb + "...";
            }
            sb.append(text.charAt(i));
        }
        return sb.toString();
    }
}
