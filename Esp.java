package dev.wrench.module.visual;

import dev.wrench.core.Category;
import dev.wrench.core.Module;
import dev.wrench.core.setting.BoolSetting;
import dev.wrench.core.setting.ModeSetting;
import dev.wrench.core.setting.NumberSetting;
import dev.wrench.gui.Theme;
import dev.wrench.util.EntityKind;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import org.lwjgl.glfw.GLFW;

/** Wallhack through the vanilla glow outline, which renders through walls. See EntityMixin. */
public final class Esp extends Module {
    private static Esp instance;

    private final NumberSetting range = add(new NumberSetting("Range", 96, 16, 256, 8));
    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting hostile = add(new BoolSetting("Hostile", true));
    private final BoolSetting passive = add(new BoolSetting("Animals", false));
    private final BoolSetting invisible = add(new BoolSetting("Invisible", true));
    private final ModeSetting colors = add(new ModeSetting("Color", "By type", "Vanilla", "By type", "Accent", "Rainbow"));

    public Esp() {
        super("ESP", Category.VISUAL, GLFW.GLFW_KEY_V);
        instance = this;
    }

    @Override public String suffix() { return "Glow"; }

    public static boolean shouldGlow(Entity e) {
        Esp i = instance;
        if (i == null || !i.isEnabled()) return false;
        MinecraftClient mc = MinecraftClient.getInstance();
        // Entities are also ticked on the integrated server thread; only touch the client's view.
        if (!mc.isOnThread()) return false;
        ClientPlayerEntity p = mc.player;
        if (p == null || e == p) return false;

        boolean allowed = switch (EntityKind.of(e)) {
            case PLAYER -> i.players.on();
            case HOSTILE -> i.hostile.on();
            case PASSIVE -> i.passive.on();
            case IGNORED -> false;
        };
        if (!allowed || (e.isInvisible() && !i.invisible.on())) return false;
        double r = i.range.d();
        return e.squaredDistanceTo(p) <= r * r;
    }

    /** RGB outline color, or -1 to keep the vanilla team color. */
    public static int glowColor(Entity e) {
        Esp i = instance;
        if (i == null || !i.isEnabled() || i.colors.is("Vanilla") || !shouldGlow(e)) return -1;
        return switch (i.colors.get()) {
            case "By type" -> switch (EntityKind.of(e)) {
                case PLAYER -> 0xFF4D6D;
                case HOSTILE -> 0xFFA600;
                default -> 0x4DFF88;
            };
            case "Accent" -> Theme.accent(0f) & 0xFFFFFF;
            case "Rainbow" -> Theme.rainbow((e.getId() % 16) / 16f) & 0xFFFFFF;
            default -> -1;
        };
    }
}
