package me.kryticworld.visuals;

import me.kryticworld.visuals.VisualConfig.ModuleId;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.LightType;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Renders the 18 new Pulse Glass HUD modules, extended crosshair styles, and GUI blur backdrop.
 */
public final class ExtraHudRenderer {
    private ExtraHudRenderer() {}

    private static final DateTimeFormatter CLOCK_FMT = DateTimeFormatter.ofPattern("HH:mm");

    public static void drawGuiBlurBackdrop(DrawContext context, int w, int h) {
        if (!VisualConfig.isEnabled(ModuleId.GUI_BLUR)) return;
        int strength = VisualConfig.getExtraInt("gui_blur_strength", 1);
        int alpha = strength == 0 ? 0x55 : (strength == 2 ? 0xB8 : 0x88);
        int top = (alpha << 24) | 0x090C14;
        int bot = (Math.min(230, alpha + 24) << 24) | 0x05070C;
        context.fillGradient(0, 0, w, h, top, bot);
    }

    public static void renderAll(DrawContext context, MinecraftClient client) {
        if (client.player == null || client.world == null) return;
        if (VisualConfig.isEnabled(ModuleId.SOUND_RADAR)) renderSoundRadar(context, client);
        if (VisualConfig.isEnabled(ModuleId.JADE_HUD)) renderJadeHud(context, client);
        if (VisualConfig.isEnabled(ModuleId.PAPERDOLL_HUD)) renderPaperdollHud(context, client);
        if (VisualConfig.isEnabled(ModuleId.AUTO_HUD) && client.currentScreen instanceof ChatScreen) {
            renderAutoHudBadge(context, client);
        }
        if (VisualConfig.isEnabled(ModuleId.MOUNT_HUD)) renderMountHud(context, client);
        if (VisualConfig.isEnabled(ModuleId.HOTBAR_TOOLTIP)) renderHotbarTooltip(context, client);
        if (VisualConfig.isEnabled(ModuleId.ARROW_COUNTER)) renderArrowCounter(context, client);
        if (VisualConfig.isEnabled(ModuleId.ACTIONBAR_HUD)) renderActionbarHud(context, client);
        if (VisualConfig.isEnabled(ModuleId.SOUND_SUBTITLES)) renderSoundSubtitles(context, client);
        if (VisualConfig.isEnabled(ModuleId.RAM_ENTITIES_HUD)) renderRamEntitiesHud(context, client);
        if (VisualConfig.isEnabled(ModuleId.DAY_BATTERY_HUD)) renderDayBatteryHud(context, client);
        if (VisualConfig.isEnabled(ModuleId.BETTER_F3_HUD)) renderBetterF3Hud(context, client);
        if (VisualConfig.isEnabled(ModuleId.ENCHANTS_HUD)) renderEnchantsHud(context, client);
        if (VisualConfig.isEnabled(ModuleId.ATTACK_TIMER_HUD)) renderAttackTimerHud(context, client);
        if (VisualConfig.isEnabled(ModuleId.ACTIVE_BINDS_HUD)) renderActiveBindsHud(context, client);
    }

