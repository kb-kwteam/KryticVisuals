package me.kryticworld.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

public class VisualState {
    // ─── CPS Tracker ────────────────────────────────────────────────────
    private static final Deque<Long> leftClicks = new ArrayDeque<>();
    private static final Deque<Long> rightClicks = new ArrayDeque<>();

    public static void recordClick(int button) {
        long now = System.currentTimeMillis();
        if (button == 0) leftClicks.addLast(now);
        else if (button == 1) rightClicks.addLast(now);
    }

    public static int getLeftCps() {
        return pruneAndCount(leftClicks);
    }

    public static int getRightCps() {
        return pruneAndCount(rightClicks);
    }

    private static int pruneAndCount(Deque<Long> deque) {
        long cutoff = System.currentTimeMillis() - 1000L;
        while (!deque.isEmpty() && deque.peekFirst() < cutoff) {
            deque.pollFirst();
        }
        return deque.size();
    }

    // ─── Target HUD Tracker ─────────────────────────────────────────────
    private static WeakReference<LivingEntity> lastTarget = new WeakReference<>(null);
    private static long lastHitTimeMs = 0L;

    public static void setLastTarget(Entity target) {
        if (target instanceof LivingEntity living) {
            lastTarget = new WeakReference<>(living);
            lastHitTimeMs = System.currentTimeMillis();
        }
    }

    public static LivingEntity getActiveTarget(MinecraftClient client) {
        if (client.crosshairTarget instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity living && living.isAlive()) {
            lastTarget = new WeakReference<>(living);
            lastHitTimeMs = System.currentTimeMillis();
            return living;
        }
        LivingEntity prev = lastTarget.get();
        if (prev != null && prev.isAlive() && !prev.isRemoved() && System.currentTimeMillis() - lastHitTimeMs <= 3500L) {
            return prev;
        }
        if (client.currentScreen instanceof ChatScreen && VisualConfig.targetAlwaysInChat) {
            return client.player;
        }
        return null;
    }

    // ─── TPS Tracker ────────────────────────────────────────────────────
    private static long lastWorldTimeNanos = -1L;
    private static long lastWorldTimeTicks = -1L;
    private static double estimatedTps = 20.0;

    public static void onWorldTimePacket(long worldTime) {
        long now = System.nanoTime();
        if (lastWorldTimeNanos > 0 && lastWorldTimeTicks >= 0) {
            long dtNanos = now - lastWorldTimeNanos;
            long dTicks = worldTime - lastWorldTimeTicks;
            if (dtNanos > 150_000_000L && dTicks > 0 && dTicks < 200) {
                double instantTps = Math.min(20.0, dTicks / (dtNanos / 1_000_000_000.0));
                estimatedTps = estimatedTps * 0.65 + instantTps * 0.35;
                lastWorldTimeNanos = now;
                lastWorldTimeTicks = worldTime;
                return;
            }
        }
        lastWorldTimeNanos = now;
        lastWorldTimeTicks = worldTime;
    }

    public static double getEstimatedTps() {
        return Math.max(0.0, Math.min(20.0, estimatedTps));
    }

    // ─── Session Timer & Death Coords ───────────────────────────────────
    private static long sessionStartMs = System.currentTimeMillis();
    private static boolean wasDead = false;
    private static boolean inWorld = false;

    public static void onClientTick(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            inWorld = false;
            wasDead = false;
            lastWorldTimeNanos = -1L;
            return;
        }
        if (!inWorld) {
            inWorld = true;
            sessionStartMs = System.currentTimeMillis();
            estimatedTps = 20.0;
            comboCount = 0;
            showToast("KryticVisuals • Профиль: " + VisualConfig.getProfileName());
        }

        // Reset combo if player takes damage or 5 seconds pass
        if (client.player.hurtTime > 0 || (comboCount > 0 && System.currentTimeMillis() - lastComboHitMs > 5000L)) {
            comboCount = 0;
        }

        // Death coords + Death Waypoint
        boolean dead = client.player.isDead();
        if (dead && !wasDead) {
            if (VisualConfig.isEnabled(VisualConfig.ModuleId.DEATH_COORDS)) {
                int x = (int) Math.floor(client.player.getX());
                int y = (int) Math.floor(client.player.getY());
                int z = (int) Math.floor(client.player.getZ());
                String dim = client.world.getRegistryKey().getValue().getPath();
                client.inGameHud.getChatHud().addMessage(Text.literal(
                        "§6[KryticVisuals] §fКоординаты смерти: §e" + x + ", " + y + ", " + z + " §7(" + dim + ")"
                ));
            }
            if (VisualConfig.isEnabled(VisualConfig.ModuleId.WAYPOINTS)
                    || VisualConfig.isEnabled(VisualConfig.ModuleId.AUTO_DEATH_WP)) {
                String dim = client.world.getRegistryKey().getValue().getPath();
                waypoints.removeIf(w -> "Смерть".equals(w.name()));
                waypoints.add(new Waypoint("Смерть", client.player.getX(), client.player.getY() + 1.0, client.player.getZ(), dim, 0xFFEF4444));
                if (VisualConfig.isEnabled(VisualConfig.ModuleId.AUTO_DEATH_WP)) {
                    showToast("Метка смерти сохранена");
                }
            }
            sessionDeaths++;
        }
        wasDead = dead;

