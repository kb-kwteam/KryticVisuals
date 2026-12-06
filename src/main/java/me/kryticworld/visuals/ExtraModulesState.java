package me.kryticworld.visuals;

import me.kryticworld.visuals.VisualConfig.ModuleId;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.biome.Biome;

import java.io.File;
import java.util.*;

/**
 * State & client-tick logic for the 58 extended legal modules (HUD/Visuals/Utilities).
 */
public final class ExtraModulesState {
    private ExtraModulesState() {}

    public static final class SoundPing {
        public final String label;
        public final double x, y, z;
        public final float volume;
        public final long timeMs;
        public final boolean hostile;

        public SoundPing(String label, double x, double y, double z, float volume, long timeMs, boolean hostile) {
            this.label = label;
            this.x = x;
            this.y = y;
            this.z = z;
            this.volume = volume;
            this.timeMs = timeMs;
            this.hostile = hostile;
        }
    }

    public static final class TotemEffect {
        public final double x, y, z;
        public final long startMs;

        public TotemEffect(double x, double y, double z, long startMs) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.startMs = startMs;
        }
    }

    private static final List<SoundPing> SOUND_PINGS = new ArrayList<>();
    private static final List<TotemEffect> TOTEM_EFFECTS = new ArrayList<>();
    private static final Random RNG = new Random();

    // Auto HUD fade
    private static float autoHudAlpha = 1.0f;
    private static long lastActivityMs = System.currentTimeMillis();
    private static int prevSelectedSlot = -1;
    private static float prevHealth = -1f;

    // Actionbar mirror
    private static String actionBarText = "";
    private static long actionBarTimeMs = 0L;

    // Camera shake
    private static float cameraShakeStrength = 0f;
    private static long lastShakeTimeMs = 0L;

    // Presence footsteps & ambient
    private static double lastStepX, lastStepZ;
    private static long lastStepMs = 0L;
    private static long lastAmbientMs = 0L;
    private static boolean wasInWater = false;

    // Chat tabs filter: 0 = All, 1 = System/Server, 2 = Player/DM
    private static int activeChatTab = 0;

    // Dynamic FPS tracking
    private static int savedUserMaxFps = -1;
    private static boolean throttledByDynamicFps = false;

    // Screenshot gallery cache
    private static List<String> cachedScreenshots = Collections.emptyList();
    private static long lastScreenshotScanMs = 0L;

    // Discord RPC / Rich Status cache
    private static String richStatusText = "Idle";

    public static void markHudActivity() {
        lastActivityMs = System.currentTimeMillis();
    }

    public static float getAutoHudAlpha() {
        return autoHudAlpha;
    }

    public static void setActionBar(Text text) {
        if (text == null) return;
        String s = text.getString();
        if (s != null && !s.isBlank()) {
            actionBarText = s;
            actionBarTimeMs = System.currentTimeMillis();
            markHudActivity();
        }
    }

    public static String getActionBarText() {
        long now = System.currentTimeMillis();
        int keepSec = 3 + VisualConfig.getExtraInt("actionbar_keep", 1) * 2;
        if (now - actionBarTimeMs > keepSec * 1000L) return "";
        return actionBarText;
    }

    public static long getActionBarAgeMs() {
        return System.currentTimeMillis() - actionBarTimeMs;
    }

    public static void addCameraShake(float amount) {
        if (!VisualConfig.isEnabled(ModuleId.CAMERA_SHAKE)) return;
        float mult = 0.5f + VisualConfig.getExtraInt("shake_power", 1) * 0.5f;
        cameraShakeStrength = Math.min(2.5f, cameraShakeStrength + amount * mult);
        lastShakeTimeMs = System.currentTimeMillis();
    }

    public static float getCameraShakeStrength() {
        if (!VisualConfig.isEnabled(ModuleId.CAMERA_SHAKE)) return 0f;
        long dt = System.currentTimeMillis() - lastShakeTimeMs;
        float decay = Math.max(0f, cameraShakeStrength - dt * 0.0045f);
        return decay;
    }

    public static void recordSoundPing(String soundId, SoundCategory category, double x, double y, double z, float volume) {
        if (soundId == null) return;
        long now = System.currentTimeMillis();
        boolean hostile = category == SoundCategory.HOSTILE
                || soundId.contains("explode") || soundId.contains("hurt") || soundId.contains("creeper")
                || soundId.contains("skeleton") || soundId.contains("zombie") || soundId.contains("blaze")
                || soundId.contains("warden") || soundId.contains("arrow");
        String shortName = soundId;
        int colon = shortName.indexOf(':');
        if (colon >= 0) shortName = shortName.substring(colon + 1);
        shortName = shortName.replace('.', ' ').replace('_', ' ');
        if (shortName.length() > 22) shortName = shortName.substring(0, 22);
        synchronized (SOUND_PINGS) {
            SOUND_PINGS.add(new SoundPing(shortName, x, y, z, volume, now, hostile));
            if (SOUND_PINGS.size() > 32) {
                SOUND_PINGS.remove(0);
            }
        }
    }

    public static List<SoundPing> getRecentSoundPings(long maxAgeMs) {
        long now = System.currentTimeMillis();
        List<SoundPing> out = new ArrayList<>();
        synchronized (SOUND_PINGS) {
            SOUND_PINGS.removeIf(p -> now - p.timeMs > 6000L);
            for (SoundPing p : SOUND_PINGS) {
                if (now - p.timeMs <= maxAgeMs) {
                    out.add(p);
                }
            }
        }
        return out;
    }

    public static void onTotemPop(Entity entity) {
        if (entity == null) return;
        if (VisualConfig.isEnabled(ModuleId.TOTEM_STUDIO)) {
            synchronized (TOTEM_EFFECTS) {
                TOTEM_EFFECTS.add(new TotemEffect(entity.getX(), entity.getY() + 1.0, entity.getZ(), System.currentTimeMillis()));
                if (TOTEM_EFFECTS.size() > 16) TOTEM_EFFECTS.remove(0);
            }
        }
        if (VisualConfig.isEnabled(ModuleId.CAMERA_SHAKE)) {
            addCameraShake(1.25f);
        }
    }

    public static List<TotemEffect> getTotemEffects() {
        long now = System.currentTimeMillis();
        synchronized (TOTEM_EFFECTS) {
            TOTEM_EFFECTS.removeIf(e -> now - e.startMs > 2400L);
            return new ArrayList<>(TOTEM_EFFECTS);
        }
    }

    public static int getActiveChatTab() {
        return activeChatTab;
    }

    public static void cycleChatTab() {
        activeChatTab = (activeChatTab + 1) % 3;
    }

    public static String getChatTabLabel() {
        return switch (activeChatTab) {
            case 1 -> "Server";
            case 2 -> "Players";
            default -> "All";
        };
    }

    public static boolean isSlotLocked(int hotbarSlot) {
        if (!VisualConfig.isEnabled(ModuleId.SLOT_LOCK) || hotbarSlot < 0 || hotbarSlot > 8) return false;
        int mask = VisualConfig.getExtraInt("slot_lock_mask", 0);
        return (mask & (1 << hotbarSlot)) != 0;
    }

    public static void toggleSlotLock(int hotbarSlot) {
        if (hotbarSlot < 0 || hotbarSlot > 8) return;
        int mask = VisualConfig.getExtraInt("slot_lock_mask", 0);
        mask ^= (1 << hotbarSlot);
        VisualConfig.setExtraInt("slot_lock_mask", mask);
    }

    public static float computeSoundOcclusionFactor(MinecraftClient client, double sx, double sy, double sz) {
        if (!VisualConfig.isEnabled(ModuleId.SOUND_OCCLUSION) || client == null || client.player == null || client.world == null) {
            return 1.0f;
        }
        Vec3d eye = client.player.getEyePos();
        Vec3d src = new Vec3d(sx, sy, sz);
        double dist = eye.distanceTo(src);
        if (dist < 2.2 || dist > 48.0) return 1.0f;
        BlockHitResult hit = client.world.raycast(new RaycastContext(
                eye, src, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, client.player));
        if (hit.getType() == HitResult.Type.BLOCK) {
            float damp = switch (VisualConfig.getExtraInt("occlusion_damp", 1)) {
                case 0 -> 0.72f;
                case 2 -> 0.35f;
                default -> 0.52f;
            };
            return damp;
        }
        return 1.0f;
    }

    public static float computeSoundMixerScale(SoundCategory category, String soundId) {
        if (!VisualConfig.isEnabled(ModuleId.SOUND_MIXER)) return 1.0f;
        int mode = VisualConfig.getExtraInt("mixer_profile", 0);
        // 0 = PvP Focus (boost hostile/players, soften weather/ambient)
        // 1 = Quiet Farm (soften players/hostile/blocks)
        // 2 = Crystal Clear (mute ambient/weather, crisp hits)
        if (mode == 0) {
            if (category == SoundCategory.WEATHER || category == SoundCategory.AMBIENT) return 0.30f;
            if (category == SoundCategory.PLAYERS || category == SoundCategory.HOSTILE) return 1.15f;
        } else if (mode == 1) {
            if (category == SoundCategory.HOSTILE || category == SoundCategory.BLOCKS) return 0.45f;
        } else if (mode == 2) {
            if (category == SoundCategory.AMBIENT || category == SoundCategory.WEATHER || category == SoundCategory.MUSIC) return 0.15f;
            if (soundId != null && (soundId.contains("hit") || soundId.contains("totem") || soundId.contains("orb"))) return 1.25f;
        }
        return 1.0f;
    }

    public static List<String> getKeybindConflicts(MinecraftClient client) {
        if (client == null || client.options == null) return Collections.emptyList();
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (KeyBinding kb : client.options.allKeys) {
            if (kb.isUnbound()) continue;
            String keyName = kb.getBoundKeyLocalizedText().getString();
            map.computeIfAbsent(keyName, k -> new ArrayList<>()).add(kb.getId());
        }
        List<String> out = new ArrayList<>();
        for (var e : map.entrySet()) {
            if (e.getValue().size() > 1) {
                out.add(e.getKey() + " x" + e.getValue().size());
                if (out.size() >= 6) break;
            }
        }
        return out;
    }

    public static List<String> getScreenshots(MinecraftClient client) {
        long now = System.currentTimeMillis();
        if (now - lastScreenshotScanMs < 4000L && !cachedScreenshots.isEmpty()) {
            return cachedScreenshots;
        }
        lastScreenshotScanMs = now;
        if (client == null) return Collections.emptyList();
        File dir = new File(client.runDirectory, "screenshots");
        if (!dir.isDirectory()) return Collections.emptyList();
        File[] files = dir.listFiles((d, name) -> name.toLowerCase(Locale.ROOT).endsWith(".png"));
        if (files == null || files.length == 0) return Collections.emptyList();
        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
        List<String> list = new ArrayList<>();
        for (int i = 0; i < Math.min(8, files.length); i++) {
            list.add(files[i].getName());
        }
        cachedScreenshots = list;
        return list;
    }

    public static String getEnchantDescription(String enchantId) {
        if (enchantId == null) return "";
        String key = enchantId.toLowerCase(Locale.ROOT);
        if (key.contains("protection") && !key.contains("fire") && !key.contains("blast") && !key.contains("projectile")) {
            return "Reduces overall incoming damage";
        }
        if (key.contains("fire_protection")) return "Reduces fire damage and burn duration";
        if (key.contains("blast_protection")) return "Reduces explosion damage and knockback";
        if (key.contains("projectile_protection")) return "Reduces arrow and trident damage";
        if (key.contains("feather_falling")) return "Cushions fall and ender pearl damage";
        if (key.contains("sharpness")) return "Increases melee attack damage";
        if (key.contains("smite")) return "Bonus damage vs undead mobs";
        if (key.contains("bane_of_arthropods")) return "Bonus damage and slow vs spiders";
        if (key.contains("knockback")) return "Pushes targets back on melee hit";
        if (key.contains("fire_aspect")) return "Ignites hit targets";
        if (key.contains("looting")) return "More mob drops and rare loot";
        if (key.contains("sweeping")) return "Boosts sweep arc damage";
        if (key.contains("efficiency")) return "Mines blocks faster";
        if (key.contains("silk_touch")) return "Drops mined blocks intact";
        if (key.contains("fortune")) return "Increases ore and crop drop count";
        if (key.contains("unbreaking")) return "Slows durability loss";
        if (key.contains("mending")) return "Repairs item using collected XP";
        if (key.contains("power")) return "Boosts bow arrow damage";
        if (key.contains("punch")) return "Adds knockback to arrows";
        if (key.contains("flame")) return "Fires flaming arrows";
        if (key.contains("infinity")) return "Prevents consuming regular arrows";
        if (key.contains("thorns")) return "Reflects damage back to attackers";
        if (key.contains("depth_strider")) return "Increases underwater move speed";
        if (key.contains("frost_walker")) return "Freezes water under your feet";
        if (key.contains("soul_speed")) return "Faster movement on soul sand";
        if (key.contains("swift_sneak")) return "Faster movement while sneaking";
        if (key.contains("wind_burst")) return "Launches attacker up on mace smash";
        if (key.contains("density")) return "Adds mace smash damage per block fallen";
        if (key.contains("breach")) return "Pierces target armor with mace";
        if (key.contains("loyalty")) return "Thrown trident returns to hand";
        if (key.contains("riptide")) return "Propels player in rain or water";
        if (key.contains("channeling")) return "Summons lightning during storms";
        if (key.contains("multishot")) return "Fires 3 projectiles per crossbow shot";
        if (key.contains("quick_charge")) return "Reloads crossbow faster";
        if (key.contains("piercing")) return "Arrows pierce through targets";
        return "Enhances equipment stats";
    }

    public static String getRichStatusText() {
        return richStatusText;
    }

    public static void onTick(MinecraftClient client) {
        if (client == null) return;
        long now = System.currentTimeMillis();

        // Dynamic FPS limiter when unfocused
        if (VisualConfig.isEnabled(ModuleId.DYNAMIC_FPS)) {
            boolean focused = client.isWindowFocused();
            if (!focused) {
                int cap = switch (VisualConfig.getExtraInt("dyn_fps_cap", 1)) {
                    case 0 -> 10;
                    case 2 -> 30;
                    default -> 15;
                };
                if (!throttledByDynamicFps) {
                    savedUserMaxFps = client.options.getMaxFps().getValue();
                    throttledByDynamicFps = true;
                }
                client.getInactivityFpsLimiter().setMaxFps(cap);
            } else if (throttledByDynamicFps) {
                client.getInactivityFpsLimiter().setMaxFps(Math.max(30, savedUserMaxFps));
                throttledByDynamicFps = false;
            }
        } else if (throttledByDynamicFps) {
            client.getInactivityFpsLimiter().setMaxFps(Math.max(30, savedUserMaxFps));
            throttledByDynamicFps = false;
        }

        ClientPlayerEntity player = client.player;
        ClientWorld world = client.world;
        if (player == null || world == null) return;

        // Auto HUD activity tracking
        int slot = player.getInventory().getSelectedSlot();
        float hp = player.getHealth() + player.getAbsorptionAmount();
        if (slot != prevSelectedSlot || Math.abs(hp - prevHealth) > 0.01f
                || Math.abs(player.getVelocity().x) > 0.03 || Math.abs(player.getVelocity().z) > 0.03
                || player.isUsingItem() || player.handSwinging) {
            markHudActivity();
        }
        prevSelectedSlot = slot;
        prevHealth = hp;

        if (VisualConfig.isEnabled(ModuleId.AUTO_HUD)) {
            long idleMs = now - lastActivityMs;
            int timeoutMs = (3 + VisualConfig.getExtraInt("auto_hud_delay", 1) * 3) * 1000;
            float target = idleMs > timeoutMs ? 0.22f : 1.0f;
            autoHudAlpha = MathHelper.lerp(0.10f, autoHudAlpha, target);
        } else {
            autoHudAlpha = 1.0f;
        }

        // Camera shake on player hurt
        if (VisualConfig.isEnabled(ModuleId.CAMERA_SHAKE) && player.hurtTime == 9) {
            addCameraShake(1.0f);
        }

        // Water splashes & entry droplets
        boolean inWater = player.isTouchingWater();
        if (VisualConfig.isEnabled(ModuleId.WATER_SPLASHES)) {
            if (inWater != wasInWater || (inWater && player.getVelocity().horizontalLengthSquared() > 0.01 && RNG.nextFloat() < 0.45f)) {
                int count = inWater != wasInWater ? 10 : 3;
                for (int i = 0; i < count; i++) {
                    double ox = (RNG.nextDouble() - 0.5) * 0.9;
                    double oz = (RNG.nextDouble() - 0.5) * 0.9;
                    world.addParticleClient(ParticleTypes.SPLASH, player.getX() + ox, player.getY() + 0.15, player.getZ() + oz,
                            ox * 0.15, 0.18 + RNG.nextDouble() * 0.15, oz * 0.15);
                }
            }
        }
        wasInWater = inWater;

        // Fireflies & Atmospheric Dust
        if (VisualConfig.isEnabled(ModuleId.FIREFLIES_DUST)) {
            int density = 1 + VisualConfig.getExtraInt("fireflies_density", 1);
            long timeOfDay = world.getTimeOfDay() % 24000L;
            boolean night = timeOfDay > 12500L && timeOfDay < 23500L;
            if (RNG.nextFloat() < 0.35f * density) {
                double rx = player.getX() + (RNG.nextDouble() - 0.5) * 18.0;
                double ry = player.getY() + 0.5 + RNG.nextDouble() * 5.0;
                double rz = player.getZ() + (RNG.nextDouble() - 0.5) * 18.0;
                world.addParticleClient(night ? ParticleTypes.GLOW : ParticleTypes.END_ROD, rx, ry, rz,
                        (RNG.nextDouble() - 0.5) * 0.02, 0.01 + RNG.nextDouble() * 0.02, (RNG.nextDouble() - 0.5) * 0.02);
            }
        }

        // Snoring Zzz trails on sleeping players
        if (VisualConfig.isEnabled(ModuleId.SNORING_TRAILS) && (world.getTime() % 14L == 0)) {
            for (PlayerEntity p : world.getPlayers()) {
                if (p.isSleeping() && p.squaredDistanceTo(player) < 400.0) {
                    world.addParticleClient(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.65, p.getZ(), 0.0, 0.04, 0.0);
                }
            }
        }

        // Visuality Sparks on low-HP entities or nearby golems/blazes/crystal sparks
        if (VisualConfig.isEnabled(ModuleId.VISUALITY_SPARKS) && (world.getTime() % 6L == 0)) {
            if (player.isUsingItem()) {
                world.addParticleClient(ParticleTypes.WAX_ON, player.getX() + (RNG.nextDouble() - 0.5) * 0.6,
                        player.getY() + 1.0, player.getZ() + (RNG.nextDouble() - 0.5) * 0.6, 0, 0.02, 0);
            }
            for (Entity e : world.getEntities()) {
                if (e instanceof LivingEntity le && e != player && le.isOnFire() && le.squaredDistanceTo(player) < 324.0) {
                    world.addParticleClient(ParticleTypes.FLAME, le.getX(), le.getY() + le.getHeight() * 0.6, le.getZ(),
                            (RNG.nextDouble() - 0.5) * 0.04, 0.04, (RNG.nextDouble() - 0.5) * 0.04);
                }
            }
        }

        // Presence Footsteps enhanced material step sound
        if (VisualConfig.isEnabled(ModuleId.PRESENCE_STEPS) && player.isOnGround() && !player.isSneaking()) {
            double dx = player.getX() - lastStepX;
            double dz = player.getZ() - lastStepZ;
            double distSq = dx * dx + dz * dz;
            double threshold = player.isSprinting() ? 2.4 : 3.2;
            if (distSq > threshold && now - lastStepMs > 180L) {
                lastStepX = player.getX();
                lastStepZ = player.getZ();
                lastStepMs = now;
                BlockPos below = player.getBlockPos().down();
                BlockState bs = world.getBlockState(below);
                if (!bs.isAir()) {
                    float vol = 0.08f + VisualConfig.getExtraInt("steps_volume", 1) * 0.06f;
                    world.playSoundClient(player.getX(), player.getY(), player.getZ(),
                            bs.getSoundGroup().getStepSound(), SoundCategory.PLAYERS, vol, 0.92f + RNG.nextFloat() * 0.16f, false);
                }
            }
        }

        // Ambient Biome Sounds
        if (VisualConfig.isEnabled(ModuleId.AMBIENT_SOUNDS) && now - lastAmbientMs > 9500L) {
            lastAmbientMs = now;
            RegistryEntry<Biome> biome = world.getBiome(player.getBlockPos());
            String bName = biome.getIdAsString().toLowerCase(Locale.ROOT);
            float vol = 0.06f + VisualConfig.getExtraInt("ambient_volume", 1) * 0.05f;
            if (bName.contains("cave") || bName.contains("deep") || player.getY() < 42) {
                world.playSoundClient(player.getX(), player.getY(), player.getZ(),
                        SoundEvents.AMBIENT_CAVE.value(), SoundCategory.AMBIENT, vol, 1.0f, false);
            } else if (player.isSubmergedInWater()) {
                world.playSoundClient(player.getX(), player.getY(), player.getZ(),
                        SoundEvents.AMBIENT_UNDERWATER_LOOP, SoundCategory.AMBIENT, vol, 1.0f, false);
            }
        }

        // Extended Rich Status string
        if (VisualConfig.isEnabled(ModuleId.DISCORD_RPC_EXT)) {
            String dim = world.getRegistryKey().getValue().getPath();
            String srv = client.getCurrentServerEntry() != null ? client.getCurrentServerEntry().address : "Singleplayer";
            richStatusText = srv + " | " + dim + " | " + (int) Math.ceil(hp) + " HP";
        }
    }
}
