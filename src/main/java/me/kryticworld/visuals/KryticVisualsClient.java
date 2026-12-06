package me.kryticworld.visuals;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class KryticVisualsClient implements ClientModInitializer {
    private static KeyBinding openMenuKey;
    private static KeyBinding zoomKey;
    private static KeyBinding profileKey;
    private static KeyBinding freelookKey;
    private static KeyBinding mediaPrevKey;
    private static KeyBinding mediaPlayKey;
    private static KeyBinding mediaNextKey;

    @Override
    public void onInitializeClient() {
        System.setProperty("java.awt.headless", "false");
        VisualConfig.load();

        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.kryticvisuals.menu",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyBinding.Category.MISC
        ));

        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.kryticvisuals.zoom",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_C,
                KeyBinding.Category.MISC
        ));

        profileKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.kryticvisuals.profile",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_P,
                KeyBinding.Category.MISC
        ));

        freelookKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.kryticvisuals.freelook",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_V,
                KeyBinding.Category.MISC
        ));

        mediaPrevKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.kryticvisuals.media_prev",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_F7,
                KeyBinding.Category.MISC
        ));

        mediaPlayKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.kryticvisuals.media_play",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_F8,
                KeyBinding.Category.MISC
        ));

        mediaNextKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.kryticvisuals.media_next",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_F9,
                KeyBinding.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            VisualState.onClientTick(client);
            VisualState.updateBorderless(client);

            while (openMenuKey.wasPressed()) {
                if (client.currentScreen == null) {
                    KryticMenuScreen.open();
                }
            }
            while (profileKey.wasPressed()) {
                if (client.currentScreen == null && VisualConfig.isEnabled(VisualConfig.ModuleId.PROFILE_BIND)) {
                    VisualConfig.switchProfile((VisualConfig.activeProfileIndex + 1) % 3);
                }
            }
            while (mediaPrevKey.wasPressed()) {
                VisualState.sendMediaKey(0xB1, "⏮ Предыдущий трек");
            }
            while (mediaPlayKey.wasPressed()) {
                VisualState.sendMediaKey(0xB3, "⏯ Пауза / Старт");
            }
            while (mediaNextKey.wasPressed()) {
                VisualState.sendMediaKey(0xB0, "⏭ Следующий трек");
            }
            boolean wantFreelook = freelookKey != null
                    && freelookKey.isPressed()
                    && client.currentScreen == null
                    && client.player != null
                    && VisualConfig.isEnabled(VisualConfig.ModuleId.FREELOOK);
            VisualState.setFreelookActive(client, wantFreelook);
        });

        HudRenderCallback.EVENT.register(HudRenderer::render);
        ChatDragHandler.register();
        TrailRenderer.register();
        MediaLyricsManager.ensureStarted();

        net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, tooltipContext, tooltipType, lines) -> {
            if (stack == null || stack.isEmpty()) return;
            if (VisualConfig.isEnabled(VisualConfig.ModuleId.SHULKER_PREVIEW)) {
                var container = stack.get(net.minecraft.component.DataComponentTypes.CONTAINER);
                if (container != null) {
                    int maxShow = VisualConfig.shulkerCompact ? 4 : 7;
                    int shown = 0;
                    for (net.minecraft.item.ItemStack inner : container.iterateNonEmpty()) {
                        if (shown == 0) {
                            lines.add(net.minecraft.text.Text.literal("§bСодержимое:"));
                        }
                        if (shown < maxShow) {
                            lines.add(net.minecraft.text.Text.literal(" §7• §f" + inner.getName().getString() + " §7x" + inner.getCount()));
                        }
                        shown++;
                    }
                    if (shown > maxShow) {
                        lines.add(net.minecraft.text.Text.literal(" §8...и ещё " + (shown - maxShow)));
                    }
                }
            }
            if (VisualConfig.isEnabled(VisualConfig.ModuleId.EXACT_DURABILITY) && stack.isDamageable()) {
                int max = stack.getMaxDamage();
                int rem = Math.max(0, max - stack.getDamage());
                int pct = Math.round((rem * 100.0f) / Math.max(1, max));
                String colorCode = !VisualConfig.exactDurabilityColor ? "§f" : (pct > 50 ? "§a" : (pct > 20 ? "§e" : "§c"));
                lines.add(net.minecraft.text.Text.literal("§7Прочность: " + colorCode + rem + "§7/" + max + " (" + pct + "%)"));
            }
            if (VisualConfig.isEnabled(VisualConfig.ModuleId.ENCHANT_DESC)) {
                var ench = stack.getOrDefault(net.minecraft.component.DataComponentTypes.ENCHANTMENTS,
                        net.minecraft.component.type.ItemEnchantmentsComponent.DEFAULT);
                for (var entry : ench.getEnchantments()) {
                    String eid = entry.getIdAsString();
                    String desc = ExtraModulesState.getEnchantDescription(eid);
                    if (!desc.isEmpty()) {
                        lines.add(net.minecraft.text.Text.literal(" §8› §7" + desc));
                    }
                }
            }
            if (VisualConfig.isEnabled(VisualConfig.ModuleId.LEGENDARY_TOOLTIPS) && !lines.isEmpty()) {
                String rarity = stack.getRarity().name();
                if (!"COMMON".equals(rarity)) {
                    lines.add(1, net.minecraft.text.Text.literal("§d✦ §l" + rarity + " ITEM"));
                }
            }
        });

        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (VisualConfig.isEnabled(VisualConfig.ModuleId.GUI_BLUR)
                    && client.world != null
                    && !(screen instanceof KryticMenuScreen)) {
                net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.beforeRender(screen).register((scr, ctx, mx, my, td) -> {
                    ExtraHudRenderer.drawGuiBlurBackdrop(ctx, scaledWidth, scaledHeight);
                });
            }
            if (screen instanceof net.minecraft.client.gui.screen.GameMenuScreen
                    && VisualConfig.isEnabled(VisualConfig.ModuleId.QUICK_RECONNECT)
                    && VisualState.getLastServerInfo() != null) {
                var btn = net.minecraft.client.gui.widget.ButtonWidget.builder(
                        net.minecraft.text.Text.literal("Перезайти"),
                        b -> {
                            var info = VisualState.getLastServerInfo();
                            if (info != null) {
                                if (client.world != null) client.world.disconnect(net.minecraft.text.Text.literal("Reconnect"));
                                net.minecraft.client.gui.screen.multiplayer.ConnectScreen.connect(
                                        new net.minecraft.client.gui.screen.TitleScreen(), client,
                                        net.minecraft.client.network.ServerAddress.parse(info.address), info, false, null);
                            }
                        }
                ).dimensions(scaledWidth - 94, 8, 86, 20).build();
                net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).add(btn);
            }
            if (screen instanceof net.minecraft.client.gui.screen.DeathScreen
                    && VisualConfig.isEnabled(VisualConfig.ModuleId.AUTO_RESPAWN)
                    && client.player != null) {
                client.player.requestRespawn();
                return;
            }
            if (screen instanceof net.minecraft.client.gui.screen.DisconnectedScreen
                    && VisualConfig.isEnabled(VisualConfig.ModuleId.AUTO_RECONNECT)
                    && VisualState.getLastServerInfo() != null) {
                final long openedMs = System.currentTimeMillis();
                final boolean[] triggered = {false};
                net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(screen).register((scr, context, mouseX, mouseY, tickDelta) -> {
                    if (triggered[0]) return;
                    var info = VisualState.getLastServerInfo();
                    if (info == null) return;
                    long elapsed = System.currentTimeMillis() - openedMs;
                    long remainSec = Math.max(0L, (5000L - elapsed + 999L) / 1000L);
                    String msg = "Auto Reconnect: через " + remainSec + "с...";
                    int tw = client.textRenderer.getWidth(msg);
                    context.drawTextWithShadow(client.textRenderer, msg, (scaledWidth - tw) / 2, 16, 0xFF38BDF8);
                    if (elapsed >= 5000L) {
                        triggered[0] = true;
                        net.minecraft.client.gui.screen.multiplayer.ConnectScreen.connect(
                                new net.minecraft.client.gui.screen.TitleScreen(), client,
                                net.minecraft.client.network.ServerAddress.parse(info.address), info, false, null);
                    }
                });
            }
        });
    }

    public static boolean isZoomKeyPressed() {
        return zoomKey != null && zoomKey.isPressed();
    }
}
