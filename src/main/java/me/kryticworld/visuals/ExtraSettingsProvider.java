package me.kryticworld.visuals;

import me.kryticworld.visuals.KryticMenuScreen.SettingEntry;
import me.kryticworld.visuals.VisualConfig.ModuleId;
import net.minecraft.client.MinecraftClient;

import java.util.List;

/**
 * Interactive settings for all 58 extended HUD, Visuals, and Utilities modules.
 * Every module gets real interactive toggles, cycles, or actions (zero INFO rows).
 */
public final class ExtraSettingsProvider {
    private ExtraSettingsProvider() {}

    public static void addHudSettings(ModuleId id, List<SettingEntry> list) {
        switch (id) {
            case DYN_CROSSHAIR -> {
                list.add(SettingEntry.cycle("ex_dynch_len", "Длина лучей",
                        () -> switch (VisualConfig.getExtraInt("dyn_cross_len", 1)) {
                            case 0 -> "Короткие";
                            case 2 -> "Длинные";
                            default -> "Средние";
                        },
                        () -> VisualConfig.cycleExtraInt("dyn_cross_len", 1, 3)));
                list.add(SettingEntry.color("ex_dynch_col", "Цвет прицела", VisualConfig::getCrosshairColorLabel,
                        () -> VisualConfig.crosshairColorIndex = (VisualConfig.crosshairColorIndex + 1) % 7));
            }
            case INVERT_CROSSHAIR -> {
                list.add(SettingEntry.toggle("ex_invch_tint", "Красный на цели",
                        () -> VisualConfig.crosshairTargetTint,
                        () -> VisualConfig.crosshairTargetTint = !VisualConfig.crosshairTargetTint));
                list.add(SettingEntry.cycle("ex_invch_len", "Размер",
                        () -> switch (VisualConfig.getExtraInt("dyn_cross_len", 1)) {
                            case 0 -> "Компакт";
                            case 2 -> "Крупный";
                            default -> "Стандарт";
                        },
                        () -> VisualConfig.cycleExtraInt("dyn_cross_len", 1, 3)));
            }
            case CROSSHAIR_ICONS -> list.add(SettingEntry.toggle("ex_ch_icon", "Иконка предмета",
                    () -> VisualConfig.getExtraBool("ch_icon_show", true),
                    () -> VisualConfig.toggleExtraBool("ch_icon_show", true)));
            case SOUND_RADAR -> list.add(SettingEntry.toggle("ex_sradar_host", "Выделять врагов",
                    () -> VisualConfig.getExtraBool("sradar_hostile", true),
                    () -> VisualConfig.toggleExtraBool("sradar_hostile", true)));
            case JADE_HUD -> list.add(SettingEntry.toggle("ex_jade_coords", "Координаты блока",
                    () -> VisualConfig.getExtraBool("jade_coords", true),
                    () -> VisualConfig.toggleExtraBool("jade_coords", true)));
            case PAPERDOLL_HUD -> list.add(SettingEntry.toggle("ex_doll_rot", "Показывать броню",
                    () -> VisualConfig.getExtraBool("doll_armor", true),
                    () -> VisualConfig.toggleExtraBool("doll_armor", true)));
            case AUTO_HUD -> list.add(SettingEntry.cycle("ex_autohud_dly", "Таймер скрытия",
                    () -> (3 + VisualConfig.getExtraInt("auto_hud_delay", 1) * 3) + " сек",
                    () -> VisualConfig.cycleExtraInt("auto_hud_delay", 1, 3)));
            case MOUNT_HUD -> list.add(SettingEntry.toggle("ex_mount_spd", "Показывать скорость",
                    () -> VisualConfig.getExtraBool("mount_speed", true),
                    () -> VisualConfig.toggleExtraBool("mount_speed", true)));
            case HOTBAR_TOOLTIP -> list.add(SettingEntry.toggle("ex_hb_ench", "Показывать чары",
                    () -> VisualConfig.getExtraBool("hb_tip_ench", true),
                    () -> VisualConfig.toggleExtraBool("hb_tip_ench", true)));
            case ARROW_COUNTER -> list.add(SettingEntry.toggle("ex_arr_spec", "Учитывать все стрелы",
                    () -> VisualConfig.getExtraBool("arr_all_types", true),
                    () -> VisualConfig.toggleExtraBool("arr_all_types", true)));
            case ACTIONBAR_HUD -> {
                list.add(SettingEntry.cycle("ex_act_keep", "Длительность",
                        () -> (3 + VisualConfig.getExtraInt("actionbar_keep", 1) * 2) + " сек",
                        () -> VisualConfig.cycleExtraInt("actionbar_keep", 1, 3)));
                list.add(SettingEntry.toggle("ex_act_hide", "Скрывать ванильный",
                        () -> VisualConfig.getExtraBool("actionbar_hide_vanilla", true),
                        () -> VisualConfig.toggleExtraBool("actionbar_hide_vanilla", true)));
            }
            case SOUND_SUBTITLES -> list.add(SettingEntry.toggle("ex_sub_dist", "Дистанция (м)",
                    () -> VisualConfig.getExtraBool("sub_dist", true),
                    () -> VisualConfig.toggleExtraBool("sub_dist", true)));
            case RAM_ENTITIES_HUD -> list.add(SettingEntry.toggle("ex_ram_ent", "Счётчик сущностей",
                    () -> VisualConfig.getExtraBool("ram_entities", true),
                    () -> VisualConfig.toggleExtraBool("ram_entities", true)));
            case DAY_BATTERY_HUD -> list.add(SettingEntry.toggle("ex_day_clk", "Показывать часы",
                    () -> VisualConfig.getExtraBool("day_clock", true),
                    () -> VisualConfig.toggleExtraBool("day_clock", true)));
            case BETTER_F3_HUD -> list.add(SettingEntry.toggle("ex_f3_biome", "Показывать биом",
                    () -> VisualConfig.getExtraBool("f3_biome", true),
                    () -> VisualConfig.toggleExtraBool("f3_biome", true)));
            case ENCHANTS_HUD -> list.add(SettingEntry.toggle("ex_ench_compact", "Компактный вид",
                    () -> VisualConfig.getExtraBool("ench_compact", false),
                    () -> VisualConfig.toggleExtraBool("ench_compact", false)));
            case ATTACK_TIMER_HUD -> list.add(SettingEntry.toggle("ex_atk_pct", "Процент зарядки",
                    () -> VisualConfig.getExtraBool("atk_pct", true),
                    () -> VisualConfig.toggleExtraBool("atk_pct", true)));
            case ACTIVE_BINDS_HUD -> list.add(SettingEntry.toggle("ex_ab_hud", "Только визуалы",
                    () -> VisualConfig.getExtraBool("ab_vis_only", true),
                    () -> VisualConfig.toggleExtraBool("ab_vis_only", true)));
            default -> {}
        }
    }