        // Auto Sprint (legit forward sprint)
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.AUTO_SPRINT)
                && client.currentScreen == null
                && client.options.forwardKey.isPressed()
                && !client.player.isSneaking()
                && !client.player.isUsingItem()
                && !client.player.horizontalCollision) {
            client.player.setSprinting(true);
        }

        // Trails recording
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.TRAILS)) {
            recordTrailPoint(client.player.getX(), client.player.getY(), client.player.getZ());
        } else if (!trailPoints.isEmpty()) {
            trailPoints.clear();
        }

        // Jump Circles recording
        boolean onGround = client.player.isOnGround();
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.JUMP_CIRCLES)) {
            if (wasOnGround && !onGround && client.player.getVelocity().y > 0.12) {
                jumpCircles.addLast(new JumpCircle(client.player.getX(), client.player.getY() + 0.02, client.player.getZ(), System.currentTimeMillis()));
            }
        } else if (!jumpCircles.isEmpty()) {
            jumpCircles.clear();
        }
        wasOnGround = onGround;

        // FPS & Ping Graph + BPS sampling
        long nowMs = System.currentTimeMillis();
        if (nowMs - lastFpsSampleMs >= 100L) {
            lastFpsSampleMs = nowMs;
            fpsHistory[fpsWriteIdx] = Math.max(0, client.getCurrentFps());
            fpsWriteIdx = (fpsWriteIdx + 1) % fpsHistory.length;

            int ping = 0;
            if (client.getNetworkHandler() != null) {
                var entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
                if (entry != null) ping = entry.getLatency();
            }
            pingHistory[pingWriteIdx] = Math.max(0, ping);
            pingWriteIdx = (pingWriteIdx + 1) % pingHistory.length;
        }

        double dx = client.player.getX() - client.player.lastX;
        double dz = client.player.getZ() - client.player.lastZ;
        currentBps = Math.sqrt(dx * dx + dz * dz) * 20.0;

        // Toggle Sneak
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.TOGGLE_SNEAK) && client.currentScreen == null) {
            boolean physDown = client.options.sneakKey.wasPressed();
            if (physDown) {
                sneakToggled = !sneakToggled;
            }
            if (sneakToggled) {
                client.options.sneakKey.setPressed(true);
            }
        } else {
            sneakToggled = false;
        }

        // Ambient Particles (Snowflakes / Sparks)
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.AMBIENT_PARTS)) {
            var pType = (nowMs / 100) % 2 == 0
                    ? net.minecraft.particle.ParticleTypes.SNOWFLAKE
                    : net.minecraft.particle.ParticleTypes.END_ROD;
            double px = client.player.getX() + (Math.random() - 0.5) * 14.0;
            double py = client.player.getY() + 1.5 + Math.random() * 5.0;
            double pz = client.player.getZ() + (Math.random() - 0.5) * 14.0;
            client.world.addParticleClient(pType, px, py, pz, 0.0, -0.03, 0.0);
        }

        // Damage Popups & Kill Effect tracking
        updateCombatVisuals(client);

        // Remember current server for Auto Reconnect
        if (client.getCurrentServerEntry() != null) {
            lastServerInfo = client.getCurrentServerEntry();
        }
        updatePickupLogger(client, nowMs);
        updateCooldownAlerts(client);
        updateEnvironmentAndMotion(client, nowMs);
    }

    public static String getSessionDurationFormatted() {
        long sec = Math.max(0L, (System.currentTimeMillis() - sessionStartMs) / 1000L);
        long h = sec / 3600L;
        long m = (sec % 3600L) / 60L;
        long s = sec % 60L;
        if (h > 0) return String.format("%d:%02d:%02d", h, m, s);
        return String.format("%02d:%02d", m, s);
    }

    // ─── Smooth Zoom ────────────────────────────────────────────────────
    private static float zoomScrollMultiplier = -1f;
    private static float smoothedFovFactor = 1.0f;
    private static long lastFrameNanos = System.nanoTime();

    public static boolean isZoomActive(MinecraftClient client) {
        return VisualConfig.isEnabled(VisualConfig.ModuleId.ZOOM)
                && KryticVisualsClient.isZoomKeyPressed()
                && client.currentScreen == null;
    }

    public static void onZoomScroll(double vertical) {
        if (zoomScrollMultiplier < 0f) {
            zoomScrollMultiplier = VisualConfig.getZoomMultiplier();
        }
        if (vertical > 0) {
            zoomScrollMultiplier = Math.max(0.08f, zoomScrollMultiplier * 0.82f);
        } else if (vertical < 0) {
            zoomScrollMultiplier = Math.min(0.85f, zoomScrollMultiplier / 0.82f);
        }
    }

    public static void resetZoomScroll() {
        zoomScrollMultiplier = -1f;
    }

    public static float getZoomFovFactor(MinecraftClient client) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrameNanos) / 1_000_000_000.0f);
        lastFrameNanos = now;

        boolean active = isZoomActive(client);
        float target = active
                ? (zoomScrollMultiplier > 0f ? zoomScrollMultiplier : VisualConfig.getZoomMultiplier())
                : 1.0f;
        if (!active) zoomScrollMultiplier = -1f;

        if (!VisualConfig.zoomSmooth) {
            smoothedFovFactor = target;
        } else {
            float speed = Math.min(1.0f, dt * 14.0f);
            smoothedFovFactor += (target - smoothedFovFactor) * speed;
        }
        return smoothedFovFactor;
    }

    // ─── Cooldowns Duration Cache ───────────────────────────────────────
    private static final Map<Identifier, Integer> cooldownTotalTicks = new HashMap<>();

    public static void recordCooldown(Identifier group, int durationTicks) {
        if (group != null && durationTicks > 0) {
            cooldownTotalTicks.put(group, durationTicks);
        }
    }

    public static String formatCooldownRemaining(Identifier group, float progress) {
        Integer total = cooldownTotalTicks.get(group);
        if (total != null && total > 0) {
            float sec = (total * progress) / 20.0f;
            return sec >= 10.0f ? String.format("%.0fs", sec) : String.format("%.1fs", sec);
        }
        return Math.round(progress * 100) + "%";
    }

    // ─── Combo Counter ──────────────────────────────────────────────────
    private static int comboCount = 0;
    private static long lastComboHitMs = 0L;

    public static void recordComboHit(Entity target) {
        if (target instanceof LivingEntity) {
            long now = System.currentTimeMillis();
            if (now - lastComboHitMs > 5000L) comboCount = 0;
            comboCount++;
            lastComboHitMs = now;
        }
    }

    public static int getComboCount() {
        if (comboCount > 0 && System.currentTimeMillis() - lastComboHitMs > 5000L) {
            comboCount = 0;
        }
        return comboCount;
    }

    // ─── Toast Notifications ────────────────────────────────────────────
    private static String toastMessage = "";
    private static long toastExpireMs = 0L;

    public static void showToast(String msg) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.TOASTS)) return;
        toastMessage = msg;
        toastExpireMs = System.currentTimeMillis() + 2600L;
    }

    public static String getActiveToast() {
        if (toastMessage.isEmpty() || System.currentTimeMillis() > toastExpireMs) return null;
        return toastMessage;
    }

    public static float getToastAlpha() {
        long rem = toastExpireMs - System.currentTimeMillis();
        if (rem <= 0) return 0f;
        if (rem < 400L) return rem / 400.0f;
        return 1.0f;
    }

    // ─── Freelook (360° Camera) ─────────────────────────────────────────
    private static boolean freelookActive = false;
    private static float freelookYaw = 0f;
    private static float freelookPitch = 0f;
    private static net.minecraft.client.option.Perspective savedPerspective = null;

    public static void setFreelookActive(MinecraftClient client, boolean active) {
        if (active == freelookActive) return;
        freelookActive = active;
        if (active && client.player != null) {
            freelookYaw = client.player.getYaw();
            freelookPitch = client.player.getPitch();
            savedPerspective = client.options.getPerspective();
            if (savedPerspective.isFirstPerson()) {
                client.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
            }
        } else if (!active && savedPerspective != null) {
            client.options.setPerspective(savedPerspective);
            savedPerspective = null;
        }
    }

    public static boolean isFreelookActive(MinecraftClient client) {
        return freelookActive && client != null && client.player != null && VisualConfig.isEnabled(VisualConfig.ModuleId.FREELOOK);
    }

    public static void updateFreelook(double cursorDeltaX, double cursorDeltaY) {
        freelookYaw += (float) (cursorDeltaX * 0.15);
        freelookPitch = Math.max(-90.0f, Math.min(90.0f, freelookPitch + (float) (cursorDeltaY * 0.15)));
    }

    public static float getFreelookYaw() {
        return freelookYaw;
    }

    public static float getFreelookPitch() {
        return freelookPitch;
    }

    // ─── Trails (3D Player Ribbon) ──────────────────────────────────────
    public record TrailPoint(double x, double y, double z, long timeMs) {}
    private static final Deque<TrailPoint> trailPoints = new ArrayDeque<>();

    public static void recordTrailPoint(double x, double y, double z) {
        long now = System.currentTimeMillis();
        TrailPoint last = trailPoints.peekLast();
        if (last == null || ((x - last.x) * (x - last.x) + (y - last.y) * (y - last.y) + (z - last.z) * (z - last.z)) > 0.015) {
            trailPoints.addLast(new TrailPoint(x, y, z, now));
        }
        long maxAge = VisualConfig.getTrailsDurationMs();
        while (!trailPoints.isEmpty() && now - trailPoints.peekFirst().timeMs > maxAge) {
            trailPoints.pollFirst();
        }
    }

    public static Deque<TrailPoint> getTrailPoints() {
        long now = System.currentTimeMillis();
        long maxAge = VisualConfig.getTrailsDurationMs();
        while (!trailPoints.isEmpty() && now - trailPoints.peekFirst().timeMs > maxAge) {
            trailPoints.pollFirst();
        }
        return trailPoints;
    }

    // ─── Jump Circles ───────────────────────────────────────────────────
    public record JumpCircle(double x, double y, double z, long timeMs) {}
    private static final Deque<JumpCircle> jumpCircles = new ArrayDeque<>();
    private static boolean wasOnGround = true;

    public static Deque<JumpCircle> getJumpCircles() {
        long now = System.currentTimeMillis();
        while (!jumpCircles.isEmpty() && now - jumpCircles.peekFirst().timeMs > 950L) {
            jumpCircles.pollFirst();
        }
        return jumpCircles;
    }

    // ─── FPS Graph History ──────────────────────────────────────────────
    private static final int[] fpsHistory = new int[48];
    private static int fpsWriteIdx = 0;
    private static long lastFpsSampleMs = 0L;

    public static int[] getFpsSamplesOrdered() {
        int[] out = new int[fpsHistory.length];
        for (int i = 0; i < fpsHistory.length; i++) {
            out[i] = fpsHistory[(fpsWriteIdx + i) % fpsHistory.length];
        }
        return out;
    }

    // ─── Borderless Fullscreen ──────────────────────────────────────────
    private static boolean appliedBorderless = false;
    private static int savedWinX = 100, savedWinY = 100, savedWinW = 1280, savedWinH = 720;

    public static void updateBorderless(MinecraftClient client) {
        if (client == null || client.getWindow() == null) return;
        boolean want = VisualConfig.isEnabled(VisualConfig.ModuleId.BORDERLESS);
        if (want == appliedBorderless) return;
        if (client.options.getFullscreen().getValue()) return;

        long handle = client.getWindow().getHandle();
        if (handle == 0L) return;
        appliedBorderless = want;

        if (want) {
            int[] x = new int[1], y = new int[1], w = new int[1], h = new int[1];
            org.lwjgl.glfw.GLFW.glfwGetWindowPos(handle, x, y);
            org.lwjgl.glfw.GLFW.glfwGetWindowSize(handle, w, h);
            savedWinX = x[0]; savedWinY = y[0]; savedWinW = Math.max(640, w[0]); savedWinH = Math.max(480, h[0]);
            long monitor = org.lwjgl.glfw.GLFW.glfwGetPrimaryMonitor();
            org.lwjgl.glfw.GLFWVidMode mode = monitor != 0L ? org.lwjgl.glfw.GLFW.glfwGetVideoMode(monitor) : null;
            if (mode != null) {
                org.lwjgl.glfw.GLFW.glfwSetWindowAttrib(handle, org.lwjgl.glfw.GLFW.GLFW_DECORATED, org.lwjgl.glfw.GLFW.GLFW_FALSE);
                org.lwjgl.glfw.GLFW.glfwSetWindowPos(handle, 0, 0);
                org.lwjgl.glfw.GLFW.glfwSetWindowSize(handle, mode.width(), mode.height());
            }
        } else {
            org.lwjgl.glfw.GLFW.glfwSetWindowAttrib(handle, org.lwjgl.glfw.GLFW.GLFW_DECORATED, org.lwjgl.glfw.GLFW.GLFW_TRUE);
            org.lwjgl.glfw.GLFW.glfwSetWindowPos(handle, savedWinX, savedWinY);
            org.lwjgl.glfw.GLFW.glfwSetWindowSize(handle, savedWinW, savedWinH);
        }
    }

    // ─── Session Stats, BPS, Ping Graph, Toggle Sneak, Auto GG ──────────
    private static int sessionHits = 0;
    private static int sessionDeaths = 0;
    private static double currentBps = 0.0;
    private static final int[] pingHistory = new int[48];
    private static int pingWriteIdx = 0;
    private static boolean sneakToggled = false;
    private static long lastAutoGgMs = 0L;

    public static void recordSessionHit(Entity target) {
        if (target instanceof LivingEntity) sessionHits++;
    }

    public static int getSessionHits() { return sessionHits; }
    public static int getSessionDeaths() { return sessionDeaths; }
    public static double getCurrentBps() { return currentBps; }
    public static boolean isSneakToggled() { return sneakToggled; }

    public static int[] getPingSamplesOrdered() {
        int[] out = new int[pingHistory.length];
        for (int i = 0; i < pingHistory.length; i++) {
            out[i] = pingHistory[(pingWriteIdx + i) % pingHistory.length];
        }
        return out;
    }

    public static void checkAutoGg(String rawChat) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.AUTO_GG) || rawChat == null) return;
        long now = System.currentTimeMillis();
        if (now - lastAutoGgMs < 8000L) return;
        String low = rawChat.toLowerCase();
        if (low.contains("победа!") || low.contains("вы выиграли") || low.contains("victory!") || low.contains("1st place") || low.contains("game over")) {
            lastAutoGgMs = now;
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null && mc.getNetworkHandler() != null) {
                mc.getNetworkHandler().sendChatMessage("gg");
            }
        }
    }

    // ─── Waypoints ──────────────────────────────────────────────────────
    public record Waypoint(String name, double x, double y, double z, String dim, int color) {}
    private static final java.util.List<Waypoint> waypoints = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static java.util.List<Waypoint> getWaypoints() { return waypoints; }

    public static void addHomeWaypoint() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;
        String dim = mc.world.getRegistryKey().getValue().getPath();
        waypoints.removeIf(w -> "Дом".equals(w.name()));
        waypoints.add(new Waypoint("Дом", mc.player.getX(), mc.player.getY() + 1.2, mc.player.getZ(), dim, 0xFF22C55E));
        showToast("Метка «Дом» установлена");
    }

    public static void clearWaypoints() {
        waypoints.clear();
        showToast("Метки очищены");
    }

    // ─── Hitmarker, Hit Distance, UI Sound, Screenshot Clipboard ────────
    private static long lastHitmarkerMs = 0L;
    private static double lastHitDist = 0.0;
    private static long lastHitDistMs = 0L;

    public static void recordHitFeedback(Entity player, Entity target) {
        if (target instanceof LivingEntity living && player != null) {
            lastHitmarkerMs = System.currentTimeMillis();
            lastHitDist = Math.sqrt(player.squaredDistanceTo(target));
            lastHitDistMs = lastHitmarkerMs;
            trackedTargets.putIfAbsent(living.getId(), new TrackedTarget(new WeakReference<>(living), living.getHealth() + living.getAbsorptionAmount(), lastHitmarkerMs));
            TrackedTarget tt = trackedTargets.get(living.getId());
            if (tt != null) tt.expireMs = lastHitmarkerMs + 6000L;
            if (VisualConfig.isEnabled(VisualConfig.ModuleId.HIT_SHOCKWAVE)) {
                hitShockwaves.addLast(new HitShockwave(living.getX(), living.getY() + target.getHeight() * 0.55, living.getZ(), lastHitmarkerMs));
                while (hitShockwaves.size() > 24) hitShockwaves.pollFirst();
            }
            if (VisualConfig.isEnabled(VisualConfig.ModuleId.COMBAT_LOG_HUD)) {
                String tName = maskName(living.getName().getString(), MinecraftClient.getInstance());
                addCombatLog("Удар: " + tName + String.format(" (%.1fm)", lastHitDist));
            }
        }
    }

    public static LivingEntity getLastAttackedTarget(MinecraftClient client) {
        if (client == null || client.player == null) return null;
        if (client.crosshairTarget instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity living && living.isAlive() && living != client.player) {
            return living;
        }
        LivingEntity prev = lastTarget.get();
        if (prev != null && prev.isAlive() && !prev.isRemoved() && prev != client.player && System.currentTimeMillis() - lastHitTimeMs <= 5000L) {
            return prev;
        }
        return null;
    }

    // ─── Damage Popups, Kill Effect, Hit Shockwave & Projectile Trails ──
    public record DamagePopup(double x, double y, double z, float amount, long timeMs) {}
    public record KillAnimation(double x, double y, double z, int style, long timeMs) {}
    public record HitShockwave(double x, double y, double z, long timeMs) {}
    private static class TrackedTarget {
        final WeakReference<LivingEntity> ref;
        float lastHp;
        long expireMs;
        TrackedTarget(WeakReference<LivingEntity> ref, float lastHp, long now) {
            this.ref = ref; this.lastHp = lastHp; this.expireMs = now + 6000L;
        }
    }
    private static final Map<Integer, TrackedTarget> trackedTargets = new HashMap<>();
    private static final Deque<DamagePopup> damagePopups = new ArrayDeque<>();
    private static final Deque<KillAnimation> killAnimations = new ArrayDeque<>();
    private static final Deque<HitShockwave> hitShockwaves = new ArrayDeque<>();
    private static final Map<Integer, Deque<TrailPoint>> projectileTrails = new HashMap<>();

    private static void updateCombatVisuals(MinecraftClient client) {
        long now = System.currentTimeMillis();
        var it = trackedTargets.entrySet().iterator();
        while (it.hasNext()) {
            TrackedTarget tt = it.next().getValue();
            LivingEntity e = tt.ref.get();
            if (e == null || now > tt.expireMs) {
                it.remove();
                continue;
            }
            float curHp = Math.max(0f, e.getHealth() + e.getAbsorptionAmount());
            if (curHp < tt.lastHp - 0.1f) {
                float dmg = tt.lastHp - curHp;
                if (VisualConfig.isEnabled(VisualConfig.ModuleId.DAMAGE_POPUPS)) {
                    damagePopups.addLast(new DamagePopup(
                            e.getX() + (Math.random() - 0.5) * 0.4,
                            e.getY() + e.getHeight() + 0.15,
                            e.getZ() + (Math.random() - 0.5) * 0.4,
                            dmg, now
                    ));
                }
                tt.lastHp = curHp;
            }
            if (e.isDead() || curHp <= 0f) {
                sessionKills++;
                if (VisualConfig.isEnabled(VisualConfig.ModuleId.COMBAT_LOG_HUD)) {
                    addCombatLog("Убит: " + maskName(e.getName().getString(), client));
                }
                if (VisualConfig.isEnabled(VisualConfig.ModuleId.KILL_EFFECT) && client.world != null) {
                    int style = VisualConfig.killEffectStyle;
                    killAnimations.addLast(new KillAnimation(e.getX(), e.getY(), e.getZ(), style, now));
                    var pType = switch (style) {
                        case 1 -> net.minecraft.particle.ParticleTypes.PORTAL;
                        case 2 -> net.minecraft.particle.ParticleTypes.SOUL_FIRE_FLAME;
                        case 3 -> net.minecraft.particle.ParticleTypes.FLAME;
                        case 4 -> net.minecraft.particle.ParticleTypes.ELECTRIC_SPARK;
                        case 5 -> net.minecraft.particle.ParticleTypes.PORTAL;
                        default -> net.minecraft.particle.ParticleTypes.FIREWORK;
                    };
                    for (int i = 0; i < 20; i++) {
                        double vx = (Math.random() - 0.5) * 0.42;
                        double vy = (style == 1 ? -0.15 : 0.1) + Math.random() * 0.35;
                        double vz = (Math.random() - 0.5) * 0.42;
                        client.world.addParticleClient(pType,
                                e.getX(), e.getY() + e.getHeight() * 0.5, e.getZ(), vx, vy, vz);
                    }
                    if (VisualConfig.killEffectSound && client.player != null) {
                        var snd = switch (style) {
                            case 1 -> net.minecraft.sound.SoundEvents.ENTITY_ENDERMAN_TELEPORT;
                            case 2 -> net.minecraft.sound.SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME;
                            case 3 -> net.minecraft.sound.SoundEvents.ENTITY_GENERIC_EXPLODE.value();
                            case 4 -> net.minecraft.sound.SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER;
                            case 5 -> net.minecraft.sound.SoundEvents.BLOCK_BEACON_DEACTIVATE;
                            default -> net.minecraft.sound.SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST;
                        };
                        client.player.playSound(snd, 0.7f, 1.05f);
                    }
                }
                it.remove();
            }
        }
        while (!damagePopups.isEmpty() && now - damagePopups.peekFirst().timeMs() > 950L) {
            damagePopups.pollFirst();
        }
        while (!killAnimations.isEmpty() && now - killAnimations.peekFirst().timeMs() > 1400L) {
            killAnimations.pollFirst();
        }
        while (!hitShockwaves.isEmpty() && now - hitShockwaves.peekFirst().timeMs() > 650L) {
            hitShockwaves.pollFirst();
        }

        // Projectile Trails tracking
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.PROJECTILE_TRAILS) && client.world != null && client.player != null) {
            for (Entity ent : client.world.getEntities()) {
                if (ent instanceof net.minecraft.entity.projectile.ProjectileEntity proj
                        && proj.squaredDistanceTo(client.player) < 4096.0
                        && proj.getVelocity().lengthSquared() > 0.01) {
                    Deque<TrailPoint> dq = projectileTrails.computeIfAbsent(proj.getId(), k -> new ArrayDeque<>());
                    dq.addLast(new TrailPoint(proj.getX(), proj.getY(), proj.getZ(), now));
                    while (dq.size() > 28) dq.pollFirst();
                }
            }
        }
        var ptIt = projectileTrails.entrySet().iterator();
        while (ptIt.hasNext()) {
            Deque<TrailPoint> dq = ptIt.next().getValue();
            while (!dq.isEmpty() && now - dq.peekFirst().timeMs() > 650L) {
                dq.pollFirst();
            }
            if (dq.isEmpty()) ptIt.remove();
        }
    }

    public static Deque<HitShockwave> getHitShockwaves() {
        long now = System.currentTimeMillis();
        while (!hitShockwaves.isEmpty() && now - hitShockwaves.peekFirst().timeMs() > 650L) {
            hitShockwaves.pollFirst();
        }
        return hitShockwaves;
    }

    public static Map<Integer, Deque<TrailPoint>> getProjectileTrails() {
        return projectileTrails;
    }

    public static Deque<KillAnimation> getKillAnimations() {
        long now = System.currentTimeMillis();
        while (!killAnimations.isEmpty() && now - killAnimations.peekFirst().timeMs() > 1400L) {
            killAnimations.pollFirst();
        }
        return killAnimations;
    }

    public static Deque<DamagePopup> getDamagePopups() {
        long now = System.currentTimeMillis();
        while (!damagePopups.isEmpty() && now - damagePopups.peekFirst().timeMs() > 950L) {
            damagePopups.pollFirst();
        }
        return damagePopups;
    }

    public static void sendMediaKey(int vkCode, String toastLabel) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.MEDIA_CONTROLS)) return;
        showToast(toastLabel);
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                String ps = "Add-Type -TypeDefinition 'using System;using System.Runtime.InteropServices;public class K{[DllImport(\"user32.dll\")]public static extern void keybd_event(byte bVk,byte bScan,uint dwFlags,UIntPtr dwExtraInfo);}'; " +
                        "[K]::keybd_event(" + vkCode + ",0,0,[UIntPtr]::Zero); [K]::keybd_event(" + vkCode + ",0,2,[UIntPtr]::Zero)";
                new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", ps).start();
            } catch (Throwable ignored) {
            }
        });
    }

    public static float getHitmarkerAlpha() {
        long dt = System.currentTimeMillis() - lastHitmarkerMs;
        if (dt < 0 || dt > 200L) return 0f;
        return 1.0f - (dt / 200.0f);
    }

    public static double getLastHitDist() {
        if (System.currentTimeMillis() - lastHitDistMs > 5000L) return 0.0;
        return lastHitDist;
    }

    public static void playUiClick() {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.UI_SOUNDS)) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(net.minecraft.client.sound.PositionedSoundInstance.ui(
                    net.minecraft.sound.SoundEvents.UI_BUTTON_CLICK.value(), 1.25f, 0.35f));
        }
    }

    public static void copyLatestScreenshotAsync(java.io.File gameDir) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.SCREENSHOT_COPY) || gameDir == null) return;
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                Thread.sleep(450L);
                java.io.File dir = new java.io.File(gameDir, "screenshots");
                java.io.File[] files = dir.listFiles((d, name) -> name.toLowerCase().endsWith(".png"));
                if (files == null || files.length == 0) return;
                java.io.File newest = files[0];
                for (java.io.File f : files) {
                    if (f.lastModified() > newest.lastModified()) newest = f;
                }
                String path = newest.getAbsolutePath().replace("'", "''");
                String ps = "Add-Type -AssemblyName System.Windows.Forms; Add-Type -AssemblyName System.Drawing; " +
                        "$img = [System.Drawing.Image]::FromFile('" + path + "'); " +
                        "[System.Windows.Forms.Clipboard]::SetImage($img); $img.Dispose()";
                new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-STA", "-Command", ps).start();
            } catch (Throwable ignored) {
            }
        });
    }

    // ─── Streamer Mode, Pickup Logger, Totem Tracker & Auto Reconnect ──
    public record PickupEntry(net.minecraft.item.ItemStack stack, int count, long timeMs) {}
    private static final Deque<PickupEntry> pickupLog = new ArrayDeque<>();
    private static final Map<net.minecraft.item.Item, Integer> prevInvCounts = new HashMap<>();
    private static boolean invInitialized = false;
    private static final Map<Integer, Integer> totemPopCounts = new HashMap<>();
    private static net.minecraft.client.network.ServerInfo lastServerInfo = null;

    public static String maskName(String raw, MinecraftClient client) {
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.STREAMER_MODE) || raw == null) return raw;
        if (client != null && client.player != null) {
            String self = client.player.getName().getString();
            if (raw.equals(self)) return "KryticUser";
        }
        return "Игрок";
    }

    public static net.minecraft.client.network.ServerInfo getLastServerInfo() {
        return lastServerInfo;
    }

    public static void onEntityTotemPop(Entity entity) {
        if (entity == null) return;
        long now = System.currentTimeMillis();
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.TOTEM_POP_3D)) {
            totemPop3ds.addLast(new TotemPop3D(entity.getX(), entity.getY() + entity.getHeight() * 0.5, entity.getZ(), now));
            while (totemPop3ds.size() > 16) totemPop3ds.pollFirst();
        }
        if (!VisualConfig.isEnabled(VisualConfig.ModuleId.TOTEM_TRACKER)) return;
        int pops = totemPopCounts.merge(entity.getId(), 1, Integer::sum);
        MinecraftClient mc = MinecraftClient.getInstance();
        String name = maskName(entity.getName().getString(), mc);
        showToast(name + " тотем! [x" + pops + "]");
        addCombatLog("Тотем: " + name + " [x" + pops + "]");
    }

    public static int getTotemPopCount(int entityId) {
        return totemPopCounts.getOrDefault(entityId, 0);
    }

    private static void updatePickupLogger(MinecraftClient client, long now) {
        if (client.player == null || !VisualConfig.isEnabled(VisualConfig.ModuleId.PICKUP_LOGGER)) {
            invInitialized = false;
            prevInvCounts.clear();
            pickupLog.clear();
            return;
        }
        Map<net.minecraft.item.Item, Integer> cur = new HashMap<>();
        Map<net.minecraft.item.Item, net.minecraft.item.ItemStack> samples = new HashMap<>();
        var inv = client.player.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            var st = inv.getStack(i);
            if (!st.isEmpty()) {
                cur.merge(st.getItem(), st.getCount(), Integer::sum);
                samples.putIfAbsent(st.getItem(), st.copyWithCount(1));
            }
        }
        if (invInitialized && client.currentScreen == null) {
            for (var e : cur.entrySet()) {
                int diff = e.getValue() - prevInvCounts.getOrDefault(e.getKey(), 0);
                if (diff > 0) {
                    pickupLog.addLast(new PickupEntry(samples.get(e.getKey()), diff, now));
                    while (pickupLog.size() > 5) pickupLog.pollFirst();
                }
            }
        }
        prevInvCounts.clear();
        prevInvCounts.putAll(cur);
        invInitialized = true;
        while (!pickupLog.isEmpty() && now - pickupLog.peekFirst().timeMs() > 3500L) {
            pickupLog.pollFirst();
        }
    }

    public static Deque<PickupEntry> getPickupLog() {
        long now = System.currentTimeMillis();
        while (!pickupLog.isEmpty() && now - pickupLog.peekFirst().timeMs() > 3500L) {
            pickupLog.pollFirst();
        }
        return pickupLog;
    }

    // ─── Combat Log, Cooldown Alert, KW Helper & Coords Share ───────────
    private static final Deque<String> combatLogEntries = new ArrayDeque<>();
    private static boolean prevPearlCd = false, prevGappleCd = false, prevShieldCd = false;

    public static void addCombatLog(String line) {
        combatLogEntries.addLast(line);
        while (combatLogEntries.size() > 5) combatLogEntries.pollFirst();
    }

    public static Deque<String> getCombatLogEntries() {
        return combatLogEntries;
    }

    private static void updateCooldownAlerts(MinecraftClient client) {
        if (client.player == null || !VisualConfig.isEnabled(VisualConfig.ModuleId.COOLDOWN_ALERT)) {
            prevPearlCd = false; prevGappleCd = false; prevShieldCd = false;
            return;
        }
        var cm = client.player.getItemCooldownManager();
        boolean pearl = cm.isCoolingDown(net.minecraft.item.Items.ENDER_PEARL.getDefaultStack());
        boolean gapple = cm.isCoolingDown(net.minecraft.item.Items.ENCHANTED_GOLDEN_APPLE.getDefaultStack());
        boolean shield = cm.isCoolingDown(net.minecraft.item.Items.SHIELD.getDefaultStack());

        if (prevPearlCd && !pearl) notifyCooldownReady(client, "Жемчуг готов!");
        if (prevGappleCd && !gapple) notifyCooldownReady(client, "Чарка готова!");
        if (prevShieldCd && !shield) notifyCooldownReady(client, "Щит готов!");

        prevPearlCd = pearl; prevGappleCd = gapple; prevShieldCd = shield;
    }

    private static void notifyCooldownReady(MinecraftClient client, String msg) {
        showToast(msg);
        if (client.player != null) {
            client.player.playSound(net.minecraft.sound.SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.55f, 1.35f);
        }
    }

    public static void runServerCommand(String cmd) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.player != null && mc.player.networkHandler != null) {
            String clean = cmd.startsWith("/") ? cmd.substring(1) : cmd;
            mc.player.networkHandler.sendChatCommand(clean);
            showToast("Команда: /" + clean);
        }
    }

    public static void sendCoordsToChat() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.player != null && mc.player.networkHandler != null) {
            String msg = String.format("Мои координаты: X:%d Y:%d Z:%d",
                    mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ());
            mc.player.networkHandler.sendChatMessage(msg);
            showToast("Координаты отправлены!");
        }
    }

    // ─── Kill Counter, Totem Pop 3D, Block Place 3D, Chat Filter/Mention ─
    private static int sessionKills = 0;
    public static int getSessionKills() { return sessionKills; }

    public record TotemPop3D(double x, double y, double z, long timeMs) {}
    public record BlockPlaceAnim(int x, int y, int z, long timeMs) {}
    private static final Deque<TotemPop3D> totemPop3ds = new ArrayDeque<>();
    private static final Deque<BlockPlaceAnim> blockPlaceAnims = new ArrayDeque<>();
    private static final Map<String, Long> recentChatTimes = new HashMap<>();

    public static void onBlockPlaced(net.minecraft.util.math.BlockPos pos) {
        if (pos == null || !VisualConfig.isEnabled(VisualConfig.ModuleId.BLOCK_PLACE_ANIM)) return;
        blockPlaceAnims.addLast(new BlockPlaceAnim(pos.getX(), pos.getY(), pos.getZ(), System.currentTimeMillis()));
        while (blockPlaceAnims.size() > 24) blockPlaceAnims.pollFirst();
    }

    public static Deque<TotemPop3D> getTotemPop3ds() {
        long now = System.currentTimeMillis();
        while (!totemPop3ds.isEmpty() && now - totemPop3ds.peekFirst().timeMs() > 1100L) totemPop3ds.pollFirst();
        return totemPop3ds;
    }

    public static Deque<BlockPlaceAnim> getBlockPlaceAnims() {
        long now = System.currentTimeMillis();
        while (!blockPlaceAnims.isEmpty() && now - blockPlaceAnims.peekFirst().timeMs() > 360L) blockPlaceAnims.pollFirst();
        return blockPlaceAnims;
    }

    public static boolean checkIncomingChatAllowed(String raw) {
        if (raw == null || raw.isBlank()) return true;
        long now = System.currentTimeMillis();
        MinecraftClient mc = MinecraftClient.getInstance();

        if (VisualConfig.isEnabled(VisualConfig.ModuleId.CHAT_MENTION) && mc != null && mc.player != null) {
            String nick = mc.player.getName().getString();
            if (!nick.isEmpty() && raw.toLowerCase().contains(nick.toLowerCase()) && !raw.startsWith("<" + nick + ">")) {
                mc.player.playSound(net.minecraft.sound.SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 0.7f, 1.4f);
                showToast("Вас упомянули в чате!");
            }
        }

        if (VisualConfig.isEnabled(VisualConfig.ModuleId.CHAT_ANTISPAM)) {
            String norm = raw.trim().replaceAll("\\s+", " ");
            Long prev = recentChatTimes.get(norm);
            recentChatTimes.put(norm, now);
            if (recentChatTimes.size() > 64) {
                recentChatTimes.entrySet().removeIf(en -> now - en.getValue() > 8000L);
            }
            if (prev != null && now - prev < 6000L) {
                return false;
            }
        }
        return true;
    }

    // ─── Sway, Mouse, Camera Roll, Leaves, MicroParticles, Audio, Extras ──
    private static float lastYaw = Float.NaN, lastPitch = Float.NaN;
    private static float itemSwayX = 0f, itemSwayY = 0f;
    private static float mouseDotX = 0f, mouseDotY = 0f;
    private static float cameraRollDeg = 0f;
    private static boolean prevEnvOnGround = true;
    private static float prevEnvFallDist = 0f;
    private static long lastHeartbeatMs = 0L, lastHungerCueMs = 0L;
    private static int envTickCounter = 0;

    private static boolean stopwatchRunning = false;
    private static long stopwatchAccumMs = 0L;
    private static long stopwatchStartMs = 0L;

    public record GraffitiSpot(double x, double y, double z, String text, int color, long expireMs) {}
    private static final Deque<GraffitiSpot> graffitis = new ArrayDeque<>();
    private static net.minecraft.util.math.BlockPos buildingCenter = null;
    private static final Map<String, Integer> potionMaxTicks = new HashMap<>();

    public static float getItemSwayX() { return itemSwayX; }
    public static float getItemSwayY() { return itemSwayY; }
    public static float getMouseDotX() { return mouseDotX; }
    public static float getMouseDotY() { return mouseDotY; }
    public static float getCameraRollDeg() { return cameraRollDeg; }

    public static void recordPotionMax(String id, int ticks) {
        if (id == null || ticks <= 0) return;
        potionMaxTicks.merge(id, ticks, Math::max);
    }

    public static int getPotionMax(String id, int curTicks) {
        return Math.max(curTicks, potionMaxTicks.getOrDefault(id, curTicks));
    }

    public static void toggleStopwatch() {
        long now = System.currentTimeMillis();
        if (stopwatchRunning) {
            stopwatchAccumMs += Math.max(0L, now - stopwatchStartMs);
            stopwatchRunning = false;
        } else {
            stopwatchStartMs = now;
            stopwatchRunning = true;
        }
    }

    public static void resetStopwatch() {
        stopwatchRunning = false;
        stopwatchAccumMs = 0L;
    }

    public static boolean isStopwatchRunning() { return stopwatchRunning; }

    public static String getStopwatchFormatted() {
        long total = stopwatchAccumMs + (stopwatchRunning ? Math.max(0L, System.currentTimeMillis() - stopwatchStartMs) : 0L);
        long tenths = (total / 100L) % 10L;
        long sec = (total / 1000L) % 60L;
        long min = total / 60000L;
        return String.format("%02d:%02d.%d", min, sec, tenths);
    }

    public static void placeGraffiti() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null || mc.world == null) return;
        double x, y, z;
        if (mc.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult bhr
                && bhr.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK) {
            var pos = bhr.getBlockPos().offset(bhr.getSide());
            x = pos.getX() + 0.5;
            y = pos.getY() + 0.55;
            z = pos.getZ() + 0.5;
        } else {
            var look = mc.player.getRotationVector();
            x = mc.player.getX() + look.x * 2.5;
            y = mc.player.getY() + 1.4 + look.y * 1.5;
            z = mc.player.getZ() + look.z * 2.5;
        }
        String label = VisualConfig.getGraffitiLabel();
        int col = VisualConfig.getAccentColor();
        graffitis.addLast(new GraffitiSpot(x, y, z, label, col, System.currentTimeMillis() + 15000L));
        while (graffitis.size() > 8) graffitis.pollFirst();
        showToast("Граффити: " + label);
    }

    public static Deque<GraffitiSpot> getGraffitis() {
        long now = System.currentTimeMillis();
        while (!graffitis.isEmpty() && now > graffitis.peekFirst().expireMs()) graffitis.pollFirst();
        return graffitis;
    }

    public static void setBuildingCenterToPlayer() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.player != null) {
            buildingCenter = mc.player.getBlockPos();
            showToast("Центр сферы: " + buildingCenter.getX() + ", " + buildingCenter.getY() + ", " + buildingCenter.getZ());
        }
    }

    public static void clearBuildingCenter() {
        buildingCenter = null;
        showToast("Сфера стройки сброшена");
    }

    public static net.minecraft.util.math.BlockPos getBuildingCenter() {
        return buildingCenter;
    }

    private static void updateEnvironmentAndMotion(MinecraftClient client, long nowMs) {
        if (client.player == null || client.world == null) return;
        envTickCounter++;

        // 1. Item Sway & Mousestrokes from head rotation delta
        float yaw = client.player.getYaw();
        float pitch = client.player.getPitch();
        if (Float.isNaN(lastYaw)) {
            lastYaw = yaw;
            lastPitch = pitch;
        }
        float dYaw = net.minecraft.util.math.MathHelper.wrapDegrees(yaw - lastYaw);
        float dPitch = pitch - lastPitch;
        lastYaw = yaw;
        lastPitch = pitch;

        float targetSwayX = Math.max(-0.08f, Math.min(0.08f, -dYaw * 0.0022f));
        float targetSwayY = Math.max(-0.06f, Math.min(0.06f, -dPitch * 0.0022f));
        itemSwayX += (targetSwayX - itemSwayX) * 0.25f;
        itemSwayY += (targetSwayY - itemSwayY) * 0.25f;

        float targetDotX = Math.max(-1f, Math.min(1f, dYaw / 14.0f));
        float targetDotY = Math.max(-1f, Math.min(1f, dPitch / 12.0f));
        mouseDotX += (targetDotX - mouseDotX) * 0.35f;
        mouseDotY += (targetDotY - mouseDotY) * 0.35f;

        // 2. Camera Overhaul strafe roll
        float strafe = 0f;
        if (client.options.leftKey.isPressed()) strafe -= 1f;
        if (client.options.rightKey.isPressed()) strafe += 1f;
        float targetRoll = strafe * 1.65f + Math.max(-1.2f, Math.min(1.2f, dYaw * 0.10f));
        cameraRollDeg += (targetRoll - cameraRollDeg) * 0.22f;

        // 3. Falling Leaves & Landing Dust
        boolean onGround = client.player.isOnGround();
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.FALLING_LEAVES)) {
            if (!prevEnvOnGround && onGround && prevEnvFallDist > 2.2f) {
                for (int i = 0; i < 8; i++) {
                    double ang = (i * Math.PI * 0.25);
                    client.world.addParticleClient(net.minecraft.particle.ParticleTypes.CLOUD,
                            client.player.getX(), client.player.getY() + 0.05, client.player.getZ(),
                            Math.cos(ang) * 0.08, 0.02, Math.sin(ang) * 0.08);
                }
            }
            if (envTickCounter % 3 == 0) {
                var bp = client.player.getBlockPos().add(
                        (int) ((Math.random() - 0.5) * 12),
                        2 + (int) (Math.random() * 6),
                        (int) ((Math.random() - 0.5) * 12)
                );
                var st = client.world.getBlockState(bp);
                if (st.isIn(net.minecraft.registry.tag.BlockTags.LEAVES) && client.world.getBlockState(bp.down()).isAir()) {
                    var leafEffect = st.isOf(net.minecraft.block.Blocks.CHERRY_LEAVES)
                            ? net.minecraft.particle.ParticleTypes.CHERRY_LEAVES
                            : net.minecraft.particle.ParticleTypes.PALE_OAK_LEAVES;
                    client.world.addParticleClient(leafEffect,
                            bp.getX() + Math.random(), bp.getY() - 0.1, bp.getZ() + Math.random(),
                            0.0, -0.02, 0.0);
                }
            }
        }
        prevEnvOnGround = onGround;
        prevEnvFallDist = (float) client.player.fallDistance;

        // 4. Subtle World Micro-Particles (lanterns, campfires, amethyst ambiance)
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.SUBTLE_PARTICLES) && envTickCounter % 5 == 0) {
            for (int k = 0; k < 2; k++) {
                var bp = client.player.getBlockPos().add(
                        (int) ((Math.random() - 0.5) * 10),
                        (int) ((Math.random() - 0.5) * 5),
                        (int) ((Math.random() - 0.5) * 10)
                );
                var st = client.world.getBlockState(bp);
                if (st.isOf(net.minecraft.block.Blocks.CAMPFIRE) || st.isOf(net.minecraft.block.Blocks.SOUL_CAMPFIRE)
                        || st.isOf(net.minecraft.block.Blocks.TORCH) || st.isOf(net.minecraft.block.Blocks.WALL_TORCH)) {
                    client.world.addParticleClient(net.minecraft.particle.ParticleTypes.SMALL_FLAME,
                            bp.getX() + 0.5 + (Math.random() - 0.5) * 0.25,
                            bp.getY() + 0.65,
                            bp.getZ() + 0.5 + (Math.random() - 0.5) * 0.25,
                            (Math.random() - 0.5) * 0.02, 0.04, (Math.random() - 0.5) * 0.02);
                } else if (st.isOf(net.minecraft.block.Blocks.LANTERN) || st.isOf(net.minecraft.block.Blocks.SOUL_LANTERN)
                        || st.isOf(net.minecraft.block.Blocks.AMETHYST_CLUSTER)) {
                    client.world.addParticleClient(net.minecraft.particle.ParticleTypes.END_ROD,
                            bp.getX() + 0.2 + Math.random() * 0.6, bp.getY() + 0.2 + Math.random() * 0.6, bp.getZ() + 0.2 + Math.random() * 0.6,
                            0.0, 0.015, 0.0);
                }
            }
        }

        // 5. Low-HP Heartbeat & Hunger Audio Cues
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.LOW_HP_HEARTBEAT)) {
            if (client.player.getHealth() <= 6.0f && client.player.isAlive() && nowMs - lastHeartbeatMs > 850L) {
                lastHeartbeatMs = nowMs;
                client.player.playSound(net.minecraft.sound.SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM.value(), 0.55f, 0.65f);
            }
            if (client.player.getHungerManager().getFoodLevel() <= 4 && nowMs - lastHungerCueMs > 4500L) {
                lastHungerCueMs = nowMs;
                client.player.playSound(net.minecraft.sound.SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 0.4f, 0.55f);
            }
        }
    }
}
