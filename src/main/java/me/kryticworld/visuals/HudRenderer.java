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

    private static final int DIVIDER_COLOR = 0x2AFFFFFF;
    private static final int TEXT_WHITE = 0xFFF8FAFC;
    private static final int TEXT_MUTED = 0xFFA1A1AA;
    private static final int TEXT_GREEN = 0xFF22C55E;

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

    public static void render(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        if (VisualConfig.isEnabled(VisualConfig.ModuleId.HIT_BLUR)) {
            renderHitBlur(context, client);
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
                baseW = hudWidth(formatCoordsText(client)) + 16;
                baseH = 18;
            }
            case ARMOR -> {
                baseW = 60;
                baseH = 84;
            }
            case KEYSTROKES -> {
                baseW = 64;
                baseH = 42 + (VisualConfig.keystrokesShowClicks ? 20 : 0) + (VisualConfig.keystrokesShowSpace ? 18 : 0);
            }
            case POTIONS -> {
                Collection<StatusEffectInstance> effects = client.player.getStatusEffects();
                int count = effects.isEmpty() ? 1 : effects.size();
                int rowH = VisualConfig.potionsShowBars ? 14 : 12;
                baseW = 112;
                baseH = 16 + count * rowH;
            }
            case TARGET_HUD -> {
                baseW = 136;
                baseH = 38;
            }
            case CPS_COUNTER -> {
                baseW = hudWidth(formatCpsText()) + 16;
                baseH = 18;
            }
            case SERVER_INFO -> {
                baseW = 12 + 6 + hudWidth(formatServerInfoText(client)) + 16;
                baseH = 18;
            }
            case COOLDOWNS -> {
                int rows = Math.max(1, getActiveCooldowns(client).size());
                baseW = 86;
                baseH = 18 + rows * 16;
            }
            case TPS_PING -> {
                baseW = hudWidth(formatTpsPingText(client)) + 16;
                baseH = 18;
            }
            case COMBO_HUD -> {
                baseW = Math.max(hudWidth("Combo: 99"), hudWidth("Combo: " + VisualState.getComboCount())) + 16;
                baseH = 18;
            }
            case INVENTORY -> {
                baseW = 9 * 18 + 8;
                baseH = 3 * 18 + 8;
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
                baseW = hudWidth("00:00 | 12:00") + 16;
                baseH = 18;
            }
            case BIOME -> {
                baseW = hudWidth(formatBiomeText(client)) + 16;
                baseH = 18;
            }
            case FPS_GRAPH -> {
                baseW = 104;
                baseH = 36;
            }
            case SPEEDOMETER -> {
                baseW = hudWidth("00.0 BPS") + 16;
                baseH = 18;
            }
            case SESSION_STATS -> {
                baseW = 108;
                baseH = 44;
            }
            case HELD_ITEM -> {
                baseW = 96;
                baseH = 22;
            }
            case PING_GRAPH -> {
                baseW = 104;
                baseH = 36;
            }
            case MEDIA_HUD -> {
                baseW = 148;
                baseH = 30;
            }
            case ARMOR_ALERT -> {
                baseW = 112;
                baseH = 18;
            }
            case HIT_DISTANCE -> {
                baseW = hudWidth("Reach: 3.00 m") + 16;
                baseH = 18;
            }
            case CHUNK_HUD -> {
                baseW = hudWidth(formatChunkText(client)) + 16;
                baseH = 18;
            }
            case POTION_ALERT -> {
                baseW = 118;
                baseH = 18;
            }
            case PICKUP_LOGGER -> {
                int count = Math.max(1, VisualState.getPickupLog().size());
                baseW = 128;
                baseH = 18 + count * 16;
            }
            case TOTEM_ALERT, ELYTRA_ALERT, LAG_ALERT -> {
                baseW = 126;
                baseH = 18;
            }
            case COMBAT_LOG_HUD -> {
                int count = Math.max(1, VisualState.getCombatLogEntries().size());
                baseW = 132;
                baseH = 18 + count * 12;
            }
            case KILL_COUNTER -> {
                baseW = hudWidth("Kills: 10 (10.0)") + 16;
                baseH = 18;
            }
            case LOW_HP_ALERT, FALL_ALERT, FIREWORK_ALERT, HUNGER_ALERT -> {
                baseW = 124;
                baseH = 18;
            }
            case PVP_SUPPLIES -> {
                baseW = 148;
                baseH = 22;
            }
            case OFFHAND_HUD -> {
                baseW = 36;
                baseH = 22;
            }
            case MOUSESTROKES -> {
                baseW = 52;
                baseH = 52;
            }
            case SATURATION_HUD -> {
                baseW = hudWidth(formatSaturationText(client)) + 16;
                baseH = 18;
            }
            case ARMOR_PROTECTION -> {
                baseW = hudWidth(formatArmorProtectionText(client)) + 16;
                baseH = 18;
            }
            case STOPWATCH_HUD -> {
                baseW = 15 + hudWidth("Секундомер: " + VisualState.getStopwatchFormatted()) + 10;
                baseH = 18;
            }
            case RESOURCE_PACK_HUD -> {
                baseW = hudWidth(getActivePackName(client)) + 16;
                baseH = 18;
            }
            default -> {
                baseW = 0; baseH = 0;
            }
        }

        int scaledW = Math.round(baseW * scale);
        int scaledH = Math.round(baseH * scale);
        int px = Math.round(cfg.normX * Math.max(0, screenW - scaledW));
        int py = Math.round(cfg.normY * Math.max(0, screenH - scaledH));
        return new Bounds(px, py, scaledW, scaledH);
    }

    // ─── Dynamic Island ─────────────────────────────────────────────────

    private record IslandMetrics(
            int pillH, int iconSize, int headSize, int gap, int padX, boolean showDividers,
            String nick, String pingNum, String fpsNum, int totalW
    ) {}

    private static IslandMetrics getIslandMetrics(MinecraftClient client) {
        boolean compact = VisualConfig.islandCompact;
        int pillH = compact ? 18 : 22;
        int iconSize = compact ? 12 : 14;
        int headSize = compact ? 10 : 11;
        int gap = compact ? 5 : 7;
        int padX = compact ? 8 : 11;
        boolean dividers = !compact;

        String nick = VisualState.maskName(client.player.getName().getString(), client);
        String pingNum = String.valueOf(getPing(client));
        String fpsNum = String.valueOf(client.getCurrentFps());

        int w = padX + iconSize;
        if (VisualConfig.islandShowNick) {
            w += (dividers ? gap + 1 + gap : gap) + headSize + 5 + hudWidth(nick);
        }
        if (VisualConfig.islandShowPing) {
            w += (dividers ? gap + 1 + gap : gap) + hudWidth(pingNum + " ms");
        }
        if (VisualConfig.islandShowFps) {
            w += (dividers ? gap + 1 + gap : gap) + hudWidth(fpsNum + " FPS");
        }
        w += padX;

        return new IslandMetrics(pillH, iconSize, headSize, gap, padX, dividers, nick, pingNum, fpsNum, w);
    }

    private static void renderDynamicIsland(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.ISLAND, client);
        float scale = VisualConfig.island.getScale();
        IslandMetrics m = getIslandMetrics(client);

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, m.totalW, m.pillH, m.pillH / 2);

        float cx = m.padX;

        context.drawTexture(
                RenderPipelines.GUI_TEXTURED, KV_ICON,
                Math.round(cx), (m.pillH - m.iconSize) / 2, 0f, 0f,
                m.iconSize, m.iconSize, m.iconSize, m.iconSize
        );
        cx += m.iconSize;

        if (VisualConfig.islandShowNick) {
            cx = advanceSegment(context, cx, m.gap, m.pillH, m.showDividers);
            PlayerSkinDrawer.draw(context, client.player.getSkin(), Math.round(cx), (m.pillH - m.headSize) / 2, m.headSize);
            cx += m.headSize + 5;
            drawHudTextCentered(context, m.nick, cx, 0, m.pillH, TEXT_WHITE);
            cx += hudWidthF(m.nick);
        }

        if (VisualConfig.islandShowPing) {
            cx = advanceSegment(context, cx, m.gap, m.pillH, m.showDividers);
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
                ? String.format("%d, %d, %d", x, y, z)
                : String.format("XYZ: %d, %d, %d", x, y, z);
        if (VisualConfig.coordsShowDirection) {
            return base + " [" + getFacingShort(client.player.getHorizontalFacing()) + "]";
        }
        return base;
    }

    private static void renderCoordsPill(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.COORDS, client);
        float scale = VisualConfig.coords.getScale();
        String text = formatCoordsText(client);
        int baseW = hudWidth(text) + 16;
        int baseH = 18;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawHudTextCentered(context, text, 8, 0, baseH, TEXT_MUTED);

        context.getMatrices().popMatrix();
    }

    // ─── Armor & Totems ─────────────────────────────────────────────────

    private static void renderArmorAndTotems(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.ARMOR, client);
        float scale = VisualConfig.armor.getScale();
        EquipmentSlot[] slots = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
        int totems = countTotems(client);

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, 60, 84, 8);

        int rowY = 4;
        for (EquipmentSlot slot : slots) {
            ItemStack stack = client.player.getEquippedStack(slot);
            if (!stack.isEmpty()) {
                context.drawItem(stack, 4, rowY);
                if (stack.isDamageable()) {
                    int max = stack.getMaxDamage();
                    int rem = Math.max(0, max - stack.getDamage());
                    int pct = Math.max(0, Math.round((rem * 100f) / max));
                    int col = pct > 50 ? TEXT_GREEN : (pct > 25 ? 0xFFF59E0B : 0xFFEF4444);
                    String label = VisualConfig.armorShowExact ? String.valueOf(rem) : (pct + "%");
                    drawHudTextCentered(context, label, 23, rowY, 15, col);
                }
            } else {
                drawHudTextCentered(context, "-", 10, rowY, 15, TEXT_MUTED);
            }
            rowY += 15;
        }

        context.drawItem(new ItemStack(Items.TOTEM_OF_UNDYING), 4, rowY + 2);
        drawHudTextCentered(context, "x" + totems, 23, rowY + 2, 15, totems > 0 ? TEXT_WHITE : TEXT_MUTED);

        context.getMatrices().popMatrix();
    }

    // ─── Keystrokes ─────────────────────────────────────────────────────

    private static void renderKeystrokes(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.KEYSTROKES, client);
        float scale = VisualConfig.keystrokes.getScale();

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        int kSize = 20;
        int gap = 2;
        drawKeyBox(context, kSize + gap, 0, kSize, kSize, "W", client.options.forwardKey.isPressed());
        drawKeyBox(context, 0, kSize + gap, kSize, kSize, "A", client.options.leftKey.isPressed());
        drawKeyBox(context, kSize + gap, kSize + gap, kSize, kSize, "S", client.options.backKey.isPressed());
        drawKeyBox(context, (kSize + gap) * 2, kSize + gap, kSize, kSize, "D", client.options.rightKey.isPressed());

        int nextY = (kSize + gap) * 2;
        if (VisualConfig.keystrokesShowClicks) {
            int mbW = 31;
            String lLabel = VisualConfig.keystrokesShowCps ? VisualState.getLeftCps() + " L" : "LMB";
            String rLabel = VisualConfig.keystrokesShowCps ? VisualState.getRightCps() + " R" : "RMB";
            drawKeyBox(context, 0, nextY, mbW, 18, lLabel, client.options.attackKey.isPressed());
            drawKeyBox(context, mbW + gap, nextY, mbW, 18, rLabel, client.options.useKey.isPressed());
            nextY += 20;
        }
        if (VisualConfig.keystrokesShowSpace) {
            drawKeyBox(context, 0, nextY, 64, 16, "SPACE", client.options.jumpKey.isPressed());
        }

        context.getMatrices().popMatrix();
    }

    private static void drawKeyBox(DrawContext context, int x, int y, int w, int h, String label, boolean pressed) {
        int bg = pressed ? VisualConfig.getAccentColor() : VisualConfig.getIslandBgColor();
        drawRoundedRect(context, x, y, w, h, VisualConfig.applyCornerRadius(4), bg);
        float tw = hudWidthF(label);
        drawHudTextCentered(context, label, x + (w - tw) * 0.5f, y, h, TEXT_WHITE);
    }

    // ─── Potions ────────────────────────────────────────────────────────

    private static void renderPotions(DrawContext context, MinecraftClient client) {
        Collection<StatusEffectInstance> effects = client.player.getStatusEffects();
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (effects.isEmpty() && !inChat && !VisualConfig.potionsAlwaysShow) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.POTIONS, client);
        float scale = VisualConfig.potions.getScale();
        int count = effects.isEmpty() ? 1 : effects.size();
        int rowH = VisualConfig.potionsShowBars ? 14 : 12;
        int baseW = 112;
        int baseH = 16 + count * rowH;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 6);
        drawHudText(context, "Эффекты", 6, 3, VisualConfig.getAccentColor());

        int y = 15;
        if (effects.isEmpty()) {
            drawHudText(context, "Нет эффектов", 6, y, TEXT_MUTED);
        } else {
            float tickRate = client.world != null ? client.world.getTickManager().getTickRate() : 20.0f;
            for (StatusEffectInstance eff : effects) {
                String effKey = eff.getEffectType().getIdAsString();
                int ticks = eff.getDuration();
                VisualState.recordPotionMax(effKey, ticks);
                int maxTicks = VisualState.getPotionMax(effKey, ticks);

                String dur = StatusEffectUtil.getDurationText(eff, 1.0f, tickRate).getString();
                float durW = hudWidthF(" " + dur);
                String name = SmoothFontRenderer.trimToWidth(
                        eff.getEffectType().value().getName().getString(),
                        Math.max(30f, baseW - 12f - durW),
                        SmoothFontRenderer.SIZE_REGULAR
                );
                drawHudText(context, name + " " + dur, 6, y, TEXT_WHITE);
                if (VisualConfig.potionsShowBars) {
                    float frac = eff.isInfinite() ? 1.0f
                            : (maxTicks > 0 ? Math.max(0f, Math.min(1f, (float) ticks / (float) maxTicks)) : 1.0f);
                    drawRoundedRect(context, 6, y + 10, baseW - 12, 2, 1, 0x26FFFFFF);
                    int barW = Math.max(2, Math.round((baseW - 12) * frac));
                    int barColor = 0xFF000000 | (eff.getEffectType().value().getColor() & 0x00FFFFFF);
                    drawRoundedRect(context, 6, y + 10, barW, 2, 1, barColor);
                }
                y += rowH;
            }
        }

        context.getMatrices().popMatrix();
    }

    // ─── Target HUD ─────────────────────────────────────────────────────

    private static float targetTrailRatio = 1.0f;
    private static int targetTrailId = -1;
    private static long lastTargetAnimMs = System.currentTimeMillis();

    private static void renderTargetHud(DrawContext context, MinecraftClient client) {
        LivingEntity target = VisualState.getActiveTarget(client);
        if (target == null) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.TARGET_HUD, client);
        float scale = VisualConfig.targetHud.getScale();
        int baseW = 142;
        int baseH = 40;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 9);

        if (target instanceof AbstractClientPlayerEntity playerTarget) {
            PlayerSkinDrawer.draw(context, playerTarget.getSkin(), 6, 8, 24);
        } else {
            drawRoundedRect(context, 6, 8, 24, 24, 5, 0xFF272730);
            context.drawTexture(RenderPipelines.GUI_TEXTURED, KV_ICON, 10, 12, 0f, 0f, 16, 16, 16, 16);
        }

        String name = SmoothFontRenderer.trimToWidth(VisualState.maskName(target.getName().getString(), client), 72, SmoothFontRenderer.SIZE_REGULAR);
        drawHudText(context, name, 36, 5, TEXT_WHITE);

        float hp = Math.max(0f, target.getHealth() + target.getAbsorptionAmount());
        float maxHp = Math.max(1f, target.getMaxHealth() + target.getAbsorptionAmount());
        float ratio = Math.min(1f, hp / maxHp);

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

        if (VisualConfig.targetShowHpNumbers) {
            String hpStr = String.format("%.1f", hp);
            float hw = hudWidthF(hpStr);
            drawHudText(context, hpStr, baseW - hw - 7, 5, ratio > 0.5f ? TEXT_GREEN : (ratio > 0.25f ? 0xFFF59E0B : 0xFFEF4444));
        }

        int barX = 36;
        int barY = 18;
        int barW = baseW - 43;
        int barH = 5;
        drawRoundedRect(context, barX, barY, barW, barH, 2, 0xFF272733);
        int trailW = Math.max(targetTrailRatio > 0 ? 4 : 0, Math.round(barW * targetTrailRatio));
        if (trailW > 0) {
            drawRoundedRect(context, barX, barY, trailW, barH, 2, 0xCCFFFFFF);
        }
        int fillW = Math.max(ratio > 0 ? 4 : 0, Math.round(barW * ratio));
        if (fillW > 0) {
            drawRoundedRect(context, barX, barY, fillW, barH, 2, VisualConfig.getAccentColor());
        }

        double dist = Math.sqrt(client.player.squaredDistanceTo(target));
        int pops = VisualConfig.isEnabled(VisualConfig.ModuleId.TOTEM_TRACKER) ? VisualState.getTotemPopCount(target.getId()) : 0;
        String distText = pops > 0 ? String.format("%.1fm • T:%d", dist, pops) : String.format("%.1fm", dist);
        SmoothFontRenderer.drawString(context, distText, 36, 26, pops > 0 ? 0xFFFBBF24 : TEXT_MUTED, SmoothFontRenderer.SIZE_SMALL);

        // Compact target armor icons on bottom right
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        int ax = baseW - 46;
        for (EquipmentSlot slot : slots) {
            ItemStack st = target.getEquippedStack(slot);
            if (!st.isEmpty()) {
                context.getMatrices().pushMatrix();
                context.getMatrices().translate(ax, 25);
                context.getMatrices().scale(0.65f, 0.65f);
                context.drawItem(st, 0, 0);
                context.getMatrices().popMatrix();
            }
            ax += 10;
        }

        context.getMatrices().popMatrix();
    }

    // ─── CPS Pill ───────────────────────────────────────────────────────

    private static String formatCpsText() {
        return "CPS: " + VisualState.getLeftCps() + " | " + VisualState.getRightCps();
    }

    private static void renderCpsPill(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.CPS_COUNTER, client);
        float scale = VisualConfig.cpsCounter.getScale();
        String text = formatCpsText();
        int baseW = hudWidth(text) + 16;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, 18, 8);
        drawHudTextCentered(context, text, 8, 0, 18, TEXT_WHITE);

        context.getMatrices().popMatrix();
    }

    // ─── KryticWorld Server & Session HUD ───────────────────────────────

    private static String formatServerInfoText(MinecraftClient client) {
        ServerInfo info = client.getCurrentServerEntry();
        String host = (info != null && info.address != null && !info.address.isEmpty()) ? info.address : "KryticWorld";
        if (host.length() > 22) host = host.substring(0, 22);
        return host + " | " + VisualState.getSessionDurationFormatted();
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
        int baseW = 86;
        int baseH = 18 + rows * 16;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 6);
        drawHudText(context, "Кулдауны", 6, 3, VisualConfig.getAccentColor());

        int y = 16;
        if (list.isEmpty()) {
            context.drawItem(new ItemStack(Items.ENDER_PEARL), 4, y);
            drawHudTextCentered(context, "Готов", 23, y, 16, TEXT_MUTED);
        } else {
            for (CooldownEntry entry : list) {
                context.drawItem(entry.stack, 4, y);
                String rem = VisualState.formatCooldownRemaining(entry.group, entry.progress);
                drawHudTextCentered(context, rem, 24, y, 16, TEXT_WHITE);
                y += 16;
            }
        }

        context.getMatrices().popMatrix();
    }

    // ─── Ping & TPS Pill ────────────────────────────────────────────────

    private static String formatTpsPingText(MinecraftClient client) {
        return String.format("%d ms | TPS %.1f", getPing(client), VisualState.getEstimatedTps());
    }

    private static void renderTpsPingPill(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.TPS_PING, client);
        float scale = VisualConfig.tpsPing.getScale();
        int ping = getPing(client);
        double tps = VisualState.getEstimatedTps();
        String pStr = ping + " ms";
        String sep = " | ";
        String tStr = String.format("TPS %.1f", tps);

        int baseW = hudWidth(pStr + sep + tStr) + 16;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, 18, 8);
        float cx = 8;
        int pCol = ping < 70 ? TEXT_GREEN : (ping < 140 ? 0xFFF59E0B : 0xFFEF4444);
        drawHudTextCentered(context, pStr, cx, 0, 18, pCol);
        cx += hudWidthF(pStr);
        drawHudTextCentered(context, sep, cx, 0, 18, TEXT_MUTED);
        cx += hudWidthF(sep);
        int tCol = tps >= 18.0 ? TEXT_GREEN : (tps >= 14.0 ? 0xFFF59E0B : 0xFFEF4444);
        drawHudTextCentered(context, tStr, cx, 0, 18, tCol);

        context.getMatrices().popMatrix();
    }

    // ─── Combo Counter ──────────────────────────────────────────────────

    private static void renderComboPill(DrawContext context, MinecraftClient client) {
        int combo = VisualState.getComboCount();
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (combo <= 0 && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.COMBO_HUD, client);
        float scale = VisualConfig.comboHud.getScale();
        String label = "Combo: ";
        String val = String.valueOf(combo);
        int baseW = Math.max(hudWidth("Combo: 99"), hudWidth(label + val)) + 16;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, 18, 8);
        drawHudTextCentered(context, label, 8, 0, 18, TEXT_MUTED);
        drawHudTextCentered(context, val, 8 + hudWidthF(label), 0, 18, VisualConfig.getAccentColor());

        context.getMatrices().popMatrix();
    }

    // ─── Inventory HUD ──────────────────────────────────────────────────

    private static void renderInventoryHud(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.INVENTORY, client);
        float scale = VisualConfig.inventory.getScale();
        int baseW = 9 * 18 + 8;
        int baseH = 3 * 18 + 8;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 8);

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int slot = 9 + row * 9 + col;
                int ix = 4 + col * 18;
                int iy = 4 + row * 18;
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

        int aBg = Math.round(0x8C * alpha);
        int bgCol = (aBg << 24) | 0x0A0D14;
        int borderCol = (Math.round(0x66 * alpha) << 24) | (VisualConfig.getAccentColor() & 0x00FFFFFF);
        int glassRim = (Math.round(0x28 * alpha) << 24) | 0xFFFFFF;
        int textCol = (Math.round(0xFF * alpha) << 24) | 0xF8FAFC;

        drawRoundedRect(context, tx, ty, tw, th, 11, bgCol);
        drawRoundedOutline(context, tx, ty, tw, th, 11, glassRim);
        drawRoundedOutline(context, tx, ty, tw, th, 11, borderCol);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, KV_ICON, tx + 8, ty + 4, 0f, 0f, 14, 14, 14, 14);
        drawHudTextCentered(context, msg, tx + 26, ty, th, textCol);
    }

    // ─── Drawing Primitives ─────────────────────────────────────────────

    private static int hudWidth(String text) {
        return (int) Math.ceil(hudWidthF(text));
    }

    private static float hudWidthF(String text) {
        return SmoothFontRenderer.getWidth(text, SmoothFontRenderer.SIZE_REGULAR);
    }

    private static void drawHudCard(DrawContext context, int x, int y, int w, int h, int baseRadius) {
        int r = VisualConfig.applyCornerRadius(baseRadius);
        int bg = VisualConfig.getIslandBgColor();
        int style = VisualConfig.hudStyle; // 0:Стекло, 1:Неон, 2:Минимал, 3:Прозрачн
        int alpha = (bg >>> 24) & 0xFF;
        int accent = VisualConfig.getAccentColor() & 0x00FFFFFF;

        if (style == 3) { // Прозрачный (ультра-лёгкий Pulse-стиль)
            drawRoundedRect(context, x, y, w, h, r, (Math.min(0x32, alpha) << 24) | 0x0A0D14);
            SmoothUiRenderer.drawRoundedOutline(context, x, y, w, h, r, 0x26FFFFFF);
            return;
        }

        if (alpha > 10 && style != 2) {
            int shA = Math.min(0x28, alpha / 4);
            drawRoundedRect(context, x + 1, y + 1, w, h, r, shA << 24);
        }
        drawRoundedRect(context, x, y, w, h, r, bg);

        if (style == 1) { // Неон (тонкая светящаяся акцентная обводка + мягкий ореол)
            SmoothUiRenderer.drawRoundedOutline(context, x - 1, y - 1, w + 2, h + 2, r + 1, (0x24 << 24) | accent);
            SmoothUiRenderer.drawRoundedOutline(context, x, y, w, h, r, (0xAA << 24) | accent);
        } else if (style == 2) { // Минимал
            SmoothUiRenderer.drawRoundedOutline(context, x, y, w, h, r, 0x1AFFFFFF);
        } else { // Стекло (как PulseVisuals: полупрозрачный тёмный фон + тончайшая 1px обводка)
            SmoothUiRenderer.drawRoundedOutline(context, x, y, w, h, r, 0x2CFFFFFF);
            SmoothUiRenderer.drawRoundedOutline(context, x, y, w, h, r, (0x34 << 24) | accent);
        }
    }

    private static void drawHudText(DrawContext context, String text, float x, float y, int color) {
        if (VisualConfig.textShadow) {
            int alpha = (color >>> 24) & 0xFF;
            int shadowCol = ((alpha * 140 / 255) << 24);
            SmoothFontRenderer.drawString(context, text, x + 0.7f, y + 0.7f, shadowCol, SmoothFontRenderer.SIZE_REGULAR);
        }
        SmoothFontRenderer.drawString(context, text, x, y, color, SmoothFontRenderer.SIZE_REGULAR);
    }

    private static void drawHudTextCentered(DrawContext context, String text, float x, float boxY, float boxH, int color) {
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
        float titleW = hudWidthF(title);
        drawHudText(context, title, (baseW - titleW) * 0.5f, 4, VisualConfig.getAccentColor());

        int y = 17;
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

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        int y = 0;
        int shown = 0;
        for (ClientBossBar bar : bossBars.values()) {
            if (shown >= 3) break;
            drawHudCard(context, 0, y, baseW, rowH, 8);
            String title = SmoothFontRenderer.trimToWidth(bar.getName().getString(), baseW - 16f, SmoothFontRenderer.SIZE_REGULAR);
            float tw = hudWidthF(title);
            drawHudText(context, title, (baseW - tw) * 0.5f, y + 3, TEXT_WHITE);

            int barX = 10;
            int barY = y + 14;
            int barW = baseW - 20;
            drawRoundedRect(context, barX, barY, barW, 4, 2, 0xFF272733);
            int fillW = Math.max(bar.getPercent() > 0.01f ? 4 : 0, Math.round(barW * Math.max(0f, Math.min(1f, bar.getPercent()))));
            if (fillW > 0) {
                drawRoundedRect(context, barX, barY, fillW, 4, 2, VisualConfig.getAccentColor());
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

    private static void renderClockPill(DrawContext context, MinecraftClient client) {
        String realTime = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
        long wt = client.world != null ? (client.world.getTimeOfDay() % 24000L) : 0L;
        int mcH = (int) ((wt / 1000L + 6) % 24);
        int mcM = (int) ((wt % 1000L) * 60 / 1000L);
        String text = String.format("%s | %02d:%02d", realTime, mcH, mcM);

        Bounds b = getModuleBounds(VisualConfig.ModuleId.CLOCK, client);
        float scale = VisualConfig.clock.getScale();
        int baseW = hudWidth(text) + 16;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, 18, 8);
        drawHudTextCentered(context, text, 8, 0, 18, TEXT_WHITE);
        context.getMatrices().popMatrix();
    }

    // ─── Biome HUD ──────────────────────────────────────────────────────

    private static String formatBiomeText(MinecraftClient client) {
        if (client.world == null || client.player == null) return "Biome: Plains";
        String raw = client.world.getBiome(client.player.getBlockPos()).getKey()
                .map(k -> k.getValue().getPath()).orElse("plains");
        String[] parts = raw.split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }

    private static void renderBiomePill(DrawContext context, MinecraftClient client) {
        String text = formatBiomeText(client);
        Bounds b = getModuleBounds(VisualConfig.ModuleId.BIOME, client);
        float scale = VisualConfig.biome.getScale();
        int baseW = hudWidth(text) + 16;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, 18, 8);
        drawHudTextCentered(context, text, 8, 0, 18, TEXT_WHITE);
        context.getMatrices().popMatrix();
    }

    // ─── FPS Graph HUD ──────────────────────────────────────────────────

    private static void renderFpsGraphHud(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.FPS_GRAPH, client);
        float scale = VisualConfig.fpsGraph.getScale();
        int baseW = 104;
        int baseH = 36;
        int[] samples = VisualState.getFpsSamplesOrdered();
        int maxFps = 60;
        for (int s : samples) if (s > maxFps) maxFps = s;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawHudText(context, client.getCurrentFps() + " FPS", 6, 3, TEXT_WHITE);

        int gx = 6, gy = 15, gw = baseW - 12, gh = 16;
        int accent = VisualConfig.getAccentColor();
        int barW = Math.max(1, gw / samples.length);
        for (int i = 0; i < samples.length; i++) {
            float frac = Math.min(1f, samples[i] / (float) maxFps);
            int bh = Math.max(1, Math.round(gh * frac));
            int bx = gx + i * 2;
            if (bx + barW > gx + gw) break;
            context.fill(bx, gy + gh - bh, bx + 1, gy + gh, accent);
        }
        context.getMatrices().popMatrix();
    }

    // ─── Speedometer (BPS) ──────────────────────────────────────────────

    private static void renderSpeedometerPill(DrawContext context, MinecraftClient client) {
        String text = String.format("%.1f BPS", VisualState.getCurrentBps());
        Bounds b = getModuleBounds(VisualConfig.ModuleId.SPEEDOMETER, client);
        float scale = VisualConfig.speedometer.getScale();
        int baseW = Math.max(hudWidth("00.0 BPS"), hudWidth(text)) + 16;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, 18, 8);
        drawHudTextCentered(context, text, 8, 0, 18, TEXT_WHITE);
        context.getMatrices().popMatrix();
    }

    // ─── Session Stats ──────────────────────────────────────────────────

    private static void renderSessionStatsHud(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.SESSION_STATS, client);
        float scale = VisualConfig.sessionStats.getScale();
        int baseW = 108, baseH = 44;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawHudText(context, "Сессия: " + VisualState.getSessionDurationFormatted(), 6, 4, VisualConfig.getAccentColor());
        drawHudText(context, "Удары: " + VisualState.getSessionHits(), 6, 17, TEXT_WHITE);
        drawHudText(context, "Смерти: " + VisualState.getSessionDeaths(), 6, 29, TEXT_MUTED);
        context.getMatrices().popMatrix();
    }

    // ─── Held Item Durability ───────────────────────────────────────────

    private static void renderHeldItemPill(DrawContext context, MinecraftClient client) {
        ItemStack stack = client.player.getMainHandStack();
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if ((stack.isEmpty() || !stack.isDamageable()) && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.HELD_ITEM, client);
        float scale = VisualConfig.heldItem.getScale();
        int baseW = 96, baseH = 22;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);

        if (!stack.isEmpty() && stack.isDamageable()) {
            context.drawItem(stack, 4, 3);
            int max = stack.getMaxDamage();
            int rem = Math.max(0, max - stack.getDamage());
            int pct = Math.max(0, Math.round((rem * 100f) / max));
            int col = pct > 50 ? TEXT_GREEN : (pct > 25 ? 0xFFF59E0B : 0xFFEF4444);
            drawHudTextCentered(context, rem + " (" + pct + "%)", 24, 0, baseH, col);
        } else {
            context.drawItem(new ItemStack(Items.DIAMOND_SWORD), 4, 3);
            drawHudTextCentered(context, "1561 (100%)", 24, 0, baseH, TEXT_MUTED);
        }
        context.getMatrices().popMatrix();
    }

    // ─── Ping Graph HUD ─────────────────────────────────────────────────

    private static void renderPingGraphHud(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.PING_GRAPH, client);
        float scale = VisualConfig.pingGraph.getScale();
        int baseW = 104, baseH = 36;
        int[] samples = VisualState.getPingSamplesOrdered();
        int maxPing = 100;
        for (int s : samples) if (s > maxPing) maxPing = s;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawHudText(context, getPing(client) + " ms", 6, 3, TEXT_WHITE);

        int gx = 6, gy = 15, gw = baseW - 12, gh = 16;
        int accent = VisualConfig.getAccentColor();
        for (int i = 0; i < samples.length; i++) {
            float frac = Math.min(1f, samples[i] / (float) maxPing);
            int bh = Math.max(1, Math.round(gh * frac));
            int bx = gx + i * 2;
            if (bx + 1 > gx + gw) break;
            context.fill(bx, gy + gh - bh, bx + 1, gy + gh, accent);
        }
        context.getMatrices().popMatrix();
    }

    // ─── Media Player HUD ───────────────────────────────────────────────

    private static void renderMediaHud(DrawContext context, MinecraftClient client) {
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (!MediaLyricsManager.hasTrack() && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.MEDIA_HUD, client);
        float scale = VisualConfig.mediaHud.getScale();
        int baseW = 148, baseH = 30;

        String title = MediaLyricsManager.hasTrack() ? MediaLyricsManager.getCurrentTitle() : "Нет активного трека";
        String artist = MediaLyricsManager.hasTrack() ? MediaLyricsManager.getCurrentArtist() : "Включи музыку в плеере";
        double dur = Math.max(1.0, MediaLyricsManager.getDurationSec());
        double pos = MediaLyricsManager.getInterpolatedPositionSec();
        float frac = MediaLyricsManager.hasTrack() ? (float) Math.max(0.0, Math.min(1.0, pos / dur)) : 0.0f;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 8);
        String tShow = SmoothFontRenderer.trimToWidth("♪ " + title, baseW - 14f, SmoothFontRenderer.SIZE_REGULAR);
        String aShow = SmoothFontRenderer.trimToWidth(artist, baseW - 14f, SmoothFontRenderer.SIZE_SMALL);
        drawHudText(context, tShow, 7, 3, TEXT_WHITE);
        SmoothFontRenderer.drawString(context, aShow, 7, 14, TEXT_MUTED, SmoothFontRenderer.SIZE_SMALL);

        drawRoundedRect(context, 7, 24, baseW - 14, 3, 1, 0xFF272733);
        int fillW = Math.max(frac > 0.01f ? 3 : 0, Math.round((baseW - 14) * frac));
        if (fillW > 0) {
            drawRoundedRect(context, 7, 24, fillW, 3, 1, VisualConfig.getAccentColor());
        }
        context.getMatrices().popMatrix();
    }

    // ─── Armor Status Alert (<15%) ──────────────────────────────────────

    private static void renderArmorAlert(DrawContext context, MinecraftClient client) {
        boolean low = false;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack st = client.player.getEquippedStack(slot);
            if (!st.isEmpty() && st.isDamageable()) {
                int max = st.getMaxDamage();
                int rem = max - st.getDamage();
                if (max > 0 && (rem * 100f / max) < 15.0f) {
                    low = true;
                    break;
                }
            }
        }
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (!low && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.ARMOR_ALERT, client);
        float scale = VisualConfig.armorAlert.getScale();
        int baseW = 112, baseH = 18;
        boolean pulse = (System.currentTimeMillis() / 350) % 2 == 0;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawRoundedRect(context, 0, 0, baseW, baseH, 8, pulse ? 0xCC7F1D1D : 0xCC18181F);
        drawRoundedOutline(context, 0, 0, baseW, baseH, 8, 0xFFEF4444);
        String msg = "! Броня < 15% !";
        drawHudTextCentered(context, msg, (baseW - hudWidthF(msg)) * 0.5f, 0, baseH, 0xFFFCA5A5);

        context.getMatrices().popMatrix();
    }

    // ─── Hit Distance HUD ───────────────────────────────────────────────

    private static void renderHitDistancePill(DrawContext context, MinecraftClient client) {
        double d = VisualState.getLastHitDist();
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (d <= 0.0 && !inChat) return;

        String text = String.format("Reach: %.2f m", d > 0 ? d : 2.85);
        Bounds b = getModuleBounds(VisualConfig.ModuleId.HIT_DISTANCE, client);
        float scale = VisualConfig.hitDistance.getScale();
        int baseW = Math.max(hudWidth("Reach: 3.00 m"), hudWidth(text)) + 16;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, 18, 8);
        drawHudTextCentered(context, text, 8, 0, 18, TEXT_WHITE);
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
        int baseW = hudWidth(text) + 16;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, 18, 8);
        drawHudTextCentered(context, text, 8, 0, 18, TEXT_MUTED);
        context.getMatrices().popMatrix();
    }

    // ─── Crosshair Hitmarker ────────────────────────────────────────────

    private static void renderHitmarker(DrawContext context) {
        float alpha = VisualState.getHitmarkerAlpha();
        if (alpha <= 0.02f) return;
        int cx = context.getScaledWindowWidth() / 2;
        int cy = context.getScaledWindowHeight() / 2;
        int col = (Math.round(255 * alpha) << 24) | (VisualConfig.getAccentColor() & 0x00FFFFFF);

        for (int i = 3; i <= 7; i++) {
            context.fill(cx - i, cy - i, cx - i + 1, cy - i + 1, col);
            context.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, col);
            context.fill(cx - i, cy + i, cx - i + 1, cy + i + 1, col);
            context.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, col);
        }
    }

    // ─── Potion Alert (<10s) ────────────────────────────────────────────

    private static void renderPotionAlert(DrawContext context, MinecraftClient client) {
        String expiringName = null;
        int expiringSec = 999;
        for (StatusEffectInstance eff : client.player.getStatusEffects()) {
            if (eff.getEffectType().value().isBeneficial() && !eff.isInfinite() && eff.getDuration() > 0 && eff.getDuration() < 200) {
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
                : "! Зелье < 10с !";

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawRoundedRect(context, 0, 0, baseW, baseH, 8, 0xCC78350F);
        drawRoundedOutline(context, 0, 0, baseW, baseH, 8, 0xFFF59E0B);
        drawHudTextCentered(context, msg, (baseW - hudWidthF(msg)) * 0.5f, 0, baseH, 0xFFFDE68A);

        context.getMatrices().popMatrix();
    }

    private static void renderPickupLogger(DrawContext context, MinecraftClient client) {
        var logs = VisualState.getPickupLog();
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (logs.isEmpty() && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.PICKUP_LOGGER, client);
        float scale = VisualConfig.pickupLogger.getScale();
        int baseW = 128;
        int rows = Math.max(1, logs.size());
        int baseH = 18 + rows * 16;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);

        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawHudText(context, "Подобрано", 7, 4, VisualConfig.getAccentColor());

        if (logs.isEmpty()) {
            drawHudText(context, "+1 Предмет", 7, 20, TEXT_MUTED);
        } else {
            int y = 18;
            for (VisualState.PickupEntry pe : logs) {
                context.getMatrices().pushMatrix();
                context.getMatrices().translate(6, y);
                context.getMatrices().scale(0.8f, 0.8f);
                context.drawItem(pe.stack(), 0, 0);
                context.getMatrices().popMatrix();
                String itemName = SmoothFontRenderer.trimToWidth(pe.stack().getName().getString(), 70, SmoothFontRenderer.SIZE_SMALL);
                SmoothFontRenderer.drawCenteredY(context, "+" + pe.count() + " " + itemName, 22, y, 14, TEXT_WHITE, SmoothFontRenderer.SIZE_SMALL);
                y += 16;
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
        int baseW = 126, baseH = 18;
        String msg = !hasOffhand ? "! Нет тотема в руке !" : "! Мало тотемов: " + totems + " !";

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawRoundedRect(context, 0, 0, baseW, baseH, 8, 0xCC7F1D1D);
        drawRoundedOutline(context, 0, 0, baseW, baseH, 8, 0xFFEF4444);
        drawHudTextCentered(context, msg, (baseW - hudWidthF(msg)) * 0.5f, 0, baseH, 0xFFFCA5A5);
        context.getMatrices().popMatrix();
    }

    private static void renderElytraAlert(DrawContext context, MinecraftClient client) {
        ItemStack chest = client.player.getEquippedStack(EquipmentSlot.CHEST);
        boolean warn = chest.isOf(Items.ELYTRA) && chest.isDamageable()
                && ((chest.getMaxDamage() - chest.getDamage()) / (float) Math.max(1, chest.getMaxDamage())) < 0.15f;
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (!warn && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.ELYTRA_ALERT, client);
        float scale = VisualConfig.elytraAlert.getScale();
        int baseW = 126, baseH = 18;
        String msg = "! Элитры < 15% !";

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawRoundedRect(context, 0, 0, baseW, baseH, 8, 0xCC78350F);
        drawRoundedOutline(context, 0, 0, baseW, baseH, 8, 0xFFF59E0B);
        drawHudTextCentered(context, msg, (baseW - hudWidthF(msg)) * 0.5f, 0, baseH, 0xFFFDE68A);
        context.getMatrices().popMatrix();
    }

    private static void renderLagAlert(DrawContext context, MinecraftClient client) {
        double tps = VisualState.getEstimatedTps();
        int ping = getPing(client);
        boolean warn = tps < 16.0 || ping > 180;
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (!warn && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.LAG_ALERT, client);
        float scale = VisualConfig.lagAlert.getScale();
        int baseW = 126, baseH = 18;
        String msg = ping > 180 ? ("! Пинг: " + ping + "ms !") : String.format("! TPS: %.1f !", tps);

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawRoundedRect(context, 0, 0, baseW, baseH, 8, 0xCC7C2D12);
        drawRoundedOutline(context, 0, 0, baseW, baseH, 8, 0xFFF97316);
        drawHudTextCentered(context, msg, (baseW - hudWidthF(msg)) * 0.5f, 0, baseH, 0xFFFED7AA);
        context.getMatrices().popMatrix();
    }

    private static void renderCombatLog(DrawContext context, MinecraftClient client) {
        var entries = VisualState.getCombatLogEntries();
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (entries.isEmpty() && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.COMBAT_LOG_HUD, client);
        float scale = VisualConfig.combatLog.getScale();
        int baseW = 132;
        int rows = Math.max(1, entries.size());
        int baseH = 18 + rows * 12;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawHudText(context, "Combat Log", 7, 4, VisualConfig.getAccentColor());

        if (entries.isEmpty()) {
            SmoothFontRenderer.drawString(context, "Нет событий", 7, 17, TEXT_MUTED, SmoothFontRenderer.SIZE_SMALL);
        } else {
            int y = 17;
            for (String line : entries) {
                String trimmed = SmoothFontRenderer.trimToWidth(line, baseW - 14f, SmoothFontRenderer.SIZE_SMALL);
                SmoothFontRenderer.drawString(context, trimmed, 7, y, TEXT_WHITE, SmoothFontRenderer.SIZE_SMALL);
                y += 12;
            }
        }
        context.getMatrices().popMatrix();
    }

    private static void renderKillCounter(DrawContext context, MinecraftClient client) {
        int kills = VisualState.getSessionKills();
        int deaths = Math.max(1, VisualState.getSessionDeaths());
        double kd = kills / (double) deaths;
        String text = String.format("Kills: %d (%.1f)", kills, kd);
        Bounds b = getModuleBounds(VisualConfig.ModuleId.KILL_COUNTER, client);
        float scale = VisualConfig.killCounter.getScale();
        int baseW = hudWidth(text) + 16;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, 18, 8);
        drawHudTextCentered(context, text, 8, 0, 18, TEXT_WHITE);
        context.getMatrices().popMatrix();
    }

    private static void renderLowHpAlert(DrawContext context, MinecraftClient client) {
        float hp = client.player.getHealth();
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (hp > 6.0f && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.LOW_HP_ALERT, client);
        float scale = VisualConfig.lowHpAlert.getScale();
        int baseW = 124, baseH = 18;
        String msg = String.format("! LOW HP: %.1f !", hp);

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawRoundedRect(context, 0, 0, baseW, baseH, 8, 0xAA7F1D1D);
        drawRoundedOutline(context, 0, 0, baseW, baseH, 8, 0xFFEF4444);
        drawHudTextCentered(context, msg, (baseW - hudWidthF(msg)) * 0.5f, 0, baseH, 0xFFFCA5A5);
        context.getMatrices().popMatrix();
    }

    private static void renderPvpSupplies(DrawContext context, MinecraftClient client) {
        int totems = countItem(client, Items.TOTEM_OF_UNDYING);
        int gapples = countItem(client, Items.GOLDEN_APPLE) + countItem(client, Items.ENCHANTED_GOLDEN_APPLE);
        int pearls = countItem(client, Items.ENDER_PEARL);
        int arrows = countItem(client, Items.ARROW) + countItem(client, Items.TIPPED_ARROW) + countItem(client, Items.SPECTRAL_ARROW);

        Bounds b = getModuleBounds(VisualConfig.ModuleId.PVP_SUPPLIES, client);
        float scale = VisualConfig.pvpSupplies.getScale();
        int baseW = 148, baseH = 22;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 9);

        Item[] icons = {Items.TOTEM_OF_UNDYING, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.ARROW};
        int[] counts = {totems, gapples, pearls, arrows};
        int x = 6;
        for (int i = 0; i < 4; i++) {
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(x, 4);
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
        int baseW = 36, baseH = 22;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);
        if (!off.isEmpty()) {
            context.getMatrices().pushMatrix();
            context.getMatrices().translate(4, 3);
            context.getMatrices().scale(0.9f, 0.9f);
            context.drawItem(off, 0, 0);
            context.getMatrices().popMatrix();
            int total = countItem(client, off.getItem());
            SmoothFontRenderer.drawCenteredY(context, String.valueOf(total), 21, 0, baseH, TEXT_WHITE, SmoothFontRenderer.SIZE_SMALL);
        } else {
            SmoothFontRenderer.drawCenteredY(context, "—", 14, 0, baseH, TEXT_MUTED, SmoothFontRenderer.SIZE_SMALL);
        }
        context.getMatrices().popMatrix();
    }

    private static void renderFallAlert(DrawContext context, MinecraftClient client) {
        boolean warn = client.player.fallDistance > 4.5f && !client.player.isGliding();
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (!warn && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.FALL_ALERT, client);
        float scale = VisualConfig.fallAlert.getScale();
        int baseW = 124, baseH = 18;
        String msg = String.format("! ПАДЕНИЕ: %.0fm !", client.player.fallDistance);

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawRoundedRect(context, 0, 0, baseW, baseH, 8, 0xAA7F1D1D);
        drawRoundedOutline(context, 0, 0, baseW, baseH, 8, 0xFFEF4444);
        drawHudTextCentered(context, msg, (baseW - hudWidthF(msg)) * 0.5f, 0, baseH, 0xFFFCA5A5);
        context.getMatrices().popMatrix();
    }

    private static void renderFireworkAlert(DrawContext context, MinecraftClient client) {
        int fw = countItem(client, Items.FIREWORK_ROCKET);
        boolean warn = client.player.isGliding() && fw < 4;
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (!warn && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.FIREWORK_ALERT, client);
        float scale = VisualConfig.fireworkAlert.getScale();
        int baseW = 124, baseH = 18;
        String msg = "! Фейерверки: " + fw + " !";

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawRoundedRect(context, 0, 0, baseW, baseH, 8, 0xAA78350F);
        drawRoundedOutline(context, 0, 0, baseW, baseH, 8, 0xFFF59E0B);
        drawHudTextCentered(context, msg, (baseW - hudWidthF(msg)) * 0.5f, 0, baseH, 0xFFFDE68A);
        context.getMatrices().popMatrix();
    }

    private static void renderHungerAlert(DrawContext context, MinecraftClient client) {
        int food = client.player.getHungerManager().getFoodLevel();
        boolean warn = food <= 6;
        boolean inChat = client.currentScreen instanceof ChatScreen;
        if (!warn && !inChat) return;

        Bounds b = getModuleBounds(VisualConfig.ModuleId.HUNGER_ALERT, client);
        float scale = VisualConfig.hungerAlert.getScale();
        int baseW = 124, baseH = 18;
        String msg = "! Мало еды: " + food + "/20 !";

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawRoundedRect(context, 0, 0, baseW, baseH, 8, 0xAA78350F);
        drawRoundedOutline(context, 0, 0, baseW, baseH, 8, 0xFFF59E0B);
        drawHudTextCentered(context, msg, (baseW - hudWidthF(msg)) * 0.5f, 0, baseH, 0xFFFDE68A);
        context.getMatrices().popMatrix();
    }

    // ─── Mousestrokes, Saturation, Armor Protection, Stopwatch, Pack HUD ──

    private static void renderMousestrokes(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.MOUSESTROKES, client);
        float scale = VisualConfig.mousestrokes.getScale();
        int baseW = 52, baseH = 52;
        int accent = VisualConfig.getAccentColor() & 0x00FFFFFF;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);

        // Crosshair axes
        context.fill(8, 24, baseW - 8, 25, 0x1EFFFFFF);
        context.fill(26, 7, 27, baseH - 11, 0x1EFFFFFF);

        // Smooth mouse velocity dot
        int cx = 26 + Math.round(VisualState.getMouseDotX() * 15.0f);
        int cy = 24 + Math.round(VisualState.getMouseDotY() * 14.0f);
        drawRoundedRect(context, cx - 4, cy - 4, 8, 8, 4, (0x45 << 24) | accent);
        drawRoundedRect(context, cx - 2, cy - 2, 4, 4, 2, 0xFF000000 | accent);

        // LMB / RMB mini bars at bottom
        boolean lmb = client.options.attackKey.isPressed();
        boolean rmb = client.options.useKey.isPressed();
        drawRoundedRect(context, 6, 44, 18, 4, 2, lmb ? (0xDD << 24) | accent : 0x26FFFFFF);
        drawRoundedRect(context, 28, 44, 18, 4, 2, rmb ? (0xDD << 24) | accent : 0x26FFFFFF);

        context.getMatrices().popMatrix();
    }

    private static String formatSaturationText(MinecraftClient client) {
        int food = client.player.getHungerManager().getFoodLevel();
        float sat = client.player.getHungerManager().getSaturationLevel();
        FoodComponent fc = client.player.getMainHandStack().get(DataComponentTypes.FOOD);
        if (fc == null) fc = client.player.getOffHandStack().get(DataComponentTypes.FOOD);
        if (fc != null) {
            return String.format("Еда: %d | Сат: %.1f (+%d/+%.1f)", food, sat, fc.nutrition(), fc.saturation());
        }
        return String.format("Еда: %d/20 | Сат: %.1f", food, sat);
    }

    private static void renderSaturationHud(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.SATURATION_HUD, client);
        float scale = VisualConfig.saturationHud.getScale();
        String txt = formatSaturationText(client);
        int baseW = hudWidth(txt) + 16;
        int baseH = 18;
        boolean previewFood = client.player.getMainHandStack().contains(DataComponentTypes.FOOD)
                || client.player.getOffHandStack().contains(DataComponentTypes.FOOD);

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawHudTextCentered(context, txt, 8, 0, baseH, previewFood ? 0xFFFDE68A : TEXT_WHITE);
        context.getMatrices().popMatrix();
    }

    private static String formatArmorProtectionText(MinecraftClient client) {
        double armor = client.player.getAttributeValue(EntityAttributes.ARMOR);
        double toughness = client.player.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
        float refDmg = 8.0f;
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
        double protRed = epf / 25.0;
        double totalRed = 1.0 - (1.0 - armorRed) * (1.0 - protRed);
        int pct = (int) Math.round(totalRed * 100.0);
        return "Защита: " + pct + "% (EPF " + epf + ")";
    }

    private static void renderArmorProtection(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.ARMOR_PROTECTION, client);
        float scale = VisualConfig.armorProtection.getScale();
        String txt = formatArmorProtectionText(client);
        int baseW = hudWidth(txt) + 16;
        int baseH = 18;
        int col = client.player.getAttributeValue(EntityAttributes.ARMOR) >= 16.0 ? 0xFF67E8F9 : TEXT_WHITE;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawHudTextCentered(context, txt, 8, 0, baseH, col);
        context.getMatrices().popMatrix();
    }

    private static void renderStopwatchHud(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.STOPWATCH_HUD, client);
        float scale = VisualConfig.stopwatchHud.getScale();
        String txt = "Секундомер: " + VisualState.getStopwatchFormatted();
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
        for (int i = packs.size() - 1; i >= 0; i--) {
            ResourcePackProfile p = packs.get(i);
            String id = p.getId();
            if ("vanilla".equals(id) || "fabric".equals(id) || "programmer_art".equals(id) || "high_contrast".equals(id)) {
                continue;
            }
            chosen = p.getDisplayName().getString().replaceAll("§.", "");
            break;
        }
        if (chosen == null || chosen.isBlank()) chosen = "Default";
        if (chosen.length() > 22) chosen = chosen.substring(0, 20) + "..";
        return "Пак: " + chosen;
    }

    private static void renderResourcePackHud(DrawContext context, MinecraftClient client) {
        Bounds b = getModuleBounds(VisualConfig.ModuleId.RESOURCE_PACK_HUD, client);
        float scale = VisualConfig.resourcePackHud.getScale();
        String txt = getActivePackName(client);
        int baseW = hudWidth(txt) + 16;
        int baseH = 18;

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(b.x, b.y);
        context.getMatrices().scale(scale, scale);
        drawHudCard(context, 0, 0, baseW, baseH, 8);
        drawHudTextCentered(context, txt, 8, 0, baseH, TEXT_WHITE);
        context.getMatrices().popMatrix();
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
