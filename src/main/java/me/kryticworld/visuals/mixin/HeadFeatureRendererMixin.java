package me.kryticworld.visuals.mixin;

import me.kryticworld.visuals.VisualConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.feature.HeadFeatureRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.ModelWithHead;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeadFeatureRenderer.class)
public abstract class HeadFeatureRendererMixin<S extends LivingEntityRenderState, M extends EntityModel<S> & ModelWithHead>
        extends FeatureRenderer<S, M> {

    @Unique private static Identifier krytic$whiteTex = null;

    public HeadFeatureRendererMixin(FeatureRendererContext<S, M> context) {
        super(context);
    }

    @Unique
    private static Identifier getWhiteTex() {
        if (krytic$whiteTex != null) return krytic$whiteTex;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getTextureManager() == null) return null;
        NativeImage img = new NativeImage(1, 1, false);
        img.setColorArgb(0, 0, 0xFFFFFFFF);
        Identifier id = Identifier.of("kryticvisuals", "white_pixel");
        client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "kryticvisuals_white", img));
        krytic$whiteTex = id;
        return id;
    }

    @Inject(
            method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/LivingEntityRenderState;FF)V",
            at = @At("HEAD")
    )
    private void krytic$chinaHat(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                 S state, float limbAngle, float limbDistance, CallbackInfo ci) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.CHINA_HAT)
                && !VisualConfig.isEnabled(VisualConfig.ModuleId.WINGS)
                && !VisualConfig.isEnabled(VisualConfig.ModuleId.SANTA_HAT)) return;
        if (!(state instanceof PlayerEntityRenderState prs)) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || prs.playerName == null) return;
        if (!prs.playerName.getString().equals(client.player.getName().getString())) return;

        Identifier white = getWhiteTex();
        if (white == null) return;

        if (VisualConfig.isEnabled(VisualConfig.ModuleId.WINGS)
                && this.getContextModel() instanceof net.minecraft.client.render.entity.model.BipedEntityModel<?> biped) {
            int wrgb = VisualConfig.getWingsRgb();
            int wr = (wrgb >> 16) & 0xFF, wg = (wrgb >> 8) & 0xFF, wb = wrgb & 0xFF;
            float flap = (float) Math.sin(System.currentTimeMillis() * 0.0045) * 0.14f;

            matrices.push();
            this.getContextModel().getRootPart().applyTransform(matrices);
            biped.body.applyTransform(matrices);
            matrices.translate(0.0f, 0.18f, 0.16f);

            queue.submitCustom(matrices, RenderLayers.entityTranslucentEmissive(white), (entry, vc) -> {
                for (int side = -1; side <= 1; side += 2) {
                    float x0 = side * 0.06f;
                    float x1 = side * 0.92f;
                    float z1 = 0.24f + flap;
                    vc.vertex(entry, x0, -0.15f, 0.0f).color(wr, wg, wb, 170).texture(0.5f, 0.5f)
                            .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 0f, 1f);
                    vc.vertex(entry, x1, -0.45f, z1).color(wr, wg, wb, 95).texture(0.5f, 0.5f)
                            .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 0f, 1f);
                    vc.vertex(entry, x1 * 0.85f, 0.42f, z1).color(wr, wg, wb, 55).texture(0.5f, 0.5f)
                            .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 0f, 1f);
                    vc.vertex(entry, x0, 0.35f, 0.0f).color(wr, wg, wb, 150).texture(0.5f, 0.5f)
                            .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 0f, 1f);
                }
            });
            matrices.pop();
        }

        if (VisualConfig.isEnabled(VisualConfig.ModuleId.SANTA_HAT)) {
            matrices.push();
            this.getContextModel().getRootPart().applyTransform(matrices);
            this.getContextModel().getHead().applyTransform(matrices);
            matrices.translate(0.0f, -0.50f, 0.0f);

            queue.submitCustom(matrices, RenderLayers.entityTranslucentEmissive(white), (entry, vc) -> {
                int segs = 24;
                float brimR = 0.34f;
                float brimH = -0.09f;
                float tipY = -0.44f;
                float tipZ = 0.08f; // slight festive tilt back

                for (int i = 0; i < segs; i++) {
                    double a1 = (i * 2.0 * Math.PI) / segs;
                    double a2 = ((i + 1) * 2.0 * Math.PI) / segs;
                    float x1 = (float) Math.cos(a1) * brimR, z1 = (float) Math.sin(a1) * brimR;
                    float x2 = (float) Math.cos(a2) * brimR, z2 = (float) Math.sin(a2) * brimR;

                    // White fluffy brim band
                    vc.vertex(entry, x1, brimH, z1).color(248, 250, 252, 235).texture(0.5f, 0.5f)
                            .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 0f, 1f);
                    vc.vertex(entry, x2, brimH, z2).color(248, 250, 252, 235).texture(0.5f, 0.5f)
                            .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 0f, 1f);
                    vc.vertex(entry, x2, 0.0f, z2).color(226, 232, 240, 235).texture(0.5f, 0.5f)
                            .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 0f, 1f);
                    vc.vertex(entry, x1, 0.0f, z1).color(226, 232, 240, 235).texture(0.5f, 0.5f)
                            .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 0f, 1f);

                    // Colored Santa cone (classic red / sky blue / purple / accent)
                    int sRgb = switch (VisualConfig.santaHatColorPreset) {
                        case 1 -> 0x38BDF8;
                        case 2 -> 0xA855F7;
                        case 3 -> VisualConfig.getAccentColor();
                        default -> 0xDC2626;
                    };
                    int sr = (sRgb >> 16) & 0xFF, sg = (sRgb >> 8) & 0xFF, sb = sRgb & 0xFF;
                    float cx1 = x1 * 0.85f, cz1 = z1 * 0.85f;
                    float cx2 = x2 * 0.85f, cz2 = z2 * 0.85f;
                    vc.vertex(entry, 0f, tipY, tipZ).color(sr, sg, sb, 240).texture(0.5f, 0.5f)
                            .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, -1f, 0f);
                    vc.vertex(entry, 0f, tipY, tipZ).color(sr, sg, sb, 240).texture(0.5f, 0.5f)
                            .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, -1f, 0f);
                    vc.vertex(entry, cx2, brimH, cz2).color((sr * 4) / 5, (sg * 4) / 5, (sb * 4) / 5, 240).texture(0.5f, 0.5f)
                            .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, -1f, 0f);
                    vc.vertex(entry, cx1, brimH, cz1).color((sr * 4) / 5, (sg * 4) / 5, (sb * 4) / 5, 240).texture(0.5f, 0.5f)
                            .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, -1f, 0f);
                }

                // White pom-pom at tip
                float pr = 0.075f;
                vc.vertex(entry, -pr, tipY - pr, tipZ).color(255, 255, 255, 250).texture(0.5f, 0.5f)
                        .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 0f, 1f);
                vc.vertex(entry, pr, tipY - pr, tipZ).color(255, 255, 255, 250).texture(0.5f, 0.5f)
                        .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 0f, 1f);
                vc.vertex(entry, pr, tipY + pr, tipZ).color(255, 255, 255, 250).texture(0.5f, 0.5f)
                        .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 0f, 1f);
                vc.vertex(entry, -pr, tipY + pr, tipZ).color(255, 255, 255, 250).texture(0.5f, 0.5f)
                        .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 0f, 1f);
            });
            matrices.pop();
        }

        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.CHINA_HAT)) return;

        int rgb = VisualConfig.getChinaHatRgb();
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;

        matrices.push();
        this.getContextModel().getRootPart().applyTransform(matrices);
        this.getContextModel().getHead().applyTransform(matrices);
        matrices.translate(0.0f, -0.52f, 0.0f);

        queue.submitCustom(matrices, RenderLayers.entityTranslucentEmissive(white), (entry, vc) -> {
            int segs = 28;
            float radius = 0.62f;
            float height = -0.32f; // negative Y is up in entity model space
            for (int i = 0; i < segs; i++) {
                double a1 = (i * 2.0 * Math.PI) / segs;
                double a2 = ((i + 1) * 2.0 * Math.PI) / segs;
                float x1 = (float) Math.cos(a1) * radius;
                float z1 = (float) Math.sin(a1) * radius;
                float x2 = (float) Math.cos(a2) * radius;
                float z2 = (float) Math.sin(a2) * radius;

                // Quad cone slice (top apex repeated as degenerate quad)
                vc.vertex(entry, 0f, height, 0f).color(r, g, b, 195).texture(0.5f, 0.5f)
                        .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, -1f, 0f);
                vc.vertex(entry, 0f, height, 0f).color(r, g, b, 195).texture(0.5f, 0.5f)
                        .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, -1f, 0f);
                vc.vertex(entry, x2, 0f, z2).color(r, g, b, 125).texture(0.5f, 0.5f)
                        .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, -1f, 0f);
                vc.vertex(entry, x1, 0f, z1).color(r, g, b, 125).texture(0.5f, 0.5f)
                        .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, -1f, 0f);
            }
        });

        matrices.pop();
    }
}