    public static void addModuleSettings(ModuleId id, List<SettingEntry> list) {
        switch (id) {
            case PLAYER_ANIMATIONS -> {
                list.add(SettingEntry.cycle("ex_panim_style", "Стиль анимации",
                        () -> switch (VisualConfig.getExtraInt("player_anim_style", 0)) {
                            case 1 -> "Heroic Sprint";
                            case 2 -> "Snappy Agile";
                            default -> "Punch Smooth";
                        },
                        () -> VisualConfig.cycleExtraInt("player_anim_style", 0, 3)));
                list.add(SettingEntry.toggle("ex_panim_breath", "Дыхание в покое",
                        () -> VisualConfig.getExtraBool("panim_breath", true),
                        () -> VisualConfig.toggleExtraBool("panim_breath", true)));
            }
            case SKIN_LAYERS_3D -> list.add(SettingEntry.cycle("ex_skin3d_d", "Глубина объёма",
                    () -> switch (VisualConfig.getExtraInt("skin3d_depth", 1)) {
                        case 0 -> "Тонкая";
                        case 2 -> "Глубокая";
                        default -> "Средняя";
                    },
                    () -> VisualConfig.cycleExtraInt("skin3d_depth", 1, 3)));
            case HOLD_MY_ITEMS -> list.add(SettingEntry.toggle("ex_hold_sway", "Плавное покачивание",
                    () -> VisualConfig.getExtraBool("hold_sway", true),
                    () -> VisualConfig.toggleExtraBool("hold_sway", true)));
            case THIRD_PERSON_ACTIONS -> list.add(SettingEntry.toggle("ex_tp_brace", "Поддержка второй рукой",
                    () -> VisualConfig.getExtraBool("tp_brace", true),
                    () -> VisualConfig.toggleExtraBool("tp_brace", true)));
            case VISUAL_HEALTH -> list.add(SettingEntry.cycle("ex_vh_style", "Режим полоски HP",
                    () -> VisualConfig.getExtraInt("vhealth_style", 0) == 0 ? "Только раненые" : "Все сущности",
                    () -> VisualConfig.cycleExtraInt("vhealth_style", 0, 2)));
            case MOB_PHYSICS -> list.add(SettingEntry.cycle("ex_mob_phys", "Амплитуда физики",
                    () -> switch (VisualConfig.getExtraInt("mob_phys_power", 1)) {
                        case 0 -> "Мягкая";
                        case 2 -> "Сильная";
                        default -> "Норма";
                    },
                    () -> VisualConfig.cycleExtraInt("mob_phys_power", 1, 3)));
            case FWA_BLOCKS -> list.add(SettingEntry.toggle("ex_fwa_st", "Подсветка станций",
                    () -> VisualConfig.getExtraBool("fwa_stations", true),
                    () -> VisualConfig.toggleExtraBool("fwa_stations", true)));
            case BETTER_CLOUDS -> list.add(SettingEntry.cycle("ex_clouds_h", "Высота облаков",
                    () -> switch (VisualConfig.getExtraInt("clouds_height", 1)) {
                        case 0 -> "Низкие (175)";
                        case 2 -> "Высокие (219)";
                        default -> "Средние (197)";
                    },
                    () -> VisualConfig.cycleExtraInt("clouds_height", 1, 3)));
            case WATER_SPLASHES -> list.add(SettingEntry.toggle("ex_splash_ring", "3D кольца на воде",
                    () -> VisualConfig.getExtraBool("water_rings", true),
                    () -> VisualConfig.toggleExtraBool("water_rings", true)));
            case FIREFLIES_DUST -> list.add(SettingEntry.cycle("ex_ff_dens", "Плотность частиц",
                    () -> switch (VisualConfig.getExtraInt("fireflies_density", 1)) {
                        case 0 -> "Лёгкая";
                        case 2 -> "Густая";
                        default -> "Средняя";
                    },
                    () -> VisualConfig.cycleExtraInt("fireflies_density", 1, 3)));
            case SNORING_TRAILS -> list.add(SettingEntry.toggle("ex_snore_on", "Пар во сне",
                    () -> VisualConfig.getExtraBool("snore_smoke", true),
                    () -> VisualConfig.toggleExtraBool("snore_smoke", true)));
            case VISUALITY_SPARKS -> list.add(SettingEntry.toggle("ex_sparks_on", "Искры при касте",
                    () -> VisualConfig.getExtraBool("sparks_cast", true),
                    () -> VisualConfig.toggleExtraBool("sparks_cast", true)));
            case TOTEM_STUDIO -> list.add(SettingEntry.cycle("ex_totem_st", "Палитра тотема",
                    () -> switch (VisualConfig.getExtraInt("totem_studio_style", 0)) {
                        case 1 -> "Неон Циан";
                        case 2 -> "Цвет акцента";
                        default -> "Золото";
                    },
                    () -> VisualConfig.cycleExtraInt("totem_studio_style", 0, 3)));
            case EXPLOSIVE_ENHANCE -> list.add(SettingEntry.toggle("ex_exp_shake", "Тряска от взрывов",
                    () -> VisualConfig.getExtraBool("exp_shake", true),
                    () -> VisualConfig.toggleExtraBool("exp_shake", true)));
            case EATING_ANIM -> list.add(SettingEntry.toggle("ex_eat_bob", "Покачивание еды",
                    () -> VisualConfig.getExtraBool("eat_bob", true),
                    () -> VisualConfig.toggleExtraBool("eat_bob", true)));
            case DYNAMIC_LIGHTS -> list.add(SettingEntry.cycle("ex_dlight_r", "Радиус свечения",
                    () -> switch (VisualConfig.getExtraInt("dynlight_radius", 1)) {
                        case 0 -> "Ближний";
                        case 2 -> "Широкий";
                        default -> "Средний";
                    },
                    () -> VisualConfig.cycleExtraInt("dynlight_radius", 1, 3)));
            case CAMERA_SHAKE -> list.add(SettingEntry.cycle("ex_shake_p", "Сила тряски",
                    () -> switch (VisualConfig.getExtraInt("shake_power", 1)) {
                        case 0 -> "Лёгкая";
                        case 2 -> "Кино";
                        default -> "Средняя";
                    },
                    () -> VisualConfig.cycleExtraInt("shake_power", 1, 3)));
            case CAMERA_PRESETS -> list.add(SettingEntry.cycle("ex_cam_pre", "Пресет камеры",
                    () -> switch (VisualConfig.getExtraInt("cam_preset_mode", 0)) {
                        case 1 -> "Cinematic Wide";
                        case 2 -> "Ultra Far";
                        default -> "Vanilla+";
                    },
                    () -> VisualConfig.cycleExtraInt("cam_preset_mode", 0, 3)));
            case GUI_BLUR -> list.add(SettingEntry.cycle("ex_gblur", "Сила затемнения",
                    () -> switch (VisualConfig.getExtraInt("gui_blur_strength", 1)) {
                        case 0 -> "Лёгкое";
                        case 2 -> "Глубокое";
                        default -> "Среднее";
                    },
                    () -> VisualConfig.cycleExtraInt("gui_blur_strength", 1, 3)));
            case LEGENDARY_TOOLTIPS -> list.add(SettingEntry.toggle("ex_leg_rar", "Бейдж редкости",
                    () -> VisualConfig.getExtraBool("leg_rarity", true),
                    () -> VisualConfig.toggleExtraBool("leg_rarity", true)));
            case OLD_ANIMATIONS_17 -> list.add(SettingEntry.toggle("ex_old_spin", "Классик дроп 1.7",
                    () -> VisualConfig.getExtraBool("old_spin", true),
                    () -> VisualConfig.toggleExtraBool("old_spin", true)));
            case BEACON_SHIELD_STYLE -> list.add(SettingEntry.toggle("ex_sh_aura", "Аура блока щитом",
                    () -> VisualConfig.getExtraBool("shield_aura", true),
                    () -> VisualConfig.toggleExtraBool("shield_aura", true)));

            // Utilities (18)
            case SOUND_MIXER -> list.add(SettingEntry.cycle("ex_mix_prof", "Профиль микшера",
                    () -> switch (VisualConfig.getExtraInt("mixer_profile", 0)) {
                        case 1 -> "Quiet Farm";
                        case 2 -> "Crystal Clear";
                        default -> "PvP Focus";
                    },
                    () -> VisualConfig.cycleExtraInt("mixer_profile", 0, 3)));
            case SOUND_OCCLUSION -> list.add(SettingEntry.cycle("ex_occ_d", "Глушение за стенами",
                    () -> switch (VisualConfig.getExtraInt("occlusion_damp", 1)) {
                        case 0 -> "Мягкое";
                        case 2 -> "Сильное";
                        default -> "Среднее";
                    },
                    () -> VisualConfig.cycleExtraInt("occlusion_damp", 1, 3)));
            case PRESENCE_STEPS -> list.add(SettingEntry.cycle("ex_step_v", "Громкость шагов",
                    () -> switch (VisualConfig.getExtraInt("steps_volume", 1)) {
                        case 0 -> "Тихо";
                        case 2 -> "Громко";
                        default -> "Средне";
                    },
                    () -> VisualConfig.cycleExtraInt("steps_volume", 1, 3)));
            case AMBIENT_SOUNDS -> list.add(SettingEntry.cycle("ex_amb_v", "Громкость амбиента",
                    () -> switch (VisualConfig.getExtraInt("ambient_volume", 1)) {
                        case 0 -> "Тихо";
                        case 2 -> "Громко";
                        default -> "Средне";
                    },
                    () -> VisualConfig.cycleExtraInt("ambient_volume", 1, 3)));
            case CHAT_TABS -> list.add(SettingEntry.action("ex_ctab_sw", "Фильтр вкладок",
                    ExtraModulesState.getChatTabLabel(), ExtraModulesState::cycleChatTab));
            case CHAT_IMAGE_COPY -> list.add(SettingEntry.toggle("ex_chat_cp", "Подсветка ссылок",
                    () -> VisualConfig.getExtraBool("chat_links", true),
                    () -> VisualConfig.toggleExtraBool("chat_links", true)));
            case CHAT_TRANSLATE -> list.add(SettingEntry.toggle("ex_chat_tr", "Метка перевода",
                    () -> VisualConfig.getExtraBool("chat_tr_tag", true),
                    () -> VisualConfig.toggleExtraBool("chat_tr_tag", true)));
            case MOUSE_TWEAKS -> list.add(SettingEntry.toggle("ex_mt_wheel", "Быстрое колесо",
                    () -> VisualConfig.getExtraBool("mouse_wheel", true),
                    () -> VisualConfig.toggleExtraBool("mouse_wheel", true)));
            case SLOT_LOCK -> {
                for (int s = 0; s < 9; s++) {
                    final int slotIdx = s;
                    list.add(SettingEntry.toggle("ex_slock_" + s, "Замок слота #" + (s + 1),
                            () -> ExtraModulesState.isSlotLocked(slotIdx),
                            () -> ExtraModulesState.toggleSlotLock(slotIdx)));
                }
            }
            case ENCHANT_DESC -> list.add(SettingEntry.toggle("ex_edesc_on", "Описание в тултипе",
                    () -> VisualConfig.getExtraBool("edesc_show", true),
                    () -> VisualConfig.toggleExtraBool("edesc_show", true)));
            case SCROLL_TOOLTIP -> list.add(SettingEntry.toggle("ex_sctip_on", "Прокрутка длинных",
                    () -> VisualConfig.getExtraBool("scroll_tip", true),
                    () -> VisualConfig.toggleExtraBool("scroll_tip", true)));
            case KEYBIND_SEARCH -> list.add(SettingEntry.action("ex_kb_scan", "Проверить конфликты",
                    ExtraModulesState.getKeybindConflicts(MinecraftClient.getInstance()).size() + " конфл.",
                    () -> {
                        var listC = ExtraModulesState.getKeybindConflicts(MinecraftClient.getInstance());
                        VisualState.showToast(listC.isEmpty() ? "Конфликтов клавиш нет!" : "Конфликты: " + String.join(", ", listC));
                    }));
            case SCREENSHOT_GALLERY -> list.add(SettingEntry.action("ex_ss_scan", "Обновить галерею",
                    ExtraModulesState.getScreenshots(MinecraftClient.getInstance()).size() + " фото",
                    () -> {
                        var shots = ExtraModulesState.getScreenshots(MinecraftClient.getInstance());
                        VisualState.showToast(shots.isEmpty() ? "Скриншотов пока нет" : "Последний: " + shots.get(0));
                    }));
            case DISCORD_RPC_EXT -> list.add(SettingEntry.action("ex_drpc_st", "Показать статус",
                    "Статус", () -> VisualState.showToast(ExtraModulesState.getRichStatusText())));
            case ASYNC_CULLING -> list.add(SettingEntry.cycle("ex_acull_d", "Дальность скрытия",
                    () -> switch (VisualConfig.getExtraInt("async_cull_dist", 1)) {
                        case 0 -> "24 блока";
                        case 2 -> "48 блоков";
                        default -> "36 блоков";
                    },
                    () -> VisualConfig.cycleExtraInt("async_cull_dist", 1, 3)));
            case PARTICLE_CULL -> list.add(SettingEntry.cycle("ex_pcull_d", "Радиус частиц",
                    () -> VisualConfig.getExtraInt("pcull_dist", 1) == 0 ? "14 блоков" : "24 блока",
                    () -> VisualConfig.cycleExtraInt("pcull_dist", 1, 2)));
            case DYNAMIC_FPS -> list.add(SettingEntry.cycle("ex_dfps_c", "FPS без фокуса",
                    () -> switch (VisualConfig.getExtraInt("dyn_fps_cap", 1)) {
                        case 0 -> "10 FPS";
                        case 2 -> "30 FPS";
                        default -> "15 FPS";
                    },
                    () -> VisualConfig.cycleExtraInt("dyn_fps_cap", 1, 3)));
            case LIGHTMAP_CACHE -> list.add(SettingEntry.toggle("ex_lcache", "Кэш яркости",
                    () -> VisualConfig.getExtraBool("lightmap_cache", true),
                    () -> VisualConfig.toggleExtraBool("lightmap_cache", true)));
            default -> {}
        }
    }
}