    public static boolean renderExtendedCrosshair(DrawContext context, MinecraftClient client) {
        if (client.player == null || !client.options.getPerspective().isFirstPerson()) return false;
        int cx = context.getScaledWindowWidth() / 2;
        int cy = context.getScaledWindowHeight() / 2;

        boolean dyn = VisualConfig.isEnabled(ModuleId.DYN_CROSSHAIR);
        boolean inv = VisualConfig.isEnabled(ModuleId.INVERT_CROSSHAIR);
        boolean icons = VisualConfig.isEnabled(ModuleId.CROSSHAIR_ICONS);

        if (icons) {
            ItemStack main = client.player.getMainHandStack();
            if (!main.isEmpty()) {
                context.getMatrices().pushMatrix();
                context.getMatrices().translate(cx + 8f, cy + 6f);
                context.getMatrices().scale(0.62f, 0.62f);
                context.drawItem(main, 0, 0);
                context.getMatrices().popMatrix();
            }
        }

        if (!dyn && !inv) return false;

        int color = inv ? 0xFFE2E8F0 : VisualConfig.getCrosshairColor();
        if (VisualConfig.crosshairTargetTint && client.crosshairTarget instanceof EntityHitResult) {
            color = 0xFFEF4444;
        }
        int outline = inv ? 0xFF090D16 : 0x88000000;

        int gap = 2;
        int arm = 4;
        if (dyn) {
            float speed = (float) client.player.getVelocity().horizontalLength();
            float cd = 1.0f - client.player.getAttackCooldownProgress(0f);
            int spread = Math.round(speed * 14f + cd * 6f);
            gap = MathHelper.clamp(2 + spread, 2, 11);
            arm = 3 + VisualConfig.getExtraInt("dyn_cross_len", 1);
        }

        // Inverted / crisp outline arms
        if (inv) {
            context.fill(cx - gap - arm - 1, cy - 1, cx - gap + 1, cy + 2, outline);
            context.fill(cx + gap, cy - 1, cx + gap + arm + 2, cy + 2, outline);
            context.fill(cx - 1, cy - gap - arm - 1, cx + 2, cy - gap + 1, outline);
            context.fill(cx - 1, cy + gap, cx + 2, cy + gap + arm + 2, outline);
        }
        context.fill(cx - gap - arm, cy, cx - gap, cy + 1, color);
        context.fill(cx + gap + 1, cy, cx + gap + 1 + arm, cy + 1, color);
        context.fill(cx, cy - gap - arm, cx + 1, cy - gap, color);
        context.fill(cx, cy + gap + 1, cx + 1, cy + gap + 1 + arm, color);
        context.fill(cx, cy, cx + 1, cy + 1, color);
        return true;
    }

    public static HudRenderer.Bounds computeBounds(ModuleId id, MinecraftClient client, int baseWIn, int baseHIn) {
        int baseW = baseWIn;
        int baseH = baseHIn;
        switch (id) {
            case DYN_CROSSHAIR, INVERT_CROSSHAIR, CROSSHAIR_ICONS -> { baseW = 0; baseH = 0; }
            case SOUND_RADAR -> { baseW = 74; baseH = 74; }
            case JADE_HUD -> { baseW = 148; baseH = 34; }
            case PAPERDOLL_HUD -> { baseW = 54; baseH = 74; }
            case AUTO_HUD -> { baseW = 92; baseH = 18; }
            case MOUNT_HUD -> { baseW = 128; baseH = 34; }
            case HOTBAR_TOOLTIP -> { baseW = 146; baseH = 30; }
            case ARROW_COUNTER -> { baseW = 54; baseH = 20; }
            case ACTIONBAR_HUD -> { baseW = 176; baseH = 22; }
            case SOUND_SUBTITLES -> { baseW = 148; baseH = 68; }
            case RAM_ENTITIES_HUD -> { baseW = 144; baseH = 18; }
            case DAY_BATTERY_HUD -> { baseW = 132; baseH = 18; }
            case BETTER_F3_HUD -> { baseW = 142; baseH = 58; }
            case ENCHANTS_HUD -> { baseW = 136; baseH = 62; }
            case ATTACK_TIMER_HUD -> { baseW = 96; baseH = 24; }
            case ACTIVE_BINDS_HUD -> { baseW = 126; baseH = 72; }
            default -> {}
        }
        int screenW = client.getWindow().getScaledWidth();
        int screenH = client.getWindow().getScaledHeight();
        VisualConfig.ModuleSettings cfg = VisualConfig.get(id);
        float scale = cfg.getScale();
        int scaledW = Math.round(baseW * scale);
        int scaledH = Math.round(baseH * scale);
        int px = Math.round(cfg.normX * Math.max(0, screenW - scaledW));
        int py = Math.round(cfg.normY * Math.max(0, screenH - scaledH));
        return new HudRenderer.Bounds(px, py, scaledW, scaledH);
    }

    private static void beginCard(DrawContext context, ModuleId id, int baseW, int baseH, int radius) {
        MinecraftClient client = MinecraftClient.getInstance();
        HudRenderer.Bounds b = computeBounds(id, client, baseW, baseH);
        float scale = VisualConfig.get(id).getScale();
        context.getMatrices().pushMatrix();
        context.getMatrices().translate((float) b.x, (float) b.y);
        context.getMatrices().scale(scale, scale);
        HudRenderer.drawHudCard(context, 0, 0, baseW, baseH, radius);
    }

