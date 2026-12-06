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
            int tRgb = VisualConfig.getExtraColorRgb(VisualConfig.totemPopColorIndex, 0f);
            int tr = (tRgb >> 16) & 0xFF, tg = (tRgb >> 8) & 0xFF, tb = tRgb & 0xFF;
            for (VisualState.TotemPop3D tp : pops) {
                float t = Math.min(1f, (now - tp.timeMs()) / 1100.0f);
                float ease = 1f - (1f - t) * (1f - t);
                int alpha = Math.round(240 * (1f - t));
                if (alpha <= 2) continue;

                float tx = (float) (tp.x() - camPos.x);
                float ty = (float) (tp.y() - camPos.y);
                float tz = (float) (tp.z() - camPos.z);

                KillEffectRenderer.drawBillboard(context, matrices, glowTex, camRot, tx, ty + ease * 0.6f, tz, 1.35f, tr, tg, tb, alpha / 2);

                matrices.push();
                matrices.translate(tx, ty, tz);
                context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                    float r1 = 0.25f + ease * 1.85f;
                    KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, -0.35f + ease * 0.5f, 0f, Math.max(0.05f, r1 - 0.26f), r1, tr, tg, tb, alpha, 32);
                    KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, 0.25f + ease * 0.8f, 0f, Math.max(0.04f, r1 * 0.65f - 0.18f), r1 * 0.65f, 255, 255, 255, alpha, 28);
                    KillEffectRenderer.drawSphere3D(vc, entry, 0f, ease * 1.1f, 0f, 0.20f * (1f - t * 0.45f), 8, 12, tr, tg, tb, alpha);
                });
                matrices.pop();
            }
        }

        // 7. Block Place 3D Animation
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.BLOCK_PLACE_ANIM)) {
            var anims = VisualState.getBlockPlaceAnims();
            if (!anims.isEmpty()) {
                int bRgb = VisualConfig.getExtraColorRgb(VisualConfig.blockPlaceColorIndex, 0f);
                int br = (bRgb >> 16) & 0xFF, bg = (bRgb >> 8) & 0xFF, bb = bRgb & 0xFF;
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
                        KillEffectRenderer.drawBox3D(vc, entry, cx, cy, cz, hs, hs, hs, br, bg, bb, a);
                    }
                });
                matrices.pop();
            }
        }

        // 8. Glowing Loot Aura 3D (strictly line-of-sight, no X-Ray)
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.GLOWING_LOOT) && client.world != null && client.player != null) {
            double maxDistSq = VisualConfig.glowingLootDistPreset == 0 ? 196.0 : (VisualConfig.glowingLootDistPreset == 2 ? 1296.0 : 576.0);
            int lRgb = VisualConfig.getExtraColorRgb(VisualConfig.glowingLootColorIndex, 0f);
            int lr = (lRgb >> 16) & 0xFF, lg = (lRgb >> 8) & 0xFF, lb = lRgb & 0xFF;
            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                for (Entity ent : client.world.getEntities()) {
                    if (!(ent instanceof net.minecraft.entity.ItemEntity ie)) continue;
                    if (ent.squaredDistanceTo(client.player) > maxDistSq) continue;
                    if (!client.player.canSee(ent)) continue;
                    if (VisualConfig.glowingLootRareOnly) {
                        var st = ie.getStack();
                        String p = net.minecraft.registry.Registries.ITEM.getId(st.getItem()).getPath();
                        boolean rare = st.hasEnchantments() || st.isDamageable()
                                || p.contains("diamond") || p.contains("netherite") || p.contains("totem")
                                || p.contains("golden_apple") || p.contains("elytra") || p.contains("shulker") || p.contains("emerald");
                        if (!rare) continue;
                    }
                    float ix = (float) ent.getX();
                    float iy = (float) ent.getY() + 0.04f;
                    float iz = (float) ent.getZ();
                    float pulse = 0.28f + (float) Math.sin(now * 0.005 + ent.getId()) * 0.05f;
                    KillEffectRenderer.drawSoftRing3D(vc, entry, ix, iy, iz, pulse * 0.45f, pulse, lr, lg, lb, 185, 20);
                }
            });
            matrices.pop();
        }

        // 9. Chunk Borders 3D
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.CHUNK_BORDERS_3D) && client.player != null) {
            int cx0 = (client.player.getBlockX() >> 4) << 4;
            int cz0 = (client.player.getBlockZ() >> 4) << 4;
            int cx1 = cx0 + 16, cz1 = cz0 + 16;
            float span = VisualConfig.chunkBordersHeightPreset == 0 ? 12f : (VisualConfig.chunkBordersHeightPreset == 2 ? 32f : 20f);
            float yBot = Math.max(client.world != null ? client.world.getBottomY() : -64, (float) client.player.getY() - span * 0.8f);
            float yTop = (float) client.player.getY() + span;
            float t = 0.018f;
            int cRgb = VisualConfig.getExtraColorRgb(VisualConfig.chunkBordersColorIndex, 0f);
            int cr = (cRgb >> 16) & 0xFF, cg = (cRgb >> 8) & 0xFF, cb = cRgb & 0xFF;

            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                drawEdge(vc, entry, cx0, yBot, cz0, cx0, yTop, cz0, t, cr, cg, cb, 205);
                drawEdge(vc, entry, cx1, yBot, cz0, cx1, yTop, cz0, t, cr, cg, cb, 205);
                drawEdge(vc, entry, cx1, yBot, cz1, cx1, yTop, cz1, t, cr, cg, cb, 205);
                drawEdge(vc, entry, cx0, yBot, cz1, cx0, yTop, cz1, t, cr, cg, cb, 205);
                if (VisualConfig.chunkBordersSubchunks) {
                    int baseSub = Math.max(-64, (int) Math.floor(yBot / 16.0) * 16);
                    for (int hy = baseSub; hy <= yTop; hy += 8) {
                        drawEdge(vc, entry, cx0, hy, cz0, cx1, hy, cz0, t * 0.7f, 251, 191, 36, 130);
                        drawEdge(vc, entry, cx1, hy, cz0, cx1, hy, cz1, t * 0.7f, 251, 191, 36, 130);
                        drawEdge(vc, entry, cx1, hy, cz1, cx0, hy, cz1, t * 0.7f, 251, 191, 36, 130);
                        drawEdge(vc, entry, cx0, hy, cz1, cx0, hy, cz0, t * 0.7f, 251, 191, 36, 130);
                    }
                }
            });
            matrices.pop();
        }

        // 10. Light Level 3D Overlay
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.LIGHT_OVERLAY) && client.world != null && client.player != null) {
            var pPos = client.player.getBlockPos();
            int rad = VisualConfig.lightOverlayRadiusPreset == 0 ? 5 : (VisualConfig.lightOverlayRadiusPreset == 2 ? 9 : 7);
            int maxLight = VisualConfig.lightOverlayMode == 1 ? 7 : 0;
            int loRgb = VisualConfig.getExtraColorRgb(VisualConfig.lightOverlayColorIndex, 0f);
            int lr = (loRgb >> 16) & 0xFF, lg = (loRgb >> 8) & 0xFF, lb = loRgb & 0xFF;

            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                for (int dx = -rad; dx <= rad; dx++) {
                    for (int dz = -rad; dz <= rad; dz++) {
                        for (int dy = -2; dy <= 2; dy++) {
                            var bp = pPos.add(dx, dy, dz);
                            var below = bp.down();
                            if (client.world.getBlockState(bp).isAir()
                                    && client.world.getBlockState(below).isSolidBlock(client.world, below)) {
                                int blockLight = client.world.getLightLevel(net.minecraft.world.LightType.BLOCK, bp);
                                if (blockLight <= maxLight) {
                                    float bx = bp.getX() + 0.5f, by = bp.getY() + 0.025f, bz = bp.getZ() + 0.5f;
                                    KillEffectRenderer.drawQuad(vc, entry,
                                            bx - 0.15f, by, bz - 0.15f,
                                            bx - 0.15f, by, bz + 0.15f,
                                            bx + 0.15f, by, bz + 0.15f,
                                            bx + 0.15f, by, bz - 0.15f,
                                            lr, lg, lb, blockLight == 0 ? 185 : 105);
                                }
                            }
                        }
                    }
                }
            });
            matrices.pop();
        }

        // 11. 3D Graffiti / Hologram Badges
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.GRAFFITI_3D)) {
            var list = VisualState.getGraffitis();
            if (!list.isEmpty()) {
                float gsScale = VisualConfig.graffitiScalePreset == 0 ? 0.018f : (VisualConfig.graffitiScalePreset == 2 ? 0.036f : 0.025f);
                float bbSize = VisualConfig.graffitiScalePreset == 0 ? 0.70f : (VisualConfig.graffitiScalePreset == 2 ? 1.35f : 0.95f);
                for (VisualState.GraffitiSpot gs : list) {
                    float gx = (float) (gs.x() - camPos.x);
                    float gy = (float) (gs.y() - camPos.y);
                    float gz = (float) (gs.z() - camPos.z);
                    int r = (gs.color() >> 16) & 0xFF, g = (gs.color() >> 8) & 0xFF, b = gs.color() & 0xFF;

                    KillEffectRenderer.drawBillboard(context, matrices, glowTex, camRot, gx, gy, gz, bbSize, r, g, b, 130);

                    matrices.push();
                    matrices.translate(gx, gy, gz);
                    matrices.multiply(camRot);
                    matrices.scale(gsScale, -gsScale, gsScale);
                    int tw = client.textRenderer.getWidth(gs.text());
                    client.textRenderer.draw(
                            gs.text(), -tw * 0.5f, -4f, (0xFF << 24) | (gs.color() & 0x00FFFFFF), true,
                            matrices.peek().getPositionMatrix(), context.consumers(),
                            net.minecraft.client.font.TextRenderer.TextLayerType.SEE_THROUGH,
                            0x88090D16, net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE
                    );
                    matrices.pop();
                }
            }
        }

        // 12. 3D Building Shapes Guide
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.BUILDING_SHAPES) && VisualState.getBuildingCenter() != null) {
            var c = VisualState.getBuildingCenter();
            float rad = VisualConfig.getBuildingRadius();
            float bx = (float) (c.getX() + 0.5 - camPos.x);
            float by = (float) (c.getY() + 0.05 - camPos.y);
            float bz = (float) (c.getZ() + 0.5 - camPos.z);
            int sRgb = VisualConfig.getExtraColorRgb(VisualConfig.buildingShapeColorIndex, 0f);
            int sr = (sRgb >> 16) & 0xFF, sg = (sRgb >> 8) & 0xFF, sb = sRgb & 0xFF;
            int shape = VisualConfig.buildingShapeType;

            matrices.push();
            matrices.translate(bx, by, bz);
            if (shape == 2) { // Куб
                float h = rad * 2.0f;
                context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                    float t = 0.025f;
                    drawEdge(vc, entry, -rad, 0f, -rad, rad, 0f, -rad, t, sr, sg, sb, 200);
                    drawEdge(vc, entry, rad, 0f, -rad, rad, 0f, rad, t, sr, sg, sb, 200);
                    drawEdge(vc, entry, rad, 0f, rad, -rad, 0f, rad, t, sr, sg, sb, 200);
                    drawEdge(vc, entry, -rad, 0f, rad, -rad, 0f, -rad, t, sr, sg, sb, 200);
                    drawEdge(vc, entry, -rad, h, -rad, rad, h, -rad, t, sr, sg, sb, 140);
                    drawEdge(vc, entry, rad, h, -rad, rad, h, rad, t, sr, sg, sb, 140);
                    drawEdge(vc, entry, rad, h, rad, -rad, h, rad, t, sr, sg, sb, 140);
                    drawEdge(vc, entry, -rad, h, rad, -rad, h, -rad, t, sr, sg, sb, 140);
                    drawEdge(vc, entry, -rad, 0f, -rad, -rad, h, -rad, t, sr, sg, sb, 170);
                    drawEdge(vc, entry, rad, 0f, -rad, rad, h, -rad, t, sr, sg, sb, 170);
                    drawEdge(vc, entry, rad, 0f, rad, rad, h, rad, t, sr, sg, sb, 170);
                    drawEdge(vc, entry, -rad, 0f, rad, -rad, h, rad, t, sr, sg, sb, 170);
                });
            } else if (shape == 1) { // Цилиндр
                context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                    KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, 0f, 0f, rad - 0.12f, rad + 0.12f, sr, sg, sb, 205, 56);
                    KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, 3.0f, 0f, rad - 0.10f, rad + 0.10f, sr, sg, sb, 150, 56);
                    KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, 6.0f, 0f, rad - 0.10f, rad + 0.10f, sr, sg, sb, 110, 56);
                });
            } else { // Сфера
                context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                    KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, 0f, 0f, rad - 0.12f, rad + 0.12f, sr, sg, sb, 205, 56);
                });
                matrices.multiply(new Quaternionf().rotateX((float) (Math.PI * 0.5)));
                context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                    KillEffectRenderer.drawSoftRing3D(vc, entry, 0f, 0f, 0f, rad - 0.08f, rad + 0.08f, sr, sg, sb, 130, 48);
                });
            }
            matrices.pop();
        }

        // 13. Wavey 3D Cape (3rd person flowing segmented cape)
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.WAVEY_CAPES) && !client.options.getPerspective().isFirstPerson() && client.player != null) {
            float px = (float) (client.player.getX() - camPos.x);
            float py = (float) (client.player.getY() - camPos.y);
            float pz = (float) (client.player.getZ() - camPos.z);
            float bodyYaw = (float) -Math.toRadians(client.player.bodyYaw);
            double speed = Math.hypot(client.player.getVelocity().x, client.player.getVelocity().z);
            float swingTilt = (float) Math.min(0.65, speed * 2.2) + 0.10f;
            float waveAmp = VisualConfig.capeStylePreset == 1 ? 0.018f : (VisualConfig.capeStylePreset == 2 ? 0.065f : 0.04f);
            float waveFreq = VisualConfig.capeStylePreset == 2 ? 0.013f : 0.008f;
            int cRgb = VisualConfig.getExtraColorRgb(VisualConfig.capeColorIndex, 0f);
            int cr = (cRgb >> 16) & 0xFF, cg = (cRgb >> 8) & 0xFF, cb = cRgb & 0xFF;

            matrices.push();
            matrices.translate(px, py + (client.player.isSneaking() ? 1.15f : 1.38f), pz);
            matrices.multiply(new Quaternionf().rotateY(bodyYaw));
            context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(whiteTex), (entry, vc) -> {
                int segs = 6;
                float prevY = 0f, prevZ = -0.14f;
                float halfW = 0.28f;
                for (int s = 1; s <= segs; s++) {
                    float f = s / (float) segs;
                    float wave = (float) Math.sin(now * waveFreq - s * 0.7) * (waveAmp + (float) speed * 0.25f);
                    float nextY = -f * 0.92f;
                    float nextZ = -0.14f - f * swingTilt + wave;
                    int shade = Math.round(255 * (0.75f + 0.25f * (1f - f)));
                    int sr = Math.min(255, (cr * shade) / 255);
                    int sg = Math.min(255, (cg * shade) / 255);
                    int sb = Math.min(255, (cb * shade) / 255);
                    KillEffectRenderer.drawQuad(vc, entry,
                            -halfW, prevY, prevZ,
                            halfW, prevY, prevZ,
                            halfW, nextY, nextZ,
                            -halfW, nextY, nextZ,
                            sr, sg, sb, 235);
                    if (VisualConfig.capeShowStripe && (s == 3 || s == 4)) {
                        KillEffectRenderer.drawQuad(vc, entry,
                                -0.05f, prevY, prevZ - 0.004f,
                                0.05f, prevY, prevZ - 0.004f,
                                0.05f, nextY, nextZ - 0.004f,
                                -0.05f, nextY, nextZ - 0.004f,
                                255, 255, 255, 210);
                    }
                    prevY = nextY;
                    prevZ = nextZ;
                }
            });
            matrices.pop();
        }

        Extra3DPlusRenderer.render(context, client, matrices, camPos, whiteTex, glowTex, now);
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
