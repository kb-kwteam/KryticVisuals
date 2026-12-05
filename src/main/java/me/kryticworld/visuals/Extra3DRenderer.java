package me.kryticworld.visuals;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

public class Extra3DRenderer {

    public static void render(WorldRenderContext context, MinecraftClient client, MatrixStack matrices,
                              Vec3d camPos, Identifier whiteTex, Identifier glowTex, long now) {
        var camRot = context.worldState().cameraRenderState.orientation;
        int accent = VisualConfig.getAccentColor();
        int ar = (accent >> 16) & 0xFF, ag = (accent >> 8) & 0xFF, ab = accent & 0xFF;

        // 1. Target ESP 3D
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.TARGET_ESP)) {
            LivingEntity target = VisualState.getLastAttackedTarget(client);
            if (target != null) {
                int tRgb = VisualConfig.getExtraColorRgb(VisualConfig.targetEspColorIndex, 0f);
                int tr = (tRgb >> 16) & 0xFF, tg = (tRgb >> 8) & 0xFF, tb = tRgb & 0xFF;
                float tx = (float) (target.getX() - camPos.x);
                float ty = (float) (target.getY() - camPos.y);
                float tz = (float) (target.getZ() - camPos.z);
                float h = target.getHeight();
                float w = Math.max(0.55f, target.getWidth() * 0.85f);
                int style = VisualConfig.targetEspStyle;

                if (style == 1) { // Кольцо
                    float sweep = (float) ((Math.sin(now * 0.004) + 1.0) * 0.5) * h;
                    matrices.push();
                    matrices.translate(tx, ty + sweep, tz);
                    matrices.multiply(new Quaternionf().rotateX((float) Math.sin(now * 0.003) * 0.25f));
                    context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                        KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, 0f, 0f, w * 0.72f, w * 1.15f, tr, tg, tb, 230, 32);
                        KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, 0.04f, 0f, w * 0.85f, w * 1.02f, 255, 255, 255, 160, 32);
                    });
                    matrices.pop();
                } else {
                    for (int i = 0; i < 4; i++) {
                        double ang = (now * 0.0038) + i * (Math.PI * 0.5);
                        float ox = tx + (float) Math.cos(ang) * w;
                        float oz = tz + (float) Math.sin(ang) * w;
                        float oy = ty + h * 0.5f + (float) Math.sin(now * 0.005 + i * 1.5) * (h * 0.35f);
                        int cRgb = VisualConfig.getExtraColorRgb(VisualConfig.targetEspColorIndex, i * 0.18f);
                        int cr = (cRgb >> 16) & 0xFF, cg = (cRgb >> 8) & 0xFF, cb = cRgb & 0xFF;

                        if (style == 0) { // Сферы
                            KillEffectRenderer.drawBillboard(context, matrices, glowTex, camRot, ox, oy, oz, 0.42f, cr, cg, cb, 170);
                            matrices.push();
                            matrices.translate(ox, oy, oz);
                            context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) ->
                                    KillEffectRenderer.drawSphere3D(vc, entry, 0f, 0f, 0f, 0.09f, 6, 8, cr, cg, cb, 240));
                            matrices.pop();
                        } else { // Кристаллы (2: Кристаллы)
                            matrices.push();
                            matrices.translate(ox, oy, oz);
                            matrices.multiply(new Quaternionf().rotateY((float) (now * 0.004 + i)));
                            context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                                KillEffectRenderer.drawCone3D(vc, entry, 0f, 0.16f, 0f, 0.08f, -0.16f, 4, cr, cg, cb, 240);
                                KillEffectRenderer.drawCone3D(vc, entry, 0f, -0.16f, 0f, 0.08f, 0.16f, 4, cr, cg, cb, 210);
                            });
                            matrices.pop();
                        }
                    }
                }
            }
        }

        // 2. Hit Shockwave (3D-волна удара)
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.HIT_SHOCKWAVE)) {
            Deque<VisualState.HitShockwave> waves = VisualState.getHitShockwaves();
            if (!waves.isEmpty()) {
                int wRgb = VisualConfig.getExtraColorRgb(VisualConfig.hitShockwaveColorIndex, 0f);
                int wr = (wRgb >> 16) & 0xFF, wg = (wRgb >> 8) & 0xFF, wb = wRgb & 0xFF;
                for (VisualState.HitShockwave hw : waves) {
                    float t = Math.min(1f, (now - hw.timeMs()) / 650.0f);
                    float ease = 1f - (1f - t) * (1f - t);
                    int alpha = Math.round(230 * (1f - t));
                    if (alpha <= 2) continue;

                    float hx = (float) (hw.x() - camPos.x);
                    float hy = (float) (hw.y() - camPos.y);
                    float hz = (float) (hw.z() - camPos.z);

                    KillEffectRenderer.drawBillboard(context, matrices, glowTex, camRot, hx, hy, hz,
                            0.55f + ease * 1.15f, wr, wg, wb, Math.round(alpha * 0.7f));

                    matrices.push();
                    matrices.translate(hx, hy, hz);
                    matrices.multiply(camRot);
                    matrices.multiply(new Quaternionf().rotateX((float) (Math.PI * 0.5)));
                    float rOut = 0.15f + ease * 1.15f;
                    float rIn = Math.max(0.03f, rOut - 0.18f);
                    context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) ->
                            KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, 0f, 0f, rIn, rOut, wr, wg, wb, alpha, 28));
                    matrices.pop();
                }
            }
        }

        // 3. Projectile Trails (3D-шлейф снарядов)
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.PROJECTILE_TRAILS)) {
            Map<Integer, Deque<VisualState.TrailPoint>> pTrails = VisualState.getProjectileTrails();
            if (!pTrails.isEmpty()) {
                matrices.push();
                matrices.translate(-camPos.x, -camPos.y, -camPos.z);
                context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                    for (Deque<VisualState.TrailPoint> dq : pTrails.values()) {
                        if (dq.size() < 2) continue;
                        List<VisualState.TrailPoint> pts = new ArrayList<>(dq);
                        for (int i = 0; i < pts.size() - 1; i++) {
                            VisualState.TrailPoint p1 = pts.get(i);
                            VisualState.TrailPoint p2 = pts.get(i + 1);
                            float f = i / (float) (pts.size() - 1);
                            int a = Math.round(210 * f);
                            if (a <= 2) continue;
                            int pRgb = VisualConfig.getExtraColorRgb(VisualConfig.projectileTrailsColorIndex, f * 0.6f);
                            int pr = (pRgb >> 16) & 0xFF, pg = (pRgb >> 8) & 0xFF, pb = pRgb & 0xFF;
                            float w = 0.025f + f * 0.035f;
                            float x1 = (float) p1.x(), y1 = (float) p1.y(), z1 = (float) p1.z();
                            float x2 = (float) p2.x(), y2 = (float) p2.y(), z2 = (float) p2.z();
                            KillEffectRenderer.drawQuad(vc, entry, x1, y1 - w, z1, x1, y1 + w, z1, x2, y2 + w, z2, x2, y2 - w, z2, pr, pg, pb, a);
                            KillEffectRenderer.drawQuad(vc, entry, x1 - w, y1, z1, x1 + w, y1, z1, x2 + w, y2, z2, x2 - w, y2, z2, pr, pg, pb, a);
                        }
                    }
                });
                matrices.pop();
            }
        }

        // 4. 3D Aura / Нимб / Рога (3rd person)
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.AURA_3D) && !client.options.getPerspective().isFirstPerson()) {
            float px = (float) (client.player.getX() - camPos.x);
            float py = (float) (client.player.getY() - camPos.y);
            float pz = (float) (client.player.getZ() - camPos.z);
            float ph = client.player.getHeight();
            int aStyle = VisualConfig.aura3dStyle;

            if (aStyle == 1) { // Нимб
                float bob = (float) Math.sin(now * 0.004) * 0.04f;
                int nRgb = VisualConfig.getExtraColorRgb(VisualConfig.aura3dColorIndex, 0f);
                int nr = (nRgb >> 16) & 0xFF, ng = (nRgb >> 8) & 0xFF, nb = nRgb & 0xFF;
                matrices.push();
                matrices.translate(px, py + ph + 0.28f + bob, pz);
                matrices.multiply(new Quaternionf().rotateY((float) (now * 0.002)));
                context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                    KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, 0f, 0f, 0.24f, 0.42f, nr, ng, nb, 235, 32);
                    KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, 0.01f, 0f, 0.29f, 0.37f, 255, 255, 255, 190, 32);
                });
                matrices.pop();
            } else if (aStyle == 2) { // Рога
                float yawRad = (float) -Math.toRadians(client.player.getHeadYaw());
                matrices.push();
                matrices.translate(px, py + ph - 0.02f, pz);
                matrices.multiply(new Quaternionf().rotateY(yawRad));
                context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                    for (int side = -1; side <= 1; side += 2) {
                        KillEffectRenderer.drawCone3D(vc, entry, side * 0.26f, 0.36f, 0.08f, 0.055f, -0.34f, 8, 220, 38, 38, 245);
                        KillEffectRenderer.drawSphere3D(vc, entry, side * 0.16f, 0.03f, 0.12f, 0.06f, 6, 8, 127, 29, 29, 245);
                    }
                });
                matrices.pop();
            } else { // 0: Сферы
                for (int i = 0; i < 5; i++) {
                    double ang = (now * 0.003) + i * (2.0 * Math.PI / 5.0);
                    float sx = px + (float) Math.cos(ang) * 0.85f;
                    float sz = pz + (float) Math.sin(ang) * 0.85f;
                    float sy = py + ph * 0.55f + (float) Math.sin(now * 0.005 + i) * 0.22f;
                    int sRgb = VisualConfig.getExtraColorRgb(VisualConfig.aura3dColorIndex, i * 0.16f);
                    int sr = (sRgb >> 16) & 0xFF, sg = (sRgb >> 8) & 0xFF, sb = sRgb & 0xFF;
                    KillEffectRenderer.drawBillboard(context, matrices, glowTex, camRot, sx, sy, sz, 0.36f, sr, sg, sb, 165);
                    matrices.push();
                    matrices.translate(sx, sy, sz);
                    context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) ->
                            KillEffectRenderer.drawSphere3D(vc, entry, 0f, 0f, 0f, 0.075f, 6, 8, sr, sg, sb, 235));
                    matrices.pop();
                }
            }
        }

        // 5. 3D Hitboxes (Стильные 3D-рамки вокруг сущностей)
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.HITBOX_3D) && client.world != null) {
            boolean firstPerson = client.options.getPerspective().isFirstPerson();
            int hRgb = VisualConfig.getExtraColorRgb(VisualConfig.hitbox3dColorIndex, 0f);
            int hr = (hRgb >> 16) & 0xFF, hg = (hRgb >> 8) & 0xFF, hb = hRgb & 0xFF;
            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                for (Entity ent : client.world.getEntities()) {
                    if (!(ent instanceof LivingEntity) || !ent.isAlive()) continue;
                    if (ent == client.player && firstPerson) continue;
                    if (ent.squaredDistanceTo(client.player) > 2304.0) continue; // 48 blocks

                    Box b = ent.getBoundingBox();
                    float x1 = (float) b.minX, y1 = (float) b.minY, z1 = (float) b.minZ;
                    float x2 = (float) b.maxX, y2 = (float) b.maxY, z2 = (float) b.maxZ;
                    float t = 0.014f;

                    drawEdge(vc, entry, x1, y1, z1, x1, y2, z1, t, hr, hg, hb, 210);
                    drawEdge(vc, entry, x2, y1, z1, x2, y2, z1, t, hr, hg, hb, 210);
                    drawEdge(vc, entry, x2, y1, z2, x2, y2, z2, t, hr, hg, hb, 210);
                    drawEdge(vc, entry, x1, y1, z2, x1, y2, z2, t, hr, hg, hb, 210);

                    drawEdge(vc, entry, x1, y1, z1, x2, y1, z1, t, hr, hg, hb, 210);
                    drawEdge(vc, entry, x2, y1, z1, x2, y1, z2, t, hr, hg, hb, 210);
                    drawEdge(vc, entry, x2, y1, z2, x1, y1, z2, t, hr, hg, hb, 210);
                    drawEdge(vc, entry, x1, y1, z2, x1, y1, z1, t, hr, hg, hb, 210);

                    drawEdge(vc, entry, x1, y2, z1, x2, y2, z1, t, hr, hg, hb, 210);
                    drawEdge(vc, entry, x2, y2, z1, x2, y2, z2, t, hr, hg, hb, 210);
                    drawEdge(vc, entry, x2, y2, z2, x1, y2, z2, t, hr, hg, hb, 210);
                    drawEdge(vc, entry, x1, y2, z2, x1, y2, z1, t, hr, hg, hb, 210);
                }
            });
            matrices.pop();
        }

        // 6. Totem Pop 3D
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.TOTEM_POP_3D)) {
            var pops = VisualState.getTotemPop3ds();
            for (VisualState.TotemPop3D tp : pops) {
                float t = Math.min(1f, (now - tp.timeMs()) / 1100.0f);
                float ease = 1f - (1f - t) * (1f - t);
                int alpha = Math.round(240 * (1f - t));
                if (alpha <= 2) continue;

                float tx = (float) (tp.x() - camPos.x);
                float ty = (float) (tp.y() - camPos.y);
                float tz = (float) (tp.z() - camPos.z);

                KillEffectRenderer.drawBillboard(context, matrices, glowTex, camRot, tx, ty + ease * 0.6f, tz, 1.35f, 251, 191, 36, alpha / 2);

                matrices.push();
                matrices.translate(tx, ty, tz);
                context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                    float r1 = 0.25f + ease * 1.85f;
                    KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, -0.35f + ease * 0.5f, 0f, Math.max(0.05f, r1 - 0.26f), r1, 251, 191, 36, alpha, 32);
                    KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, 0.25f + ease * 0.8f, 0f, Math.max(0.04f, r1 * 0.65f - 0.18f), r1 * 0.65f, 34, 197, 94, alpha, 28);
                    KillEffectRenderer.drawSphere3D(vc, entry, 0f, ease * 1.1f, 0f, 0.20f * (1f - t * 0.45f), 8, 12, 254, 240, 138, alpha);
                });
                matrices.pop();
            }
        }

        // 7. Block Place 3D Animation
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.BLOCK_PLACE_ANIM)) {
            var anims = VisualState.getBlockPlaceAnims();
            if (!anims.isEmpty()) {
                matrices.push();
                matrices.translate(-camPos.x, -camPos.y, -camPos.z);
                context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                    for (VisualState.BlockPlaceAnim bp : anims) {
                        float t = Math.min(1f, (now - bp.timeMs()) / 360.0f);
                        float ease = 1f - (1f - t) * (1f - t);
                        int a = Math.round(135 * (1f - t));
                        if (a <= 2) continue;
                        float pad = 0.015f + (1f - ease) * 0.28f;
                        float cx = bp.x() + 0.5f, cy = bp.y() + 0.5f, cz = bp.z() + 0.5f;
                        float hs = 0.5f + pad;
                        KillEffectRenderer.drawBox3D(vc, entry, cx, cy, cz, hs, hs, hs, ar, ag, ab, a);
                    }
                });
                matrices.pop();
            }
        }
    }

    private static void drawEdge(net.minecraft.client.render.VertexConsumer vc, MatrixStack.Entry entry,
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
