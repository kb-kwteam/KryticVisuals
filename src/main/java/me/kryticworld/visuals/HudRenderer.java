package me.kryticworld.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.resource.ResourcePackProfile;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class HudRenderer {
    public static final Identifier KV_ICON = Identifier.of("kryticvisuals", "icon.png");

    static final int DIVIDER_COLOR = 0x2AFFFFFF;
    static final int TEXT_WHITE = 0xFFF8FAFC;
    static final int TEXT_MUTED = 0xFFA1A1AA;
    static final int TEXT_GREEN = 0xFF22C55E;

    private static final Item[] TRACKED_COOLDOWN_ITEMS = {
            Items.ENDER_PEARL,
            Items.CHORUS_FRUIT,
            Items.ENCHANTED_GOLDEN_APPLE,
            Items.GOLDEN_APPLE,
            Items.WIND_CHARGE,
            Items.SHIELD,
            Items.FIREWORK_ROCKET
    };

    public static class Bounds {
        public final int x, y, w, h;
        public Bounds(int x, int y, int w, int h) {
            this.x = x; this.y = y; this.w = w; this.h = h;
        }
        public boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private static final java.util.Map<String, Float> keyPressAnims = new java.util.HashMap<>();
    private static long lastKeyAnimNanos = System.nanoTime();

    public static void render(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        if (VisualConfig.isEnabled(VisualConfig.ModuleId.HIT_BLUR)) {
            renderHitBlur(context, client);
        }
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.SCREEN_BORDER_PULSE)) {
            renderScreenBorderPulse(context, client);
        }

        if (VisualConfig.hideOnF1 && client.options.hudHidden) return;
        if (VisualConfig.hideInDebug && client.getDebugHud().shouldShowDebugHud()) return;

        if (VisualConfig.island.enabled)     renderDynamicIsland(context, client);
        if (VisualConfig.coords.enabled)     renderCoordsPill(context, client);
        if (VisualConfig.armor.enabled)      renderArmorAndTotems(context, client);
        if (VisualConfig.keystrokes.enabled) renderKeystrokes(context, client);
        if (VisualConfig.potions.enabled)    renderPotions(context, client);
        if (VisualConfig.targetHud.enabled)  renderTargetHud(context, client);
        if (VisualConfig.cpsCounter.enabled) renderCpsPill(context, client);
        if (VisualConfig.serverInfo.enabled) renderServerInfoPill(context, client);
        if (VisualConfig.cooldowns.enabled)  renderCooldowns(context, client);
        if (VisualConfig.tpsPing.enabled)    renderTpsPingPill(context, client);
        if (VisualConfig.comboHud.enabled)   renderComboPill(context, client);
        if (VisualConfig.inventory.enabled)  renderInventoryHud(context, client);
        if (VisualConfig.compass.enabled)    renderCompassHud(context, client);
        if (VisualConfig.clock.enabled)      renderClockPill(context, client);
        if (VisualConfig.biome.enabled)      renderBiomePill(context, client);
        if (VisualConfig.fpsGraph.enabled)   renderFpsGraphHud(context, client);
        if (VisualConfig.speedometer.enabled)renderSpeedometerPill(context, client);
        if (VisualConfig.sessionStats.enabled)renderSessionStatsHud(context, client);
        if (VisualConfig.heldItem.enabled)   renderHeldItemPill(context, client);
        if (VisualConfig.pingGraph.enabled)  renderPingGraphHud(context, client);
        if (VisualConfig.mediaHud.enabled)   renderMediaHud(context, client);
        if (VisualConfig.armorAlert.enabled) renderArmorAlert(context, client);
        if (VisualConfig.hitDistance.enabled)renderHitDistancePill(context, client);
        if (VisualConfig.chunkHud.enabled)   renderChunkPill(context, client);
        if (VisualConfig.potionAlert.enabled)renderPotionAlert(context, client);
        if (VisualConfig.pickupLogger.enabled) renderPickupLogger(context, client);
        if (VisualConfig.totemAlert.enabled) renderTotemAlert(context, client);
        if (VisualConfig.elytraAlert.enabled) renderElytraAlert(context, client);
        if (VisualConfig.lagAlert.enabled)   renderLagAlert(context, client);
        if (VisualConfig.combatLog.enabled)  renderCombatLog(context, client);
        if (VisualConfig.killCounter.enabled)renderKillCounter(context, client);
        if (VisualConfig.lowHpAlert.enabled) renderLowHpAlert(context, client);
        if (VisualConfig.pvpSupplies.enabled)renderPvpSupplies(context, client);
        if (VisualConfig.offhandHud.enabled) renderOffhandHud(context, client);
        if (VisualConfig.fallAlert.enabled)  renderFallAlert(context, client);
        if (VisualConfig.fireworkAlert.enabled) renderFireworkAlert(context, client);
        if (VisualConfig.hungerAlert.enabled)renderHungerAlert(context, client);
        if (VisualConfig.mousestrokes.enabled) renderMousestrokes(context, client);
        if (VisualConfig.saturationHud.enabled) renderSaturationHud(context, client);
        if (VisualConfig.armorProtection.enabled) renderArmorProtection(context, client);
        if (VisualConfig.stopwatchHud.enabled) renderStopwatchHud(context, client);
        if (VisualConfig.resourcePackHud.enabled) renderResourcePackHud(context, client);
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.HITMARKER)) renderHitmarker(context);
        ExtraHudRenderer.renderAll(context, client);

        if (client.currentScreen instanceof ChatScreen) {
            if (VisualConfig.scoreboard.enabled && client.world != null
                    && client.world.getScoreboard().getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR) == null) {
                renderScoreboardPreview(context, client);
            }
            if (VisualConfig.bossbar.enabled) {
                renderBossbarPreview(context, client);
            }
        }

        renderToast(context, client);
    }

    private static void renderHitBlur(DrawContext context, MinecraftClient client) {
        int hurt = client.player.hurtTime;
        if (hurt <= 0) return;

        int sw = context.getScaledWindowWidth();
        int sh = context.getScaledWindowHeight();
        float frac = Math.min(1.0f, hurt / 10.0f);
        float maxAlpha = switch (VisualConfig.hitBlurIntensity) {
            case 0 -> 0.25f;
            case 2 -> 0.65f;
            default -> 0.42f;
        };
        int rgb = VisualConfig.getHitBlurColor() & 0x00FFFFFF;
        int bands = 10;
        int thickness = 24;
        int step = thickness / bands;

        for (int i = 0; i < bands; i++) {
            float falloff = 1.0f - (i / (float) bands);
            int alpha = Math.round(255 * maxAlpha * frac * falloff * falloff);
            if (alpha <= 1) continue;
            int col = (alpha << 24) | rgb;
            int off = i * step;
            context.fill(off, off, sw - off, off + step, col);
            context.fill(off, sh - off - step, sw - off, sh - off, col);
            context.fill(off, off + step, off + step, sh - off - step, col);
            context.fill(sw - off - step, off + step, sw - off, sh - off - step, col);
        }
    }

    public static void renderCustomCrosshair(DrawContext context, MinecraftClient client) {
        if (ExtraHudRenderer.renderExtendedCrosshair(context, client)) return;
        if (client.player == null || !client.options.getPerspective().isFirstPerson()) return;

        int cx = context.getScaledWindowWidth() / 2;
        int cy = context.getScaledWindowHeight() / 2;
        boolean hittingEntity = VisualConfig.crosshairTargetTint && (client.crosshairTarget instanceof EntityHitResult);
        int color = hittingEntity ? 0xFFEF4444 : VisualConfig.getCrosshairColor();

        int armLen = switch (VisualConfig.crosshairSizePreset) {
            case 0 -> 3;
            case 2 -> 6;
            default -> 4;
        };

        switch (VisualConfig.crosshairStyle) {
            case 1 -> {
                int r = VisualConfig.crosshairSizePreset == 0 ? 1 : 2;
                drawRoundedRect(context, cx - r, cy - r, r * 2, r * 2, r, color);
            }
            case 2 -> {
                int r = armLen + 2;
                drawRoundedOutline(context, cx - r, cy - r, r * 2, r * 2, r, color);
                context.fill(cx, cy, cx + 1, cy + 1, color);
            }
            default -> {
                int gap = 2;
                context.fill(cx - gap - armLen, cy, cx - gap, cy + 1, color);
                context.fill(cx + gap + 1, cy, cx + gap + 1 + armLen, cy + 1, color);
                context.fill(cx, cy - gap - armLen, cx + 1, cy - gap, color);
                context.fill(cx, cy + gap + 1, cx + 1, cy + gap + 1 + armLen, color);
            }
        }
    }

    public static Bounds getModuleBounds(VisualConfig.ModuleId id, MinecraftClient client) {
        if (client.player == null || id.tab != VisualConfig.ModuleTab.HUD) return new Bounds(0, 0, 0, 0);
        int screenW = client.getWindow().getScaledWidth();
        int screenH = client.getWindow().getScaledHeight();
        VisualConfig.ModuleSettings cfg = VisualConfig.get(id);
        float scale = cfg.getScale();

        int baseW;
        int baseH;
        switch (id) {
            case ISLAND -> {
                IslandMetrics m = getIslandMetrics(client);
                baseW = m.totalW;
                baseH = m.pillH;
            }
            case COORDS -> {
                baseW = 10 + hudWidth(formatCoordsText(client)) + 14;
                baseH = 18;
            }
            case ARMOR -> {
                if (VisualConfig.armorHorizontal) {
                    baseW = 148;
                    baseH = 26;
                } else {
                    baseW = 64;
                    baseH = 92;
                }
            }
            case KEYSTROKES -> {
                baseW = 64;
                baseH = 42 + (VisualConfig.keystrokesShowClicks ? 20 : 0) + (VisualConfig.keystrokesShowSpace ? 18 : 0);
            }
            case POTIONS -> {
                Collection<StatusEffectInstance> effects = client.player.getStatusEffects();
                int count = effects.isEmpty() ? 1 : effects.size();
                int rowH = VisualConfig.potionsShowBars ? 15 : 12;
                baseW = 122;
                baseH = 20 + count * rowH;
            }
            case TARGET_HUD -> {
                baseW = 156;
                baseH = 46;
            }
            case CPS_COUNTER -> {
                baseW = 10 + hudWidth(formatCpsText()) + 14;
                baseH = 18;
            }
            case SERVER_INFO -> {
                baseW = 12 + 6 + hudWidth(formatServerInfoText(client)) + 16;
                baseH = 18;
            }
            case COOLDOWNS -> {
                int rows = Math.max(1, getActiveCooldowns(client).size());
                baseW = 94;
                baseH = 20 + rows * 17;
            }
            case TPS_PING -> {
                baseW = 10 + hudWidth(formatTpsPingText(client)) + 14;
                baseH = 18;
            }
            case COMBO_HUD -> {
                baseW = 10 + Math.max(hudWidth(getComboPrefix() + "99"), hudWidth(getComboPrefix() + VisualState.getComboCount())) + 14;
                baseH = 18;
            }
            case INVENTORY -> {
                baseW = 9 * 18 + 10;
                baseH = (VisualConfig.inventoryShowTitle ? 16 : 0) + 3 * 18 + 10;
            }
            case SCOREBOARD -> {
                baseW = 132;
                baseH = 104;
            }
            case BOSSBAR -> {
                baseW = 184;
                baseH = 22;
            }
            case COMPASS -> {
                baseW = 160;
                baseH = 20;
            }
            case CLOCK -> {
                baseW = 10 + hudWidth(formatClockText(client)) + 14;
                baseH = 18;
            }
            case BIOME -> {
                baseW = 10 + hudWidth(formatBiomeText(client)) + 14;
                baseH = 18;
            }
            case FPS_GRAPH -> {
                baseW = 104;
                baseH = 38;
            }
            case SPEEDOMETER -> {
                baseW = 10 + Math.max(hudWidth("00.00 км/ч"), hudWidth(formatSpeedText())) + 14;
                baseH = 18;
            }
            case SESSION_STATS -> {
                baseW = 114;
                baseH = 48;
            }
            case HELD_ITEM -> {
                baseW = 102;
                baseH = 24;
            }
            case PING_GRAPH -> {
                baseW = 104;
                baseH = 38;
            }
            case MEDIA_HUD -> {
                baseW = 152;
                baseH = 32;
            }
            case ARMOR_ALERT -> {
                baseW = 112;
                baseH = 18;
            }
            case HIT_DISTANCE -> {
                baseW = 10 + Math.max(hudWidth("Reach: 3.00 m"), hudWidth(formatHitDistanceText())) + 14;
                baseH = 18;
            }
            case CHUNK_HUD -> {
                baseW = 10 + hudWidth(formatChunkText(client)) + 14;
                baseH = 18;
            }
            case POTION_ALERT -> {
                baseW = 118;
                baseH = 18;
            }
            case PICKUP_LOGGER -> {
                int count = Math.max(1, Math.min(VisualConfig.pickupLoggerLimit, VisualState.getPickupLog().size()));
                baseW = 132;
                baseH = 20 + count * 16;
            }
            case TOTEM_ALERT, ELYTRA_ALERT, LAG_ALERT -> {
                baseW = 126;
                baseH = 18;
            }
            case COMBAT_LOG_HUD -> {
                int count = Math.max(1, Math.min(VisualConfig.combatLogLimit, VisualState.getCombatLogEntries().size()));
                baseW = 136;
                baseH = 20 + count * 12;
            }
            case KILL_COUNTER -> {
                baseW = 10 + hudWidth(formatKillCounterText()) + 14;
                baseH = 18;
            }
            case LOW_HP_ALERT, FALL_ALERT, FIREWORK_ALERT, HUNGER_ALERT -> {
                baseW = 124;
                baseH = 18;
            }
            case PVP_SUPPLIES -> {
                baseW = VisualConfig.pvpSuppliesCompact ? 116 : 152;
                baseH = 24;
            }
            case OFFHAND_HUD -> {
                baseW = 40;
                baseH = 24;
            }
            case MOUSESTROKES -> {
                baseW = 54;
                baseH = 54;
            }
            case SATURATION_HUD -> {
                baseW = 10 + hudWidth(formatSaturationText(client)) + 14;
                baseH = VisualConfig.saturationShowBar ? 23 : 18;
            }
            case ARMOR_PROTECTION -> {
                baseW = 10 + hudWidth(formatArmorProtectionText(client)) + 14;
                baseH = VisualConfig.armorProtShowBar ? 23 : 18;
            }
            case STOPWATCH_HUD -> {
                baseW = 15 + hudWidth("Таймер: " + formatStopwatchString()) + 10;
                baseH = 18;
            }
            case RESOURCE_PACK_HUD -> {
                baseW = 10 + hudWidth(getActivePackName(client)) + 14;
                baseH = 18;
            }
            default -> {
                return ExtraHudRenderer.computeBounds(id, client, 0, 0);
            }
        }

        int scaledW = Math.round(baseW * scale);
        int scaledH = Math.round(baseH * scale);
        int px = Math.round(cfg.normX * Math.max(0, screenW - scaledW));
        int py = Math.round(cfg.normY * Math.max(0, screenH - scaledH));
        return new Bounds(px, py, scaledW, scaledH);
    }

    // ─── Dynamic Island (Pulse Visuals Watermark) ────────────────────────

    private record IslandMetrics(
            int pillH, int iconSize, int headSize, int gap, int padX, boolean showDividers,
            String brandOrVibe, String nick, String pingNum, String fpsNum, int totalW
    ) {}

    private static IslandMetrics getIslandMetrics(MinecraftClient client) {
        boolean compact = VisualConfig.islandCompact || VisualConfig.islandStyle == 2;
        int pillH = compact ? 18 : 22;
        int iconSize = compact ? 11 : 13;
        int headSize = compact ? 10 : 11;
        int gap = compact ? 5 : 7;
        int padX = compact ? 8 : 10;
        boolean dividers = !compact;

        String brand = (VisualConfig.isEnabled(VisualConfig.ModuleId.STATUS_VIBE) && VisualConfig.statusVibeInIsland)
                ? VisualConfig.getStatusVibeText() : "KryticVisuals";
        String nick = VisualState.maskName(client.player.getName().getString(), client);
        String pingNum = String.valueOf(getPing(client));
        String fpsNum = String.valueOf(client.getCurrentFps());

        int w = padX + (VisualConfig.islandStyle != 2 ? iconSize + 5 : 0) + hudWidth(brand);
        if (VisualConfig.islandShowNick) {
            w += (dividers ? gap + 1 + gap : gap) + headSize + 4 + hudWidth(nick);
        }
        if (VisualConfig.islandShowPing) {
            w += (dividers ? gap + 1 + gap : gap) + 6 + hudWidth(pingNum + " ms");
        }
        if (VisualConfig.islandShowFps) {
            w += (dividers ? gap + 1 + gap : gap) + hudWidth(fpsNum + " FPS");
        }
        w += padX;

        return new IslandMetrics(pillH, iconSize, headSize, gap, padX, dividers, brand, nick, pingNum, fpsNum, w);
    }

    private static void renderDynamicIsland(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.ISLAND, client);
        float scale = VisualConfig.island.getScale();
        IslandMetrics m = getIslandMetrics(client);
        int accent = VisualConfig.getAccentColor();

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        if (VisualConfig.islandStyle == 0) {
            drawRoundedOutline(context, -1, -1, m.totalW + 2, m.pillH + 2, m.pillH / 2 + 1, (0x1D << 24) | (accent & 0x00FFFFFF));
        }
        drawHudCard(context, 0, 0, m.totalW, m.pillH, m.pillH / 2);

        float cx = m.padX;
        if (VisualConfig.islandStyle != 2) {
            context.drawTexture(
                    RenderPipelines.GUI_TEXTURED, KV_ICON,
                    Math.round(cx), (m.pillH - m.iconSize) / 2, 0f, 0f,
                    m.iconSize, m.iconSize, m.iconSize, m.iconSize
            );
            cx += m.iconSize + 5;
        }
        drawHudTextCentered(context, m.brandOrVibe, cx, 0, m.pillH, accent);
        cx += hudWidthF(m.brandOrVibe);

        if (VisualConfig.islandShowNick) {
            cx = advanceSegment(context, cx, m.gap, m.pillH, m.showDividers);
            PlayerSkinDrawer.draw(context, client.player.getSkin(), Math.round(cx), (m.pillH - m.headSize) / 2, m.headSize);
            cx += m.headSize + 4;
            drawHudTextCentered(context, m.nick, cx, 0, m.pillH, TEXT_WHITE);
            cx += hudWidthF(m.nick);
        }

        if (VisualConfig.islandShowPing) {
            cx = advanceSegment(context, cx, m.gap, m.pillH, m.showDividers);
            int pVal = getPing(client);
            int dotCol = pVal < 80 ? TEXT_GREEN : (pVal < 150 ? 0xFFF59E0B : 0xFFEF4444);
            drawRoundedRect(context, Math.round(cx), (m.pillH - 4) / 2, 4, 4, 2, dotCol);
            cx += 6;
            drawHudTextCentered(context, m.pingNum, cx, 0, m.pillH, TEXT_WHITE);
            cx += hudWidthF(m.pingNum);
            drawHudTextCentered(context, " ms", cx, 0, m.pillH, TEXT_MUTED);
            cx += hudWidthF(" ms");
        }

        if (VisualConfig.islandShowFps) {
            cx = advanceSegment(context, cx, m.gap, m.pillH, m.showDividers);
            drawHudTextCentered(context, m.fpsNum, cx, 0, m.pillH, TEXT_WHITE);
            cx += hudWidthF(m.fpsNum);
            drawHudTextCentered(context, " FPS", cx, 0, m.pillH, TEXT_MUTED);
        }

        context.getMatrices().popMatrix();
    }

    private static float advanceSegment(DrawContext context, float cx, int gap, int pillH, boolean divider) {
        cx += gap;
        if (divider) {
            int padY = Math.max(4, pillH / 4);
            int ix = Math.round(cx);
            context.fill(ix, padY, ix + 1, pillH - padY, DIVIDER_COLOR);
            cx += 1 + gap;
        }
        return cx;
    }

    // ─── Coordinates ────────────────────────────────────────────────────

    private static String formatCoordsText(MinecraftClient client) {
        int x = (int) Math.floor(client.player.getX());
        int y = (int) Math.floor(client.player.getY());
        int z = (int) Math.floor(client.player.getZ());
        String base = VisualConfig.coordsCompact
                ? (VisualConfig.coordsShowY ? String.format("%d, %d, %d", x, y, z) : String.format("%d, %d", x, z))
                : (VisualConfig.coordsShowY ? String.format("XYZ: %d, %d, %d", x, y, z) : String.format("XZ: %d, %d", x, z));
        if (VisualConfig.coordsShowDirection) {
            base += " [" + getFacingShort(client.player.getHorizontalFacing()) + "]";
        }
        if (VisualConfig.coordsShowNether && client.world != null) {
            String dim = client.world.getRegistryKey().getValue().getPath();
            if ("the_nether".equals(dim)) {
                base += String.format(" (O: %d, %d)", x * 8, z * 8);
            } else if ("overworld".equals(dim)) {
                base += String.format(" (N: %d, %d)", x / 8, z / 8);
            }
        }
        return base;
    }

    private static void renderCoordsPill(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.COORDS, client);
        float scale = VisualConfig.coords.getScale();
        String text = formatCoordsText(client);
        int baseW = 10 + hudWidth(text) + 14;
        int baseH = 18;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawPulsePillAccent(context, baseH, VisualConfig.getAccentColor());
        drawHudTextCentered(context, text, 10, 0, baseH, TEXT_WHITE);

        context.getMatrices().popMatrix();
    }

    // ─── Armor & Totems (Pulse Horizontal Dock & Vertical Card) ──────────

    private static void renderArmorAndTotems(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.ARMOR, client);
        float scale = VisualConfig.armor.getScale();
        EquipmentSlot[] slots = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
        int totems = countTotems(client);

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        if (VisualConfig.armorHorizontal) {
            int baseW = 148, baseH = 26;
            drawHudCard(context, 0, 0, baseW, baseH, 8);
            int ix = 6;
            for (EquipmentSlot slot : slots) {
                ItemStack stack = client.player.getEquippedStack(slot);
                if (!stack.isEmpty()) {
                    context.getMatrices().pushMatrix();
                    context.getMatrices().translate(ix + 1, 2);
                    context.getMatrices().scale(0.88f, 0.88f);
                    context.drawItem(stack, 0, 0);
                    context.getMatrices().popMatrix();
                    if (stack.isDamageable() && VisualConfig.armorShowDurabilityBar) {
                        int max = Math.max(1, stack.getMaxDamage());
                        int rem = Math.max(0, max - stack.getDamage());
                        float frac = Math.min(1f, rem / (float) max);
                        int col = frac > 0.5f ? TEXT_GREEN : (frac > 0.25f ? 0xFFF59E0B : 0xFFEF4444);
                        drawRoundedRect(context, ix + 1, 20, 16, 2, 1, 0x26FFFFFF);
                        drawRoundedRect(context, ix + 1, 20, Math.max(2, Math.round(16 * frac)), 2, 1, col);
                    }
                } else {
                    SmoothFontRenderer.drawCenteredY(context, "—", ix + 5, 2, 18, 0x55FFFFFF, SmoothFontRenderer.SIZE_SMALL);
                }
                ix += 24;
            }
            context.fill(ix + 2, 5, ix + 3, baseH - 5, DIVIDER_COLOR);
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(ix + 7, 3);
            context.getMatrices().scale(0.88f, 0.88f);
            context.drawItem(new ItemStack(Items.TOTEM_OF_UNDYING), 0, 0);
            context.getMatrices().popMatrix();
            SmoothFontRenderer.drawCenteredY(context, "x" + totems, ix + 24, 0, baseH, totems > 0 ? TEXT_WHITE : TEXT_MUTED, SmoothFontRenderer.SIZE_SMALL);
        } else {
            drawHudCard(context, 0, 0, 64, 92, 8);
            drawPulseHeader(context, 64, "Броня", null, VisualConfig.getAccentColor());
            int rowY = 17;
            for (EquipmentSlot slot : slots) {
                ItemStack stack = client.player.getEquippedStack(slot);
                if (!stack.isEmpty()) {
                    context.getMatrices().pushMatrix();
                    context.getMatrices().translate(5, rowY);
                    context.getMatrices().scale(0.8f, 0.8f);
                    context.drawItem(stack, 0, 0);
                    context.getMatrices().popMatrix();
                    if (stack.isDamageable()) {
                        int max = stack.getMaxDamage();
                        int rem = Math.max(0, max - stack.getDamage());
                        int pct = Math.max(0, Math.round((rem * 100f) / max));
                        int col = pct > 50 ? TEXT_GREEN : (pct > 25 ? 0xFFF59E0B : 0xFFEF4444);
                        String label = VisualConfig.armorShowExact ? String.valueOf(rem) : (pct + "%");
                        SmoothFontRenderer.drawCenteredY(context, label, 22, rowY, 13, col, SmoothFontRenderer.SIZE_SMALL);
                    }
                } else {
                    drawHudTextCentered(context, "-", 11, rowY, 13, TEXT_MUTED);
                }
                rowY += 14;
            }
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(5, rowY + 1);
            context.getMatrices().scale(0.8f, 0.8f);
            context.drawItem(new ItemStack(Items.TOTEM_OF_UNDYING), 0, 0);
            context.getMatrices().popMatrix();
            drawHudTextCentered(context, "x" + totems, 22, rowY + 1, 14, totems > 0 ? TEXT_WHITE : TEXT_MUTED);
        }

        context.getMatrices().popMatrix();
    }

    // ─── Keystrokes (Pulse Glass + Smooth Fade) ─────────────────────────

    private static float frameDtKey = 0.016f;

    private static void renderKeystrokes(DrawContext context, MinecraftClient client) {
        long nowNanos = System.nanoTime();
        frameDtKey = Math.min(0.1f, Math.max(0.001f, (nowNanos - lastKeyAnimNanos) / 1_000_000_000.0f));
        lastKeyAnimNanos = nowNanos;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.KEYSTROKES, client);
        float scale = VisualConfig.keystrokes.getScale();

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        int kSize = 20;
        int gap = 2;
        drawKeyBox(context, "W", kSize + gap, 0, kSize, kSize, "W", client.options.forwardKey.isPressed());
        drawKeyBox(context, "A", 0, kSize + gap, kSize, kSize, "A", client.options.leftKey.isPressed());
        drawKeyBox(context, "S", kSize + gap, kSize + gap, kSize, kSize, "S", client.options.backKey.isPressed());
        drawKeyBox(context, "D", (kSize + gap) * 2, kSize + gap, kSize, kSize, "D", client.options.rightKey.isPressed());

        int nextY = (kSize + gap) * 2;
        if (VisualConfig.keystrokesShowClicks) {
            int mbW = 31;
            String lLabel = VisualConfig.keystrokesShowCps ? VisualState.getLeftCps() + " L" : "LMB";
            String rLabel = VisualConfig.keystrokesShowCps ? VisualState.getRightCps() + " R" : "RMB";
            drawKeyBox(context, "LMB", 0, nextY, mbW, 18, lLabel, client.options.attackKey.isPressed());
            drawKeyBox(context, "RMB", mbW + gap, nextY, mbW, 18, rLabel, client.options.useKey.isPressed());
            nextY += 20;
        }
        if (VisualConfig.keystrokesShowSpace) {
            drawKeyBox(context, "SPC", 0, nextY, 64, 16, "SPACE", client.options.jumpKey.isPressed());
        }

        context.getMatrices().popMatrix();
    }

    private static void drawKeyBox(DrawContext context, String id, int x, int y, int w, int h, String label, boolean pressed) {
        float target = pressed ? 1.0f : 0.0f;
        float cur = keyPressAnims.getOrDefault(id, target);
        if (VisualConfig.keystrokesSmoothFade) {
            cur += (target - cur) * Math.min(1.0f, frameDtKey * 18.0f);
        } else {
            cur = target;
        }
        keyPressAnims.put(id, cur);

        int r = VisualConfig.applyCornerRadius(5);
        int baseBg = VisualConfig.getIslandBgColor();
        int accent = VisualConfig.getAccentColor();
        int pressBg = (0xCC << 24) | (accent & 0x00FFFFFF);
        int bg = SmoothUiRenderer.lerpArgb(baseBg, pressBg, cur);
        drawRoundedRect(context, x, y, w, h, r, bg);
        int borderCol = SmoothUiRenderer.lerpArgb(0x28FFFFFF, 0xFF000000 | (accent & 0x00FFFFFF), cur);
        SmoothUiRenderer.drawRoundedOutline(context, x, y, w, h, r, borderCol);

        float tw = hudWidthF(label);
        drawHudTextCentered(context, label, x + (w - tw) * 0.5f, y, h, TEXT_WHITE);
    }

    // ─── Potions (Pulse Glass Header + Timer Pill + Gradient Bar) ───────

    private static void renderPotions(DrawContext context, MinecraftClient client) {
        Collection<StatusEffectInstance> effects = client.player.getStatusEffects();
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (effects.isEmpty() && !inChat && !VisualConfig.potionsAlwaysShow) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.POTIONS, client);
        float scale = VisualConfig.potions.getScale();
        int count = effects.isEmpty() ? 1 : effects.size();
        int rowH = VisualConfig.potionsShowBars ? 15 : 12;
        int baseW = 122;
        int baseH = 20 + count * rowH;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 7);
        drawPulseHeader(context, baseW, "Эффекты", effects.isEmpty() ? null : String.valueOf(effects.size()), VisualConfig.getAccentColor());

        int y = 18;
        if (effects.isEmpty()) {
            drawHudText(context, "Нет эффектов", 7, y, TEXT_MUTED);
        } else {
            float tickRate = client.world != null ? client.world.getTickManager().getTickRate() : 20.0f;
            for (StatusEffectInstance eff : effects) {
                String effKey = eff.getEffectType().getIdAsString();
                int ticks = eff.getDuration();
                VisualState.recordPotionMax(effKey, ticks);
                int maxTicks = VisualState.getPotionMax(effKey, ticks);
                int effRgb = eff.getEffectType().value().getColor() & 0x00FFFFFF;
                int barColor = 0xFF000000 | effRgb;

                String dur = StatusEffectUtil.getDurationText(eff, 1.0f, tickRate).getString();
                float durW = hudWidthF(dur) + 8f;
                int textX = VisualConfig.potionsShowIcons ? 13 : 6;
                if (VisualConfig.potionsShowIcons) {
                    drawRoundedRect(context, 6, y + 3, 4, 4, 2, barColor);
                }
                String name = SmoothFontRenderer.trimToWidth(
                        eff.getEffectType().value().getName().getString(),
                        Math.max(30f, baseW - textX - durW - 6f),
                        SmoothFontRenderer.SIZE_REGULAR
                );
                drawHudText(context, name, textX, y, TEXT_WHITE);
                SmoothFontRenderer.drawString(context, dur, baseW - hudWidthF(dur) - 6f, y, TEXT_MUTED, SmoothFontRenderer.SIZE_REGULAR);
                if (VisualConfig.potionsShowBars) {
                    float frac = eff.isInfinite() ? 1.0f
                            : (maxTicks > 0 ? Math.max(0f, Math.min(1f, (float) ticks / (float) maxTicks)) : 1.0f);
                    drawRoundedRect(context, 6, y + 10, baseW - 12, 2, 1, 0x24FFFFFF);
                    int barW = Math.max(2, Math.round((baseW - 12) * frac));
                    int lightCol = SmoothUiRenderer.lerpArgb(barColor, 0xFFFFFFFF, 0.35f);
                    SmoothUiRenderer.drawHorizontalGradient(context, 6, y + 10, barW, 2, barColor, lightCol);
                }
                y += rowH;
            }
        }

        context.getMatrices().popMatrix();
    }

    // ─── Target HUD (Signature Pulse Visuals Style) ─────────────────────

    private static float targetTrailRatio = 1.0f;
    private static int targetTrailId = -1;
    private static long lastTargetAnimMs = System.currentTimeMillis();

    private static void renderTargetHud(DrawContext context, MinecraftClient client) {
        LivingEntity target = VisualState.getActiveTarget(client);
        if (target == null) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.TARGET_HUD, client);
        float scale = VisualConfig.targetHud.getScale();
        int baseW = 156;
        int baseH = 46;
        int accent = VisualConfig.getAccentColor();

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 8);

        // Avatar with subtle hurt flash ring
        if (target instanceof AbstractClientPlayerEntity playerTarget) {
            PlayerSkinDrawer.draw(context, playerTarget.getSkin(), 7, 10, 26);
        } else {
            drawRoundedRect(context, 7, 10, 26, 26, 5, 0xFF1F2330);
            context.drawTexture(RenderPipelines.GUI_TEXTURED, KV_ICON, 12, 15, 0f, 0f, 16, 16, 16, 16);
        }
        if (target.hurtTime > 0) {
            drawRoundedRect(context, 7, 10, 26, 26, 4, (Math.min(0x88, target.hurtTime * 16) << 24) | 0xEF4444);
        }
        SmoothUiRenderer.drawRoundedOutline(context, 6, 9, 28, 28, 4, target.hurtTime > 0 ? 0xCCEF4444 : ((0x66 << 24) | (accent & 0x00FFFFFF)));

        float hp = Math.max(0f, target.getHealth());
        float abs = Math.max(0f, target.getAbsorptionAmount());
        float maxHp = Math.max(1f, target.getMaxHealth());
        float totalHp = hp + abs;
        float ratio = Math.min(1f, hp / maxHp);

        String winTag = "";
        int winCol = TEXT_MUTED;
        if (VisualConfig.targetShowWinBadge && client.player != null && target != client.player) {
            float myHp = client.player.getHealth() + client.player.getAbsorptionAmount();
            if (myHp > totalHp + 0.5f) { winTag = "WIN"; winCol = TEXT_GREEN; }
            else if (myHp + 0.5f < totalHp) { winTag = "LOSE"; winCol = 0xFFEF4444; }
            else { winTag = "EVEN"; winCol = 0xFFF59E0B; }
        }

        String hpStr = VisualConfig.targetShowHpNumbers ? String.format("%.1f", totalHp) : "";
        float rightReserved = (hpStr.isEmpty() ? 0 : hudWidthF(hpStr) + 6) + (winTag.isEmpty() ? 0 : SmoothFontRenderer.getWidth(winTag, SmoothFontRenderer.SIZE_SMALL) + 6);
        String name = SmoothFontRenderer.trimToWidth(VisualState.maskName(target.getName().getString(), client), Math.max(44f, baseW - 44f - rightReserved), SmoothFontRenderer.SIZE_REGULAR);
        drawHudText(context, name, 39, 6, TEXT_WHITE);

        float rxCursor = baseW - 7f;
        if (VisualConfig.targetShowHpNumbers) {
            float hw = hudWidthF(hpStr);
            rxCursor -= hw;
            drawHudText(context, hpStr, rxCursor, 6, ratio > 0.5f ? TEXT_GREEN : (ratio > 0.25f ? 0xFFF59E0B : 0xFFEF4444));
            rxCursor -= 5f;
        }
        if (!winTag.isEmpty()) {
            float ww = SmoothFontRenderer.getWidth(winTag, SmoothFontRenderer.SIZE_SMALL);
            rxCursor -= (ww + 6f);
            drawRoundedRect(context, Math.round(rxCursor), 6, Math.round(ww + 6f), 10, 3, (0x24 << 24) | (winCol & 0x00FFFFFF));
            SmoothFontRenderer.drawCenteredY(context, winTag, rxCursor + 3f, 6, 10, winCol, SmoothFontRenderer.SIZE_SMALL);
        }

        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, Math.max(0.001f, (now - lastTargetAnimMs) / 1000.0f));
        lastTargetAnimMs = now;
        if (target.getId() != targetTrailId) {
            targetTrailId = target.getId();
            targetTrailRatio = ratio;
        } else if (targetTrailRatio > ratio) {
            targetTrailRatio = Math.max(ratio, targetTrailRatio - dt * 1.4f);
        } else {
            targetTrailRatio = ratio;
        }

        // Sleek Pulse gradient HP bar + absorption overlay
        int barX = 39;
        int barY = 20;
        int barW = baseW - 46;
        int barH = 6;
        drawRoundedRect(context, barX, barY, barW, barH, 3, 0x28FFFFFF);
        int trailW = Math.max(targetTrailRatio > 0 ? 4 : 0, Math.round(barW * targetTrailRatio));
        if (trailW > 0) {
            drawRoundedRect(context, barX, barY, trailW, barH, 3, 0xAAFFFFFF);
        }
        int fillW = Math.max(ratio > 0 ? 4 : 0, Math.round(barW * ratio));
        if (fillW > 0) {
            int colR = SmoothUiRenderer.lerpArgb(accent, 0xFFFFFFFF, 0.35f);
            SmoothUiRenderer.drawHorizontalGradient(context, barX, barY, fillW, barH, accent, colR);
            context.fill(barX, barY, barX + fillW, barY + 1, 0x35FFFFFF);
        }
        if (abs > 0.1f) {
            float absFrac = Math.min(1f, abs / maxHp);
            int absW = Math.max(3, Math.round(barW * absFrac));
            SmoothUiRenderer.drawHorizontalGradient(context, barX, barY + barH - 2, absW, 2, 0xFFF59E0B, 0xFFFDE047);
        }

        double dist = Math.sqrt(client.player.squaredDistanceTo(target));
        int pops = VisualConfig.isEnabled(VisualConfig.ModuleId.TOTEM_TRACKER) ? VisualState.getTotemPopCount(target.getId()) : 0;
        String distText = pops > 0 ? String.format("%.1fm • T:%d", dist, pops) : String.format("%.1fm", dist);
        SmoothFontRenderer.drawString(context, distText, 39, 31, pops > 0 ? 0xFFFBBF24 : TEXT_MUTED, SmoothFontRenderer.SIZE_SMALL);

        if (VisualConfig.targetShowArmor) {
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            int ax = baseW - 47;
            for (EquipmentSlot slot : slots) {
                ItemStack st = target.getEquippedStack(slot);
                if (!st.isEmpty()) {
                    context.getMatrices().pushMatrix();
                    context.getMatrices().translate(ax, 29);
                    context.getMatrices().scale(0.68f, 0.68f);
                    context.drawItem(st, 0, 0);
                    context.getMatrices().popMatrix();
                }
                ax += 10;
            }
        }

        context.getMatrices().popMatrix();
    }

    // ─── CPS Pill ───────────────────────────────────────────────────────

    private static String formatCpsText() {
        return switch (VisualConfig.cpsFormatPreset) {
            case 1 -> "LMB: " + VisualState.getLeftCps();
            case 2 -> "CPS: " + (VisualState.getLeftCps() + VisualState.getRightCps());
            default -> "CPS: " + VisualState.getLeftCps() + " | " + VisualState.getRightCps();
        };
    }

    private static void renderCpsPill(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.CPS_COUNTER, client);
        float scale = VisualConfig.cpsCounter.getScale();
        String text = formatCpsText();
        int baseW = 10 + hudWidth(text) + 14;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, 18, 8);
        drawPulsePillAccent(context, 18, VisualConfig.getAccentColor());
        drawHudTextCentered(context, text, 10, 0, 18, TEXT_WHITE);

        context.getMatrices().popMatrix();
    }

    // ─── KryticWorld Server & Session HUD ───────────────────────────────

    private static String formatServerInfoText(MinecraftClient client) {
        String host;
        if (VisualConfig.isEnabled(VisualConfig.ModuleId.STREAMER_MODE) && VisualConfig.streamerHideServer) {
            host = "Private Server";
        } else {
            ServerInfo info = client.getCurrentServerEntry();
            host = (info != null && info.address != null && !info.address.isEmpty()) ? info.address : "KryticWorld";
        }
        if (host.length() > 22) host = host.substring(0, 22);
        return VisualConfig.serverInfoShowSession ? (host + " | " + VisualState.getSessionDurationFormatted()) : host;
    }

    private static void renderServerInfoPill(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.SERVER_INFO, client);
        float scale = VisualConfig.serverInfo.getScale();
        String text = formatServerInfoText(client);
        int baseW = 12 + 6 + hudWidth(text) + 16;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, 18, 8);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, KV_ICON, 6, 3, 0f, 0f, 12, 12, 12, 12);
        drawHudTextCentered(context, text, 22, 0, 18, TEXT_WHITE);

        context.getMatrices().popMatrix();
    }

    // ─── Cooldowns HUD ──────────────────────────────────────────────────

    private record CooldownEntry(ItemStack stack, Identifier group, float progress) {}

    private static List<CooldownEntry> getActiveCooldowns(MinecraftClient client) {
        List<CooldownEntry> out = new ArrayList<>();
        ItemCooldownManager mgr = client.player.getItemCooldownManager();
        for (Item item : TRACKED_COOLDOWN_ITEMS) {
            ItemStack stack = new ItemStack(item);
            if (mgr.isCoolingDown(stack)) {
                float p = mgr.getCooldownProgress(stack, 0.0f);
                if (p > 0.001f) {
                    out.add(new CooldownEntry(stack, mgr.getGroup(stack), p));
                }
            }
        }
        return out;
    }

    private static void renderCooldowns(DrawContext context, MinecraftClient client) {
        List<CooldownEntry> list = getActiveCooldowns(client);
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (list.isEmpty() && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.COOLDOWNS, client);
        float scale = VisualConfig.cooldowns.getScale();
        int rows = Math.max(1, list.size());
        int baseW = 94;
        int baseH = 20 + rows * 17;
        int accent = VisualConfig.getAccentColor();

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 7);
        drawPulseHeader(context, baseW, "Кулдауны", null, accent);

        int y = 18;
        if (list.isEmpty()) {
            context.drawItem(new ItemStack(Items.ENDER_PEARL), 5, y);
            drawHudTextCentered(context, "Готов", 24, y, 16, TEXT_MUTED);
        } else {
            for (CooldownEntry entry : list) {
                context.drawItem(entry.stack, 5, y);
                String rem = VisualState.formatCooldownRemaining(entry.group, entry.progress);
                drawHudTextCentered(context, rem, 25, y, 13, TEXT_WHITE);
                if (VisualConfig.cooldownsShowBars) {
                    drawRoundedRect(context, 25, y + 13, baseW - 31, 2, 1, 0x24FFFFFF);
                    int barW = Math.max(2, Math.round((baseW - 31) * entry.progress));
                    SmoothUiRenderer.drawHorizontalGradient(context, 25, y + 13, barW, 2, accent, 0xFFFFFFFF);
                }
                y += 17;
            }
        }

        context.getMatrices().popMatrix();
    }

    // ─── Ping & TPS Pill ────────────────────────────────────────────────

    private static String formatTpsPingText(MinecraftClient client) {
        if (VisualConfig.tpsPingShowMs && VisualConfig.tpsPingShowTps) {
            return String.format("%d ms | TPS %.1f", getPing(client), VisualState.getEstimatedTps());
        } else if (VisualConfig.tpsPingShowMs) {
            return getPing(client) + " ms";
        }
        return String.format("TPS %.1f", VisualState.getEstimatedTps());
    }

    private static void renderTpsPingPill(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.TPS_PING, client);
        float scale = VisualConfig.tpsPing.getScale();
        int ping = getPing(client);
        double tps = VisualState.getEstimatedTps();
        String pStr = ping + " ms";
        String sep = " | ";
        String tStr = String.format("TPS %.1f", tps);

        int baseW = 10 + hudWidth(formatTpsPingText(client)) + 14;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, 18, 8);
        drawPulsePillAccent(context, 18, VisualConfig.getAccentColor());
        float cx = 10;
        if (VisualConfig.tpsPingShowMs) {
            int pCol = ping < 70 ? TEXT_GREEN : (ping < 140 ? 0xFFF59E0B : 0xFFEF4444);
            drawHudTextCentered(context, pStr, cx, 0, 18, pCol);
            cx += hudWidthF(pStr);
            if (VisualConfig.tpsPingShowTps) {
                drawHudTextCentered(context, sep, cx, 0, 18, TEXT_MUTED);
                cx += hudWidthF(sep);
            }
        }
        if (VisualConfig.tpsPingShowTps) {
            int tCol = tps >= 18.0 ? TEXT_GREEN : (tps >= 14.0 ? 0xFFF59E0B : 0xFFEF4444);
            drawHudTextCentered(context, tStr, cx, 0, 18, tCol);
        }

        context.getMatrices().popMatrix();
    }

    // ─── Combo Counter ──────────────────────────────────────────────────

    private static String getComboPrefix() {
        return switch (VisualConfig.comboLabelPreset) {
            case 1 -> "Hits: ";
            case 2 -> "Streak: ";
            default -> "Combo: ";
        };
    }

    private static void renderComboPill(DrawContext context, MinecraftClient client) {
        int combo = VisualState.getComboCount();
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (combo <= 0 && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.COMBO_HUD, client);
        float scale = VisualConfig.comboHud.getScale();
        String label = getComboPrefix();
        String val = String.valueOf(combo);
        int baseW = 10 + Math.max(hudWidth(label + "99"), hudWidth(label + val)) + 14;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, 18, 8);
        drawPulsePillAccent(context, 18, VisualConfig.getAccentColor());
        drawHudTextCentered(context, label, 10, 0, 18, TEXT_MUTED);
        drawHudTextCentered(context, val, 10 + hudWidthF(label), 0, 18, VisualConfig.getAccentColor());

        context.getMatrices().popMatrix();
    }

    // ─── Inventory HUD ──────────────────────────────────────────────────

    private static void renderInventoryHud(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.INVENTORY, client);
        float scale = VisualConfig.inventory.getScale();
        int topOff = VisualConfig.inventoryShowTitle ? 16 : 0;
        int baseW = 9 * 18 + 10;
        int baseH = topOff + 3 * 18 + 10;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 8);
        if (VisualConfig.inventoryShowTitle) {
            drawPulseHeader(context, baseW, "Инвентарь", null, VisualConfig.getAccentColor());
        }

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int slot = 9 + row * 9 + col;
                int ix = 5 + col * 18;
                int iy = 5 + topOff + row * 18;
                if (VisualConfig.inventoryShowGrid) {
                    drawRoundedRect(context, ix, iy, 17, 17, 3, 0x16FFFFFF);
                }
                ItemStack stack = client.player.getInventory().getStack(slot);
                if (!stack.isEmpty()) {
                    context.drawItem(stack, ix + 1, iy + 1);
                    context.drawStackOverlay(client.textRenderer, stack, ix + 1, iy + 1);
                }
            }
        }

        context.getMatrices().popMatrix();
    }

    // ─── Toast Notification ─────────────────────────────────────────────

    private static void renderToast(DrawContext context, MinecraftClient client) {
        String msg = VisualState.getActiveToast();
        if (msg == null) return;
        float alpha = VisualState.getToastAlpha();
        if (alpha <= 0.02f) return;

        int sw = context.getScaledWindowWidth();
        int tw = hudWidth(msg) + 34;
        int th = 22;
        int tx = (sw - tw) / 2;
        int ty = 8;
        if (VisualConfig.island.enabled) {
            Bounds ib = getModuleBounds(VisualConfig.ModuleId.ISLAND, client);
            if (ib.y < 60 && Math.abs((ib.x + ib.w / 2) - sw / 2) < (tw / 2 + ib.w / 2 + 8)) {
                ty = ib.y + ib.h + 6;
            }
        }

        int aBg = Math.round(0x9C * alpha);
        int bgCol = (aBg << 24) | 0x090C14;
        int borderCol = (Math.round(0x66 * alpha) << 24) | (VisualConfig.getAccentColor() & 0x00FFFFFF);
        int glassRim = (Math.round(0x2E * alpha) << 24) | 0xFFFFFF;
        int textCol = (Math.round(0xFF * alpha) << 24) | 0xF8FAFC;

        drawRoundedRect(context, tx, ty, tw, th, 11, bgCol);
        drawRoundedOutline(context, tx, ty, tw, th, 11, glassRim);
        drawRoundedOutline(context, tx, ty, tw, th, 11, borderCol);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, KV_ICON, tx + 8, ty + 4, 0f, 0f, 14, 14, 14, 14);
        drawHudTextCentered(context, msg, tx + 26, ty, th, textCol);
    }

    // ─── Drawing Primitives (Pulse Glassmorphism) ───────────────────────

    static int hudWidth(String text) {
        return (int) Math.ceil(hudWidthF(text));
    }

    static float hudWidthF(String text) {
        return SmoothFontRenderer.getWidth(text, SmoothFontRenderer.SIZE_REGULAR);
    }

    static void drawHudCard(DrawContext context, int x, int y, int w, int h, int baseRadius) {
        int r = VisualConfig.applyCornerRadius(baseRadius);
        int bg = VisualConfig.getIslandBgColor();
        int alpha = (bg >>> 24) & 0xFF;
        int accent = VisualConfig.getAccentColor() & 0x00FFFFFF;
        SmoothUiRenderer.drawPulseGlassCard(context, x, y, w, h, r, alpha, accent, VisualConfig.hudStyle);
    }

    static void drawPulsePillAccent(DrawContext context, int h, int accent) {
        drawRoundedRect(context, 5, 4, 2, Math.max(4, h - 8), 1, accent);
    }

    static void drawPulseHeader(DrawContext context, int w, String title, String badge, int accent) {
        drawRoundedRect(context, 6, 4, 2, 8, 1, accent);
        drawHudText(context, title, 11, 3, TEXT_WHITE);
        if (badge != null && !badge.isEmpty()) {
            float bw = SmoothFontRenderer.getWidth(badge, SmoothFontRenderer.SIZE_SMALL) + 6f;
            int bx = w - Math.round(bw) - 6;
            drawRoundedRect(context, bx, 3, Math.round(bw), 10, 3, (0x2A << 24) | (accent & 0x00FFFFFF));
            SmoothFontRenderer.drawCenteredY(context, badge, bx + 3f, 3, 10, accent, SmoothFontRenderer.SIZE_SMALL);
        }
        context.fill(5, 15, w - 5, 16, 0x1AFFFFFF);
    }

    private static void drawAlertCard(DrawContext context, int w, int h, int bgHex, int rimHex, String msg, int textHex) {
        boolean pulseOn = !VisualConfig.alertPulseAnim || ((System.currentTimeMillis() / 350L) % 2L == 0L);
        int bg = (pulseOn ? 0xC8 : 0x88) << 24 | (bgHex & 0x00FFFFFF);
        int r = VisualConfig.applyCornerRadius(7);
        drawRoundedRect(context, 0, 0, w, h, r, bg);
        if (w > 6) {
            context.fillGradient(3, 1, w - 3, h / 2, 0x16FFFFFF, 0x00FFFFFF);
        }
        SmoothUiRenderer.drawRoundedOutline(context, 0, 0, w, h, r, 0xFF000000 | (rimHex & 0x00FFFFFF));
        drawHudTextCentered(context, msg, (w - hudWidthF(msg)) * 0.5f, 0, h, 0xFF000000 | (textHex & 0x00FFFFFF));
    }

    static void drawHudText(DrawContext context, String text, float x, float y, int color) {
        if (VisualConfig.textShadow) {
            int alpha = (color >>> 24) & 0xFF;
            int shadowCol = ((alpha * 140 / 255) << 24);
            SmoothFontRenderer.drawString(context, text, x + 0.7f, y + 0.7f, shadowCol, SmoothFontRenderer.SIZE_REGULAR);
        }
        SmoothFontRenderer.drawString(context, text, x, y, color, SmoothFontRenderer.SIZE_REGULAR);
    }

    static void drawHudTextCentered(DrawContext context, String text, float x, float boxY, float boxH, int color) {
        if (VisualConfig.textShadow) {
            int alpha = (color >>> 24) & 0xFF;
            int shadowCol = ((alpha * 140 / 255) << 24);
            SmoothFontRenderer.drawCenteredY(context, text, x + 0.7f, boxY + 0.7f, boxH, shadowCol, SmoothFontRenderer.SIZE_REGULAR);
        }
        SmoothFontRenderer.drawCenteredY(context, text, x, boxY, boxH, color, SmoothFontRenderer.SIZE_REGULAR);
    }

    // ─── Custom Scoreboard ──────────────────────────────────────────────

    public static void renderCustomScoreboard(DrawContext context, MinecraftClient client, ScoreboardObjective objective) {
        if (client.player == null || objective == null) return;
        if (VisualConfig.hideOnF1 && client.options.hudHidden) return;
        if (VisualConfig.hideInDebug && client.getDebugHud().shouldShowDebugHud()) return;

        Scoreboard sb = objective.getScoreboard();
        List<ScoreboardEntry> entries = sb.getScoreboardEntries(objective).stream()
                .filter(e -> !e.hidden())
                .sorted(Comparator.comparingInt(ScoreboardEntry::value).reversed()
                        .thenComparing(ScoreboardEntry::owner, String.CASE_INSENSITIVE_ORDER))
                .limit(15)
                .toList();

        String title = objective.getDisplayName().getString();
        List<String> lines = new ArrayList<>();
        List<String> scores = new ArrayList<>();
        float maxW = hudWidthF(title);

        for (ScoreboardEntry entry : entries) {
            Team team = sb.getScoreHolderTeam(entry.owner());
            String line = Team.decorateName(team, entry.name()).getString();
            String scoreStr = VisualConfig.scoreboardHideNumbers ? "" : String.valueOf(entry.value());
            lines.add(line);
            scores.add(scoreStr);
            float rowW = hudWidthF(line) + (scoreStr.isEmpty() ? 0 : 12 + hudWidthF(scoreStr));
            if (rowW > maxW) maxW = rowW;
        }

        int baseW = Math.max(100, (int) Math.ceil(maxW) + 16);
        int baseH = 20 + Math.max(1, lines.size()) * 11;
        float scale = VisualConfig.scoreboard.getScale();
        int screenW = client.getWindow().getScaledWidth();
        int screenH = client.getWindow().getScaledHeight();
        int scaledW = Math.round(baseW * scale);
        int scaledH = Math.round(baseH * scale);
        int px = Math.round(VisualConfig.scoreboard.normX * Math.max(0, screenW - scaledW));
        int py = Math.round(VisualConfig.scoreboard.normY * Math.max(0, screenH - scaledH));

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(px, py);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawPulseHeader(context, baseW, SmoothFontRenderer.trimToWidth(title, baseW - 18f, SmoothFontRenderer.SIZE_REGULAR), null, VisualConfig.getAccentColor());

        int y = 18;
        for (int i = 0; i < lines.size(); i++) {
            drawHudText(context, lines.get(i), 8, y, TEXT_WHITE);
            String sc = scores.get(i);
            if (!sc.isEmpty()) {
                drawHudText(context, sc, baseW - 8 - hudWidthF(sc), y, 0xFFEF4444);
            }
            y += 11;
        }

        context.getMatrices().popMatrix();
    }

    // ─── Custom Bossbar ─────────────────────────────────────────────────

    public static void renderCustomBossbar(DrawContext context, MinecraftClient client, Map<UUID, ClientBossBar> bossBars) {
        if (client.player == null || bossBars == null || bossBars.isEmpty()) return;
        if (VisualConfig.hideOnF1 && client.options.hudHidden) return;
        if (VisualConfig.hideInDebug && client.getDebugHud().shouldShowDebugHud()) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.BOSSBAR, client);
        float scale = VisualConfig.bossbar.getScale();
        int baseW = 184;
        int rowH = 22;
        int accent = VisualConfig.getAccentColor();

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        int y = 0;
        int shown = 0;
        for (ClientBossBar bar : bossBars.values()) {
            if (shown >= VisualConfig.bossbarMaxCount) break;
            drawHudCard(context, 0, y, baseW, rowH, 8);
            String title = SmoothFontRenderer.trimToWidth(bar.getName().getString(), baseW - 16f, SmoothFontRenderer.SIZE_REGULAR);
            float tw = hudWidthF(title);
            drawHudText(context, title, (baseW - tw) * 0.5f, y + 3, TEXT_WHITE);

            int barX = 10;
            int barY = y + 14;
            int barW = baseW - 20;
            drawRoundedRect(context, barX, barY, barW, 4, 2, 0x26FFFFFF);
            int fillW = Math.max(bar.getPercent() > 0.01f ? 4 : 0, Math.round(barW * Math.max(0f, Math.min(1f, bar.getPercent()))));
            if (fillW > 0) {
                if (VisualConfig.bossbarStyle == 0) {
                    int colR = SmoothUiRenderer.lerpArgb(accent, 0xFFFFFFFF, 0.3f);
                    SmoothUiRenderer.drawHorizontalGradient(context, barX, barY, fillW, 4, accent, colR);
                } else {
                    drawRoundedRect(context, barX, barY, fillW, 4, 2, accent);
                }
            }
            y += rowH + 4;
            shown++;
        }

        context.getMatrices().popMatrix();
    }

    private static void renderScoreboardPreview(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.SCOREBOARD, client);
        float scale = VisualConfig.scoreboard.getScale();
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, 132, 54, 8);
        drawHudText(context, "KryticWorld", 34, 4, VisualConfig.getAccentColor());
        drawHudText(context, "Игрок: " + VisualState.maskName(client.player.getName().getString(), client), 8, 18, TEXT_WHITE);
        drawHudText(context, "Пинг: " + getPing(client) + " ms", 8, 30, TEXT_MUTED);
        context.getMatrices().popMatrix();
    }

    private static void renderBossbarPreview(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.BOSSBAR, client);
        float scale = VisualConfig.bossbar.getScale();
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, 184, 22, 8);
        String title = "Bossbar Preview";
        drawHudText(context, title, (184 - hudWidthF(title)) * 0.5f, 3, TEXT_WHITE);
        drawRoundedRect(context, 10, 14, 164, 4, 2, 0xFF272733);
        drawRoundedRect(context, 10, 14, 115, 4, 2, VisualConfig.getAccentColor());
        context.getMatrices().popMatrix();
    }

    // ─── Compass HUD ────────────────────────────────────────────────────

    private static void renderCompassHud(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.COMPASS, client);
        float scale = VisualConfig.compass.getScale();
        int baseW = 160;
        int baseH = 20;

        float yaw = ((client.player.getYaw() % 360f) + 360f) % 360f;
        String[] dirs = { "S", "SW", "W", "NW", "N", "NE", "E", "SE" };

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 8);
        context.fill(baseW / 2, 2, baseW / 2 + 1, 5, VisualConfig.getAccentColor());

        for (int i = 0; i < dirs.length; i++) {
            float angle = i * 45f;
            float diff = ((angle - yaw + 540f) % 360f) - 180f;
            if (Math.abs(diff) <= 75f) {
                float px = baseW * 0.5f + (diff / 75f) * (baseW * 0.44f);
                boolean cardinal = (i % 2 == 0);
                int col = cardinal ? TEXT_WHITE : TEXT_MUTED;
                float w = hudWidthF(dirs[i]);
                drawHudTextCentered(context, dirs[i], px - w * 0.5f, 3, baseH - 3, col);
            }
        }
        context.getMatrices().popMatrix();
    }

    // ─── Clock HUD ──────────────────────────────────────────────────────

    private static String formatClockText(MinecraftClient client) {
        String pat = VisualConfig.clock24h ? "HH:mm" : "hh:mm a";
        String realTime = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern(pat));
        if (!VisualConfig.clockShowMcTime) return realTime;
        long wt = client.world != null ? (client.world.getTimeOfDay() % 24000L) : 0L;
        int mcH = (int) ((wt / 1000L + 6) % 24);
        int mcM = (int) ((wt % 1000L) * 60 / 1000L);
        return String.format("%s | MC %02d:%02d", realTime, mcH, mcM);
    }

    private static void renderClockPill(DrawContext context, MinecraftClient client) {
        String text = formatClockText(client);
        Bounds b = getModuleBounds(VisualConfig.ModuleId.CLOCK, client);
        float scale = VisualConfig.clock.getScale();
        int baseW = 10 + hudWidth(text) + 14;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, 18, 8);
        drawPulsePillAccent(context, 18, VisualConfig.getAccentColor());
        drawHudTextCentered(context, text, 10, 0, 18, TEXT_WHITE);
        context.getMatrices().popMatrix();
    }

    // ─── Biome HUD ──────────────────────────────────────────────────────

    private static String formatBiomeText(MinecraftClient client) {
        if (client.world == null || client.player == null) return "Plains";
        String raw = client.world.getBiome(client.player.getBlockPos()).getKey()
                .map(k -> k.getValue().getPath()).orElse("plains");
        String[] parts = raw.split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        if (VisualConfig.biomeShowHeight) {
            sb.append(" (Y:").append(client.player.getBlockY()).append(')');
        }
        return sb.toString();
    }

    private static void renderBiomePill(DrawContext context, MinecraftClient client) {
        String text = formatBiomeText(client);
        Bounds b = getModuleBounds(VisualConfig.ModuleId.BIOME, client);
        float scale = VisualConfig.biome.getScale();
        int baseW = 10 + hudWidth(text) + 14;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, 18, 8);
        drawPulsePillAccent(context, 18, VisualConfig.getAccentColor());
        drawHudTextCentered(context, text, 10, 0, 18, TEXT_WHITE);
        context.getMatrices().popMatrix();
    }

    // ─── FPS Graph HUD ──────────────────────────────────────────────────

    private static void renderFpsGraphHud(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.FPS_GRAPH, client);
        float scale = VisualConfig.fpsGraph.getScale();
        int baseW = 104;
        int baseH = 38;
        int[] samples = VisualState.getFpsSamplesOrdered();
        int maxFps = 60;
        long sum = 0;
        for (int s : samples) {
            if (s > maxFps) maxFps = s;
            sum += s;
        }
        int avg = (int) (sum / Math.max(1, samples.length));

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        int accent = VisualConfig.getAccentColor();
        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawPulseHeader(context, baseW, client.getCurrentFps() + " FPS", VisualConfig.fpsGraphShowAvg ? ("~" + avg) : null, accent);

        int gx = 6, gy = 17, gw = baseW - 12, gh = 17;
        for (int i = 0; i < samples.length; i++) {
            float frac = Math.min(1f, samples[i] / (float) maxFps);
            int bh = Math.max(1, Math.round(gh * frac));
            int bx = gx + i * 2;
            if (bx + 1 > gx + gw) break;
            if (VisualConfig.fpsGraphFill) {
                context.fillGradient(bx, gy + gh - bh, bx + 2, gy + gh, accent, (0x28 << 24) | (accent & 0x00FFFFFF));
            } else {
                context.fill(bx, gy + gh - bh, bx + 2, gy + gh - bh + 2, accent);
            }
        }
        context.getMatrices().popMatrix();
    }

    // ─── Speedometer (BPS / Km/h) ───────────────────────────────────────

    private static String formatSpeedText() {
        double bps = VisualState.getCurrentBps();
        return switch (VisualConfig.speedUnitPreset) {
            case 1 -> String.format("%.1f км/ч", bps * 3.6);
            case 2 -> String.format("%.2f m/s", bps);
            default -> String.format("%.1f BPS", bps);
        };
    }

    private static void renderSpeedometerPill(DrawContext context, MinecraftClient client) {
        String text = formatSpeedText();
        Bounds b = getModuleBounds(VisualConfig.ModuleId.SPEEDOMETER, client);
        float scale = VisualConfig.speedometer.getScale();
        int baseW = 10 + Math.max(hudWidth("00.00 км/ч"), hudWidth(text)) + 14;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, 18, 8);
        drawPulsePillAccent(context, 18, VisualConfig.getAccentColor());
        drawHudTextCentered(context, text, 10, 0, 18, TEXT_WHITE);
        context.getMatrices().popMatrix();
    }

    // ─── Session Stats ──────────────────────────────────────────────────

    private static void renderSessionStatsHud(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.SESSION_STATS, client);
        float scale = VisualConfig.sessionStats.getScale();
        int baseW = 114, baseH = 48;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawPulseHeader(context, baseW, "Сессия", VisualState.getSessionDurationFormatted(), VisualConfig.getAccentColor());
        drawHudText(context, "Удары: " + VisualState.getSessionHits(), 7, 19, TEXT_WHITE);
        String line2 = VisualConfig.sessionShowKd
                ? String.format("K/D: %d / %d", VisualState.getSessionKills(), VisualState.getSessionDeaths())
                : ("Смерти: " + VisualState.getSessionDeaths());
        drawHudText(context, line2, 7, 32, TEXT_MUTED);
        context.getMatrices().popMatrix();
    }

    // ─── Held Item Durability ───────────────────────────────────────────

    private static void renderHeldItemPill(DrawContext context, MinecraftClient client) {
        ItemStack stack = client.player.getMainHandStack();
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if ((stack.isEmpty() || !stack.isDamageable()) && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.HELD_ITEM, client);
        float scale = VisualConfig.heldItem.getScale();
        int baseW = 102, baseH = 24;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);

        if (!stack.isEmpty() && stack.isDamageable()) {
            context.drawItem(stack, 5, 4);
            int max = Math.max(1, stack.getMaxDamage());
            int rem = Math.max(0, max - stack.getDamage());
            int pct = Math.max(0, Math.round((rem * 100f) / max));
            int col = pct > 50 ? TEXT_GREEN : (pct > 25 ? 0xFFF59E0B : 0xFFEF4444);
            String txt = VisualConfig.heldItemExactNum ? (rem + " (" + pct + "%)") : (pct + "%");
            drawHudTextCentered(context, txt, 25, 0, VisualConfig.heldItemShowBar ? 18 : baseH, col);
            if (VisualConfig.heldItemShowBar) {
                drawRoundedRect(context, 25, 18, baseW - 31, 2, 1, 0x24FFFFFF);
                drawRoundedRect(context, 25, 18, Math.max(2, Math.round((baseW - 31) * (pct / 100f))), 2, 1, col);
            }
        } else {
            context.drawItem(new ItemStack(Items.DIAMOND_SWORD), 5, 4);
            drawHudTextCentered(context, "1561 (100%)", 25, 0, baseH, TEXT_MUTED);
        }
        context.getMatrices().popMatrix();
    }

    // ─── Ping Graph HUD ─────────────────────────────────────────────────

    private static void renderPingGraphHud(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.PING_GRAPH, client);
        float scale = VisualConfig.pingGraph.getScale();
        int baseW = 104, baseH = 38;
        int[] samples = VisualState.getPingSamplesOrdered();
        int maxPing = 100;
        for (int s : samples) if (s > maxPing) maxPing = s;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        int ping = getPing(client);
        int col = !VisualConfig.pingGraphColorCoded ? VisualConfig.getAccentColor()
                : (ping < 80 ? TEXT_GREEN : (ping < 150 ? 0xFFF59E0B : 0xFFEF4444));
        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawPulseHeader(context, baseW, ping + " ms", null, col);

        int gx = 6, gy = 17, gw = baseW - 12, gh = 17;
        for (int i = 0; i < samples.length; i++) {
            float frac = Math.min(1f, samples[i] / (float) maxPing);
            int bh = Math.max(1, Math.round(gh * frac));
            int bx = gx + i * 2;
            if (bx + 1 > gx + gw) break;
            int barCol = !VisualConfig.pingGraphColorCoded ? col
                    : (samples[i] < 80 ? TEXT_GREEN : (samples[i] < 150 ? 0xFFF59E0B : 0xFFEF4444));
            context.fillGradient(bx, gy + gh - bh, bx + 2, gy + gh, barCol, (0x28 << 24) | (barCol & 0x00FFFFFF));
        }
        context.getMatrices().popMatrix();
    }

    // ─── Media Player HUD ───────────────────────────────────────────────

    private static void renderMediaHud(DrawContext context, MinecraftClient client) {
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (!MediaLyricsManager.hasTrack() && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.MEDIA_HUD, client);
        float scale = VisualConfig.mediaHud.getScale();
        int baseW = 152, baseH = 32;
        int accent = VisualConfig.getAccentColor();

        String title = MediaLyricsManager.hasTrack() ? MediaLyricsManager.getCurrentTitle() : "Нет активного трека";
        String artist = MediaLyricsManager.hasTrack() ? MediaLyricsManager.getCurrentArtist() : "Включи музыку в плеере";
        double dur = Math.max(1.0, MediaLyricsManager.getDurationSec());
        double pos = MediaLyricsManager.getInterpolatedPositionSec();
        float frac = MediaLyricsManager.hasTrack() ? (float) Math.max(0.0, Math.min(1.0, pos / dur)) : 0.0f;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawPulsePillAccent(context, 18, accent);
        String tShow = SmoothFontRenderer.trimToWidth(title, baseW - 18f, SmoothFontRenderer.SIZE_REGULAR);
        String aShow = SmoothFontRenderer.trimToWidth(artist, baseW - (VisualConfig.mediaHudShowTime ? 48f : 18f), SmoothFontRenderer.SIZE_SMALL);
        drawHudText(context, tShow, 10, 4, TEXT_WHITE);
        SmoothFontRenderer.drawString(context, aShow, 10, 15, TEXT_MUTED, SmoothFontRenderer.SIZE_SMALL);
        if (VisualConfig.mediaHudShowTime && MediaLyricsManager.hasTrack()) {
            int ps = (int) pos;
            String tm = String.format("%d:%02d", ps / 60, ps % 60);
            SmoothFontRenderer.drawString(context, tm, baseW - SmoothFontRenderer.getWidth(tm, SmoothFontRenderer.SIZE_SMALL) - 7, 15, TEXT_MUTED, SmoothFontRenderer.SIZE_SMALL);
        }

        drawRoundedRect(context, 7, 25, baseW - 14, 3, 1, 0x26FFFFFF);
        int fillW = Math.max(frac > 0.01f ? 3 : 0, Math.round((baseW - 14) * frac));
        if (fillW > 0) {
            SmoothUiRenderer.drawHorizontalGradient(context, 7, 25, fillW, 3, accent, 0xFFFFFFFF);
        }
        context.getMatrices().popMatrix();
    }

    // ─── Armor Status Alert ─────────────────────────────────────────────

    private static void renderArmorAlert(DrawContext context, MinecraftClient client) {
        int thr = VisualConfig.alertArmorPctPreset == 0 ? 10 : (VisualConfig.alertArmorPctPreset == 2 ? 25 : 15);
        boolean low = false;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack st = client.player.getEquippedStack(slot);
            if (!st.isEmpty() && st.isDamageable()) {
                int max = st.getMaxDamage();
                int rem = max - st.getDamage();
                if (max > 0 && (rem * 100f / max) < thr) {
                    low = true;
                    break;
                }
            }
        }
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (!low && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.ARMOR_ALERT, client);
        float scale = VisualConfig.armorAlert.getScale();

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawAlertCard(context, 112, 18, 0x7F1D1D, 0xEF4444, "! Броня < " + thr + "% !", 0xFCA5A5);
        context.getMatrices().popMatrix();
    }

    // ─── Hit Distance HUD ───────────────────────────────────────────────

    private static String formatHitDistanceText() {
        double d = VisualState.getLastHitDist();
        return String.format("Reach: %.2f m", d > 0 ? d : 2.85);
    }

    private static void renderHitDistancePill(DrawContext context, MinecraftClient client) {
        double d = VisualState.getLastHitDist();
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (d <= 0.0 && !inChat) return;

        String text = formatHitDistanceText();
        Bounds b = getModuleBounds(VisualConfig.ModuleId.HIT_DISTANCE, client);
        float scale = VisualConfig.hitDistance.getScale();
        int baseW = 10 + Math.max(hudWidth("Reach: 3.00 m"), hudWidth(text)) + 14;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, 18, 8);
        drawPulsePillAccent(context, 18, VisualConfig.getAccentColor());
        drawHudTextCentered(context, text, 10, 0, 18, TEXT_WHITE);
        context.getMatrices().popMatrix();
    }

    // ─── Chunk Coords HUD ───────────────────────────────────────────────

    private static String formatChunkText(MinecraftClient client) {
        int bx = (int) Math.floor(client.player.getX());
        int bz = (int) Math.floor(client.player.getZ());
        int cx = bx >> 4;
        int cz = bz >> 4;
        return String.format("Chunk: %d, %d [%d, %d]", cx, cz, bx & 15, bz & 15);
    }

    private static void renderChunkPill(DrawContext context, MinecraftClient client) {
        String text = formatChunkText(client);
        Bounds b = getModuleBounds(VisualConfig.ModuleId.CHUNK_HUD, client);
        float scale = VisualConfig.chunkHud.getScale();
        int baseW = 10 + hudWidth(text) + 14;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, 18, 8);
        drawPulsePillAccent(context, 18, VisualConfig.getAccentColor());
        drawHudTextCentered(context, text, 10, 0, 18, TEXT_WHITE);
        context.getMatrices().popMatrix();
    }

    // ─── Crosshair Hitmarker ────────────────────────────────────────────

    private static void renderHitmarker(DrawContext context) {
        float alpha = VisualState.getHitmarkerAlpha();
        if (alpha <= 0.02f) return;
        int cx = context.getScaledWindowWidth() / 2;
        int cy = context.getScaledWindowHeight() / 2;
        int rgb = VisualConfig.hitmarkerColorIndex == 6 ? 0xFFFFFF : (VisualConfig.getExtraColorRgb(VisualConfig.hitmarkerColorIndex, 0f) & 0x00FFFFFF);
        int col = (Math.round(255 * alpha) << 24) | rgb;
        int end = VisualConfig.hitmarkerSizePreset == 0 ? 5 : (VisualConfig.hitmarkerSizePreset == 2 ? 9 : 7);

        for (int i = 3; i <= end; i++) {
            context.fill(cx - i, cy - i, cx - i + 1, cy - i + 1, col);
            context.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, col);
            context.fill(cx - i, cy + i, cx - i + 1, cy + i + 1, col);
            context.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, col);
        }
    }

    // ─── Potion Alert ───────────────────────────────────────────────────

    private static void renderPotionAlert(DrawContext context, MinecraftClient client) {
        int secThr = VisualConfig.alertPotionSecPreset == 0 ? 5 : (VisualConfig.alertPotionSecPreset == 2 ? 15 : 10);
        String expiringName = null;
        int expiringSec = 999;
        for (StatusEffectInstance eff : client.player.getStatusEffects()) {
            if (eff.getEffectType().value().isBeneficial() && !eff.isInfinite() && eff.getDuration() > 0 && eff.getDuration() < secThr * 20) {
                int s = Math.max(1, eff.getDuration() / 20);
                if (s < expiringSec) {
                    expiringSec = s;
                    expiringName = eff.getEffectType().value().getName().getString();
                }
            }
        }
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (expiringName == null && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.POTION_ALERT, client);
        float scale = VisualConfig.potionAlert.getScale();
        int baseW = 118, baseH = 18;
        String msg = expiringName != null
                ? SmoothFontRenderer.trimToWidth("! " + expiringName + " " + expiringSec + "с !", baseW - 12f, SmoothFontRenderer.SIZE_REGULAR)
                : "! Зелье < " + secThr + "с !";

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawAlertCard(context, baseW, baseH, 0x78350F, 0xF59E0B, msg, 0xFDE68A);
        context.getMatrices().popMatrix();
    }

    private static void renderPickupLogger(DrawContext context, MinecraftClient client) {
        var logs = VisualState.getPickupLog();
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (logs.isEmpty() && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.PICKUP_LOGGER, client);
        float scale = VisualConfig.pickupLogger.getScale();
        int baseW = 132;
        int maxRows = Math.max(1, VisualConfig.pickupLoggerLimit);
        int rows = Math.max(1, Math.min(maxRows, logs.size()));
        int baseH = 20 + rows * 16;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawPulseHeader(context, baseW, "Подобрано", null, VisualConfig.getAccentColor());

        if (logs.isEmpty()) {
            drawHudText(context, "+1 Предмет", 7, 21, TEXT_MUTED);
        } else {
            int y = 19;
            int shown = 0;
            for (VisualState.PickupEntry pe : logs) {
                if (shown >= maxRows) break;
                context.getMatrices().pushMatrix();
                context.getMatrices().translate(6, y);
                context.getMatrices().scale(0.8f, 0.8f);
                context.drawItem(pe.stack(), 0, 0);
                context.getMatrices().popMatrix();
                String itemName = SmoothFontRenderer.trimToWidth(pe.stack().getName().getString(), 74, SmoothFontRenderer.SIZE_SMALL);
                SmoothFontRenderer.drawCenteredY(context, "+" + pe.count() + " " + itemName, 22, y, 14, TEXT_WHITE, SmoothFontRenderer.SIZE_SMALL);
                y += 16;
                shown++;
            }
        }

        context.getMatrices().popMatrix();
    }

    private static void renderTotemAlert(DrawContext context, MinecraftClient client) {
        int totems = countTotems(client);
        boolean hasOffhand = client.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if ((hasOffhand && totems > 1) && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.TOTEM_ALERT, client);
        float scale = VisualConfig.totemAlert.getScale();
        String msg = !hasOffhand ? "! Нет тотема в руке !" : "! Мало тотемов: " + totems + " !";

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawAlertCard(context, 126, 18, 0x7F1D1D, 0xEF4444, msg, 0xFCA5A5);
        context.getMatrices().popMatrix();
    }

    private static void renderElytraAlert(DrawContext context, MinecraftClient client) {
        int thr = VisualConfig.alertArmorPctPreset == 0 ? 10 : (VisualConfig.alertArmorPctPreset == 2 ? 25 : 15);
        ItemStack chest = client.player.getEquippedStack(EquipmentSlot.CHEST);
        boolean warn = chest.isOf(Items.ELYTRA) && chest.isDamageable()
                && ((chest.getMaxDamage() - chest.getDamage()) * 100f / Math.max(1, chest.getMaxDamage())) < thr;
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (!warn && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.ELYTRA_ALERT, client);
        float scale = VisualConfig.elytraAlert.getScale();

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawAlertCard(context, 126, 18, 0x78350F, 0xF59E0B, "! Элитры < " + thr + "% !", 0xFDE68A);
        context.getMatrices().popMatrix();
    }

    private static void renderLagAlert(DrawContext context, MinecraftClient client) {
        int pingThr = VisualConfig.alertLagPingPreset == 0 ? 140 : (VisualConfig.alertLagPingPreset == 2 ? 250 : 180);
        double tps = VisualState.getEstimatedTps();
        int ping = getPing(client);
        boolean warn = tps < 16.0 || ping > pingThr;
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (!warn && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.LAG_ALERT, client);
        float scale = VisualConfig.lagAlert.getScale();
        String msg = ping > pingThr ? ("! Пинг: " + ping + "ms !") : String.format("! TPS: %.1f !", tps);

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawAlertCard(context, 126, 18, 0x7C2D12, 0xF97316, msg, 0xFED7AA);
        context.getMatrices().popMatrix();
    }

    private static void renderCombatLog(DrawContext context, MinecraftClient client) {
        var entries = VisualState.getCombatLogEntries();
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (entries.isEmpty() && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.COMBAT_LOG_HUD, client);
        float scale = VisualConfig.combatLog.getScale();
        int baseW = 136;
        int maxRows = Math.max(1, VisualConfig.combatLogLimit);
        int rows = Math.max(1, Math.min(maxRows, entries.size()));
        int baseH = 20 + rows * 12;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawPulseHeader(context, baseW, "Combat Log", null, VisualConfig.getAccentColor());

        if (entries.isEmpty()) {
            SmoothFontRenderer.drawString(context, "Нет событий", 7, 19, TEXT_MUTED, SmoothFontRenderer.SIZE_SMALL);
        } else {
            int y = 19;
            int shown = 0;
            for (String line : entries) {
                if (shown >= maxRows) break;
                String trimmed = SmoothFontRenderer.trimToWidth(line, baseW - 14f, SmoothFontRenderer.SIZE_SMALL);
                SmoothFontRenderer.drawString(context, trimmed, 7, y, TEXT_WHITE, SmoothFontRenderer.SIZE_SMALL);
                y += 12;
                shown++;
            }
        }
        context.getMatrices().popMatrix();
    }

    private static String formatKillCounterText() {
        int kills = VisualState.getSessionKills();
        int deaths = Math.max(1, VisualState.getSessionDeaths());
        double kd = kills / (double) deaths;
        return VisualConfig.killCounterShowKd ? String.format("Kills: %d (%.1f K/D)", kills, kd) : ("Kills: " + kills);
    }

    private static void renderKillCounter(DrawContext context, MinecraftClient client) {
        String text = formatKillCounterText();
        Bounds b = getModuleBounds(VisualConfig.ModuleId.KILL_COUNTER, client);
        float scale = VisualConfig.killCounter.getScale();
        int baseW = 10 + hudWidth(text) + 14;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, 18, 8);
        drawPulsePillAccent(context, 18, VisualConfig.getAccentColor());
        drawHudTextCentered(context, text, 10, 0, 18, TEXT_WHITE);
        context.getMatrices().popMatrix();
    }

    private static void renderLowHpAlert(DrawContext context, MinecraftClient client) {
        float thr = VisualConfig.alertLowHpPreset == 0 ? 4.0f : (VisualConfig.alertLowHpPreset == 2 ? 8.0f : 6.0f);
        float hp = client.player.getHealth();
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (hp > thr && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.LOW_HP_ALERT, client);
        float scale = VisualConfig.lowHpAlert.getScale();

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawAlertCard(context, 124, 18, 0x7F1D1D, 0xEF4444, String.format("! LOW HP: %.1f !", hp), 0xFCA5A5);
        context.getMatrices().popMatrix();
    }

    private static void renderPvpSupplies(DrawContext context, MinecraftClient client) {
        int totems = countItem(client, Items.TOTEM_OF_UNDYING);
        int gapples = countItem(client, Items.GOLDEN_APPLE) + countItem(client, Items.ENCHANTED_GOLDEN_APPLE);
        int pearls = countItem(client, Items.ENDER_PEARL);
        int arrows = countItem(client, Items.ARROW) + countItem(client, Items.TIPPED_ARROW) + countItem(client, Items.SPECTRAL_ARROW);

        Bounds b = getModuleBounds(VisualConfig.ModuleId.PVP_SUPPLIES, client);
        float scale = VisualConfig.pvpSupplies.getScale();
        boolean compact = VisualConfig.pvpSuppliesCompact;
        int baseW = compact ? 116 : 152, baseH = 24;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);

        Item[] icons = compact
                ? new Item[]{Items.TOTEM_OF_UNDYING, Items.GOLDEN_APPLE, Items.ENDER_PEARL}
                : new Item[]{Items.TOTEM_OF_UNDYING, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.ARROW};
        int[] counts = compact
                ? new int[]{totems, gapples, pearls}
                : new int[]{totems, gapples, pearls, arrows};
        int x = 6;
        for (int i = 0; i < icons.length; i++) {
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(x, 5);
            context.getMatrices().scale(0.8f, 0.8f);
            context.drawItem(icons[i].getDefaultStack(), 0, 0);
            context.getMatrices().popMatrix();
            SmoothFontRenderer.drawCenteredY(context, String.valueOf(counts[i]), x + 15, 0, baseH,
                    counts[i] > 0 ? TEXT_WHITE : TEXT_MUTED, SmoothFontRenderer.SIZE_SMALL);
            x += 36;
        }
        context.getMatrices().popMatrix();
    }

    private static void renderOffhandHud(DrawContext context, MinecraftClient client) {
        ItemStack off = client.player.getOffHandStack();
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (off.isEmpty() && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.OFFHAND_HUD, client);
        float scale = VisualConfig.offhandHud.getScale();
        int baseW = 40, baseH = 24;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);
        if (!off.isEmpty()) {
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(5, 4);
            context.getMatrices().scale(0.9f, 0.9f);
            context.drawItem(off, 0, 0);
            context.getMatrices().popMatrix();
            int count = VisualConfig.offhandShowTotal ? countItem(client, off.getItem()) : off.getCount();
            SmoothFontRenderer.drawCenteredY(context, String.valueOf(count), 23, 0, baseH, TEXT_WHITE, SmoothFontRenderer.SIZE_SMALL);
        } else {
            SmoothFontRenderer.drawCenteredY(context, "—", 16, 0, baseH, TEXT_MUTED, SmoothFontRenderer.SIZE_SMALL);
        }
        context.getMatrices().popMatrix();
    }

    private static void renderFallAlert(DrawContext context, MinecraftClient client) {
        float distThr = VisualConfig.alertFallDistPreset == 1 ? 6.0f : (VisualConfig.alertFallDistPreset == 2 ? 8.0f : 4.5f);
        boolean warn = client.player.fallDistance > distThr && !client.player.isGliding();
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (!warn && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.FALL_ALERT, client);
        float scale = VisualConfig.fallAlert.getScale();

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawAlertCard(context, 124, 18, 0x7F1D1D, 0xEF4444, String.format("! ПАДЕНИЕ: %.0fm !", client.player.fallDistance), 0xFCA5A5);
        context.getMatrices().popMatrix();
    }

    private static void renderFireworkAlert(DrawContext context, MinecraftClient client) {
        int fwMin = VisualConfig.alertFireworkMinPreset == 0 ? 2 : (VisualConfig.alertFireworkMinPreset == 2 ? 8 : 4);
        int fw = countItem(client, Items.FIREWORK_ROCKET);
        boolean warn = client.player.isGliding() && fw < fwMin;
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (!warn && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.FIREWORK_ALERT, client);
        float scale = VisualConfig.fireworkAlert.getScale();

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawAlertCard(context, 124, 18, 0x78350F, 0xF59E0B, "! Фейерверки: " + fw + " !", 0xFDE68A);
        context.getMatrices().popMatrix();
    }

    private static void renderHungerAlert(DrawContext context, MinecraftClient client) {
        int minFood = VisualConfig.alertHungerMinPreset == 0 ? 4 : (VisualConfig.alertHungerMinPreset == 2 ? 8 : 6);
        int food = client.player.getHungerManager().getFoodLevel();
        boolean warn = food <= minFood;
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (!warn && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.HUNGER_ALERT, client);
        float scale = VisualConfig.hungerAlert.getScale();

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawAlertCard(context, 124, 18, 0x78350F, 0xF59E0B, "! Мало еды: " + food + "/20 !", 0xFDE68A);
        context.getMatrices().popMatrix();
    }

    // ─── Mousestrokes, Saturation, Armor Protection, Stopwatch, Pack HUD ──

    private static void renderMousestrokes(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.MOUSESTROKES, client);
        float scale = VisualConfig.mousestrokes.getScale();
        int baseW = 54, baseH = 54;
        int accent = VisualConfig.getAccentColor() & 0x00FFFFFF;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);

        context.fill(8, 24, baseW - 8, 25, 0x1EFFFFFF);
        context.fill(27, 7, 28, baseH - 11, 0x1EFFFFFF);

        if (VisualConfig.mousestrokesTrail) {
            int idx = 0;
            var trail = VisualState.getMouseTrail();
            int n = Math.max(1, trail.size());
            for (float[] pt : trail) {
                float f = (idx + 1) / (float) n;
                int tx = 27 + Math.round(pt[0] * 15.0f);
                int ty = 24 + Math.round(pt[1] * 14.0f);
                int a = Math.round(90 * f);
                drawRoundedRect(context, tx - 1, ty - 1, 2, 2, 1, (a << 24) | accent);
                idx++;
            }
        }

        int cx = 27 + Math.round(VisualState.getMouseDotX() * 15.0f);
        int cy = 24 + Math.round(VisualState.getMouseDotY() * 14.0f);
        drawRoundedRect(context, cx - 4, cy - 4, 8, 8, 4, (0x45 << 24) | accent);
        drawRoundedRect(context, cx - 2, cy - 2, 4, 4, 2, 0xFF000000 | accent);

        if (VisualConfig.mousestrokesClicks) {
            boolean lmb = client.options.attackKey.isPressed();
            boolean rmb = client.options.useKey.isPressed();
            drawRoundedRect(context, 6, 45, 19, 4, 2, lmb ? (0xDD << 24) | accent : 0x26FFFFFF);
            drawRoundedRect(context, 29, 45, 19, 4, 2, rmb ? (0xDD << 24) | accent : 0x26FFFFFF);
        }

        context.getMatrices().popMatrix();
    }

    private static String formatSaturationText(MinecraftClient client) {
        int food = client.player.getHungerManager().getFoodLevel();
        float sat = client.player.getHungerManager().getSaturationLevel();
        FoodComponent fc = VisualConfig.saturationFoodPreview ? client.player.getMainHandStack().get(DataComponentTypes.FOOD) : null;
        if (fc == null && VisualConfig.saturationFoodPreview) fc = client.player.getOffHandStack().get(DataComponentTypes.FOOD);
        if (fc != null) {
            return VisualConfig.saturationCompact
                    ? String.format("%d | %.1f (+%d)", food, sat, fc.nutrition())
                    : String.format("Еда: %d | Сат: %.1f (+%d/+%.1f)", food, sat, fc.nutrition(), fc.saturation());
        }
        return VisualConfig.saturationCompact ? String.format("%d/20 | %.1f", food, sat) : String.format("Еда: %d/20 | Сат: %.1f", food, sat);
    }

    private static void renderSaturationHud(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.SATURATION_HUD, client);
        float scale = VisualConfig.saturationHud.getScale();
        String txt = formatSaturationText(client);
        int baseW = 10 + hudWidth(txt) + 14;
        int baseH = VisualConfig.saturationShowBar ? 23 : 18;
        boolean previewFood = VisualConfig.saturationFoodPreview && (client.player.getMainHandStack().contains(DataComponentTypes.FOOD)
                || client.player.getOffHandStack().contains(DataComponentTypes.FOOD));
        float satFrac = Math.max(0f, Math.min(1f, client.player.getHungerManager().getSaturationLevel() / 20.0f));

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawPulsePillAccent(context, VisualConfig.saturationShowBar ? 17 : baseH, 0xFFF59E0B);
        drawHudTextCentered(context, txt, 10, 0, VisualConfig.saturationShowBar ? 17 : baseH, previewFood ? 0xFFFDE68A : TEXT_WHITE);
        if (VisualConfig.saturationShowBar) {
            drawRoundedRect(context, 7, 17, baseW - 14, 2, 1, 0x26FFFFFF);
            int bw = Math.max(2, Math.round((baseW - 14) * satFrac));
            SmoothUiRenderer.drawHorizontalGradient(context, 7, 17, bw, 2, 0xFFF59E0B, 0xFFFDE047);
        }
        context.getMatrices().popMatrix();
    }

    private static double computeTotalProtectionRatio(MinecraftClient client, int[] epfOut) {
        double armor = client.player.getAttributeValue(EntityAttributes.ARMOR);
        double toughness = client.player.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
        float refDmg = VisualConfig.armorProtRefDmgPreset == 1 ? 12.0f : (VisualConfig.armorProtRefDmgPreset == 2 ? 20.0f : 8.0f);
        double effArmor = Math.max(armor / 5.0, armor - refDmg / (2.0 + toughness / 4.0));
        double armorRed = Math.min(20.0, Math.max(0.0, effArmor)) / 25.0;

        int epf = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack st = client.player.getEquippedStack(slot);
            if (st.isEmpty()) continue;
            ItemEnchantmentsComponent ench = EnchantmentHelper.getEnchantments(st);
            for (Object2IntMap.Entry<RegistryEntry<Enchantment>> entry : ench.getEnchantmentEntries()) {
                if (entry.getKey().matchesKey(Enchantments.PROTECTION)) {
                    epf += entry.getIntValue();
                }
            }
        }
        epf = Math.min(20, epf);
        if (epfOut != null && epfOut.length > 0) epfOut[0] = epf;
        double protRed = epf / 25.0;
        return 1.0 - (1.0 - armorRed) * (1.0 - protRed);
    }

    private static String formatArmorProtectionText(MinecraftClient client) {
        int[] epfArr = new int[1];
        int pct = (int) Math.round(computeTotalProtectionRatio(client, epfArr) * 100.0);
        return VisualConfig.armorProtShowEpf ? ("Защита: " + pct + "% (EPF " + epfArr[0] + ")") : ("Защита: " + pct + "%");
    }

    private static void renderArmorProtection(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.ARMOR_PROTECTION, client);
        float scale = VisualConfig.armorProtection.getScale();
        double red = computeTotalProtectionRatio(client, null);
        String txt = formatArmorProtectionText(client);
        int baseW = 10 + hudWidth(txt) + 14;
        int baseH = VisualConfig.armorProtShowBar ? 23 : 18;
        int col = client.player.getAttributeValue(EntityAttributes.ARMOR) >= 16.0 ? 0xFF67E8F9 : TEXT_WHITE;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawPulsePillAccent(context, VisualConfig.armorProtShowBar ? 17 : baseH, 0xFF38BDF8);
        drawHudTextCentered(context, txt, 10, 0, VisualConfig.armorProtShowBar ? 17 : baseH, col);
        if (VisualConfig.armorProtShowBar) {
            drawRoundedRect(context, 7, 17, baseW - 14, 2, 1, 0x26FFFFFF);
            int bw = Math.max(2, Math.round((baseW - 14) * (float) Math.max(0.0, Math.min(1.0, red))));
            SmoothUiRenderer.drawHorizontalGradient(context, 7, 17, bw, 2, 0xFF38BDF8, 0xFFA5F3FC);
        }
        context.getMatrices().popMatrix();
    }

    private static String formatStopwatchString() {
        String s = VisualState.getStopwatchFormatted();
        if (!VisualConfig.stopwatchShowTenths && s.length() > 5) {
            return s.substring(0, 5);
        }
        return s;
    }

    private static void renderStopwatchHud(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.STOPWATCH_HUD, client);
        float scale = VisualConfig.stopwatchHud.getScale();
        String txt = "Таймер: " + formatStopwatchString();
        int baseW = 15 + hudWidth(txt) + 10;
        int baseH = 18;
        int dotCol = VisualState.isStopwatchRunning() ? TEXT_GREEN : (0xFF000000 | (VisualConfig.getAccentColor() & 0x00FFFFFF));

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawRoundedRect(context, 7, 7, 4, 4, 2, dotCol);
        drawHudTextCentered(context, txt, 15, 0, baseH, TEXT_WHITE);
        context.getMatrices().popMatrix();
    }

    private static String getActivePackName(MinecraftClient client) {
        List<ResourcePackProfile> packs = new ArrayList<>(client.getResourcePackManager().getEnabledProfiles());
        String chosen = null;
        int customCount = 0;
        for (int i = packs.size() - 1; i >= 0; i--) {
            ResourcePackProfile p = packs.get(i);
            String id = p.getId();
            if ("vanilla".equals(id) || "fabric".equals(id) || "programmer_art".equals(id) || "high_contrast".equals(id)) {
                continue;
            }
            customCount++;
            if (chosen == null) chosen = p.getDisplayName().getString().replaceAll("§.", "");
        }
        if (chosen == null || chosen.isBlank()) {
            chosen = VisualConfig.resourcePackShowDef ? "Default" : "Vanilla";
        }
        if (chosen.length() > 20) chosen = chosen.substring(0, 18) + "..";
        return (VisualConfig.resourcePackShowCount && customCount > 1)
                ? ("Пак: " + chosen + " (+" + (customCount - 1) + ")")
                : ("Пак: " + chosen);
    }

    private static void renderResourcePackHud(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.RESOURCE_PACK_HUD, client);
        float scale = VisualConfig.resourcePackHud.getScale();
        String txt = getActivePackName(client);
        int baseW = 10 + hudWidth(txt) + 14;
        int baseH = 18;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawPulsePillAccent(context, baseH, VisualConfig.getAccentColor());
        drawHudTextCentered(context, txt, 10, 0, baseH, TEXT_WHITE);
        context.getMatrices().popMatrix();
    }

    // ─── Screen Border Pulse & Smooth Animated Hotbar Selector ──────────

    private static void renderScreenBorderPulse(DrawContext context, MinecraftClient client) {
        float hp = client.player.getHealth();
        int hurt = client.player.hurtTime;
        boolean trigger = switch (VisualConfig.screenBorderPulseMode) {
            case 0 -> hp <= 8.0f;
            case 2 -> true;
            default -> hp <= 8.0f || hurt > 0;
        };
        if (!trigger) return;

        float wave = 0.45f + 0.55f * (float) ((Math.sin(System.currentTimeMillis() * 0.008) + 1.0) * 0.5);
        float strength = hurt > 0 ? Math.min(1f, 0.4f + hurt / 10.0f) : wave * 0.65f;
        int alpha = Math.round(85 * strength);
        if (alpha <= 2) return;

        int rgb = VisualConfig.getExtraColorRgb(VisualConfig.screenBorderColorIndex, 0f) & 0x00FFFFFF;
        int colEdge = (alpha << 24) | rgb;
        int colZero = rgb; // alpha 0
        int sw = context.getScaledWindowWidth();
        int sh = context.getScaledWindowHeight();
        int band = 18;

        context.fillGradient(0, 0, sw, band, colEdge, colZero);
        context.fillGradient(0, sh - band, sw, sh, colZero, colEdge);
        for (int i = 0; i < 6; i++) {
            float f = 1f - (i / 6.0f);
            int sa = Math.round(alpha * f * f);
            int sCol = (sa << 24) | rgb;
            context.fill(i * 3, band / 2, i * 3 + 3, sh - band / 2, sCol);
            context.fill(sw - (i + 1) * 3, band / 2, sw - i * 3, sh - band / 2, sCol);
        }
    }

    public static void renderAnimatedHotbarHighlight(DrawContext context, MinecraftClient client) {
        if (client.player == null) return;
        int sw = context.getScaledWindowWidth();
        int sh = context.getScaledWindowHeight();
        float smoothSlot = VisualState.updateAndGetHotbarSlot(client.player.getInventory().getSelectedSlot());
        int barX = sw / 2 - 91 + Math.round(smoothSlot * 20.0f);
        int barY = sh - 22;
        int accent = VisualConfig.getAccentColor();
        int rgb = accent & 0x00FFFFFF;

        if (VisualConfig.hotbarAnimGlow) {
            drawRoundedRect(context, barX + 1, barY + 1, 20, 20, 3, (0x24 << 24) | rgb);
        }
        SmoothUiRenderer.drawRoundedOutline(context, barX + 1, barY + 1, 20, 20, 3, (0xCC << 24) | rgb);
        SmoothUiRenderer.drawHorizontalGradient(context, barX + 4, sh - 3, 14, 2, accent, SmoothUiRenderer.lerpArgb(accent, 0xFFFFFFFF, 0.35f));
    }

    private static int countItem(MinecraftClient client, Item item) {
        int count = 0;
        for (int i = 0; i < client.player.getInventory().size(); i++) {
            ItemStack s = client.player.getInventory().getStack(i);
            if (s.isOf(item)) count += s.getCount();
        }
        return count;
    }

    public static void drawRoundedRect(DrawContext context, int x, int y, int w, int h, int r, int color) {
        SmoothUiRenderer.drawRoundedRect(context, x, y, w, h, r, color);
    }

    public static void drawRoundedOutline(DrawContext context, int x, int y, int w, int h, int r, int color) {
        SmoothUiRenderer.drawRoundedOutline(context, x, y, w, h, r, color);
    }

    public static void drawOutline(DrawContext context, int x, int y, int w, int h, int color) {
        context.fill(x, y, x + w, y + 1, color);
        context.fill(x, y + h - 1, x + w, y + h, color);
        context.fill(x, y, x + 1, y + h, color);
        context.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static int countTotems(MinecraftClient client) {
        int count = 0;
        for (int i = 0; i < client.player.getInventory().size(); i++) {
            ItemStack s = client.player.getInventory().getStack(i);
            if (s.isOf(Items.TOTEM_OF_UNDYING)) count += s.getCount();
        }
        return count;
    }

    private static int getPing(MinecraftClient client) {
        if (client.getNetworkHandler() == null || client.player == null) return 0;
        PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
        return entry != null ? entry.getLatency() : 0;
    }

    private static String getFacingShort(Direction dir) {
        return switch (dir) {
            case NORTH -> "N (-Z)";
            case SOUTH -> "S (+Z)";
            case WEST -> "W (-X)";
            case EAST -> "E (+X)";
            default -> dir.name();
        };
    }
}
