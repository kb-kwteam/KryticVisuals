package me.kryticworld.visuals;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import org.lwjgl.glfw.GLFW;

public class ChatDragHandler {
    private static VisualConfig.ModuleId draggingModule = null;
    private static double dragOffsetX = 0;
    private static double dragOffsetY = 0;
    private static boolean wasMouseDown = false;

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof ChatScreen)) return;

            draggingModule = null;
            wasMouseDown = false;

            ScreenEvents.afterRender(screen).register((scr, context, mouseX, mouseY, tickDelta) -> {
                handleChatDrag(client, context, mouseX, mouseY, scaledWidth, scaledHeight);
            });

            ScreenEvents.remove(screen).register(scr -> {
                if (draggingModule != null) {
                    draggingModule = null;
                    VisualConfig.save();
                }
                wasMouseDown = false;
            });
        });
    }

    private static void handleChatDrag(MinecraftClient client, DrawContext context, int mouseX, int mouseY, int screenW, int screenH) {
        long window = client.getWindow().getHandle();
        boolean isDown = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

        if (isDown && !wasMouseDown) {
            for (VisualConfig.ModuleId id : VisualConfig.ModuleId.values()) {
                if (id.tab != VisualConfig.ModuleTab.HUD || !VisualConfig.get(id).enabled) continue;
                HudRenderer.Bounds b = HudRenderer.getModuleBounds(id, client);
                if (b.w > 0 && b.contains(mouseX, mouseY)) {
                    draggingModule = id;
                    dragOffsetX = mouseX - b.x;
                    dragOffsetY = mouseY - b.y;
                    break;
                }
            }
        } else if (isDown && draggingModule != null) {
            HudRenderer.Bounds b = HudRenderer.getModuleBounds(draggingModule, client);
            int maxX = Math.max(1, screenW - b.w);
            int maxY = Math.max(1, screenH - b.h);
            float newNormX = (float) ((mouseX - dragOffsetX) / maxX);
            float newNormY = (float) ((mouseY - dragOffsetY) / maxY);

            VisualConfig.ModuleSettings cfg = VisualConfig.get(draggingModule);
            cfg.normX = Math.max(0f, Math.min(1f, newNormX));
            cfg.normY = Math.max(0f, Math.min(1f, newNormY));
        } else if (!isDown && wasMouseDown && draggingModule != null) {
            draggingModule = null;
            VisualConfig.save();
        }

        wasMouseDown = isDown;

        int accent = VisualConfig.getAccentColor();
        for (VisualConfig.ModuleId id : VisualConfig.ModuleId.values()) {
            if (id.tab != VisualConfig.ModuleTab.HUD || !VisualConfig.get(id).enabled) continue;
            HudRenderer.Bounds b = HudRenderer.getModuleBounds(id, client);
            if (b.w <= 0 || b.h <= 0) continue;
            boolean active = (draggingModule == id) || b.contains(mouseX, mouseY);
            if (!VisualConfig.showChatOutlines && !active) continue;
            int col = active ? accent : 0x66F8FAFC;
            HudRenderer.drawOutline(context, b.x - 1, b.y - 1, b.w + 2, b.h + 2, col);
        }
    }
}
