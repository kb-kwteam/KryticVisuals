package me.kryticworld.visuals;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class VisualConfig {

    public enum ModuleTab { HUD, VISUALS, UTILITIES }

    public enum ModuleId {
        // ─── HUD Modules (10) ───────────────────────────────────────────
        ISLAND      ("island",      "Dynamic Island",    ModuleTab.HUD, true,  3, 0.50f, 0.018f),
        COORDS      ("coords",      "Координаты (XYZ)",  ModuleTab.HUD, true,  3, 0.01f, 0.018f),
        ARMOR       ("armor",       "Броня и Тотемы",    ModuleTab.HUD, true,  3, 0.99f, 0.98f),
        KEYSTROKES  ("keystrokes",  "Клавиши (WASD)",    ModuleTab.HUD, false, 3, 0.01f, 0.16f),
        POTIONS     ("potions",     "Эффекты зелий",     ModuleTab.HUD, true,  3, 0.01f, 0.50f),
        TARGET_HUD  ("target_hud",  "Target HUD",        ModuleTab.HUD, true,  3, 0.50f, 0.72f),
        CPS_COUNTER ("cps",         "Счётчик CPS",       ModuleTab.HUD, false, 3, 0.01f, 0.34f),
        SERVER_INFO ("server_info", "KryticWorld HUD",   ModuleTab.HUD, false, 3, 0.99f, 0.018f),
        COOLDOWNS   ("cooldowns",   "Кулдауны",          ModuleTab.HUD, true,  3, 0.99f, 0.25f),
        TPS_PING    ("tps_ping",    "Пинг и TPS",        ModuleTab.HUD, false, 3, 0.01f, 0.09f),
        COMBO_HUD   ("combo_hud",   "Combo Counter",     ModuleTab.HUD, false, 3, 0.01f, 0.42f),
        INVENTORY   ("inventory",   "Inventory HUD",     ModuleTab.HUD, false, 3, 0.99f, 0.65f),
        SCOREBOARD  ("scoreboard",  "Scoreboard",        ModuleTab.HUD, false, 3, 0.99f, 0.45f),
        BOSSBAR     ("bossbar",     "Bossbar",           ModuleTab.HUD, false, 3, 0.50f, 0.06f),
        COMPASS     ("compass",     "Компас (Direction)",ModuleTab.HUD, false, 3, 0.50f, 0.08f),
        CLOCK       ("clock",       "Часы (Время)",      ModuleTab.HUD, false, 3, 0.01f, 0.96f),
        BIOME       ("biome",       "Биом HUD",          ModuleTab.HUD, false, 3, 0.01f, 0.90f),
        FPS_GRAPH   ("fps_graph",   "График FPS",        ModuleTab.HUD, false, 3, 0.99f, 0.85f),
        SPEEDOMETER ("speedometer", "Скорость (BPS)",    ModuleTab.HUD, false, 3, 0.01f, 0.84f),
        SESSION_STATS("session_stats","Статистика сессии",ModuleTab.HUD, false, 3, 0.99f, 0.78f),
        HELD_ITEM   ("held_item",   "Прочность в руке",  ModuleTab.HUD, false, 3, 0.50f, 0.88f),
        PING_GRAPH  ("ping_graph",  "График пинга",      ModuleTab.HUD, false, 3, 0.99f, 0.93f),
        MEDIA_HUD   ("media_hud",   "Музыка (Плеер)",    ModuleTab.HUD, true,  3, 0.01f, 0.62f),
        ARMOR_ALERT ("armor_alert", "Armor Alert (<15%)",ModuleTab.HUD, true,  3, 0.50f, 0.28f),
        HIT_DISTANCE("hit_distance","Дистанция удара",   ModuleTab.HUD, false, 3, 0.50f, 0.78f),
        CHUNK_HUD   ("chunk_hud",   "Координаты чанка",  ModuleTab.HUD, false, 3, 0.01f, 0.72f),
        POTION_ALERT("potion_alert","Potion Alert (<10с)",ModuleTab.HUD, true, 3, 0.50f, 0.34f),
        PICKUP_LOGGER("pickup_logger","Pickup Logger",   ModuleTab.HUD, false, 3, 0.99f, 0.55f),
        TOTEM_ALERT ("totem_alert", "Totem Alert",       ModuleTab.HUD, true,  3, 0.50f, 0.40f),
        ELYTRA_ALERT("elytra_alert","Elytra Alert (<15%)",ModuleTab.HUD, true, 3, 0.50f, 0.46f),
        LAG_ALERT   ("lag_alert",   "Lag / TPS Alert",   ModuleTab.HUD, true,  3, 0.50f, 0.14f),
        COMBAT_LOG_HUD("combat_log","Combat Log",        ModuleTab.HUD, false, 3, 0.01f, 0.52f),
        KILL_COUNTER("kill_counter","Kill Counter HUD",  ModuleTab.HUD, false, 3, 0.01f, 0.38f),
        LOW_HP_ALERT("low_hp_alert","Low HP Alert (<6)", ModuleTab.HUD, true,  3, 0.50f, 0.22f),
        PVP_SUPPLIES("pvp_supplies","PvP Supplies HUD",  ModuleTab.HUD, false, 3, 0.50f, 0.94f),
        OFFHAND_HUD ("offhand_hud", "Offhand HUD",       ModuleTab.HUD, false, 3, 0.42f, 0.90f),
        FALL_ALERT  ("fall_alert",  "Fall / Void Alert", ModuleTab.HUD, true,  3, 0.50f, 0.52f),
        FIREWORK_ALERT("firework_alert","Firework Alert",ModuleTab.HUD, true,  3, 0.50f, 0.58f),
        HUNGER_ALERT("hunger_alert","Hunger Alert",      ModuleTab.HUD, false, 3, 0.50f, 0.64f),
        MOUSESTROKES("mousestrokes","Mousestrokes HUD",  ModuleTab.HUD, false, 3, 0.14f, 0.16f),
        SATURATION_HUD("saturation_hud","Saturation & Food",ModuleTab.HUD,false,3, 0.50f, 0.82f),
        ARMOR_PROTECTION("armor_protection","Armor Protection %",ModuleTab.HUD,false,3,0.99f,0.88f),
        STOPWATCH_HUD("stopwatch_hud","Секундомер (HUD)",ModuleTab.HUD, false, 3, 0.01f, 0.28f),
        RESOURCE_PACK_HUD("resource_pack_hud","Ресурспак (HUD)",ModuleTab.HUD,false,3,0.99f,0.96f),

        // ─── Visuals Modules (30) ───────────────────────────────────────
        LOW_FIRE      ("low_fire",      "Low Fire",        ModuleTab.VISUALS, true,  3, 0, 0),
        CROSSHAIR     ("crosshair",     "Custom Crosshair",ModuleTab.VISUALS, false, 3, 0, 0),
        HIT_BLUR      ("hit_blur",      "Hit Blur / Color",ModuleTab.VISUALS, true,  3, 0, 0),
        VIEWMODEL     ("viewmodel",     "Custom Hand",     ModuleTab.VISUALS, false, 3, 0, 0),
        SWING_ANIM    ("swing_anim",    "Swing Animations",ModuleTab.VISUALS, true,  3, 0, 0),
        ATMOSPHERE    ("atmosphere",    "Fog & Atmosphere",ModuleTab.VISUALS, false, 3, 0, 0),
        BLOCK_OVERLAY ("block_overlay", "Block Overlay",   ModuleTab.VISUALS, true,  3, 0, 0),
        CUSTOM_GLINT  ("custom_glint",  "Custom Glint",    ModuleTab.VISUALS, true,  3, 0, 0),
        NO_HURT_CAM   ("no_hurt_cam",   "No Hurt Cam",     ModuleTab.VISUALS, true,  3, 0, 0),
        PARTICLES     ("particles",     "Hit Particles",   ModuleTab.VISUALS, true,  3, 0, 0),
        TNT_TIMER     ("tnt_timer",     "TNT Timer",       ModuleTab.VISUALS, true,  3, 0, 0),
        ITEM_PHYSICS  ("item_physics",  "Item Physics",    ModuleTab.VISUALS, false, 3, 0, 0),
        CHINA_HAT     ("china_hat",     "China Hat",       ModuleTab.VISUALS, false, 3, 0, 0),
        TRAILS        ("trails",        "Trails (Шлейф)",  ModuleTab.VISUALS, false, 3, 0, 0),
        JUMP_CIRCLES  ("jump_circles",  "Jump Circles",    ModuleTab.VISUALS, false, 3, 0, 0),
        HIT_COLOR     ("hit_color",     "Entity Hit Color",ModuleTab.VISUALS, false, 3, 0, 0),
        NO_RENDER     ("no_render",     "No Render",       ModuleTab.VISUALS, true,  3, 0, 0),
        WINGS         ("wings",         "Cosmetic Wings",  ModuleTab.VISUALS, false, 3, 0, 0),
        THROWABLES    ("throwables",    "Траектория",      ModuleTab.VISUALS, false, 3, 0, 0),
        NAMETAGS      ("nametags",      "NameTags Pro",    ModuleTab.VISUALS, false, 3, 0, 0),
        PARTICLE_LIMITER("particle_limiter","Particle Limiter",ModuleTab.VISUALS, false, 3, 0, 0),
        LYRICS_ORBIT  ("lyrics_orbit",  "Текст песни 3D",  ModuleTab.VISUALS, true,  3, 0, 0),
        CUSTOM_SKY    ("custom_sky",    "Custom Sky",      ModuleTab.VISUALS, false, 3, 0, 0),
        HITMARKER     ("hitmarker",     "Хитмаркер (X)",   ModuleTab.VISUALS, true,  3, 0, 0),
        BLOCK_FILL    ("block_fill",    "Заливка блока",   ModuleTab.VISUALS, false, 3, 0, 0),
        AMBIENT_PARTS ("ambient_parts", "Снежинки / Искры",ModuleTab.VISUALS, false, 3, 0, 0),
        SANTA_HAT     ("santa_hat",     "Santa Hat",       ModuleTab.VISUALS, false, 3, 0, 0),
        LOW_SHIELD    ("low_shield",    "Low Shield",      ModuleTab.VISUALS, true,  3, 0, 0),
        DAMAGE_POPUPS ("damage_popups", "Цифры урона",     ModuleTab.VISUALS, true,  3, 0, 0),
        KILL_EFFECT   ("kill_effect",   "Эффект убийства", ModuleTab.VISUALS, true,  3, 0, 0),
        TARGET_ESP    ("target_esp",    "Target ESP 3D",   ModuleTab.VISUALS, false, 3, 0, 0),
        HIT_SHOCKWAVE ("hit_shockwave", "Волна удара 3D",  ModuleTab.VISUALS, true,  3, 0, 0),
        PROJECTILE_TRAILS("projectile_trails","След снарядов",ModuleTab.VISUALS, true, 3, 0, 0),
        AURA_3D       ("aura_3d",       "3D Аура / Нимб",  ModuleTab.VISUALS, false, 3, 0, 0),
        HITBOX_3D     ("hitbox_3d",     "3D Хитбоксы",     ModuleTab.VISUALS, false, 3, 0, 0),
        TOTEM_POP_3D  ("totem_pop_3d",  "Totem Pop 3D",    ModuleTab.VISUALS, true,  3, 0, 0),
        BLOCK_PLACE_ANIM("block_place_anim","Block Place 3D",ModuleTab.VISUALS, true, 3, 0, 0),
        ENTITY_CULLING("entity_culling","Entity Culling FPS",ModuleTab.VISUALS,false, 3, 0, 0),
        CUSTOM_FOV    ("custom_fov",    "Custom FOV",      ModuleTab.VISUALS, false, 3, 0, 0),
        ITEM_SWAY     ("item_sway",     "Item Sway (Инерция)",ModuleTab.VISUALS,true, 3, 0, 0),
        CAMERA_OVERHAUL("camera_overhaul","Camera Roll (Физика)",ModuleTab.VISUALS,false,3,0,0),
        GLOWING_LOOT  ("glowing_loot",  "Подсветка лута 3D",ModuleTab.VISUALS,true,  3, 0, 0),
        FALLING_LEAVES("falling_leaves","Листопад и пыль", ModuleTab.VISUALS, true,  3, 0, 0),
        SUBTLE_PARTICLES("subtle_particles","Микро-частицы",ModuleTab.VISUALS, true,  3, 0, 0),
        CHUNK_BORDERS_3D("chunk_borders_3d","Границы чанка 3D",ModuleTab.VISUALS,false,3, 0, 0),
        LIGHT_OVERLAY ("light_overlay", "Light Level 3D",  ModuleTab.VISUALS, false, 3, 0, 0),
        GRAFFITI_3D   ("graffiti_3d",   "3D Граффити",     ModuleTab.VISUALS, true,  3, 0, 0),
        BUILDING_SHAPES("building_shapes","3D Сфера стройки",ModuleTab.VISUALS,false, 3, 0, 0),
        TIER_TEAM_TAG ("tier_team_tag", "Team / Tier Теги",ModuleTab.VISUALS, true,  3, 0, 0),
        WAVEY_CAPES   ("wavey_capes",   "Плавный 3D-плащ", ModuleTab.VISUALS, true,  3, 0, 0),

        // ─── Utilities Modules (21) ─────────────────────────────────────
        ZOOM          ("zoom",          "Zoom (Приближ.)", ModuleTab.UTILITIES, true,  3, 0, 0),
        FULLBRIGHT    ("fullbright",    "Fullbright",      ModuleTab.UTILITIES, true,  3, 0, 0),
        CLEAR_WATER   ("clear_water",   "Clear Water",     ModuleTab.UTILITIES, true,  3, 0, 0),
        DEATH_COORDS  ("death_coords",  "Death Coords",    ModuleTab.UTILITIES, true,  3, 0, 0),
        CHAT_TWEAKS   ("chat_tweaks",   "Chat Tweaks",     ModuleTab.UTILITIES, true,  3, 0, 0),
        PROFILES      ("profiles",      "Профили конфига", ModuleTab.UTILITIES, true,  3, 0, 0),
        TOASTS        ("toasts",        "Уведомления",     ModuleTab.UTILITIES, true,  3, 0, 0),
        PROFILE_BIND  ("profile_bind",  "Бинд профиля (P)",ModuleTab.UTILITIES, true,  3, 0, 0),
        AUTO_SPRINT   ("auto_sprint",   "Auto Sprint",     ModuleTab.UTILITIES, false, 3, 0, 0),
        FREELOOK      ("freelook",      "Freelook (360°)", ModuleTab.UTILITIES, true,  3, 0, 0),
        HIT_SOUND     ("hit_sound",     "Custom Hit Sound",ModuleTab.UTILITIES, false, 3, 0, 0),
        SOUND_MUFFLER ("sound_muffler", "Sound Muffler",   ModuleTab.UTILITIES, false, 3, 0, 0),
        BORDERLESS    ("borderless",    "Fast Alt+Tab",    ModuleTab.UTILITIES, false, 3, 0, 0),
        SCREENSHOT_PREVIEW("screenshot_preview","Screenshot Toast",ModuleTab.UTILITIES, true, 3, 0, 0),
        TOGGLE_SNEAK  ("toggle_sneak",  "Toggle Sneak",    ModuleTab.UTILITIES, false, 3, 0, 0),
        AUTO_GG       ("auto_gg",       "Auto GG",         ModuleTab.UTILITIES, false, 3, 0, 0),
        WAYPOINTS     ("waypoints",     "Waypoints (Метки)",ModuleTab.UTILITIES, true, 3, 0, 0),
        CUSTOM_MENU   ("custom_menu",   "GTA 6 Меню",      ModuleTab.UTILITIES, true,  3, 0, 0),
        SCREENSHOT_COPY("screenshot_copy","F2 → Буфер",     ModuleTab.UTILITIES, true,  3, 0, 0),
        UI_SOUNDS     ("ui_sounds",     "Звуки меню",      ModuleTab.UTILITIES, true,  3, 0, 0),
        NEW_YEAR_GUI  ("new_year_gui",  "Снег в меню",     ModuleTab.UTILITIES, true,  3, 0, 0),
        MEDIA_CONTROLS("media_controls","Кнопки музыки",   ModuleTab.UTILITIES, true,  3, 0, 0),
        CAMERA_NOCLIP ("camera_noclip", "Camera NoClip",   ModuleTab.UTILITIES, false, 3, 0, 0),
        STREAMER_MODE ("streamer_mode", "Streamer Mode",   ModuleTab.UTILITIES, false, 3, 0, 0),
        TOTEM_TRACKER ("totem_tracker", "Totem Tracker",   ModuleTab.UTILITIES, true,  3, 0, 0),
        AUTO_RECONNECT("auto_reconnect","Auto Reconnect",  ModuleTab.UTILITIES, false, 3, 0, 0),
        AUTO_RESPAWN  ("auto_respawn",  "Auto Respawn",    ModuleTab.UTILITIES, false, 3, 0, 0),
        KW_HELPER     ("kw_helper",     "KW Helper",       ModuleTab.UTILITIES, true,  3, 0, 0),
        COOLDOWN_ALERT("cooldown_alert","Cooldown Alert",  ModuleTab.UTILITIES, true,  3, 0, 0),
        CHAT_COORDS   ("chat_coords",   "Коорд. другу",    ModuleTab.UTILITIES, true,  3, 0, 0),
        AUTO_DEATH_WP ("auto_death_wp", "Death Waypoint",  ModuleTab.UTILITIES, true,  3, 0, 0),
        QUICK_RECONNECT("quick_reconnect","Перезаход (Esc)",ModuleTab.UTILITIES, true,  3, 0, 0),
        SHULKER_PREVIEW("shulker_preview","Шалкер превью", ModuleTab.UTILITIES, true,  3, 0, 0),
        EXACT_DURABILITY("exact_durability","Точная прочность",ModuleTab.UTILITIES,true, 3, 0, 0),
        CHAT_MENTION  ("chat_mention",  "Звук упоминания", ModuleTab.UTILITIES, true,  3, 0, 0),
        CHAT_ANTISPAM ("chat_antispam", "Anti-Spam чат",   ModuleTab.UTILITIES, true,  3, 0, 0),
        TAB_PING      ("tab_ping",      "Tab Ping (ms)",   ModuleTab.UTILITIES, true,  3, 0, 0),
        LOW_HP_HEARTBEAT("low_hp_heartbeat","Звук сердца", ModuleTab.UTILITIES, true,  3, 0, 0),
        CHAT_HEADS    ("chat_heads",    "Значки в чате",   ModuleTab.UTILITIES, true,  3, 0, 0);

        public final String key;
        public final String displayName;
        public final ModuleTab tab;
        public final boolean defaultEnabled;
        public final int defaultSize;
        public final float defaultNormX;
        public final float defaultNormY;

        ModuleId(String key, String displayName, ModuleTab tab, boolean defaultEnabled, int defaultSize, float normX, float normY) {
            this.key = key;
            this.displayName = displayName;
            this.tab = tab;
            this.defaultEnabled = defaultEnabled;
            this.defaultSize = defaultSize;
            this.defaultNormX = normX;
            this.defaultNormY = normY;
        }
    }

    public static class ModuleSettings {
        public boolean enabled;
        public int sizeLevel; // 1..5
        public float normX;
        public float normY;

        public ModuleSettings(boolean enabled, int sizeLevel, float normX, float normY) {
            this.enabled = enabled;
            this.sizeLevel = sizeLevel;
            this.normX = normX;
            this.normY = normY;
        }

        public float getScale() {
            return switch (sizeLevel) {
                case 1 -> 0.70f;
                case 2 -> 0.85f;
                case 3 -> 1.00f;
                case 4 -> 1.15f;
                case 5 -> 1.35f;
                default -> 1.00f;
            };
        }
    }

    private static final ModuleSettings[] ALL_SETTINGS = new ModuleSettings[ModuleId.values().length];

    static {
        for (ModuleId id : ModuleId.values()) {
            ALL_SETTINGS[id.ordinal()] = new ModuleSettings(id.defaultEnabled, id.defaultSize, id.defaultNormX, id.defaultNormY);
        }
    }

    // Legacy quick references for HUD modules
    public static final ModuleSettings island     = ALL_SETTINGS[ModuleId.ISLAND.ordinal()];
    public static final ModuleSettings coords     = ALL_SETTINGS[ModuleId.COORDS.ordinal()];
    public static final ModuleSettings armor      = ALL_SETTINGS[ModuleId.ARMOR.ordinal()];
    public static final ModuleSettings keystrokes = ALL_SETTINGS[ModuleId.KEYSTROKES.ordinal()];
    public static final ModuleSettings potions    = ALL_SETTINGS[ModuleId.POTIONS.ordinal()];
    public static final ModuleSettings targetHud  = ALL_SETTINGS[ModuleId.TARGET_HUD.ordinal()];
    public static final ModuleSettings cpsCounter = ALL_SETTINGS[ModuleId.CPS_COUNTER.ordinal()];
    public static final ModuleSettings serverInfo = ALL_SETTINGS[ModuleId.SERVER_INFO.ordinal()];
    public static final ModuleSettings cooldowns  = ALL_SETTINGS[ModuleId.COOLDOWNS.ordinal()];
    public static final ModuleSettings tpsPing    = ALL_SETTINGS[ModuleId.TPS_PING.ordinal()];
    public static final ModuleSettings comboHud   = ALL_SETTINGS[ModuleId.COMBO_HUD.ordinal()];
    public static final ModuleSettings inventory  = ALL_SETTINGS[ModuleId.INVENTORY.ordinal()];
    public static final ModuleSettings scoreboard = ALL_SETTINGS[ModuleId.SCOREBOARD.ordinal()];
    public static final ModuleSettings bossbar    = ALL_SETTINGS[ModuleId.BOSSBAR.ordinal()];
    public static final ModuleSettings compass    = ALL_SETTINGS[ModuleId.COMPASS.ordinal()];
    public static final ModuleSettings clock      = ALL_SETTINGS[ModuleId.CLOCK.ordinal()];
    public static final ModuleSettings biome      = ALL_SETTINGS[ModuleId.BIOME.ordinal()];
    public static final ModuleSettings fpsGraph   = ALL_SETTINGS[ModuleId.FPS_GRAPH.ordinal()];
    public static final ModuleSettings speedometer = ALL_SETTINGS[ModuleId.SPEEDOMETER.ordinal()];
    public static final ModuleSettings sessionStats = ALL_SETTINGS[ModuleId.SESSION_STATS.ordinal()];
    public static final ModuleSettings heldItem   = ALL_SETTINGS[ModuleId.HELD_ITEM.ordinal()];
    public static final ModuleSettings pingGraph  = ALL_SETTINGS[ModuleId.PING_GRAPH.ordinal()];
    public static final ModuleSettings mediaHud   = ALL_SETTINGS[ModuleId.MEDIA_HUD.ordinal()];
    public static final ModuleSettings armorAlert = ALL_SETTINGS[ModuleId.ARMOR_ALERT.ordinal()];
    public static final ModuleSettings hitDistance = ALL_SETTINGS[ModuleId.HIT_DISTANCE.ordinal()];
    public static final ModuleSettings pickupLogger = ALL_SETTINGS[ModuleId.PICKUP_LOGGER.ordinal()];
    public static final ModuleSettings totemAlert  = ALL_SETTINGS[ModuleId.TOTEM_ALERT.ordinal()];
    public static final ModuleSettings elytraAlert = ALL_SETTINGS[ModuleId.ELYTRA_ALERT.ordinal()];
    public static final ModuleSettings lagAlert    = ALL_SETTINGS[ModuleId.LAG_ALERT.ordinal()];
    public static final ModuleSettings combatLog   = ALL_SETTINGS[ModuleId.COMBAT_LOG_HUD.ordinal()];
    public static final ModuleSettings killCounter = ALL_SETTINGS[ModuleId.KILL_COUNTER.ordinal()];
    public static final ModuleSettings lowHpAlert  = ALL_SETTINGS[ModuleId.LOW_HP_ALERT.ordinal()];
    public static final ModuleSettings pvpSupplies = ALL_SETTINGS[ModuleId.PVP_SUPPLIES.ordinal()];
    public static final ModuleSettings offhandHud  = ALL_SETTINGS[ModuleId.OFFHAND_HUD.ordinal()];
    public static final ModuleSettings fallAlert   = ALL_SETTINGS[ModuleId.FALL_ALERT.ordinal()];
    public static final ModuleSettings fireworkAlert = ALL_SETTINGS[ModuleId.FIREWORK_ALERT.ordinal()];
    public static final ModuleSettings hungerAlert = ALL_SETTINGS[ModuleId.HUNGER_ALERT.ordinal()];
    public static final ModuleSettings mousestrokes = ALL_SETTINGS[ModuleId.MOUSESTROKES.ordinal()];
    public static final ModuleSettings saturationHud = ALL_SETTINGS[ModuleId.SATURATION_HUD.ordinal()];
    public static final ModuleSettings armorProtection = ALL_SETTINGS[ModuleId.ARMOR_PROTECTION.ordinal()];
    public static final ModuleSettings stopwatchHud = ALL_SETTINGS[ModuleId.STOPWATCH_HUD.ordinal()];
    public static final ModuleSettings resourcePackHud = ALL_SETTINGS[ModuleId.RESOURCE_PACK_HUD.ordinal()];
    public static final ModuleSettings chunkHud   = ALL_SETTINGS[ModuleId.CHUNK_HUD.ordinal()];
    public static final ModuleSettings potionAlert = ALL_SETTINGS[ModuleId.POTION_ALERT.ordinal()];

    // ─── HUD & Appearance Settings ──────────────────────────────────────
    public static boolean islandShowNick       = true;
    public static boolean islandShowPing       = true;
    public static boolean islandShowFps        = true;
    public static boolean islandCompact        = false;
    public static boolean coordsShowDirection  = true;
    public static boolean coordsCompact        = false;
    public static boolean keystrokesShowClicks = true;
    public static boolean keystrokesShowCps    = true;
    public static boolean keystrokesShowSpace  = true;
    public static boolean armorShowExact       = false;
    public static boolean scoreboardHideNumbers = true;
    public static boolean potionsAlwaysShow    = false;
    public static boolean potionsShowBars      = true;
    public static boolean targetShowHpNumbers  = true;
    public static boolean targetAlwaysInChat   = true;

    public static boolean showChatOutlines     = true;
    public static boolean hideInDebug          = true;
    public static boolean hideOnF1             = true;
    public static boolean textShadow           = true;

    public static int bgAlphaPreset            = 0; // 0:85%, 1:100%, 2:60%, 3:30%, 4:0%
    public static int accentIndex              = 0; // 0..5
    public static int cornerStyle              = 0; // 0:Soft, 1:Medium, 2:Sharp
    public static int hudStyle                 = 0; // 0:Стекло, 1:Неон, 2:Минимал, 3:Прозрачн
    public static boolean menuDimBackground    = true;
    public static boolean showMenuHints        = true;

    // ─── Visuals Settings ───────────────────────────────────────────────
    public static int lowFirePreset            = 1; // 0:Чуть(-0.18), 1:Норм(-0.30), 2:Ниже(-0.42)

    public static int crosshairStyle           = 0; // 0:Крест, 1:Точка, 2:Круг
    public static int crosshairSizePreset      = 1; // 0:Мал, 1:Сред, 2:Бол
    public static int crosshairColorIndex      = 0; // uses THEME_COLORS + white
    public static boolean crosshairTargetTint  = true;

    public static int hitBlurIntensity         = 1; // 0:Слаб, 1:Сред, 2:Сильн
    public static int hitBlurColorIndex        = 5; // default Crimson Red

    public static int handOffsetX              = 0; // -4..4 (* 0.05f)
    public static int handOffsetY              = 0; // -4..4 (* 0.05f)
    public static int handOffsetZ              = 0; // -4..4 (* 0.05f)
    public static int handScalePreset          = 2; // 0:0.70, 1:0.85, 2:1.00, 3:1.15

    public static int swingStyle               = 4; // 0:Обыч, 1:1.7, 2:Плавн, 3:Топор, 4:Наклон, 5:Кругов, 6:Блок-хит
    public static int swingSpeedPreset         = 2; // 0:Медл(1.4x), 1:Норм(1.0x), 2:Быстр(0.7x)
    public static int swingTiltX               = 0; // -6..6 (* 10 deg)
    public static int swingTiltY               = 0; // -6..6 (* 10 deg)
    public static int swingTiltZ               = 0; // -6..6 (* 10 deg)
    public static int chinaHatColorIndex       = 0; // 0..5
    public static int trailsColorIndex         = 0; // 0..5 + Rainbow(6)
    public static int trailsLengthPreset       = 1; // 0:Корот, 1:Сред, 2:Длин
    public static int trailsStyle              = 0; // 0:Лента, 1:Неон-линия, 2:Сферы, 3:Пунктир
    public static int jumpCirclesColorIndex    = 0; // 0..5 + Rainbow(6)
    public static int jumpCirclesStyle         = 0; // 0:Кольцо, 1:Двойное, 2:Звезда, 3:Волна
    public static int hitColorIndex            = 4; // 0..5 (default Purple)
    public static int wingsColorIndex          = 0; // 0..5
    public static int customSkyColorIndex      = 4; // 0..5 (default Purple)
    public static int killEffectStyle          = 0; // 0:3D Салют, 1:Под землю, 2:Душа, 3:Шахид, 4:Молния, 5:Чёрная дыра
    public static boolean killEffectSound      = true;
    public static int targetEspStyle           = 0; // 0:Сферы, 1:Кольцо, 2:Кристаллы
    public static int targetEspColorIndex      = 0; // 0..6
    public static int hitShockwaveColorIndex   = 0; // 0..6
    public static int projectileTrailsColorIndex = 0; // 0..6
    public static int aura3dStyle              = 0; // 0:Сферы, 1:Нимб, 2:Рога
    public static int aura3dColorIndex         = 0; // 0..6
    public static int hitbox3dColorIndex       = 0; // 0..6
    public static int customFovPreset          = 1; // 0:0, 1:+10, 2:+20, 3:-10, 4:-15
    public static int graffitiStyle            = 0; // 0:KRYTIC, 1:GG, 2:⚡, 3:★
    public static int buildingRadiusPreset     = 1; // 0:6, 1:10, 2:16, 3:24
    public static int capeColorIndex           = 0; // 0..6
    public static boolean noRenderVignette     = true;
    public static boolean noRenderPumpkin      = true;
    public static boolean noRenderPortal       = true;
    public static boolean noRenderNausea       = true;

    public static int atmosphereTimeMode       = 0; // 0:Сервер, 1:День, 2:Закат, 3:Ночь, 4:Рассвет
    public static int atmosphereWeatherMode    = 0; // 0:Сервер, 1:Ясно, 2:Дождь
    public static int fogColorPreset           = 0; // 0:Сервер, 1:Оранж, 2:Фиолет, 3:Голуб, 4:Светлый
    public static int fogDistancePreset        = 1; // 0:Близко(0.4x), 1:Норм(1.0x), 2:Далеко(1.8x)

    public static int blockOverlayColorIndex   = 0; // 0..5 + Rainbow(6)
    public static int blockOverlayWidthPreset  = 1; // 0:Тонк(1.5), 1:Сред(2.5), 2:Толст(4.0)

    public static int customGlintColorIndex    = 0; // 0:Оранж, 1:Розов, 2:Голуб, 3:Зелён, 4:Фиол, 5:Красн, 6:Золот

    public static int particleTypePreset       = 0; // 0:Криты, 1:Чары, 2:Сердца, 3:Пламя
    public static int particleCountPreset      = 1; // 0:x4, 1:x8, 2:x16

    // ─── Utilities Settings ─────────────────────────────────────────────
    public static int zoomPreset               = 1; // 0:2x, 1:4x, 2:6x, 3:8x
    public static boolean zoomSmooth           = true;
    public static boolean clearLavaFog         = true;
    public static boolean chatPreserveHistory  = true;
    public static boolean chatCompactDupes     = true;
    public static int hitSoundPreset           = 0; // 0:Клик, 1:Колокол, 2:Сфера
    public static boolean muffleWeather        = true;
    public static boolean mufflePortal         = true;
    public static boolean muffleMinecart       = true;
    public static int activeProfileIndex       = 0; // 0:Основной, 1:PvP, 2:Стройка

    private static final int[] BG_ALPHAS = { 0x78, 0xA8, 0x52, 0x30, 0x00 };
    private static final String[] BG_LABELS = { "48%", "65%", "32%", "18%", "0%" };

    private static final int[] ACCENT_COLORS = {
            0xFFEA580C, // 0 Orange (KryticWorld)
            0xFFEC4899, // 1 Pink
            0xFF38BDF8, // 2 Sky Blue
            0xFF22C55E, // 3 Green
            0xFFA855F7, // 4 Purple
            0xFFEF4444  // 5 Red
    };
    private static final String[] ACCENT_LABELS = { "Оранж", "Розов", "Голуб", "Зелён", "Фиол", "Красн" };
    private static final String[] CORNER_LABELS = { "Станд", "Слегка", "Острые" };
    private static final String[] PROFILE_NAMES = { "Основной", "PvP", "Стройка" };
    private static final String[] PROFILE_FILES = { "kryticvisuals.properties", "kryticvisuals_pvp.properties", "kryticvisuals_build.properties" };

    private static final Path CONFIG_DIR = FabricLoader.getInstance().getConfigDir();
    private static final Path ACTIVE_PROFILE_META = CONFIG_DIR.resolve("kryticvisuals_active.txt");

    public static ModuleSettings get(ModuleId id) {
        return ALL_SETTINGS[id.ordinal()];
    }

    public static boolean isEnabled(ModuleId id) {
        return get(id).enabled;
    }

    // ─── Color & Style Accessors ────────────────────────────────────────

    public static int getIslandBgColor() {
        int a = BG_ALPHAS[clampInt(bgAlphaPreset, 0, BG_ALPHAS.length - 1)];
        return (a << 24) | 0x0A0D14;
    }

    public static String getBgAlphaLabel() { return BG_LABELS[clampInt(bgAlphaPreset, 0, BG_LABELS.length - 1)]; }
    public static void cycleBgAlpha() { bgAlphaPreset = (bgAlphaPreset + 1) % BG_ALPHAS.length; }

    public static int getAccentColor() { return ACCENT_COLORS[clampInt(accentIndex, 0, ACCENT_COLORS.length - 1)]; }
    public static String getAccentLabel() { return ACCENT_LABELS[clampInt(accentIndex, 0, ACCENT_LABELS.length - 1)]; }
    public static void cycleAccentColor() { accentIndex = (accentIndex + 1) % ACCENT_COLORS.length; }

    public static String getCornerStyleLabel() { return CORNER_LABELS[clampInt(cornerStyle, 0, 2)]; }
    public static void cycleCornerStyle() { cornerStyle = (cornerStyle + 1) % 3; }

    public static int applyCornerRadius(int r) {
        return switch (clampInt(cornerStyle, 0, 2)) {
            case 1 -> Math.max(1, r / 2);
            case 2 -> 0;
            default -> r;
        };
    }

    // ─── Visuals Presets Helpers ────────────────────────────────────────

    public static float getLowFireOffset() {
        return switch (clampInt(lowFirePreset, 0, 2)) {
            case 0 -> -0.18f;
            case 2 -> -0.42f;
            default -> -0.30f;
        };
    }

    public static String getLowFireLabel() {
        return switch (clampInt(lowFirePreset, 0, 2)) {
            case 0 -> "Чуть";
            case 2 -> "Очень";
            default -> "Средне";
        };
    }

    public static String getCrosshairStyleLabel() {
        return switch (clampInt(crosshairStyle, 0, 2)) {
            case 1 -> "Точка";
            case 2 -> "Круг";
            default -> "Крест";
        };
    }

    public static String getCrosshairSizeLabel() {
        return switch (clampInt(crosshairSizePreset, 0, 2)) {
            case 0 -> "Мал";
            case 2 -> "Бол";
            default -> "Сред";
        };
    }

    public static int getCrosshairColor() {
        return crosshairColorIndex == 6 ? 0xFFFFFFFF : ACCENT_COLORS[clampInt(crosshairColorIndex, 0, 5)];
    }

    public static String getCrosshairColorLabel() {
        return crosshairColorIndex == 6 ? "Белый" : ACCENT_LABELS[clampInt(crosshairColorIndex, 0, 5)];
    }

    public static String getHitBlurIntensityLabel() {
        return switch (clampInt(hitBlurIntensity, 0, 2)) {
            case 0 -> "Слаб";
            case 2 -> "Сильн";
            default -> "Сред";
        };
    }

    public static int getHitBlurColor() {
        return ACCENT_COLORS[clampInt(hitBlurColorIndex, 0, ACCENT_COLORS.length - 1)];
    }

    public static String getHitBlurColorLabel() {
        return ACCENT_LABELS[clampInt(hitBlurColorIndex, 0, ACCENT_LABELS.length - 1)];
    }

    public static float getHandScale() {
        return switch (clampInt(handScalePreset, 0, 3)) {
            case 0 -> 0.70f;
            case 1 -> 0.85f;
            case 3 -> 1.15f;
            default -> 1.00f;
        };
    }

    public static String getSwingStyleLabel() {
        return switch (clampInt(swingStyle, 0, 6)) {
            case 1 -> "1.7";
            case 2 -> "Плавн";
            case 3 -> "Топор";
            case 4 -> "Наклон";
            case 5 -> "Кругов";
            case 6 -> "Блок";
            default -> "Обыч";
        };
    }

    public static int getChinaHatRgb() {
        return ACCENT_COLORS[clampInt(chinaHatColorIndex, 0, ACCENT_COLORS.length - 1)] & 0x00FFFFFF;
    }

    public static String getChinaHatColorLabel() {
        return ACCENT_LABELS[clampInt(chinaHatColorIndex, 0, ACCENT_LABELS.length - 1)];
    }

    public static float getSwingDurationMultiplier() {
        return switch (clampInt(swingSpeedPreset, 0, 2)) {
            case 0 -> 1.35f;
            case 2 -> 0.68f;
            default -> 1.0f;
        };
    }

    public static String getSwingSpeedLabel() {
        return switch (clampInt(swingSpeedPreset, 0, 2)) {
            case 0 -> "Медл";
            case 2 -> "Быстр";
            default -> "Норм";
        };
    }

    public static String getAtmosphereTimeLabel() {
        return switch (clampInt(atmosphereTimeMode, 0, 4)) {
            case 1 -> "День";
            case 2 -> "Закат";
            case 3 -> "Ночь";
            case 4 -> "Рассв";
            default -> "Сервер";
        };
    }

    public static long getCustomTimeTicks() {
        return switch (atmosphereTimeMode) {
            case 1 -> 1000L;
            case 2 -> 12700L;
            case 3 -> 18000L;
            case 4 -> 23200L;
            default -> 0L;
        };
    }

    public static String getAtmosphereWeatherLabel() {
        return switch (clampInt(atmosphereWeatherMode, 0, 2)) {
            case 1 -> "Ясно";
            case 2 -> "Дождь";
            default -> "Сервер";
        };
    }

    public static String getFogColorLabel() {
        return switch (clampInt(fogColorPreset, 0, 4)) {
            case 1 -> "Оранж";
            case 2 -> "Фиол";
            case 3 -> "Голуб";
            case 4 -> "Светл";
            default -> "Сервер";
        };
    }

    public static int getFogColorRgb() {
        return switch (clampInt(fogColorPreset, 0, 4)) {
            case 1 -> 0xEA580C;
            case 2 -> 0xA855F7;
            case 3 -> 0x38BDF8;
            case 4 -> 0xE2E8F0;
            default -> -1;
        };
    }

    public static float getFogDistanceMultiplier() {
        return switch (clampInt(fogDistancePreset, 0, 2)) {
            case 0 -> 0.45f;
            case 2 -> 1.85f;
            default -> 1.0f;
        };
    }

    public static String getFogDistanceLabel() {
        return switch (clampInt(fogDistancePreset, 0, 2)) {
            case 0 -> "Близко";
            case 2 -> "Далеко";
            default -> "Норм";
        };
    }

    public static int getBlockOverlayArgb() {
        if (blockOverlayColorIndex == 6) {
            // Smooth KryticWorld pulse between orange (#EA580C) and magenta (#EC4899)
            double t = (Math.sin(System.currentTimeMillis() * 0.004) + 1.0) * 0.5;
            int r = (int) (0xEA + (0xEC - 0xEA) * t);
            int g = (int) (0x58 + (0x48 - 0x58) * t);
            int b = (int) (0x0C + (0x99 - 0x0C) * t);
            return (0xCC << 24) | (r << 16) | (g << 8) | b;
        }
        int base = ACCENT_COLORS[clampInt(blockOverlayColorIndex, 0, 5)];
        return (0xCC << 24) | (base & 0x00FFFFFF);
    }

    public static String getBlockOverlayColorLabel() {
        return blockOverlayColorIndex == 6 ? "Пульс" : ACCENT_LABELS[clampInt(blockOverlayColorIndex, 0, 5)];
    }

    public static float getBlockOverlayWidth() {
        return switch (clampInt(blockOverlayWidthPreset, 0, 2)) {
            case 0 -> 1.5f;
            case 2 -> 4.0f;
            default -> 2.5f;
        };
    }

    public static String getBlockOverlayWidthLabel() {
        return switch (clampInt(blockOverlayWidthPreset, 0, 2)) {
            case 0 -> "Тонк";
            case 2 -> "Толст";
            default -> "Сред";
        };
    }

    public static int getCustomGlintRgb() {
        if (customGlintColorIndex == 6) return 0xFFF59E0B;
        return ACCENT_COLORS[clampInt(customGlintColorIndex, 0, 5)] & 0x00FFFFFF;
    }

    public static String getCustomGlintLabel() {
        return customGlintColorIndex == 6 ? "Золото" : ACCENT_LABELS[clampInt(customGlintColorIndex, 0, 5)];
    }

    public static String getParticleTypeLabel() {
        return switch (clampInt(particleTypePreset, 0, 3)) {
            case 1 -> "Чары";
            case 2 -> "Сердца";
            case 3 -> "Пламя";
            default -> "Криты";
        };
    }

    public static int getParticleCount() {
        return switch (clampInt(particleCountPreset, 0, 2)) {
            case 0 -> 4;
            case 2 -> 16;
            default -> 8;
        };
    }

    public static float getZoomMultiplier() {
        return switch (clampInt(zoomPreset, 0, 3)) {
            case 0 -> 0.50f;
            case 2 -> 0.16f;
            case 3 -> 0.12f;
            default -> 0.25f;
        };
    }

    public static String getZoomPresetLabel() {
        return switch (clampInt(zoomPreset, 0, 3)) {
            case 0 -> "2x";
            case 2 -> "6x";
            case 3 -> "8x";
            default -> "4x";
        };
    }

    public static int getTrailsRgb(float phase) {
        if (trailsColorIndex == 6) {
            int rgb = java.awt.Color.HSBtoRGB((phase % 1.0f + 1.0f) % 1.0f, 0.85f, 1.0f);
            return rgb & 0x00FFFFFF;
        }
        return ACCENT_COLORS[clampInt(trailsColorIndex, 0, 5)] & 0x00FFFFFF;
    }

    public static String getTrailsColorLabel() {
        return trailsColorIndex == 6 ? "Радуга" : ACCENT_LABELS[clampInt(trailsColorIndex, 0, 5)];
    }

    public static String getTrailsLengthLabel() {
        return switch (clampInt(trailsLengthPreset, 0, 2)) {
            case 0 -> "Корот";
            case 2 -> "Длин";
            default -> "Сред";
        };
    }

    public static long getTrailsDurationMs() {
        return switch (clampInt(trailsLengthPreset, 0, 2)) {
            case 0 -> 700L;
            case 2 -> 2400L;
            default -> 1400L;
        };
    }

    public static int getJumpCircleRgb(float phase) {
        if (jumpCirclesColorIndex == 6) {
            return java.awt.Color.HSBtoRGB((phase % 1.0f + 1.0f) % 1.0f, 0.85f, 1.0f) & 0x00FFFFFF;
        }
        return ACCENT_COLORS[clampInt(jumpCirclesColorIndex, 0, 5)] & 0x00FFFFFF;
    }

    public static String getJumpCircleColorLabel() {
        return jumpCirclesColorIndex == 6 ? "Радуга" : ACCENT_LABELS[clampInt(jumpCirclesColorIndex, 0, 5)];
    }

    public static int getHitColorRgb() {
        return ACCENT_COLORS[clampInt(hitColorIndex, 0, 5)] & 0x00FFFFFF;
    }

    public static String getHitColorLabel() {
        return ACCENT_LABELS[clampInt(hitColorIndex, 0, 5)];
    }

    public static int getWingsRgb() {
        return ACCENT_COLORS[clampInt(wingsColorIndex, 0, 5)] & 0x00FFFFFF;
    }

    public static String getWingsColorLabel() {
        return ACCENT_LABELS[clampInt(wingsColorIndex, 0, 5)];
    }

    public static String getHitSoundLabel() {
        return switch (clampInt(hitSoundPreset, 0, 2)) {
            case 1 -> "Колокол";
            case 2 -> "Сфера";
            default -> "Клик";
        };
    }

    public static int getCustomSkyRgb() {
        return ACCENT_COLORS[clampInt(customSkyColorIndex, 0, 5)] & 0x00FFFFFF;
    }

    public static String getCustomSkyColorLabel() {
        return ACCENT_LABELS[clampInt(customSkyColorIndex, 0, 5)];
    }

    public static String getKillEffectStyleLabel() {
        return switch (clampInt(killEffectStyle, 0, 5)) {
            case 1 -> "Под землю";
            case 2 -> "Душа";
            case 3 -> "Шахид";
            case 4 -> "Молния";
            case 5 -> "Чёрная дыра";
            default -> "3D Салют";
        };
    }

    public static String getTrailsStyleLabel() {
        return switch (clampInt(trailsStyle, 0, 3)) {
            case 1 -> "Неон-линия";
            case 2 -> "Сферы";
            case 3 -> "Пунктир";
            default -> "Лента";
        };
    }

    public static String getJumpCirclesStyleLabel() {
        return switch (clampInt(jumpCirclesStyle, 0, 3)) {
            case 1 -> "Двойное";
            case 2 -> "Звезда";
            case 3 -> "Волна";
            default -> "Кольцо";
        };
    }

    public static String getTargetEspStyleLabel() {
        return switch (clampInt(targetEspStyle, 0, 2)) {
            case 1 -> "Кольцо";
            case 2 -> "Кристаллы";
            default -> "Сферы";
        };
    }

    public static String getAura3dStyleLabel() {
        return switch (clampInt(aura3dStyle, 0, 2)) {
            case 1 -> "Нимб";
            case 2 -> "Рога";
            default -> "Сферы";
        };
    }

    public static String getHudStyleLabel() {
        return switch (clampInt(hudStyle, 0, 3)) {
            case 1 -> "Неон";
            case 2 -> "Минимал";
            case 3 -> "Прозрачн";
            default -> "Стекло";
        };
    }

    public static int getExtraColorRgb(int idx, float offset) {
        if (idx == 6) {
            float hue = ((System.currentTimeMillis() % 4000L) / 4000.0f + offset) % 1.0f;
            return java.awt.Color.HSBtoRGB(hue, 0.85f, 1.0f);
        }
        return ACCENT_COLORS[clampInt(idx, 0, 5)];
    }

    public static String getExtraColorLabel(int idx) {
        return idx == 6 ? "Радуга" : ACCENT_LABELS[clampInt(idx, 0, 5)];
    }

    public static float getCustomFovDelta() {
        return switch (clampInt(customFovPreset, 0, 4)) {
            case 1 -> 10f;
            case 2 -> 20f;
            case 3 -> -10f;
            case 4 -> -15f;
            default -> 0f;
        };
    }

    public static String getCustomFovLabel() {
        return switch (clampInt(customFovPreset, 0, 4)) {
            case 1 -> "+10°";
            case 2 -> "+20°";
            case 3 -> "-10°";
            case 4 -> "-15°";
            default -> "0°";
        };
    }

    public static String getGraffitiLabel() {
        return switch (clampInt(graffitiStyle, 0, 3)) {
            case 1 -> "GG WP";
            case 2 -> "Молния ⚡";
            case 3 -> "Звезда ★";
            default -> "KRYTIC";
        };
    }

    public static float getBuildingRadius() {
        return switch (clampInt(buildingRadiusPreset, 0, 3)) {
            case 0 -> 6f;
            case 2 -> 16f;
            case 3 -> 24f;
            default -> 10f;
        };
    }

    public static String getBuildingRadiusLabel() {
        return Math.round(getBuildingRadius()) + " бл.";
    }

    public static String getProfileName() {
        return PROFILE_NAMES[clampInt(activeProfileIndex, 0, 2)];
    }

    public static void switchProfile(int index) {
        save(); // save current profile before switching
        activeProfileIndex = clampInt(index, 0, 2);
        saveActiveProfileMeta();
        load();
        VisualState.showToast("Профиль: " + getProfileName());
    }

    // ─── Bulk Actions ───────────────────────────────────────────────────

    public static void setTabEnabled(ModuleTab tab, boolean enabled) {
        for (ModuleId id : ModuleId.values()) {
            if (id.tab == tab) get(id).enabled = enabled;
        }
        save();
    }

    public static void resetHudPositions() {
        for (ModuleId id : ModuleId.values()) {
            if (id.tab != ModuleTab.HUD) continue;
            ModuleSettings s = get(id);
            s.normX = id.defaultNormX;
            s.normY = id.defaultNormY;
        }
        save();
    }

    public static void resetHudSizes() {
        for (ModuleId id : ModuleId.values()) {
            if (id.tab == ModuleTab.HUD) get(id).sizeLevel = id.defaultSize;
        }
        save();
    }

    public static void resetModulePosition(ModuleId id) {
        ModuleSettings s = get(id);
        s.normX = id.defaultNormX;
        s.normY = id.defaultNormY;
        save();
    }

    public static void resetModuleSize(ModuleId id) {
        get(id).sizeLevel = id.defaultSize;
        save();
    }

    // ─── Persistence ────────────────────────────────────────────────────

    private static Path currentConfigPath() {
        return CONFIG_DIR.resolve(PROFILE_FILES[clampInt(activeProfileIndex, 0, 2)]);
    }

    public static void load() {
        loadActiveProfileMeta();
        Path path = currentConfigPath();
        if (!Files.exists(path)) {
            save();
            return;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            props.load(in);
            for (ModuleId id : ModuleId.values()) {
                readModule(props, id, get(id));
            }
            islandShowNick          = readBool(props, "settings.islandShowNick", true);
            islandShowPing          = readBool(props, "settings.islandShowPing", true);
            islandShowFps           = readBool(props, "settings.islandShowFps", true);
            islandCompact           = readBool(props, "settings.islandCompact", false);
            coordsShowDirection     = readBool(props, "settings.coordsShowDirection", true);
            coordsCompact           = readBool(props, "settings.coordsCompact", false);
            keystrokesShowClicks    = readBool(props, "settings.keystrokesShowClicks", true);
            keystrokesShowCps       = readBool(props, "settings.keystrokesShowCps", true);
            keystrokesShowSpace     = readBool(props, "settings.keystrokesShowSpace", true);
            armorShowExact          = readBool(props, "settings.armorShowExact", false);
            scoreboardHideNumbers   = readBool(props, "settings.scoreboardHideNumbers", true);
            potionsAlwaysShow       = readBool(props, "settings.potionsAlwaysShow", false);
            targetShowHpNumbers     = readBool(props, "settings.targetShowHpNumbers", true);
            targetAlwaysInChat      = readBool(props, "settings.targetAlwaysInChat", true);

            showChatOutlines        = readBool(props, "settings.showChatOutlines", true);
            hideInDebug             = readBool(props, "settings.hideInDebug", true);
            hideOnF1                = readBool(props, "settings.hideOnF1", true);
            textShadow              = readBool(props, "settings.textShadow", true);

            bgAlphaPreset           = clampInt(parseInt(props.getProperty("settings.bgAlphaPreset"), 0), 0, 4);
            accentIndex             = clampInt(parseInt(props.getProperty("settings.accentIndex"), 0), 0, 5);
            cornerStyle             = clampInt(parseInt(props.getProperty("settings.cornerStyle"), 0), 0, 2);
            hudStyle                = clampInt(parseInt(props.getProperty("settings.hudStyle"), 0), 0, 3);
            menuDimBackground       = readBool(props, "settings.menuDimBackground", true);
            showMenuHints           = readBool(props, "settings.showMenuHints", true);

            lowFirePreset           = clampInt(parseInt(props.getProperty("vis.lowFirePreset"), 1), 0, 2);
            crosshairStyle          = clampInt(parseInt(props.getProperty("vis.crosshairStyle"), 0), 0, 2);
            crosshairSizePreset     = clampInt(parseInt(props.getProperty("vis.crosshairSizePreset"), 1), 0, 2);
            crosshairColorIndex     = clampInt(parseInt(props.getProperty("vis.crosshairColorIndex"), 0), 0, 6);
            crosshairTargetTint     = readBool(props, "vis.crosshairTargetTint", true);
            hitBlurIntensity        = clampInt(parseInt(props.getProperty("vis.hitBlurIntensity"), 1), 0, 2);
            hitBlurColorIndex       = clampInt(parseInt(props.getProperty("vis.hitBlurColorIndex"), 5), 0, 5);
            handOffsetX             = clampInt(parseInt(props.getProperty("vis.handOffsetX"), 0), -4, 4);
            handOffsetY             = clampInt(parseInt(props.getProperty("vis.handOffsetY"), 0), -4, 4);
            handOffsetZ             = clampInt(parseInt(props.getProperty("vis.handOffsetZ"), 0), -4, 4);
            handScalePreset         = clampInt(parseInt(props.getProperty("vis.handScalePreset"), 2), 0, 3);
            swingStyle              = clampInt(parseInt(props.getProperty("vis.swingStyle"), 4), 0, 6);
            swingSpeedPreset        = clampInt(parseInt(props.getProperty("vis.swingSpeedPreset"), 2), 0, 2);
            swingTiltX              = clampInt(parseInt(props.getProperty("vis.swingTiltX"), 0), -6, 6);
            swingTiltY              = clampInt(parseInt(props.getProperty("vis.swingTiltY"), 0), -6, 6);
            swingTiltZ              = clampInt(parseInt(props.getProperty("vis.swingTiltZ"), 0), -6, 6);
            chinaHatColorIndex      = clampInt(parseInt(props.getProperty("vis.chinaHatColorIndex"), 0), 0, 5);
            trailsColorIndex        = clampInt(parseInt(props.getProperty("vis.trailsColorIndex"), 0), 0, 6);
            trailsLengthPreset      = clampInt(parseInt(props.getProperty("vis.trailsLengthPreset"), 1), 0, 2);
            trailsStyle             = clampInt(parseInt(props.getProperty("vis.trailsStyle"), 0), 0, 3);
            jumpCirclesColorIndex   = clampInt(parseInt(props.getProperty("vis.jumpCirclesColorIndex"), 0), 0, 6);
            jumpCirclesStyle        = clampInt(parseInt(props.getProperty("vis.jumpCirclesStyle"), 0), 0, 3);
            hitColorIndex           = clampInt(parseInt(props.getProperty("vis.hitColorIndex"), 4), 0, 5);
            wingsColorIndex         = clampInt(parseInt(props.getProperty("vis.wingsColorIndex"), 0), 0, 5);
            customSkyColorIndex     = clampInt(parseInt(props.getProperty("vis.customSkyColorIndex"), 4), 0, 5);
            killEffectStyle         = clampInt(parseInt(props.getProperty("vis.killEffectStyle"), 0), 0, 5);
            killEffectSound         = readBool(props, "vis.killEffectSound", true);
            targetEspStyle          = clampInt(parseInt(props.getProperty("vis.targetEspStyle"), 0), 0, 2);
            targetEspColorIndex     = clampInt(parseInt(props.getProperty("vis.targetEspColorIndex"), 0), 0, 6);
            hitShockwaveColorIndex  = clampInt(parseInt(props.getProperty("vis.hitShockwaveColorIndex"), 0), 0, 6);
            projectileTrailsColorIndex = clampInt(parseInt(props.getProperty("vis.projectileTrailsColorIndex"), 0), 0, 6);
            aura3dStyle             = clampInt(parseInt(props.getProperty("vis.aura3dStyle"), 0), 0, 2);
            aura3dColorIndex        = clampInt(parseInt(props.getProperty("vis.aura3dColorIndex"), 0), 0, 6);
            hitbox3dColorIndex      = clampInt(parseInt(props.getProperty("vis.hitbox3dColorIndex"), 0), 0, 6);
            customFovPreset         = clampInt(parseInt(props.getProperty("vis.customFovPreset"), 1), 0, 4);
            graffitiStyle           = clampInt(parseInt(props.getProperty("vis.graffitiStyle"), 0), 0, 3);
            buildingRadiusPreset    = clampInt(parseInt(props.getProperty("vis.buildingRadiusPreset"), 1), 0, 3);
            capeColorIndex          = clampInt(parseInt(props.getProperty("vis.capeColorIndex"), 0), 0, 6);
            potionsShowBars         = readBool(props, "settings.potionsShowBars", true);
            noRenderVignette        = readBool(props, "vis.noRenderVignette", true);
            noRenderPumpkin         = readBool(props, "vis.noRenderPumpkin", true);
            noRenderPortal          = readBool(props, "vis.noRenderPortal", true);
            noRenderNausea          = readBool(props, "vis.noRenderNausea", true);
            atmosphereTimeMode      = clampInt(parseInt(props.getProperty("vis.atmosphereTimeMode"), 0), 0, 4);
            atmosphereWeatherMode   = clampInt(parseInt(props.getProperty("vis.atmosphereWeatherMode"), 0), 0, 2);
            fogColorPreset          = clampInt(parseInt(props.getProperty("vis.fogColorPreset"), 0), 0, 4);
            fogDistancePreset       = clampInt(parseInt(props.getProperty("vis.fogDistancePreset"), 1), 0, 2);
            blockOverlayColorIndex  = clampInt(parseInt(props.getProperty("vis.blockOverlayColorIndex"), 0), 0, 6);
            blockOverlayWidthPreset = clampInt(parseInt(props.getProperty("vis.blockOverlayWidthPreset"), 1), 0, 2);
            customGlintColorIndex   = clampInt(parseInt(props.getProperty("vis.customGlintColorIndex"), 0), 0, 6);
            particleTypePreset      = clampInt(parseInt(props.getProperty("vis.particleTypePreset"), 0), 0, 3);
            particleCountPreset     = clampInt(parseInt(props.getProperty("vis.particleCountPreset"), 1), 0, 2);

            zoomPreset              = clampInt(parseInt(props.getProperty("util.zoomPreset"), 1), 0, 3);
            zoomSmooth              = readBool(props, "util.zoomSmooth", true);
            clearLavaFog            = readBool(props, "util.clearLavaFog", true);
            chatPreserveHistory     = readBool(props, "util.chatPreserveHistory", true);
            chatCompactDupes        = readBool(props, "util.chatCompactDupes", true);
            hitSoundPreset          = clampInt(parseInt(props.getProperty("util.hitSoundPreset"), 0), 0, 2);
            muffleWeather           = readBool(props, "util.muffleWeather", true);
            mufflePortal            = readBool(props, "util.mufflePortal", true);
            muffleMinecart          = readBool(props, "util.muffleMinecart", true);
        } catch (IOException ignored) {
        }
    }

    public static void save() {
        Properties props = new Properties();
        for (ModuleId id : ModuleId.values()) {
            writeModule(props, id, get(id));
        }
        props.setProperty("settings.islandShowNick", String.valueOf(islandShowNick));
        props.setProperty("settings.islandShowPing", String.valueOf(islandShowPing));
        props.setProperty("settings.islandShowFps", String.valueOf(islandShowFps));
        props.setProperty("settings.islandCompact", String.valueOf(islandCompact));
        props.setProperty("settings.coordsShowDirection", String.valueOf(coordsShowDirection));
        props.setProperty("settings.coordsCompact", String.valueOf(coordsCompact));
        props.setProperty("settings.keystrokesShowClicks", String.valueOf(keystrokesShowClicks));
        props.setProperty("settings.keystrokesShowCps", String.valueOf(keystrokesShowCps));
        props.setProperty("settings.keystrokesShowSpace", String.valueOf(keystrokesShowSpace));
        props.setProperty("settings.armorShowExact", String.valueOf(armorShowExact));
        props.setProperty("settings.scoreboardHideNumbers", String.valueOf(scoreboardHideNumbers));
        props.setProperty("settings.potionsAlwaysShow", String.valueOf(potionsAlwaysShow));
        props.setProperty("settings.potionsShowBars", String.valueOf(potionsShowBars));
        props.setProperty("settings.targetShowHpNumbers", String.valueOf(targetShowHpNumbers));
        props.setProperty("settings.targetAlwaysInChat", String.valueOf(targetAlwaysInChat));

        props.setProperty("settings.showChatOutlines", String.valueOf(showChatOutlines));
        props.setProperty("settings.hideInDebug", String.valueOf(hideInDebug));
        props.setProperty("settings.hideOnF1", String.valueOf(hideOnF1));
        props.setProperty("settings.textShadow", String.valueOf(textShadow));

        props.setProperty("settings.bgAlphaPreset", String.valueOf(bgAlphaPreset));
        props.setProperty("settings.accentIndex", String.valueOf(accentIndex));
        props.setProperty("settings.cornerStyle", String.valueOf(cornerStyle));
        props.setProperty("settings.hudStyle", String.valueOf(hudStyle));
        props.setProperty("settings.menuDimBackground", String.valueOf(menuDimBackground));
        props.setProperty("settings.showMenuHints", String.valueOf(showMenuHints));

        props.setProperty("vis.lowFirePreset", String.valueOf(lowFirePreset));
        props.setProperty("vis.crosshairStyle", String.valueOf(crosshairStyle));
        props.setProperty("vis.crosshairSizePreset", String.valueOf(crosshairSizePreset));
        props.setProperty("vis.crosshairColorIndex", String.valueOf(crosshairColorIndex));
        props.setProperty("vis.crosshairTargetTint", String.valueOf(crosshairTargetTint));
        props.setProperty("vis.hitBlurIntensity", String.valueOf(hitBlurIntensity));
        props.setProperty("vis.hitBlurColorIndex", String.valueOf(hitBlurColorIndex));
        props.setProperty("vis.handOffsetX", String.valueOf(handOffsetX));
        props.setProperty("vis.handOffsetY", String.valueOf(handOffsetY));
        props.setProperty("vis.handOffsetZ", String.valueOf(handOffsetZ));
        props.setProperty("vis.handScalePreset", String.valueOf(handScalePreset));
        props.setProperty("vis.swingStyle", String.valueOf(swingStyle));
        props.setProperty("vis.swingSpeedPreset", String.valueOf(swingSpeedPreset));
        props.setProperty("vis.swingTiltX", String.valueOf(swingTiltX));
        props.setProperty("vis.swingTiltY", String.valueOf(swingTiltY));
        props.setProperty("vis.swingTiltZ", String.valueOf(swingTiltZ));
        props.setProperty("vis.chinaHatColorIndex", String.valueOf(chinaHatColorIndex));
        props.setProperty("vis.trailsColorIndex", String.valueOf(trailsColorIndex));
        props.setProperty("vis.trailsLengthPreset", String.valueOf(trailsLengthPreset));
        props.setProperty("vis.trailsStyle", String.valueOf(trailsStyle));
        props.setProperty("vis.jumpCirclesColorIndex", String.valueOf(jumpCirclesColorIndex));
        props.setProperty("vis.jumpCirclesStyle", String.valueOf(jumpCirclesStyle));
        props.setProperty("vis.hitColorIndex", String.valueOf(hitColorIndex));
        props.setProperty("vis.wingsColorIndex", String.valueOf(wingsColorIndex));
        props.setProperty("vis.customSkyColorIndex", String.valueOf(customSkyColorIndex));
        props.setProperty("vis.killEffectStyle", String.valueOf(killEffectStyle));
        props.setProperty("vis.killEffectSound", String.valueOf(killEffectSound));
        props.setProperty("vis.targetEspStyle", String.valueOf(targetEspStyle));
        props.setProperty("vis.targetEspColorIndex", String.valueOf(targetEspColorIndex));
        props.setProperty("vis.hitShockwaveColorIndex", String.valueOf(hitShockwaveColorIndex));
        props.setProperty("vis.projectileTrailsColorIndex", String.valueOf(projectileTrailsColorIndex));
        props.setProperty("vis.aura3dStyle", String.valueOf(aura3dStyle));
        props.setProperty("vis.aura3dColorIndex", String.valueOf(aura3dColorIndex));
        props.setProperty("vis.hitbox3dColorIndex", String.valueOf(hitbox3dColorIndex));
        props.setProperty("vis.customFovPreset", String.valueOf(customFovPreset));
        props.setProperty("vis.graffitiStyle", String.valueOf(graffitiStyle));
        props.setProperty("vis.buildingRadiusPreset", String.valueOf(buildingRadiusPreset));
        props.setProperty("vis.capeColorIndex", String.valueOf(capeColorIndex));
        props.setProperty("vis.noRenderVignette", String.valueOf(noRenderVignette));
        props.setProperty("vis.noRenderPumpkin", String.valueOf(noRenderPumpkin));
        props.setProperty("vis.noRenderPortal", String.valueOf(noRenderPortal));
        props.setProperty("vis.noRenderNausea", String.valueOf(noRenderNausea));
        props.setProperty("vis.atmosphereTimeMode", String.valueOf(atmosphereTimeMode));
        props.setProperty("vis.atmosphereWeatherMode", String.valueOf(atmosphereWeatherMode));
        props.setProperty("vis.fogColorPreset", String.valueOf(fogColorPreset));
        props.setProperty("vis.fogDistancePreset", String.valueOf(fogDistancePreset));
        props.setProperty("vis.blockOverlayColorIndex", String.valueOf(blockOverlayColorIndex));
        props.setProperty("vis.blockOverlayWidthPreset", String.valueOf(blockOverlayWidthPreset));
        props.setProperty("vis.customGlintColorIndex", String.valueOf(customGlintColorIndex));
        props.setProperty("vis.particleTypePreset", String.valueOf(particleTypePreset));
        props.setProperty("vis.particleCountPreset", String.valueOf(particleCountPreset));

        props.setProperty("util.zoomPreset", String.valueOf(zoomPreset));
        props.setProperty("util.zoomSmooth", String.valueOf(zoomSmooth));
        props.setProperty("util.clearLavaFog", String.valueOf(clearLavaFog));
        props.setProperty("util.chatPreserveHistory", String.valueOf(chatPreserveHistory));
        props.setProperty("util.chatCompactDupes", String.valueOf(chatCompactDupes));
        props.setProperty("util.hitSoundPreset", String.valueOf(hitSoundPreset));
        props.setProperty("util.muffleWeather", String.valueOf(muffleWeather));
        props.setProperty("util.mufflePortal", String.valueOf(mufflePortal));
        props.setProperty("util.muffleMinecart", String.valueOf(muffleMinecart));

        Path path = currentConfigPath();
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path)) {
                props.store(out, "KryticVisuals Configuration");
            }
        } catch (IOException ignored) {
        }
    }

    private static void loadActiveProfileMeta() {
        try {
            if (Files.exists(ACTIVE_PROFILE_META)) {
                String txt = Files.readString(ACTIVE_PROFILE_META).trim();
                activeProfileIndex = clampInt(Integer.parseInt(txt), 0, 2);
            }
        } catch (Exception ignored) {
        }
    }

    private static void saveActiveProfileMeta() {
        try {
            Files.createDirectories(CONFIG_DIR);
            Files.writeString(ACTIVE_PROFILE_META, String.valueOf(activeProfileIndex));
        } catch (IOException ignored) {
        }
    }

    private static void readModule(Properties p, ModuleId id, ModuleSettings s) {
        String prefix = id.key + ".";
        s.enabled = Boolean.parseBoolean(p.getProperty(prefix + "enabled", String.valueOf(s.enabled)));
        s.sizeLevel = clampInt(parseInt(p.getProperty(prefix + "size"), s.sizeLevel), 1, 5);
        s.normX = clampFloat(parseFloat(p.getProperty(prefix + "x"), s.normX), 0f, 1f);
        s.normY = clampFloat(parseFloat(p.getProperty(prefix + "y"), s.normY), 0f, 1f);
    }

    private static void writeModule(Properties p, ModuleId id, ModuleSettings s) {
        String prefix = id.key + ".";
        p.setProperty(prefix + "enabled", String.valueOf(s.enabled));
        p.setProperty(prefix + "size", String.valueOf(s.sizeLevel));
        p.setProperty(prefix + "x", String.valueOf(s.normX));
        p.setProperty(prefix + "y", String.valueOf(s.normY));
    }

    private static boolean readBool(Properties p, String key, boolean def) {
        String val = p.getProperty(key);
        return val != null ? Boolean.parseBoolean(val) : def;
    }

    private static int parseInt(String val, int def) {
        try { return val != null ? Integer.parseInt(val) : def; } catch (NumberFormatException e) { return def; }
    }

    private static float parseFloat(String val, float def) {
        try { return val != null ? Float.parseFloat(val) : def; } catch (NumberFormatException e) { return def; }
    }

    private static int clampInt(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static float clampFloat(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
