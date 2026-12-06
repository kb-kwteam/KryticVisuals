package me.kryticworld.visuals;

import me.kryticworld.visuals.VisualConfig.ModuleId;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

import java.util.List;

/**
 * 3D world visuals for the extended legal Visuals modules.
 */
public final class Extra3DPlusRenderer {
    private Extra3DPlusRenderer() {}

    public static void render(WorldRenderContext context, MinecraftClient client, MatrixStack matrices,
                              Vec3d camPos, Identifier whiteTex, Identifier glowTex, long now) {
        if (client == null || client.world == null || client.player == null) return;
        var camRot = context.worldState().cameraRenderState.orientation;
        int accent = VisualConfig.getAccentColor();
        int ar = (accent >> 16) & 0xFF, ag = (accent >> 8) & 0xFF, ab = accent & 0xFF;

        // 1. Visual Health (3D billboard health bar over damaged living entities)
        if (VisualConfig.isEnabled(ModuleId.VISUAL_HEALTH)) {
            int style = VisualConfig.getExtraInt("vhealth_style", 0);
            for (Entity e : client.world.getEntities()) {
                if (!(e instanceof LivingEntity le) || e == client.player || !le.isAlive()) continue;
                if (le.squaredDistanceTo(client.player) > 900.0) continue;
                float maxHp = Math.max(1f, le.getMaxHealth());
                float hp = Math.max(0f, le.getHealth());
                if (style == 0 && hp >= maxHp - 0.05f && le.getAbsorptionAmount() <= 0.05f) continue;

                float pct = Math.min(1f, hp / maxHp);
                float absPct = Math.min(1f, le.getAbsorptionAmount() / 20f);
                float ex = (float) (le.getX() - camPos.x);
                float ey = (float) (le.getY() + le.getHeight() + 0.48f - camPos.y);
                float ez = (float) (le.getZ() - camPos.z);

                int hr = pct > 0.55f ? 75 : (pct > 0.28f ? 245 : 240);
                int hg = pct > 0.55f ? 235 : (pct > 0.28f ? 185 : 68);
                int hb = pct > 0.55f ? 135 : (pct > 0.28f ? 62 : 78);

                matrices.push();
                matrices.translate(ex, ey, ez);
                matrices.multiply(camRot);
                float halfW = 0.48f;
                float barH = 0.065f;
                context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                    // Dark glass backing
                    KillEffectRenderer.drawQuad(vc, entry, -halfW - 0.02f, -barH - 0.02f, 0f,
                            halfW + 0.02f, -barH - 0.02f, 0f,
                            halfW + 0.02f, barH + 0.02f, 0f,
                            -halfW - 0.02f, barH + 0.02f, 0f, 12, 14, 22, 175);
                    float fillX = -halfW + (halfW * 2f) * pct;
                    KillEffectRenderer.drawQuad(vc, entry, -halfW, -barH, 0.002f,
                            fillX, -barH, 0.002f,
                            fillX, barH, 0.002f,
                            -halfW, barH, 0.002f, hr, hg, hb, 235);
                    if (absPct > 0.01f) {
                        float ax = -halfW + (halfW * 2f) * absPct;
                        KillEffectRenderer.drawQuad(vc, entry, -halfW, barH + 0.025f, 0.003f,
                                ax, barH + 0.025f, 0.003f,
                                ax, barH + 0.065f, 0.003f,
                                -halfW, barH + 0.065f, 0.003f, 250, 210, 70, 230);
                    }
                });
                matrices.pop();
            }
        }

        // 2. 3D Skin Layers Relief Accent (subtle volumetric depth rim on players)
        if (VisualConfig.isEnabled(ModuleId.SKIN_LAYERS_3D)) {
            int depthMode = VisualConfig.getExtraInt("skin3d_depth", 1);
            float pad = 0.03f + depthMode * 0.015f;
            for (PlayerEntity p : client.world.getPlayers()) {
                if (p == client.player && client.options.getPerspective().isFirstPerson()) continue;
                if (p.squaredDistanceTo(client.player) > 625.0) continue;
                float px = (float) (p.getX() - camPos.x);
                float py = (float) (p.getY() - camPos.y);
                float pz = (float) (p.getZ() - camPos.z);
                float rw = p.getWidth() * 0.5f + pad;
                float rh = p.getHeight() + pad;
                matrices.push();
                matrices.translate(px, py, pz);
                context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                    KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, 0.05f, 0f, rw - 0.02f, rw + 0.02f, ar, ag, ab, 95, 28);
                    KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, rh * 0.85f, 0f, rw * 0.72f, rw * 0.78f, ar, ag, ab, 75, 24);
                });
                matrices.pop();
            }
        }

        // 3. FWA / Interactive Block Highlight (100% legal: aimed block + nearby utility stations)
        if (VisualConfig.isEnabled(ModuleId.FWA_BLOCKS)) {
            int pulseAlpha = 145 + (int) (Math.sin(now * 0.005) * 45);
            if (client.crosshairTarget instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
                BlockPos pos = bhr.getBlockPos();
                drawBlockOutline3D(context, matrices, camPos, whiteTex, pos, ar, ag, ab, pulseAlpha, 0.016f);
            }
            if (VisualConfig.getExtraBool("fwa_stations", true)) {
                BlockPos center = client.player.getBlockPos();
                for (int dx = -6; dx <= 6; dx += 2) {
                    for (int dy = -2; dy <= 3; dy++) {
                        for (int dz = -6; dz <= 6; dz += 2) {
                            BlockPos p = center.add(dx, dy, dz);
                            Block b = client.world.getBlockState(p).getBlock();
                            if (b == Blocks.BEACON || b == Blocks.ENCHANTING_TABLE || b == Blocks.ENDER_CHEST || b == Blocks.ANVIL) {
                                drawBlockOutline3D(context, matrices, camPos, whiteTex, p, 110, 235, 255, 110, 0.012f);
                            }
                        }
                    }
                }
            }
        }

        // 4. Better Volumetric Clouds (3D drifting sky slabs)
        if (VisualConfig.isEnabled(ModuleId.BETTER_CLOUDS)) {
            float cloudY = 175f + VisualConfig.getExtraInt("clouds_height", 1) * 22f;
            float dy = cloudY - (float) camPos.y;
            if (Math.abs(dy) < 160f) {
                float drift = (float) ((now * 0.0025) % 64.0);
                for (int i = -2; i <= 2; i++) {
                    for (int j = -2; j <= 2; j++) {
                        if (((i + j) & 1) != 0) continue;
                        float cx = i * 26f + drift - 32f;
                        float cz = j * 26f;
                        matrices.push();
                        matrices.translate(cx, dy, cz);
                        context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                            KillEffectRenderer.drawQuad(vc, entry, -9f, 0f, -6f, 9f, 0f, -6f, 9f, 0f, 6f, -9f, 0f, 6f, 235, 242, 255, 42);
                            KillEffectRenderer.drawQuad(vc, entry, -9f, 2.2f, -6f, 9f, 2.2f, -6f, 9f, 2.2f, 6f, -9f, 2.2f, 6f, 255, 255, 255, 28);
                        });
                        matrices.pop();
                    }
                }
            }
        }

        // 5. Water Splashes 3D Surface Ripples
        if (VisualConfig.isEnabled(ModuleId.WATER_SPLASHES)) {
            for (Entity e : client.world.getEntities()) {
                if (!e.isTouchingWater() || e.squaredDistanceTo(client.player) > 400.0) continue;
                float phase = ((now + e.getId() * 170L) % 900L) / 900f;
                float rIn = 0.25f + phase * 0.9f;
                int alpha = (int) ((1f - phase) * 140);
                matrices.push();
                matrices.translate((float) (e.getX() - camPos.x), (float) (e.getY() + 0.08 - camPos.y), (float) (e.getZ() - camPos.z));
                context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                    KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, 0f, 0f, rIn, rIn + 0.08f, 150, 225, 255, alpha, 28);
                });
                matrices.pop();
            }
        }

        // 6. Totem Studio 3D (customizable double ring + ascending spiral)
        if (VisualConfig.isEnabled(ModuleId.TOTEM_STUDIO)) {
            List<ExtraModulesState.TotemEffect> effects = ExtraModulesState.getTotemEffects();
            int tStyle = VisualConfig.getExtraInt("totem_studio_style", 0);
            int tr = tStyle == 1 ? 115 : (tStyle == 2 ? ar : 255);
            int tg = tStyle == 1 ? 245 : (tStyle == 2 ? ag : 210);
            int tb = tStyle == 1 ? 255 : (tStyle == 2 ? ab : 70);
            for (ExtraModulesState.TotemEffect eff : effects) {
                float p = Math.min(1f, (now - eff.startMs) / 2200f);
                int alpha = (int) ((1f - p) * 215);
                float rad = 0.5f + p * 2.6f;
                matrices.push();
                matrices.translate((float) (eff.x - camPos.x), (float) (eff.y - camPos.y), (float) (eff.z - camPos.z));
                matrices.multiply(new Quaternionf().rotateY(p * 6.28f));
                context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                    KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, p * 1.4f, 0f, rad - 0.12f, rad + 0.12f, tr, tg, tb, alpha, 40);
                    KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, -p * 0.4f, 0f, rad * 0.6f, rad * 0.6f + 0.10f, 255, 255, 255, alpha / 2, 32);
                });
                matrices.pop();
            }
        }

        // 7. Dynamic Lights 3D Soft Glow Aura around held light items
        if (VisualConfig.isEnabled(ModuleId.DYNAMIC_LIGHTS)) {
            int radiusMode = VisualConfig.getExtraInt("dynlight_radius", 1);
            float glowRad = 0.85f + radiusMode * 0.45f;
            for (PlayerEntity p : client.world.getPlayers()) {
                if (p.squaredDistanceTo(client.player) > 625.0) continue;
                Item main = p.getMainHandStack().getItem();
                Item off = p.getOffHandStack().getItem();
                if (!isLightEmittingItem(main) && !isLightEmittingItem(off)) continue;
                matrices.push();
                matrices.translate((float) (p.getX() - camPos.x), (float) (p.getY() + 0.95 - camPos.y), (float) (p.getZ() - camPos.z));
                matrices.multiply(camRot);
                context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(glowTex), (entry, vc) -> {
                    KillEffectRenderer.drawQuad(vc, entry, -glowRad, -glowRad, 0f, glowRad, -glowRad, 0f,
                            glowRad, glowRad, 0f, -glowRad, glowRad, 0f, 255, 215, 130, 58);
                });
                matrices.pop();
            }
        }

        // 8. Beacon & Shield Aura Style
        if (VisualConfig.isEnabled(ModuleId.BEACON_SHIELD_STYLE)) {
            for (PlayerEntity p : client.world.getPlayers()) {
                if (p.squaredDistanceTo(client.player) > 625.0) continue;
                if (p.isBlocking()) {
                    float px = (float) (p.getX() - camPos.x);
                    float py = (float) (p.getY() + 0.95 - camPos.y);
                    float pz = (float) (p.getZ() - camPos.z);
                    matrices.push();
                    matrices.translate(px, py, pz);
                    matrices.multiply(new Quaternionf().rotateY((float) (now * 0.002)));
                    context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                        KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, 0f, 0f, 0.72f, 0.82f, ar, ag, ab, 150, 32);
                    });
                    matrices.pop();
                }
            }
        }
    }

    private static boolean isLightEmittingItem(Item item) {
        return item == Items.TORCH || item == Items.SOUL_TORCH || item == Items.LANTERN
                || item == Items.SOUL_LANTERN || item == Items.GLOWSTONE || item == Items.SHROOMLIGHT
                || item == Items.SEA_LANTERN || item == Items.LAVA_BUCKET || item == Items.BLAZE_ROD
                || item == Items.SPECTRAL_ARROW || item == Items.JACK_O_LANTERN;
    }

    private static void drawBlockOutline3D(WorldRenderContext context, MatrixStack matrices, Vec3d camPos,
                                           Identifier whiteTex, BlockPos pos, int r, int g, int b, int a, float t) {
        matrices.push();
        matrices.translate((float) (pos.getX() - camPos.x), (float) (pos.getY() - camPos.y), (float) (pos.getZ() - camPos.z));
        context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
            drawEdge(vc, entry, 0, 0, 0, 1, 0, 0, t, r, g, b, a);
            drawEdge(vc, entry, 1, 0, 0, 1, 0, 1, t, r, g, b, a);
            drawEdge(vc, entry, 1, 0, 1, 0, 0, 1, t, r, g, b, a);
            drawEdge(vc, entry, 0, 0, 1, 0, 0, 0, t, r, g, b, a);
            drawEdge(vc, entry, 0, 1, 0, 1, 1, 0, t, r, g, b, a);
            drawEdge(vc, entry, 1, 1, 0, 1, 1, 1, t, r, g, b, a);
            drawEdge(vc, entry, 1, 1, 1, 0, 1, 1, t, r, g, b, a);
            drawEdge(vc, entry, 0, 1, 1, 0, 1, 0, t, r, g, b, a);
            drawEdge(vc, entry, 0, 0, 0, 0, 1, 0, t, r, g, b, a);
            drawEdge(vc, entry, 1, 0, 0, 1, 1, 0, t, r, g, b, a);
            drawEdge(vc, entry, 1, 0, 1, 1, 1, 1, t, r, g, b, a);
            drawEdge(vc, entry, 0, 0, 1, 0, 1, 1, t, r, g, b, a);
        });
        matrices.pop();
    }

    private static void drawEdge(VertexConsumer vc, MatrixStack.Entry entry,
                                 float x1, float y1, float z1, float x2, float y2, float z2,
                                 float t, int r, int g, int b, int a) {
        if (Math.abs(y2 - y1) > 0.01f) {
            KillEffectRenderer.drawQuad(vc, entry, x1 - t, y1, z1, x1 + t, y1, z1, x2 + t, y2, z2, x2 - t, y2, z2, r, g, b, a);
            KillEffectRenderer.drawQuad(vc, entry, x1, y1, z1 - t, x1, y1, z1 + t, x2, y2, z2 + t, x2, y2, z2 - t, r, g, b, a);
        } else {
            KillEffectRenderer.drawQuad(vc, entry, x1, y1 - t, z1, x1, y1 + t, z1, x2, y2 + t, z2, x2, y2 - t, z2, r, g, b, a);
            KillEffectRenderer.drawQuad(vc, entry, x1 - t, y1, z1 - t, x1 + t, y1, z1 + t, x2 + t, y2, z2 + t, x2 - t, y2, z2 - t, r, g, b, a);
        }
    }
}
