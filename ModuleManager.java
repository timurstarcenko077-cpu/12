package dev.wrench.core;

import dev.wrench.WrenchClient;
import dev.wrench.config.ProfileManager;
import dev.wrench.module.client.ClickGuiModule;
import dev.wrench.module.client.InterfaceModule;
import dev.wrench.module.combat.KillAura;
import dev.wrench.module.combat.TriggerBot;
import dev.wrench.module.movement.Sprint;
import dev.wrench.module.visual.Esp;
import dev.wrench.module.visual.Fullbright;
import dev.wrench.module.visual.TargetEsp;
import dev.wrench.module.visual.TargetHudModule;
import dev.wrench.render.Overlay;
import dev.wrench.rotation.RotationEngine;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ModuleManager {
    private static final List<Module> MODULES = new ArrayList<>();
    private static final boolean[] PREV_DOWN = new boolean[GLFW.GLFW_KEY_LAST + 1];

    private static KillAura killAura;
    private static ClickGuiModule clickGui;

    private ModuleManager() {}

    public static List<Module> all() { return Collections.unmodifiableList(MODULES); }
    public static KillAura killAura() { return killAura; }
    public static ClickGuiModule clickGui() { return clickGui; }

    private static <M extends Module> M register(M m) {
        MODULES.add(m);
        return m;
    }

    public static synchronized void init() {
        if (!MODULES.isEmpty()) return;

        register(new InterfaceModule());
        clickGui = register(new ClickGuiModule());
        killAura = register(new KillAura());
        register(new TriggerBot());
        register(new Esp());
        register(new TargetEsp(killAura));
        register(new TargetHudModule(killAura));
        register(new Sprint());
        register(new Fullbright());

        ClientTickEvents.START_CLIENT_TICK.register(ModuleManager::preTick);
        ClientTickEvents.END_CLIENT_TICK.register(ModuleManager::tick);
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.CHAT,
                Identifier.of(WrenchClient.MOD_ID, "overlay"),
                (ctx, tickCounter) -> {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    if (mc.player == null) return;
                    Overlay.partial = tickCounter.getTickProgress(false);
                    for (Module m : MODULES) {
                        if (m.isEnabled()) guarded(m, () -> m.onHud(ctx, mc));
                    }
                });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> ProfileManager.onJoin(mc));

        ProfileManager.load(ProfileManager.DEFAULT);
    }

    public static void resetAll() {
        for (Module m : MODULES) m.resetToDefaults();
    }

    private static void preTick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) {
            RotationEngine.clearSilent();
            return;
        }
        for (Module m : MODULES) {
            if (m.isEnabled()) guarded(m, () -> m.onPreTick(mc));
        }
    }

    private static void tick(MinecraftClient mc) {
        pollKeys(mc);
        if (mc.player == null || mc.world == null) return;
        for (Module m : MODULES) {
            if (m.isEnabled()) guarded(m, () -> m.onTick(mc));
        }
    }

    /** Edge-detects every bound key. Tapping shorter than one tick (50 ms) can be missed. */
    private static void pollKeys(MinecraftClient mc) {
        long handle = mc.getWindow().getHandle();
        boolean allow = mc.currentScreen == null;
        boolean[] down = new boolean[MODULES.size()];

        for (int i = 0; i < MODULES.size(); i++) {
            Module m = MODULES.get(i);
            int k = m.getKey();
            if (k < 0 || k > GLFW.GLFW_KEY_LAST) continue;
            down[i] = GLFW.glfwGetKey(handle, k) == GLFW.GLFW_PRESS;
            if (down[i] && !PREV_DOWN[k] && allow) m.toggle();
        }
        for (int i = 0; i < MODULES.size(); i++) {
            int k = MODULES.get(i).getKey();
            if (k >= 0 && k <= GLFW.GLFW_KEY_LAST) PREV_DOWN[k] = down[i];
        }
    }

    /** A module that throws is switched off instead of crashing the game. */
    private static void guarded(Module m, Runnable r) {
        try {
            r.run();
        } catch (RuntimeException e) {
            WrenchClient.LOGGER.error("Module {} failed and was disabled", m.name, e);
            try {
                m.setEnabled(false);
            } catch (RuntimeException ignored) {
                // already logged
            }
        }
    }
}
