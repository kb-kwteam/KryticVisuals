package me.kryticworld.visuals;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

import java.util.Deque;

public class KillEffectRenderer {

    public static void render(WorldRenderContext context, MatrixStack matrices, Vec3d camPos,
                              Identifier whiteTex, Identifier glowTex, long now) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.KILL_EFFECT)) return;
        Deque<VisualState.KillAnimation> kills = VisualState.getKillAnimations();
        if (kills.isEmpty()) return;

        var camRot = context.worldState().cameraRenderState.orientation;

        for (VisualState.KillAnimation ka : kills) {
            float t = Math.min(1f, (now - ka.timeMs()) / 1400.0f);
            float kx = (float) (ka.x() - camPos.x);
            float ky = (float) (ka.y() - camPos.y);
            float kz = (float) (ka.z() - camPos.z);

            switch (ka.style()) {
                case 1 -> renderAbyss(context, matrices, whiteTex, glowTex, camRot, kx, ky, kz, t, now);
                case 2 -> renderSoul(context, matrices, whiteTex, glowTex, camRot, kx, ky, kz, t);
                case 3 -> renderShahed(context, matrices, whiteTex, glowTex, camRot, kx, ky, kz, t);
                case 4 -> renderLightning(context, matrices, whiteTex, glowTex, camRot, kx, ky, kz, t, ka.timeMs());
                case 5 -> renderBlackHole(context, matrices, whiteTex, glowTex, camRot, kx, ky, kz, t);
                default -> renderFirework(context, matrices, whiteTex, glowTex, camRot, kx, ky, kz, t);
            }
        }
    }

    // 0: 3D Салют
    private static void renderFirework(WorldRenderContext ctx, MatrixStack matrices,
                                       Identifier whiteTex, Identifier glowTex, Quaternionf camRot,
                                       float kx, float ky, float kz, float t) {
        if (t < 0.25f) {
            float f = t / 0.25f;
            float ry = ky + 0.3f + f * 2.1f;
            matrices.push();
            matrices.translate(kx, ry, kz);
            ctx.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                drawCone3D(vc, entry, 0f, 0.28f, 0f, 0.09f, -0.28f, 10, 248, 113, 113, 245);
                drawSphere3D(vc, entry, 0f, -0.05f, 0f, 0.08f, 6, 8, 251, 191, 36, 230);
            });
            matrices.pop();
            drawBillboard(ctx, matrices, glowTex, camRot, kx, ry - 0.12f, kz, 0.55f, 251, 191, 36, 200);
            return;
        }

        float f = (t - 0.25f) / 0.75f;
        float ease = 1f - (1f - f) * (1f - f);
        int alpha = Math.round(240 * (1f - f * f));
        float burstY = ky + 2.4f;

        if (f < 0.35f) {
            int flashA = Math.round(230 * (1f - f / 0.35f));
            drawBillboard(ctx, matrices, glowTex, camRot, kx, burstY, kz, 1.4f + f * 2.2f, 254, 240, 138, flashA);
        }

        matrices.push();
        matrices.translate(kx, burstY, kz);
        ctx.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
            float ringR = 0.2f + ease * 2.2f;
            drawSoftRing3D(vc, entry, 0f, -1.4f, 0f, Math.max(0.05f, ringR - 0.28f), ringR, 251, 191, 36, alpha, 32);
            drawSoftRing3D(vc, entry, 0f, -0.8f, 0f, Math.max(0.04f, ringR * 0.65f - 0.2f), ringR * 0.65f, 56, 189, 248, alpha, 28);

            int count = 18;
            double goldenAngle = Math.PI * (3.0 - Math.sqrt(5.0));
            for (int i = 0; i < count; i++) {
                double yDir = 1.0 - (i / (double) (count - 1)) * 2.0;
                double radiusAtY = Math.sqrt(Math.max(0.0, 1.0 - yDir * yDir));
                double theta = goldenAngle * i + f * 0.8;
                float dx = (float) (Math.cos(theta) * radiusAtY);
                float dy = (float) yDir;
                float dz = (float) (Math.sin(theta) * radiusAtY);

                float dist = 0.25f + ease * 1.95f;
                float sx = dx * dist;
                float sy = dy * dist - f * f * 1.15f;
                float sz = dz * dist;

                int[] col = switch (i % 3) {
                    case 0 -> new int[]{251, 191, 36};
                    case 1 -> new int[]{236, 72, 153};
                    default -> new int[]{56, 189, 248};
                };
                drawSphere3D(vc, entry, sx, sy, sz, 0.085f * (1f - f * 0.45f), 6, 8, col[0], col[1], col[2], alpha);
            }
        });
        matrices.pop();
    }

    // 1: Под землю
    private static void renderAbyss(WorldRenderContext ctx, MatrixStack matrices,
                                    Identifier whiteTex, Identifier glowTex, Quaternionf camRot,
                                    float kx, float ky, float kz, float t, long now) {
        int alpha = Math.round(230 * (1f - t));
        float open = (float) Math.sin(Math.min(1f, t * 2.0f) * Math.PI * 0.5);
        float portalR = 1.35f * open;

        matrices.push();
        matrices.translate(kx, ky + 0.04f, kz);
        matrices.multiply(new Quaternionf().rotateY((float) (t * 4.5f)));
        ctx.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
            drawSoftRing3D(vc, entry, 0f, 0f, 0f, portalR * 0.45f, portalR, 147, 51, 234, alpha, 32);
            drawSoftRing3D(vc, entry, 0f, 0.03f, 0f, portalR * 0.15f, portalR * 0.52f, 236, 72, 153, alpha, 24);
            // Dark abyssal pit center
            drawDisc3D(vc, entry, 0f, -0.01f, 0f, portalR * 0.42f, 15, 10, 30, Math.round(220 * (1f - t)), 24);
        });
        matrices.pop();

        float sinkY = ky + 1.65f * (1f - t * 1.45f);
        if (sinkY > ky - 0.55f) {
            matrices.push();
            matrices.translate(kx, sinkY, kz);
            ctx.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                drawSphere3D(vc, entry, 0f, 0f, 0f, 0.28f * (1f - t * 0.35f), 8, 12, 168, 85, 247, alpha);
            });
            matrices.pop();
            drawBillboard(ctx, matrices, glowTex, camRot, kx, sinkY, kz, 0.85f, 192, 38, 211, alpha / 2);
        }
    }

    // 2: Душа
    private static void renderSoul(WorldRenderContext ctx, MatrixStack matrices,
                                   Identifier whiteTex, Identifier glowTex, Quaternionf camRot,
                                   float kx, float ky, float kz, float t) {
        float ease = 1f - (1f - t) * (1f - t);
        int alpha = Math.round(235 * (1f - t * t));
        float soulY = ky + 0.7f + ease * 3.5f;
        float flap = (float) Math.sin(t * 18.0f) * 0.32f;

        drawBillboard(ctx, matrices, glowTex, camRot, kx, soulY, kz, 1.15f, 56, 189, 248, alpha / 2);

        matrices.push();
        matrices.translate(kx, soulY, kz);
        matrices.multiply(new Quaternionf().rotateY(t * 2.2f));
        ctx.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
            drawSphere3D(vc, entry, 0f, 0f, 0f, 0.24f, 10, 14, 186, 230, 253, alpha);
            drawSoftRing3D(vc, entry, 0f, -0.22f, 0f, 0.18f, 0.48f, 56, 189, 248, alpha / 2, 24);

            // Articulated 3D swept wings (left & right, two feather tiers)
            drawBox3D(vc, entry, -0.45f, 0.12f + flap * 0.35f, -0.04f, 0.32f, 0.05f, 0.12f, 125, 211, 252, alpha);
            drawBox3D(vc, entry, -0.78f, 0.22f + flap * 0.65f, -0.10f, 0.26f, 0.04f, 0.09f, 224, 242, 254, alpha);
            drawBox3D(vc, entry, 0.45f, 0.12f + flap * 0.35f, -0.04f, 0.32f, 0.05f, 0.12f, 125, 211, 252, alpha);
            drawBox3D(vc, entry, 0.78f, 0.22f + flap * 0.65f, -0.10f, 0.26f, 0.04f, 0.09f, 224, 242, 254, alpha);
        });
        matrices.pop();
    }

    // 3: Шахид (3D-дрон с дельта-крыльями, винтом и взрывом)
    private static void renderShahed(WorldRenderContext ctx, MatrixStack matrices,
                                     Identifier whiteTex, Identifier glowTex, Quaternionf camRot,
                                     float kx, float ky, float kz, float t) {
        if (t < 0.48f) {
            float f = t / 0.48f;
            float startX = kx + 4.8f;
            float startY = ky + 7.5f;
            float startZ = kz - 3.6f;

            float dx = startX + (kx - startX) * f;
            float dy = startY + (ky + 0.35f - startY) * f;
            float dz = startZ + (kz - startZ) * f;

            // Direction vector from start -> target
            float vx = kx - startX, vy = (ky + 0.35f) - startY, vz = kz - startZ;
            float yaw = (float) Math.atan2(vx, vz);
            float horiz = (float) Math.sqrt(vx * vx + vz * vz);
            float pitch = (float) -Math.atan2(vy, horiz);

            // Smoke & flame trail spheres behind drone
            for (int s = 1; s <= 5; s++) {
                float sf = Math.max(0f, f - s * 0.045f);
                float sx = startX + (kx - startX) * sf;
                float sy = startY + (ky + 0.35f - startY) * sf;
                float sz = startZ + (kz - startZ) * sf;
                drawBillboard(ctx, matrices, glowTex, camRot, sx, sy, sz,
                        0.42f + s * 0.08f, 251, 146, 60, Math.max(30, 210 - s * 36));
            }

            matrices.push();
            matrices.translate(dx, dy, dz);
            matrices.multiply(new Quaternionf().rotateY(yaw).rotateX(pitch));
            ctx.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                // Main fuselage (dark olive/charcoal)
                drawBox3D(vc, entry, 0f, 0f, 0f, 0.14f, 0.12f, 0.62f, 75, 85, 70, 255);
                // Nose warhead cone pointing +Z
                drawCone3DZ(vc, entry, 0f, 0f, 0.62f, 0.14f, 0.36f, 10, 55, 65, 55, 255);
                // Swept delta wings (left & right)
                drawDeltaWing3D(vc, entry, 0.12f, 0f, -0.45f, 0.85f, 0.92f, 0.04f, 95, 105, 88, 255, false);
                drawDeltaWing3D(vc, entry, -0.12f, 0f, -0.45f, 0.85f, 0.92f, 0.04f, 95, 105, 88, 255, true);
                // Vertical tail fin
                drawBox3D(vc, entry, 0f, 0.18f, -0.48f, 0.03f, 0.18f, 0.18f, 65, 75, 60, 255);
                // Rear spinning propeller (two crossed rotating blades)
                float propAng = t * 90.0f;
                float c = (float) Math.cos(propAng) * 0.28f;
                float s = (float) Math.sin(propAng) * 0.28f;
                drawQuad(vc, entry, -c, -s, -0.66f, c, s, -0.66f, c, s, -0.63f, -c, -s, -0.63f, 226, 232, 240, 230);
                drawQuad(vc, entry, -s, c, -0.66f, s, -c, -0.66f, s, -c, -0.63f, -s, c, -0.63f, 226, 232, 240, 230);
                // Engine glow at tail
                drawSphere3D(vc, entry, 0f, 0f, -0.68f, 0.10f, 6, 8, 251, 191, 36, 245);
            });
            matrices.pop();
        } else {
            float f = (t - 0.48f) / 0.52f;
            float ease = 1f - (1f - f) * (1f - f);
            int alpha = Math.round(240 * (1f - f));
            float fireR = 0.25f + ease * 1.45f;

            drawBillboard(ctx, matrices, glowTex, camRot, kx, ky + 0.5f, kz, 1.8f + ease * 2.4f, 249, 115, 22, alpha);

            matrices.push();
            matrices.translate(kx, ky + 0.06f, kz);
            ctx.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                if (f < 0.7f) {
                    int fa = Math.round(220 * (1f - f / 0.7f));
                    drawSphere3D(vc, entry, 0f, 0.35f + f * 0.7f, 0f, fireR * 0.65f, 10, 14, 249, 115, 22, fa);
                }
                float waveR = 0.25f + ease * 2.8f;
                drawSoftRing3D(vc, entry, 0f, 0.02f, 0f, Math.max(0.05f, waveR - 0.35f), waveR, 249, 115, 22, alpha, 32);
                drawSoftRing3D(vc, entry, 0f, 0.08f, 0f, Math.max(0.04f, waveR * 0.62f - 0.24f), waveR * 0.62f, 251, 191, 36, alpha, 24);
            });
            matrices.pop();
        }
    }

    // 4: Молния
    private static void renderLightning(WorldRenderContext ctx, MatrixStack matrices,
                                        Identifier whiteTex, Identifier glowTex, Quaternionf camRot,
                                        float kx, float ky, float kz, float t, long seed) {
        int alpha = Math.round(245 * (1f - t));
        if (t < 0.55f) {
            drawBillboard(ctx, matrices, glowTex, camRot, kx, ky + 0.25f, kz, 1.8f, 56, 189, 248, alpha);
        }

        matrices.push();
        matrices.translate(kx, ky, kz);
        ctx.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
            if (t < 0.55f) {
                float topY = 10.0f;
                float px = 0f, py = topY, pz = 0f;
                for (int seg = 1; seg <= 7; seg++) {
                    float nx = seg == 7 ? 0f : (float) Math.sin(seg * 2.9 + seed) * 0.55f;
                    float ny = topY - (seg / 7.0f) * 10.0f;
                    float nz = seg == 7 ? 0f : (float) Math.cos(seg * 3.4 + seed) * 0.55f;
                    // Outer cyan aura beam
                    drawQuad(vc, entry, px - 0.12f, py, pz, px + 0.12f, py, pz, nx + 0.12f, ny, nz, nx - 0.12f, ny, nz, 56, 189, 248, alpha / 2);
                    drawQuad(vc, entry, px, py, pz - 0.12f, px, py, pz + 0.12f, nx, ny, nz + 0.12f, nx, ny, nz - 0.12f, 56, 189, 248, alpha / 2);
                    // Bright white core beam
                    drawQuad(vc, entry, px - 0.045f, py, pz, px + 0.045f, py, pz, nx + 0.045f, ny, nz, nx - 0.045f, ny, nz, 240, 249, 255, alpha);
                    drawQuad(vc, entry, px, py, pz - 0.045f, px, py, pz + 0.045f, nx, ny, nz + 0.045f, nx, ny, nz - 0.045f, 240, 249, 255, alpha);
                    px = nx; py = ny; pz = nz;
                }
            }
            float rOut = 0.25f + t * 2.2f;
            drawSoftRing3D(vc, entry, 0f, 0.05f, 0f, Math.max(0.05f, rOut - 0.28f), rOut, 56, 189, 248, alpha, 32);
        });
        matrices.pop();
    }

    // 5: Чёрная дыра
    private static void renderBlackHole(WorldRenderContext ctx, MatrixStack matrices,
                                        Identifier whiteTex, Identifier glowTex, Quaternionf camRot,
                                        float kx, float ky, float kz, float t) {
        if (t < 0.68f) {
            float f = t / 0.68f;
            float coreR = 0.22f + f * 0.28f;
            float diskR = 1.65f * (1f - f * 0.65f);
            int alpha = Math.round(230 * (0.45f + 0.55f * f));

            drawBillboard(ctx, matrices, glowTex, camRot, kx, ky + 0.9f, kz, 1.5f, 147, 51, 234, alpha / 2);

            matrices.push();
            matrices.translate(kx, ky + 0.9f, kz);
            ctx.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                drawSphere3D(vc, entry, 0f, 0f, 0f, coreR, 10, 14, 10, 12, 22, 250);
            });
            matrices.multiply(new Quaternionf().rotateX(0.35f).rotateY(t * 7.5f));
            ctx.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                drawSoftRing3D(vc, entry, 0f, 0f, 0f, coreR + 0.08f, diskR, 168, 85, 247, alpha, 32);
                for (int i = 0; i < 6; i++) {
                    double ang = i * (Math.PI / 3.0) + t * 9.0f;
                    float ox = (float) Math.cos(ang) * diskR * 0.85f;
                    float oz = (float) Math.sin(ang) * diskR * 0.85f;
                    drawSphere3D(vc, entry, ox, 0f, oz, 0.07f, 6, 8, 216, 180, 254, alpha);
                }
            });
            matrices.pop();
        } else {
            float f = (t - 0.68f) / 0.32f;
            int alpha = Math.round(240 * (1f - f));
            float r = 0.25f + f * 2.4f;
            drawBillboard(ctx, matrices, glowTex, camRot, kx, ky + 0.9f, kz, 1.2f + f * 2.2f, 192, 132, 252, alpha);
            matrices.push();
            matrices.translate(kx, ky + 0.9f, kz);
            ctx.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                drawSoftRing3D(vc, entry, 0f, 0f, 0f, Math.max(0.05f, r - 0.32f), r, 168, 85, 247, alpha, 32);
            });
            matrices.pop();
        }
    }

    // ─── 3D Geometry Primitives ─────────────────────────────────────────────

    public static void drawBillboard(WorldRenderContext ctx, MatrixStack matrices, Identifier glowTex,
                                      Quaternionf camRot, float x, float y, float z, float size,
                                      int r, int g, int b, int a) {
        if (a <= 2) return;
        matrices.push();
        matrices.translate(x, y, z);
        matrices.multiply(camRot);
        float h = size * 0.5f;
        ctx.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(glowTex), (entry, vc) -> {
            vc.vertex(entry, -h, -h, 0f).color(r, g, b, a).texture(0f, 0f)
                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 0f, 1f);
            vc.vertex(entry, h, -h, 0f).color(r, g, b, a).texture(1f, 0f)
                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 0f, 1f);
            vc.vertex(entry, h, h, 0f).color(r, g, b, a).texture(1f, 1f)
                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 0f, 1f);
            vc.vertex(entry, -h, h, 0f).color(r, g, b, a).texture(0f, 1f)
                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 0f, 1f);
        });
        matrices.pop();
    }

    public static void drawSoftRing3D(VertexConsumer vc, MatrixStack.Entry entry,
                                       float cx, float cy, float cz, float innerR, float outerR,
                                       int r, int g, int b, int a, int segs) {
        float midR = (innerR + outerR) * 0.5f;
        for (int i = 0; i < segs; i++) {
            double a1 = (i * 2.0 * Math.PI) / segs;
            double a2 = ((i + 1) * 2.0 * Math.PI) / segs;
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float c2 = (float) Math.cos(a2), s2 = (float) Math.sin(a2);

            // Inner fade -> Mid bright
            drawQuadAlpha(vc, entry,
                    cx + c1 * innerR, cy, cz + s1 * innerR, 0,
                    cx + c1 * midR, cy, cz + s1 * midR, a,
                    cx + c2 * midR, cy, cz + s2 * midR, a,
                    cx + c2 * innerR, cy, cz + s2 * innerR, 0,
                    r, g, b);
            // Mid bright -> Outer fade
            drawQuadAlpha(vc, entry,
                    cx + c1 * midR, cy, cz + s1 * midR, a,
                    cx + c1 * outerR, cy, cz + s1 * outerR, 0,
                    cx + c2 * outerR, cy, cz + s2 * outerR, 0,
                    cx + c2 * midR, cy, cz + s2 * midR, a,
                    r, g, b);
        }
    }

    private static void drawDisc3D(VertexConsumer vc, MatrixStack.Entry entry,
                                   float cx, float cy, float cz, float radius,
                                   int r, int g, int b, int a, int segs) {
        for (int i = 0; i < segs; i++) {
            double a1 = (i * 2.0 * Math.PI) / segs;
            double a2 = ((i + 1) * 2.0 * Math.PI) / segs;
            float x1 = cx + (float) Math.cos(a1) * radius, z1 = cz + (float) Math.sin(a1) * radius;
            float x2 = cx + (float) Math.cos(a2) * radius, z2 = cz + (float) Math.sin(a2) * radius;
            drawQuad(vc, entry, cx, cy, cz, x1, cy, z1, x2, cy, z2, cx, cy, cz, r, g, b, a);
        }
    }

    public static void drawSphere3D(VertexConsumer vc, MatrixStack.Entry entry,
                                     float cx, float cy, float cz, float rad, int stacks, int slices,
                                     int r, int g, int b, int a) {
        for (int i = 0; i < stacks; i++) {
            double lat0 = Math.PI * (-0.5 + (double) i / stacks);
            double lat1 = Math.PI * (-0.5 + (double) (i + 1) / stacks);
            float y0 = (float) Math.sin(lat0), zr0 = (float) Math.cos(lat0);
            float y1 = (float) Math.sin(lat1), zr1 = (float) Math.cos(lat1);

            float shade = 0.65f + 0.35f * ((y0 + y1) * 0.5f * 0.5f + 0.5f);
            int sr = Math.min(255, Math.round(r * shade));
            int sg = Math.min(255, Math.round(g * shade));
            int sb = Math.min(255, Math.round(b * shade));

            for (int j = 0; j < slices; j++) {
                double lng0 = 2.0 * Math.PI * j / slices;
                double lng1 = 2.0 * Math.PI * (j + 1) / slices;
                float x0 = (float) Math.cos(lng0), z0 = (float) Math.sin(lng0);
                float x1 = (float) Math.cos(lng1), z1 = (float) Math.sin(lng1);

                drawQuad(vc, entry,
                        cx + x0 * zr0 * rad, cy + y0 * rad, cz + z0 * zr0 * rad,
                        cx + x0 * zr1 * rad, cy + y1 * rad, cz + z0 * zr1 * rad,
                        cx + x1 * zr1 * rad, cy + y1 * rad, cz + z1 * zr1 * rad,
                        cx + x1 * zr0 * rad, cy + y0 * rad, cz + z1 * zr0 * rad,
                        sr, sg, sb, a);
            }
        }
    }

    public static void drawBox3D(VertexConsumer vc, MatrixStack.Entry entry,
                                  float cx, float cy, float cz, float hx, float hy, float hz,
                                  int r, int g, int b, int a) {
        float x1 = cx - hx, x2 = cx + hx;
        float y1 = cy - hy, y2 = cy + hy;
        float z1 = cz - hz, z2 = cz + hz;
        // Top (bright)
        drawQuad(vc, entry, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, r, g, b, a);
        // Bottom (darker)
        drawQuad(vc, entry, x1, y1, z2, x1, y1, z1, x2, y1, z1, x2, y1, z2,
                Math.round(r * 0.55f), Math.round(g * 0.55f), Math.round(b * 0.55f), a);
        // Sides (medium shaded)
        int sr = Math.round(r * 0.8f), sg = Math.round(g * 0.8f), sb = Math.round(b * 0.8f);
        drawQuad(vc, entry, x1, y1, z1, x1, y2, z1, x2, y2, z1, x2, y1, z1, sr, sg, sb, a);
        drawQuad(vc, entry, x2, y1, z2, x2, y2, z2, x1, y2, z2, x1, y1, z2, sr, sg, sb, a);
        int er = Math.round(r * 0.68f), eg = Math.round(g * 0.68f), eb = Math.round(b * 0.68f);
        drawQuad(vc, entry, x1, y1, z2, x1, y2, z2, x1, y2, z1, x1, y1, z1, er, eg, eb, a);
        drawQuad(vc, entry, x2, y1, z1, x2, y2, z1, x2, y2, z2, x2, y1, z2, er, eg, eb, a);
    }

    public static void drawCone3D(VertexConsumer vc, MatrixStack.Entry entry,
                                   float tipX, float tipY, float tipZ, float baseR, float height, int segs,
                                   int r, int g, int b, int a) {
        float by = tipY + height;
        for (int i = 0; i < segs; i++) {
            double a1 = (i * 2.0 * Math.PI) / segs;
            double a2 = ((i + 1) * 2.0 * Math.PI) / segs;
            float x1 = tipX + (float) Math.cos(a1) * baseR, z1 = tipZ + (float) Math.sin(a1) * baseR;
            float x2 = tipX + (float) Math.cos(a2) * baseR, z2 = tipZ + (float) Math.sin(a2) * baseR;
            float shade = 0.7f + 0.3f * (float) Math.cos(a1);
            drawQuad(vc, entry, tipX, tipY, tipZ, x1, by, z1, x2, by, z2, tipX, tipY, tipZ,
                    Math.round(r * shade), Math.round(g * shade), Math.round(b * shade), a);
        }
    }

    private static void drawCone3DZ(VertexConsumer vc, MatrixStack.Entry entry,
                                    float baseX, float baseY, float baseZ, float baseR, float lengthZ, int segs,
                                    int r, int g, int b, int a) {
        float tz = baseZ + lengthZ;
        for (int i = 0; i < segs; i++) {
            double a1 = (i * 2.0 * Math.PI) / segs;
            double a2 = ((i + 1) * 2.0 * Math.PI) / segs;
            float x1 = baseX + (float) Math.cos(a1) * baseR, y1 = baseY + (float) Math.sin(a1) * baseR;
            float x2 = baseX + (float) Math.cos(a2) * baseR, y2 = baseY + (float) Math.sin(a2) * baseR;
            float shade = 0.68f + 0.32f * (float) Math.sin(a1);
            drawQuad(vc, entry, baseX, baseY, tz, x1, y1, baseZ, x2, y2, baseZ, baseX, baseY, tz,
                    Math.round(r * shade), Math.round(g * shade), Math.round(b * shade), a);
        }
    }

    private static void drawDeltaWing3D(VertexConsumer vc, MatrixStack.Entry entry,
                                        float rootX, float y, float rearZ, float span, float chord, float halfThick,
                                        int r, int g, int b, int a, boolean left) {
        float dir = left ? -1f : 1f;
        float tipX = rootX + dir * span;
        float frontZ = rearZ + chord;
        float tipRearZ = rearZ - 0.12f;
        float tipFrontZ = rearZ + 0.22f;
        // Top surface
        drawQuad(vc, entry, rootX, y + halfThick, rearZ, rootX, y + halfThick, frontZ,
                tipX, y + halfThick, tipFrontZ, tipX, y + halfThick, tipRearZ, r, g, b, a);
        // Bottom surface (darker)
        drawQuad(vc, entry, tipX, y - halfThick, tipRearZ, tipX, y - halfThick, tipFrontZ,
                rootX, y - halfThick, frontZ, rootX, y - halfThick, rearZ,
                Math.round(r * 0.6f), Math.round(g * 0.6f), Math.round(b * 0.6f), a);
        // Leading edge
        drawQuad(vc, entry, rootX, y - halfThick, frontZ, rootX, y + halfThick, frontZ,
                tipX, y + halfThick, tipFrontZ, tipX, y - halfThick, tipFrontZ,
                Math.round(r * 0.85f), Math.round(g * 0.85f), Math.round(b * 0.85f), a);
    }

    public static void drawQuad(VertexConsumer vc, MatrixStack.Entry entry,
                                 float x1, float y1, float z1, float x2, float y2, float z2,
                                 float x3, float y3, float z3, float x4, float y4, float z4,
                                 int r, int g, int b, int a) {
        vc.vertex(entry, x1, y1, z1).color(r, g, b, a).texture(0.5f, 0.5f)
                .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
        vc.vertex(entry, x2, y2, z2).color(r, g, b, a).texture(0.5f, 0.5f)
                .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
        vc.vertex(entry, x3, y3, z3).color(r, g, b, a).texture(0.5f, 0.5f)
                .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
        vc.vertex(entry, x4, y4, z4).color(r, g, b, a).texture(0.5f, 0.5f)
                .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
    }

    private static void drawQuadAlpha(VertexConsumer vc, MatrixStack.Entry entry,
                                      float x1, float y1, float z1, int a1,
                                      float x2, float y2, float z2, int a2,
                                      float x3, float y3, float z3, int a3,
                                      float x4, float y4, float z4, int a4,
                                      int r, int g, int b) {
        vc.vertex(entry, x1, y1, z1).color(r, g, b, a1).texture(0.5f, 0.5f)
                .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
        vc.vertex(entry, x2, y2, z2).color(r, g, b, a2).texture(0.5f, 0.5f)
                .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
        vc.vertex(entry, x3, y3, z3).color(r, g, b, a3).texture(0.5f, 0.5f)
                .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
        vc.vertex(entry, x4, y4, z4).color(r, g, b, a4).texture(0.5f, 0.5f)
                .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
    }
}
