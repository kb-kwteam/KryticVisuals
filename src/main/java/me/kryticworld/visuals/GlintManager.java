package me.kryticworld.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.LayeringTransform;
import net.minecraft.client.render.OutputTarget;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.TextureTransform;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.util.Optional;

public class GlintManager {
    private record GlintSet(RenderLayer glint, RenderLayer glintTranslucent, RenderLayer entityGlint, RenderLayer armorEntityGlint) {}

    private static final GlintSet[] CACHE = new GlintSet[7];

    public static RenderLayer getGlint() {
        GlintSet s = getOrBuild();
        return s != null ? s.glint : null;
    }

    public static RenderLayer getGlintTranslucent() {
        GlintSet s = getOrBuild();
        return s != null ? s.glintTranslucent : null;
    }

    public static RenderLayer getEntityGlint() {
        GlintSet s = getOrBuild();
        return s != null ? s.entityGlint : null;
    }

    public static RenderLayer getArmorEntityGlint() {
        GlintSet s = getOrBuild();
        return s != null ? s.armorEntityGlint : null;
    }

    private static GlintSet getOrBuild() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getTextureManager() == null) return null;

        int idx = Math.max(0, Math.min(CACHE.length - 1, VisualConfig.customGlintColorIndex));
        if (CACHE[idx] != null) return CACHE[idx];

        int rgb = VisualConfig.getCustomGlintRgb();
        Identifier itemTex = buildTintedTexture(client, "glint_item_" + idx, ItemRenderer.ITEM_ENCHANTMENT_GLINT, rgb);
        Identifier entityTex = buildTintedTexture(client, "glint_entity_" + idx, ItemRenderer.ENTITY_ENCHANTMENT_GLINT, rgb);

        RenderLayer armorEntity = RenderLayer.of(
                "krytic_armor_glint_" + idx,
                RenderSetup.builder(RenderPipelines.GLINT)
                        .texture("Sampler0", entityTex)
                        .textureTransform(TextureTransform.ARMOR_ENTITY_GLINT_TEXTURING)
                        .layeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                        .build()
        );
        RenderLayer translucent = RenderLayer.of(
                "krytic_glint_translucent_" + idx,
                RenderSetup.builder(RenderPipelines.GLINT)
                        .texture("Sampler0", itemTex)
                        .textureTransform(TextureTransform.GLINT_TEXTURING)
                        .outputTarget(OutputTarget.ITEM_ENTITY_TARGET)
                        .build()
        );
        RenderLayer glint = RenderLayer.of(
                "krytic_glint_" + idx,
                RenderSetup.builder(RenderPipelines.GLINT)
                        .texture("Sampler0", itemTex)
                        .textureTransform(TextureTransform.GLINT_TEXTURING)
                        .build()
        );
        RenderLayer entity = RenderLayer.of(
                "krytic_entity_glint_" + idx,
                RenderSetup.builder(RenderPipelines.GLINT)
                        .texture("Sampler0", itemTex)
                        .textureTransform(TextureTransform.ENTITY_GLINT_TEXTURING)
                        .build()
        );

        CACHE[idx] = new GlintSet(glint, translucent, entity, armorEntity);
        return CACHE[idx];
    }

    private static Identifier buildTintedTexture(MinecraftClient client, String name, Identifier vanillaSource, int rgb) {
        Identifier id = Identifier.of("kryticvisuals", name);
        float tr = ((rgb >> 16) & 0xFF) / 255.0f;
        float tg = ((rgb >> 8) & 0xFF) / 255.0f;
        float tb = (rgb & 0xFF) / 255.0f;

        NativeImage img = null;
        try {
            Optional<Resource> res = client.getResourceManager().getResource(vanillaSource);
            if (res.isPresent()) {
                try (InputStream in = res.get().getInputStream()) {
                    img = NativeImage.read(in);
                }
            }
        } catch (Exception ignored) {
        }

        if (img == null) {
            img = new NativeImage(64, 64, false);
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 64; x++) {
                    double wave = (Math.sin((x + y) * 0.25) + 1.0) * 0.35 + (Math.cos((x - y) * 0.15) + 1.0) * 0.15;
                    int r = (int) (Math.min(1.0, wave) * tr * 255);
                    int g = (int) (Math.min(1.0, wave) * tg * 255);
                    int b = (int) (Math.min(1.0, wave) * tb * 255);
                    img.setColorArgb(x, y, (0xFF << 24) | (r << 16) | (g << 8) | b);
                }
            }
        } else {
            int w = img.getWidth();
            int h = img.getHeight();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int argb = img.getColorArgb(x, y);
                    int a = (argb >>> 24) & 0xFF;
                    int sr = (argb >> 16) & 0xFF;
                    int sg = (argb >> 8) & 0xFF;
                    int sb = argb & 0xFF;
                    // Luminance-preserving tint
                    int lum = Math.min(255, Math.max(sr, Math.max(sg, sb)));
                    int r = Math.min(255, Math.round(lum * tr));
                    int g = Math.min(255, Math.round(lum * tg));
                    int b = Math.min(255, Math.round(lum * tb));
                    img.setColorArgb(x, y, (a << 24) | (r << 16) | (g << 8) | b);
                }
            }
        }

        NativeImageBackedTexture tex = new NativeImageBackedTexture(() -> "kryticvisuals_" + name, img);
        client.getTextureManager().registerTexture(id, tex);
        return id;
    }
}