    private static void endCard(DrawContext context) {
        context.getMatrices().popMatrix();
    }

    private static void renderSoundRadar(DrawContext context, MinecraftClient client) {
        int size = 74;
        beginCard(context, ModuleId.SOUND_RADAR, size, size, 12);
        int accent = VisualConfig.getAccentColor();
        int cx = size / 2;
        int cy = size / 2 + 4;
        HudRenderer.drawPulseHeader(context, size, "RADAR", "", accent);
        HudRenderer.drawRoundedRect(context, cx - 22, cy - 22, 44, 44, 22, 0x16FFFFFF);
        HudRenderer.drawRoundedRect(context, cx - 2, cy - 2, 4, 4, 2, 0xFF000000 | accent);

        float yawRad = (float) Math.toRadians(client.player.getYaw());
        List<ExtraModulesState.SoundPing> pings = ExtraModulesState.getRecentSoundPings(2500L);
        for (ExtraModulesState.SoundPing p : pings) {
            double dx = p.x - client.player.getX();
            double dz = p.z - client.player.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > 36.0) continue;
            double rx = (dx * Math.cos(yawRad) + dz * Math.sin(yawRad)) / 36.0 * 20.0;
            double rz = (-dx * Math.sin(yawRad) + dz * Math.cos(yawRad)) / 36.0 * 20.0;
            int px = MathHelper.clamp((int) Math.round(cx - rx), 8, size - 8);
            int py = MathHelper.clamp((int) Math.round(cy - rz), 18, size - 6);
            int col = p.hostile ? 0xFFEF4444 : 0xFF38BDF8;
            HudRenderer.drawRoundedRect(context, px - 2, py - 2, 4, 4, 2, col);
        }
        endCard(context);
    }

    private static void renderJadeHud(DrawContext context, MinecraftClient client) {
        int w = 148, h = 34;
        String title = "Air / Sky";
        String sub = "Look at block or mob";
        ItemStack icon = ItemStack.EMPTY;
        boolean hasTarget = false;

        if (client.crosshairTarget instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = bhr.getBlockPos();
            BlockState bs = client.world.getBlockState(pos);
            title = bs.getBlock().getName().getString();
            icon = new ItemStack(bs.getBlock().asItem());
            sub = pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
            hasTarget = true;
        } else if (client.crosshairTarget instanceof EntityHitResult ehr) {
            Entity e = ehr.getEntity();
            title = e.getName().getString();
            if (e instanceof LivingEntity le) {
                sub = String.format("HP %.1f / %.1f", le.getHealth(), le.getMaxHealth());
            } else {
                sub = "Entity";
            }
            hasTarget = true;
        }
        if (!hasTarget && !(client.currentScreen instanceof ChatScreen)) return;

        beginCard(context, ModuleId.JADE_HUD, w, h, 8);
        int accent = VisualConfig.getAccentColor();
        HudRenderer.drawPulsePillAccent(context, h, accent);
        int textX = 11;
        if (!icon.isEmpty()) {
            context.drawItem(icon, 10, 9);
            textX = 30;
        }
        if (title.length() > 18) title = title.substring(0, 18) + "...";
        HudRenderer.drawHudText(context, title, textX, 6, HudRenderer.TEXT_WHITE);
        SmoothFontRenderer.drawString(context, sub, textX, 19, HudRenderer.TEXT_MUTED, SmoothFontRenderer.SIZE_SMALL);
        endCard(context);
    }

    private static void renderPaperdollHud(DrawContext context, MinecraftClient client) {
        int w = 54, h = 74;
        beginCard(context, ModuleId.PAPERDOLL_HUD, w, h, 10);
        int accent = VisualConfig.getAccentColor();
        HudRenderer.drawPulseHeader(context, w, "DOLL", "", accent);
        try {
            InventoryScreen.drawEntity(context, 4, 16, w - 4, h - 4, 24, 0.06f, 22f, 10f, client.player);
        } catch (Throwable ignored) {
            HudRenderer.drawHudTextCentered(context, client.player.getName().getString(), 6, 20, 44, HudRenderer.TEXT_WHITE);
        }
        endCard(context);
    }

    private static void renderAutoHudBadge(DrawContext context, MinecraftClient client) {
        int w = 92, h = 18;
        beginCard(context, ModuleId.AUTO_HUD, w, h, 7);
        int pct = Math.round(ExtraModulesState.getAutoHudAlpha() * 100f);
        HudRenderer.drawPulsePillAccent(context, h, VisualConfig.getAccentColor());
        HudRenderer.drawHudTextCentered(context, "AutoHUD " + pct + "%", 11, 0, h, HudRenderer.TEXT_WHITE);
        endCard(context);
    }

    private static void renderMountHud(DrawContext context, MinecraftClient client) {
        Entity vehicle = client.player.getVehicle();
        boolean preview = client.currentScreen instanceof ChatScreen;
        if (vehicle == null && !preview) return;
        int w = 128, h = 34;
        beginCard(context, ModuleId.MOUNT_HUD, w, h, 8);
        int accent = VisualConfig.getAccentColor();
        HudRenderer.drawPulsePillAccent(context, h, accent);
        String mName = vehicle != null ? vehicle.getName().getString() : "Mount Preview";
        String stats = "HP 20/20 | Speed 0.25";
        if (vehicle instanceof LivingEntity le) {
            double spd = le.getAttributeValue(EntityAttributes.MOVEMENT_SPEED);
            stats = String.format("HP %.0f/%.0f | Spd %.2f", le.getHealth(), le.getMaxHealth(), spd);
        }
        if (mName.length() > 17) mName = mName.substring(0, 17);
        HudRenderer.drawHudText(context, mName, 11, 6, HudRenderer.TEXT_WHITE);
        SmoothFontRenderer.drawString(context, stats, 11, 19, HudRenderer.TEXT_GREEN, SmoothFontRenderer.SIZE_SMALL);
        endCard(context);
    }

    private static void renderHotbarTooltip(DrawContext context, MinecraftClient client) {
        ItemStack stack = client.player.getMainHandStack();
        boolean preview = client.currentScreen instanceof ChatScreen;
        if (stack.isEmpty() && !preview) return;
        int w = 146, h = 30;
        beginCard(context, ModuleId.HOTBAR_TOOLTIP, w, h, 8);
        int accent = VisualConfig.getAccentColor();
        HudRenderer.drawPulsePillAccent(context, h, accent);
        if (!stack.isEmpty()) {
            context.drawItem(stack, 10, 7);
            String name = stack.getName().getString();
            if (name.length() > 17) name = name.substring(0, 17);
            HudRenderer.drawHudText(context, name, 30, 5, HudRenderer.TEXT_WHITE);
            ItemEnchantmentsComponent ench = stack.getOrDefault(DataComponentTypes.ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT);
            String info = ench.isEmpty() ? ("x" + stack.getCount()) : ("Enchants: " + ench.getSize());
            if (stack.isDamageable()) {
                info = "Dur: " + (stack.getMaxDamage() - stack.getDamage()) + "/" + stack.getMaxDamage();
            }
            SmoothFontRenderer.drawString(context, info, 30, 17, HudRenderer.TEXT_MUTED, SmoothFontRenderer.SIZE_SMALL);
        } else {
            HudRenderer.drawHudTextCentered(context, "Held Item Tooltip", 11, 0, h, HudRenderer.TEXT_WHITE);
        }
        endCard(context);
    }

    private static void renderArrowCounter(DrawContext context, MinecraftClient client) {
        int arrows = 0;
        for (int i = 0; i < client.player.getInventory().size(); i++) {
            ItemStack st = client.player.getInventory().getStack(i);
            if (st.getItem() == Items.ARROW || st.getItem() == Items.SPECTRAL_ARROW || st.getItem() == Items.TIPPED_ARROW) {
                arrows += st.getCount();
            }
        }
        int w = 54, h = 20;
        beginCard(context, ModuleId.ARROW_COUNTER, w, h, 7);
        context.drawItem(new ItemStack(Items.ARROW), 4, 2);
        HudRenderer.drawHudTextCentered(context, "x" + arrows, 23, 0, h, arrows > 0 ? HudRenderer.TEXT_WHITE : 0xFFEF4444);
        endCard(context);
    }

    private static void renderActionbarHud(DrawContext context, MinecraftClient client) {
        String txt = ExtraModulesState.getActionBarText();
        boolean preview = client.currentScreen instanceof ChatScreen;
        if (txt.isEmpty()) {
            if (!preview) return;
            txt = "Actionbar Glass Preview";
        }
        int w = 176, h = 22;
        beginCard(context, ModuleId.ACTIONBAR_HUD, w, h, 8);
        HudRenderer.drawPulsePillAccent(context, h, VisualConfig.getAccentColor());
        if (txt.length() > 26) txt = txt.substring(0, 26) + "...";
        HudRenderer.drawHudTextCentered(context, txt, 11, 0, h, HudRenderer.TEXT_WHITE);
        endCard(context);
    }

    private static void renderSoundSubtitles(DrawContext context, MinecraftClient client) {
        int w = 148, h = 68;
        List<ExtraModulesState.SoundPing> pings = ExtraModulesState.getRecentSoundPings(3000L);
        if (pings.isEmpty() && !(client.currentScreen instanceof ChatScreen)) return;
        beginCard(context, ModuleId.SOUND_SUBTITLES, w, h, 8);
        int accent = VisualConfig.getAccentColor();
        HudRenderer.drawPulseHeader(context, w, "SUBTITLES", String.valueOf(pings.size()), accent);
        int y = 19;
        int shown = 0;
        for (int i = pings.size() - 1; i >= 0 && shown < 4; i--) {
            ExtraModulesState.SoundPing p = pings.get(i);
            double dist = Math.sqrt(Math.pow(p.x - client.player.getX(), 2) + Math.pow(p.z - client.player.getZ(), 2));
            String row = p.label + " (" + Math.round(dist) + "m)";
            if (row.length() > 23) row = row.substring(0, 23);
            SmoothFontRenderer.drawString(context, row, 7, y, p.hostile ? 0xFFFCA5A5 : HudRenderer.TEXT_WHITE, SmoothFontRenderer.SIZE_SMALL);
            y += 11;
            shown++;
        }
        if (shown == 0) {
            SmoothFontRenderer.drawString(context, "Listening for sounds...", 7, 24, HudRenderer.TEXT_MUTED, SmoothFontRenderer.SIZE_SMALL);
        }
        endCard(context);
    }

    private static void renderRamEntitiesHud(DrawContext context, MinecraftClient client) {
        int w = 144, h = 18;
        beginCard(context, ModuleId.RAM_ENTITIES_HUD, w, h, 7);
        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        int entities = 0;
        for (Entity ignored : client.world.getEntities()) entities++;
        String txt = "RAM " + usedMb + "MB  |  Ent " + entities;
        HudRenderer.drawPulsePillAccent(context, h, VisualConfig.getAccentColor());
        HudRenderer.drawHudTextCentered(context, txt, 11, 0, h, HudRenderer.TEXT_WHITE);
        endCard(context);
    }

    private static void renderDayBatteryHud(DrawContext context, MinecraftClient client) {
        int w = 132, h = 18;
        beginCard(context, ModuleId.DAY_BATTERY_HUD, w, h, 7);
        long day = client.world.getTimeOfDay() / 24000L;
        String nowStr = LocalTime.now().format(CLOCK_FMT);
        String txt = "Day " + day + "  |  " + nowStr;
        HudRenderer.drawPulsePillAccent(context, h, VisualConfig.getAccentColor());
        HudRenderer.drawHudTextCentered(context, txt, 11, 0, h, HudRenderer.TEXT_WHITE);
        endCard(context);
    }

    private static void renderBetterF3Hud(DrawContext context, MinecraftClient client) {
        int w = 142, h = 58;
        beginCard(context, ModuleId.BETTER_F3_HUD, w, h, 8);
        int accent = VisualConfig.getAccentColor();
        HudRenderer.drawPulseHeader(context, w, "MINI F3", client.getCurrentFps() + " FPS", accent);
        BlockPos bp = client.player.getBlockPos();
        int sky = client.world.getLightLevel(LightType.SKY, bp);
        int blk = client.world.getLightLevel(LightType.BLOCK, bp);
        String dir = client.player.getHorizontalFacing().asString().toUpperCase();
        String biome = client.world.getBiome(bp).getIdAsString();
        int colon = biome.indexOf(':');
        if (colon >= 0) biome = biome.substring(colon + 1);
        if (biome.length() > 16) biome = biome.substring(0, 16);
        SmoothFontRenderer.drawString(context, "XYZ: " + bp.getX() + " " + bp.getY() + " " + bp.getZ(), 7, 19, HudRenderer.TEXT_WHITE, SmoothFontRenderer.SIZE_SMALL);
        SmoothFontRenderer.drawString(context, "Dir: " + dir + "  Light: " + sky + "/" + blk, 7, 31, HudRenderer.TEXT_MUTED, SmoothFontRenderer.SIZE_SMALL);
        SmoothFontRenderer.drawString(context, "Biome: " + biome, 7, 43, 0xFF7DD3FC, SmoothFontRenderer.SIZE_SMALL);
        endCard(context);
    }

    private static void renderEnchantsHud(DrawContext context, MinecraftClient client) {
        int w = 136, h = 62;
        beginCard(context, ModuleId.ENCHANTS_HUD, w, h, 8);
        int accent = VisualConfig.getAccentColor();
        ItemStack stack = client.player.getMainHandStack();
        ItemEnchantmentsComponent ench = stack.getOrDefault(DataComponentTypes.ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT);
        HudRenderer.drawPulseHeader(context, w, "ENCHANTS", String.valueOf(ench.getSize()), accent);
        int y = 19;
        int shown = 0;
        for (RegistryEntry<Enchantment> entry : ench.getEnchantments()) {
            if (shown >= 4) break;
            String name = Enchantment.getName(entry, ench.getLevel(entry)).getString();
            if (name.length() > 21) name = name.substring(0, 21);
            SmoothFontRenderer.drawString(context, name, 7, y, 0xFFC4B5FD, SmoothFontRenderer.SIZE_SMALL);
            y += 10;
            shown++;
        }
        if (shown == 0) {
            SmoothFontRenderer.drawString(context, "No active enchants", 7, 25, HudRenderer.TEXT_MUTED, SmoothFontRenderer.SIZE_SMALL);
        }
        endCard(context);
    }

    private static void renderAttackTimerHud(DrawContext context, MinecraftClient client) {
        int w = 96, h = 24;
        beginCard(context, ModuleId.ATTACK_TIMER_HUD, w, h, 7);
        float prog = MathHelper.clamp(client.player.getAttackCooldownProgress(0f), 0f, 1f);
        int pct = Math.round(prog * 100f);
        int accent = VisualConfig.getAccentColor();
        int barCol = prog >= 0.99f ? HudRenderer.TEXT_GREEN : (0xFF000000 | accent);
        HudRenderer.drawHudText(context, "Swing " + pct + "%", 8, 4, HudRenderer.TEXT_WHITE);
        HudRenderer.drawRoundedRect(context, 7, 16, w - 14, 4, 2, 0x26FFFFFF);
        HudRenderer.drawRoundedRect(context, 7, 16, Math.max(2, Math.round((w - 14) * prog)), 4, 2, barCol);
        endCard(context);
    }

    private static void renderActiveBindsHud(DrawContext context, MinecraftClient client) {
        int w = 126, h = 72;
        beginCard(context, ModuleId.ACTIVE_BINDS_HUD, w, h, 8);
        int accent = VisualConfig.getAccentColor();
        List<String> enabledNames = new ArrayList<>();
        for (ModuleId id : ModuleId.values()) {
            if (VisualConfig.isEnabled(id) && id.tab != VisualConfig.ModuleTab.HUD) {
                enabledNames.add(id.displayName);
                if (enabledNames.size() >= 5) break;
            }
        }
        HudRenderer.drawPulseHeader(context, w, "MODULES", String.valueOf(enabledNames.size()), accent);
        int y = 19;
        for (String n : enabledNames) {
            if (n.length() > 19) n = n.substring(0, 19);
            SmoothFontRenderer.drawString(context, "• " + n, 7, y, HudRenderer.TEXT_WHITE, SmoothFontRenderer.SIZE_SMALL);
            y += 10;
        }
        if (enabledNames.isEmpty()) {
            SmoothFontRenderer.drawString(context, "No active modules", 7, 25, HudRenderer.TEXT_MUTED, SmoothFontRenderer.SIZE_SMALL);
        }
        endCard(context);
    }
}
