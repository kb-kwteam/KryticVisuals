package me.kryticworld.visuals;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class TrailRenderer {
    private static Identifier whiteTex = null;
    private static Identifier glowTex = null;

    private static Identifier getWhiteTex() {
        if (whiteTex != null) return whiteTex;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getTextureManager() == null) return null;
        NativeImage img = new NativeImage(1, 1, false);
        img.setColorArgb(0, 0, 0xFFFFFFFF);
        Identifier id = Identifier.of("kryticvisuals", "trail_white");
        client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "kryticvisuals_trail_white", img));
        whiteTex = id;
        return id;
    }

    private static Identifier getGlowTex() {
        if (glowTex != null) return glowTex;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getTextureManager() == null) return null;
        int sz = 64;
        NativeImage img = new NativeImage(sz, sz, false);
        for (int y = 0; y < sz; y++) {
            for (int x = 0; x < sz; x++) {
                float dx = (x - (sz - 1) * 0.5f) / ((sz - 1) * 0.5f);
                float dy = (y - (sz - 1) * 0.5f) / ((sz - 1) * 0.5f);
                double dist = Math.sqrt(dx * dx + dy * dy);
                int alpha = (int) Math.round(Math.pow(Math.max(0.0, 1.0 - dist), 2.2) * 255.0);
                img.setColorArgb(x, y, (alpha << 24) | 0x00FFFFFF);
            }
        }
        Identifier id = Identifier.of("kryticvisuals", "trail_glow");
        client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "kryticvisuals_trail_glow", img));
        glowTex = id;
        return id;
    }

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null) return;
            Identifier tex = getWhiteTex();
            Identifier gTex = getGlowTex();
            if (tex == null || gTex == null) return;

            Vec3d camPos = context.worldState().cameraRenderState.pos;
            MatrixStack matrices = context.matrices();
            long now = System.currentTimeMillis();

            // 1. Trails (3rd person)
            if (VisualConfig.isEnabled(VisualConfig.ModuleId.TRAILS) && !client.options.getPerspective().isFirstPerson()) {
                Deque<VisualState.TrailPoint> deque = VisualState.getTrailPoints();
                if (deque.size() >= 2) {
                    List<VisualState.TrailPoint> pts = new ArrayList<>(deque);
                    long maxAge = VisualConfig.getTrailsDurationMs();

                    matrices.push();
                    matrices.translate(-camPos.x, -camPos.y, -camPos.z);

                    context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(tex), (entry, vc) -> {
                        int tStyle = VisualConfig.trailsStyle;
                        float ribbonH = 0.78f;
                        float yOff = tStyle == 1 ? 0.14f : 0.22f;
                        for (int i = 0; i < pts.size() - 1; i++) {
                            if (tStyle == 3 && (i % 2 == 1)) continue; // Пунктир
                            VisualState.TrailPoint p1 = pts.get(i);
                            VisualState.TrailPoint p2 = pts.get(i + 1);
                            float a1 = Math.max(0f, 1.0f - (now - p1.timeMs()) / (float) maxAge);
                            float a2 = Math.max(0f, 1.0f - (now - p2.timeMs()) / (float) maxAge);
                            int alpha1 = Math.round(190 * a1);
                            int alpha2 = Math.round(190 * a2);
                            if (alpha1 <= 2 && alpha2 <= 2) continue;

                            float phase1 = (now * 0.0005f) + (i / (float) pts.size());
                            float phase2 = (now * 0.0005f) + ((i + 1) / (float) pts.size());
                            int rgb1 = VisualConfig.getTrailsRgb(phase1);
                            int rgb2 = VisualConfig.getTrailsRgb(phase2);

                            int r1 = (rgb1 >> 16) & 0xFF, g1 = (rgb1 >> 8) & 0xFF, b1 = rgb1 & 0xFF;
                            int r2 = (rgb2 >> 16) & 0xFF, g2 = (rgb2 >> 8) & 0xFF, b2 = rgb2 & 0xFF;

                            float x1 = (float) p1.x(), y1 = (float) p1.y() + yOff, z1 = (float) p1.z();
                            float x2 = (float) p2.x(), y2 = (float) p2.y() + yOff, z2 = (float) p2.z();

                            if (tStyle == 2) { // Сферы (светящиеся ромбы по следу)
                                if (i % 2 == 0) {
                                    float sr = 0.09f * a1;
                                    KillEffectRenderer.drawSphere3D(vc, entry, x1, y1 + 0.35f, z1, sr, 6, 8, r1, g1, b1, alpha1);
                                }
                                continue;
                            }

                            if (tStyle == 1) { // Неон-линия (яркое ядро + мягкий ореол)
                                float hCore = 0.06f;
                                float hGlow = 0.18f;
                                drawQuad(vc, entry, x1, y1, z1, x1, y1 + hCore, z1, x2, y2 + hCore, z2, x2, y2, z2, 255, 255, 255, alpha1);
                                drawQuad(vc, entry, x1, y1 - hGlow * 0.4f, z1, x1, y1 + hGlow, z1, x2, y2 + hGlow, z2, x2, y2 - hGlow * 0.4f, z2, r1, g1, b1, alpha1 / 2);
                                continue;
                            }

                            // 0: Лента (яркая нижняя кромка + плавный верх) и 3: Пунктир
                            vc.vertex(entry, x1, y1, z1).color(r1, g1, b1, alpha1).texture(0.5f, 0.5f)
                                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
                            vc.vertex(entry, x1, y1 + ribbonH, z1).color(r1, g1, b1, alpha1 / 4).texture(0.5f, 0.5f)
                                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
                            vc.vertex(entry, x2, y2 + ribbonH, z2).color(r2, g2, b2, alpha2 / 4).texture(0.5f, 0.5f)
                                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
                            vc.vertex(entry, x2, y2, z2).color(r2, g2, b2, alpha2).texture(0.5f, 0.5f)
                                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);

                            vc.vertex(entry, x2, y2, z2).color(r2, g2, b2, alpha2).texture(0.5f, 0.5f)
                                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
                            vc.vertex(entry, x2, y2 + ribbonH, z2).color(r2, g2, b2, alpha2 / 4).texture(0.5f, 0.5f)
                                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
                            vc.vertex(entry, x1, y1 + ribbonH, z1).color(r1, g1, b1, alpha1 / 4).texture(0.5f, 0.5f)
                                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
                            vc.vertex(entry, x1, y1, z1).color(r1, g1, b1, alpha1).texture(0.5f, 0.5f)
                                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
                        }
                    });

                    matrices.pop();
                }
            }

            // 2. Jump Circles (0: Кольцо, 1: Двойное, 2: Звезда, 3: Волна)
            if (VisualConfig.isEnabled(VisualConfig.ModuleId.JUMP_CIRCLES)) {
                Deque<VisualState.JumpCircle> circles = VisualState.getJumpCircles();
                if (!circles.isEmpty()) {
                    List<VisualState.JumpCircle> list = new ArrayList<>(circles);
                    matrices.push();
                    matrices.translate(-camPos.x, -camPos.y, -camPos.z);
                    context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(tex), (entry, vc) -> {
                        int jStyle = VisualConfig.jumpCirclesStyle;
                        int segs = jStyle == 2 ? 12 : 40;
                        for (VisualState.JumpCircle jc : list) {
                            float rawT = Math.min(1f, (now - jc.timeMs()) / 950.0f);
                            float easeT = 1.0f - (float) Math.pow(1.0f - rawT, 3); // smooth ease-out cubic
                            int alpha = Math.round(215 * (1.0f - rawT));
                            if (alpha <= 2) continue;

                            float cx = (float) jc.x();
                            float cy = (float) jc.y();
                            float cz = (float) jc.z();

                            if (jStyle == 3) { // Волна (3 кольца)
                                for (int w = 0; w < 3; w++) {
                                    float wt = Math.max(0f, easeT - w * 0.14f);
                                    if (wt <= 0f) continue;
                                    float rOut = 0.2f + wt * 1.25f;
                                    float rIn = Math.max(0.04f, rOut - 0.08f);
                                    int wa = Math.round(alpha * (1f - w * 0.25f));
                                    drawColoredRing3D(vc, entry, cx, cy, cz, rIn, rOut, wa, segs, now);
                                }
                                continue;
                            }

                            if (jStyle == 2) { // Звезда (вращающийся 6-конечный контур)
                                float rot = rawT * 1.8f;
                                float outerR = 0.35f + easeT * 1.15f;
                                float innerR = outerR * 0.56f;
                                for (int i = 0; i < 12; i++) {
                                    double a1 = rot + (i * Math.PI / 6.0);
                                    double a2 = rot + ((i + 1) * Math.PI / 6.0);
                                    float rad1 = (i % 2 == 0) ? outerR : innerR;
                                    float rad2 = ((i + 1) % 2 == 0) ? outerR : innerR;
                                    int rgb = VisualConfig.getJumpCircleRgb((now * 0.0006f) + (i / 12.0f));
                                    int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
                                    float x1 = cx + (float) Math.cos(a1) * rad1, z1 = cz + (float) Math.sin(a1) * rad1;
                                    float x2 = cx + (float) Math.cos(a2) * rad2, z2 = cz + (float) Math.sin(a2) * rad2;
                                    drawQuad(vc, entry, x1, cy, z1, x1, cy + 0.08f, z1, x2, cy + 0.08f, z2, x2, cy, z2, r, g, b, alpha);
                                }
                                continue;
                            }

                            float outerR = 0.25f + easeT * 1.22f;
                            float innerR = Math.max(0.05f, outerR - 0.14f * (1.0f - rawT * 0.35f));
                            drawColoredRing3D(vc, entry, cx, cy, cz, innerR, outerR, alpha, segs, now);

                            if (jStyle == 1) { // Двойное (внутреннее кольцо)
                                float r2Out = 0.15f + easeT * 0.78f;
                                float r2In = Math.max(0.03f, r2Out - 0.08f);
                                drawColoredRing3D(vc, entry, cx, cy + 0.01f, cz, r2In, r2Out, alpha, segs, now + 400L);
                            }
                        }
                    });
                    matrices.pop();
                }
            }

            // 3. Throwables + Bow / Trident Trajectory
            if (VisualConfig.isEnabled(VisualConfig.ModuleId.THROWABLES)) {
                var stack = client.player.getMainHandStack();
                boolean isThrowable = stack.isOf(net.minecraft.item.Items.ENDER_PEARL)
                        || stack.isOf(net.minecraft.item.Items.SNOWBALL)
                        || stack.isOf(net.minecraft.item.Items.EGG)
                        || stack.isOf(net.minecraft.item.Items.EXPERIENCE_BOTTLE)
                        || stack.isOf(net.minecraft.item.Items.SPLASH_POTION)
                        || stack.isOf(net.minecraft.item.Items.LINGERING_POTION);
                boolean isBow = stack.isOf(net.minecraft.item.Items.BOW) && client.player.isUsingItem();
                boolean isTrident = stack.isOf(net.minecraft.item.Items.TRIDENT) && client.player.isUsingItem();

                if (isThrowable || isBow || isTrident) {
                    float yawRad = (float) Math.toRadians(client.player.getYaw());
                    float pitchRad = (float) Math.toRadians(client.player.getPitch());
                    double px = client.player.getX() - Math.cos(yawRad) * 0.16;
                    double py = client.player.getEyeY() - 0.1;
                    double pz = client.player.getZ() - Math.sin(yawRad) * 0.16;

                    double speed = 1.5;
                    double grav = 0.03;
                    if (isBow) {
                        int useTicks = client.player.getItemUseTime();
                        float f = useTicks / 20.0f;
                        float power = Math.min(1.0f, (f * f + f * 2.0f) / 3.0f);
                        speed = Math.max(0.4, power * 3.0);
                        grav = 0.05;
                    } else if (isTrident) {
                        speed = 2.5;
                        grav = 0.05;
                    }

                    double vx = -Math.sin(yawRad) * Math.cos(pitchRad) * speed;
                    double vy = -Math.sin(pitchRad) * speed;
                    double vz = Math.cos(yawRad) * Math.cos(pitchRad) * speed;

                    int rgb = VisualConfig.getExtraColorRgb(VisualConfig.throwablesColorIndex, 0f);
                    int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
                    final double fGrav = grav;

                    matrices.push();
                    matrices.translate(-camPos.x, -camPos.y, -camPos.z);
                    context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(tex), (entry, vc) -> {
                        double cx = px, cy = py, cz = pz;
                        double cvx = vx, cvy = vy, cvz = vz;
                        for (int step = 0; step < 65; step++) {
                            double nx = cx + cvx;
                            double ny = cy + cvy;
                            double nz = cz + cvz;
                            cvx *= 0.99; cvy = cvy * 0.99 - fGrav; cvz *= 0.99;

                            float w = 0.035f;
                            int a = Math.max(25, 200 - step * 3);
                            vc.vertex(entry, (float) cx, (float) cy - w, (float) cz).color(r, g, b, a).texture(0.5f, 0.5f)
                                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
                            vc.vertex(entry, (float) cx, (float) cy + w, (float) cz).color(r, g, b, a).texture(0.5f, 0.5f)
                                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
                            vc.vertex(entry, (float) nx, (float) ny + w, (float) nz).color(r, g, b, a).texture(0.5f, 0.5f)
                                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
                            vc.vertex(entry, (float) nx, (float) ny - w, (float) nz).color(r, g, b, a).texture(0.5f, 0.5f)
                                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);

                            cx = nx; cy = ny; cz = nz;
                            if (client.world != null && !client.world.getBlockState(net.minecraft.util.math.BlockPos.ofFloored(cx, cy, cz)).isAir()) {
                                if (VisualConfig.throwablesLanding) {
                                    float lx = (float) cx, ly = (float) cy + 0.05f, lz = (float) cz;
                                    float pulse = 0.35f + (float) Math.sin(now * 0.008) * 0.06f;
                                    KillEffectRenderer.drawSoftRing3D(vc, entry, lx, ly, lz, pulse * 0.45f, pulse, r, g, b, 235, 24);
                                    KillEffectRenderer.drawSphere3D(vc, entry, lx, ly + 0.08f, lz, 0.11f, 6, 8, r, g, b, 240);
                                }
                                break;
                            }
                        }
                    });
                    matrices.pop();
                }
            }

            // 4. Floating 3D Lyrics Orbiting Around Player
            if (VisualConfig.isEnabled(VisualConfig.ModuleId.LYRICS_ORBIT) && MediaLyricsManager.isPlaying()) {
                List<String> lines = MediaLyricsManager.getOrbitingLines();
                if (!lines.isEmpty()) {
                    double px = client.player.getX();
                    double py = client.player.getY() + 1.15;
                    double pz = client.player.getZ();
                    var camRot = context.worldState().cameraRenderState.orientation;
                    int accent = VisualConfig.getAccentColor();

                    for (int i = 0; i < lines.size(); i++) {
                        String line = lines.get(i);
                        double spd = VisualConfig.lyricsOrbitSpeedPreset == 0 ? 0.00045 : (VisualConfig.lyricsOrbitSpeedPreset == 2 ? 0.00115 : 0.00075);
                        double angle = (now * spd) + (i * (2.0 * Math.PI / lines.size()));
                        double radius = 1.65;
                        double lx = px + Math.cos(angle) * radius;
                        double ly = py + Math.sin(now * 0.002 + i) * 0.18 + (i == 0 ? 0.35 : -0.15 * i);
                        double lz = pz + Math.sin(angle) * radius;

                        matrices.push();
                        matrices.translate(lx - camPos.x, ly - camPos.y, lz - camPos.z);
                        matrices.multiply(camRot);
                        float sc = i == 0 ? -0.022f : -0.017f;
                        matrices.scale(-sc, sc, 0.02f);

                        int tw = client.textRenderer.getWidth(line);
                        int col = i == 0 ? (0xFF000000 | (accent & 0x00FFFFFF)) : 0xDDE4E4E7;
                        client.textRenderer.draw(
                                line, -tw * 0.5f, 0f, col, false,
                                matrices.peek().getPositionMatrix(), context.consumers(),
                                net.minecraft.client.font.TextRenderer.TextLayerType.SEE_THROUGH,
                                0x88111217, LightmapTextureManager.MAX_LIGHT_COORDINATE
                        );
                        matrices.pop();
                    }
                }
            }

            // 5. 3D Waypoints (incl. Auto Death Waypoint)
            boolean showWps = VisualConfig.isEnabled(VisualConfig.ModuleId.WAYPOINTS);
            boolean showDeathWp = VisualConfig.isEnabled(VisualConfig.ModuleId.AUTO_DEATH_WP);
            if ((showWps || showDeathWp) && client.world != null) {
                String curDim = client.world.getRegistryKey().getValue().getPath();
                var camRot = context.worldState().cameraRenderState.orientation;
                for (VisualState.Waypoint wp : VisualState.getWaypoints()) {
                    if (!showWps && !"Смерть".equals(wp.name())) continue;
                    if (!curDim.equals(wp.dim())) continue;
                    double dx = wp.x() - camPos.x;
                    double dy = wp.y() - camPos.y;
                    double dz = wp.z() - camPos.z;
                    double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (dist < 2.0) continue;

                    double clamp = dist > 55.0 ? (55.0 / dist) : 1.0;
                    double rx = dx * clamp, ry = dy * clamp, rz = dz * clamp;
                    float scale = (float) Math.max(0.022, Math.min(0.08, dist * clamp * 0.0032));

                    String label = wp.name() + " • " + Math.round(dist) + "m";
                    int tw = client.textRenderer.getWidth(label);

                    matrices.push();
                    matrices.translate(rx, ry, rz);
                    matrices.multiply(camRot);
                    matrices.scale(scale, -scale, scale);
                    client.textRenderer.draw(
                            label, -tw * 0.5f, 0f, wp.color(), false,
                            matrices.peek().getPositionMatrix(), context.consumers(),
                            net.minecraft.client.font.TextRenderer.TextLayerType.SEE_THROUGH,
                            0x99111217, LightmapTextureManager.MAX_LIGHT_COORDINATE
                    );
                    matrices.pop();
                }
            }

            // 6. Block Fill (Translucent highlight on targeted block)
            if (VisualConfig.isEnabled(VisualConfig.ModuleId.BLOCK_FILL)
                    && client.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult bhr
                    && bhr.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK) {
                var pos = bhr.getBlockPos();
                int rgb = VisualConfig.getBlockOverlayArgb();
                int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
                int a = VisualConfig.blockFillAlphaPreset == 0 ? 32 : (VisualConfig.blockFillAlphaPreset == 2 ? 92 : 58);
                float x1 = pos.getX() - 0.002f, y1 = pos.getY() - 0.002f, z1 = pos.getZ() - 0.002f;
                float x2 = pos.getX() + 1.002f, y2 = pos.getY() + 1.002f, z2 = pos.getZ() + 1.002f;

                matrices.push();
                matrices.translate(-camPos.x, -camPos.y, -camPos.z);
                context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucentEmissive(tex), (entry, vc) -> {
                    drawQuad(vc, entry, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, r, g, b, a); // top
                    drawQuad(vc, entry, x1, y1, z2, x1, y1, z1, x2, y1, z1, x2, y1, z2, r, g, b, a); // bottom
                    drawQuad(vc, entry, x1, y1, z1, x1, y2, z1, x2, y2, z1, x2, y1, z1, r, g, b, a); // north
                    drawQuad(vc, entry, x2, y1, z2, x2, y2, z2, x1, y2, z2, x1, y1, z2, r, g, b, a); // south
                    drawQuad(vc, entry, x1, y1, z2, x1, y2, z2, x1, y2, z1, x1, y1, z1, r, g, b, a); // west
                    drawQuad(vc, entry, x2, y1, z1, x2, y2, z1, x2, y2, z2, x2, y1, z2, r, g, b, a); // east
                });
                matrices.pop();
            }

            // 7. Floating Damage Popups
            if (VisualConfig.isEnabled(VisualConfig.ModuleId.DAMAGE_POPUPS)) {
                var popups = VisualState.getDamagePopups();
                if (!popups.isEmpty()) {
                    var camRot = context.worldState().cameraRenderState.orientation;
                    for (VisualState.DamagePopup dp : popups) {
                        float t = Math.min(1f, (now - dp.timeMs()) / 950.0f);
                        int alpha = Math.max(8, Math.round(255 * (1.0f - t)));
                        String txt = String.format("-%.1f", dp.amount());
                        int tw = client.textRenderer.getWidth(txt);

                        matrices.push();
                        matrices.translate(dp.x() - camPos.x, dp.y() + t * 0.75 - camPos.y, dp.z() - camPos.z);
                        matrices.multiply(camRot);
                        float dScale = VisualConfig.damagePopupsScalePreset == 0 ? 0.020f : (VisualConfig.damagePopupsScalePreset == 2 ? 0.038f : 0.028f);
                        matrices.scale(dScale, -dScale, dScale);
                        client.textRenderer.draw(
                                txt, -tw * 0.5f, 0f, (alpha << 24) | 0xEF4444, true,
                                matrices.peek().getPositionMatrix(), context.consumers(),
                                net.minecraft.client.font.TextRenderer.TextLayerType.SEE_THROUGH,
                                0, LightmapTextureManager.MAX_LIGHT_COORDINATE
                        );
                        matrices.pop();
                    }
                }
            }

            // 8. 3D Kill Effects (0: 3D Салют, 1: Под землю, 2: Душа, 3: Шахид, 4: Молния, 5: Чёрная дыра)
            KillEffectRenderer.render(context, matrices, camPos, tex, gTex, now);

            // 9. Extra 3D Visuals (Target ESP, Hit Shockwave, Projectile Trails, 3D Aura, 3D Hitboxes)
            Extra3DRenderer.render(context, client, matrices, camPos, tex, gTex, now);
        });
    }

    private static void drawQuad(net.minecraft.client.render.VertexConsumer vc, net.minecraft.client.util.math.MatrixStack.Entry entry,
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

    private static void drawColoredRing3D(net.minecraft.client.render.VertexConsumer vc, net.minecraft.client.util.math.MatrixStack.Entry entry,
                                          float cx, float cy, float cz, float innerR, float outerR, int alpha, int segs, long nowMs) {
        for (int i = 0; i < segs; i++) {
            double a1 = (i * 2.0 * Math.PI) / segs;
            double a2 = ((i + 1) * 2.0 * Math.PI) / segs;
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float c2 = (float) Math.cos(a2), s2 = (float) Math.sin(a2);
            int rgb = VisualConfig.getJumpCircleRgb((nowMs * 0.0006f) + (i / (float) segs));
            int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;

            vc.vertex(entry, cx + c1 * innerR, cy, cz + s1 * innerR).color(r, g, b, alpha / 3).texture(0.5f, 0.5f)
                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
            vc.vertex(entry, cx + c1 * outerR, cy, cz + s1 * outerR).color(r, g, b, alpha).texture(0.5f, 0.5f)
                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
            vc.vertex(entry, cx + c2 * outerR, cy, cz + s2 * outerR).color(r, g, b, alpha).texture(0.5f, 0.5f)
                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
            vc.vertex(entry, cx + c2 * innerR, cy, cz + s2 * innerR).color(r, g, b, alpha / 3).texture(0.5f, 0.5f)
                    .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0f, 1f, 0f);
        }
    }
}
