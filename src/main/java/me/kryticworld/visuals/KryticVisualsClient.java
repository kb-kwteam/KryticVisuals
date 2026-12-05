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
    }

    public static boolean isZoomKeyPressed() {
        return zoomKey != null && zoomKey.isPressed();
    }
}
