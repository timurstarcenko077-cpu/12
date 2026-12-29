package dev.wrench.module.client;

import dev.wrench.config.ProfileManager;
import dev.wrench.core.Category;
import dev.wrench.core.Module;
import dev.wrench.core.ModuleManager;
import dev.wrench.core.setting.BoolSetting;
import dev.wrench.core.setting.ModeSetting;
import dev.wrench.gui.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Watermark, module list and the accent color used by the whole UI. */
public final class InterfaceModule extends Module {
    private final ModeSetting accent = add(new ModeSetting("Accent", "Pink", "Pink", "Violet", "Cyan", "Mint", "Rainbow"));
    private final BoolSetting watermark = add(new BoolSetting("Watermark", true));
    private final BoolSetting moduleList = add(new BoolSetting("Module list", true));

    public InterfaceModule() {
        super("Interface", Category.CLIENT, GLFW.GLFW_KEY_UNKNOWN);
        hideFromList();
        enableByDefault();
        Theme.accentMode = accent;
    }

    private static String label(Module m) {
        return m.suffix() == null ? m.name : m.name + " " + m.suffix();
    }

    @Override
    public void onHud(DrawContext ctx, MinecraftClient mc) {
        TextRenderer tr = mc.textRenderer;

        if (watermark.on()) {
            String title = "Wrench";
            int x = 6;
            int y = 6;
            int w = tr.getWidth(title) + 8 + tr.getWidth(ProfileManager.currentId()) + 8;
            ctx.fill(x - 3, y - 3, x - 3 + w + 6, y + 11, 0x90000000);
            ctx.fill(x - 3, y - 3, x - 1, y + 11, Theme.accent(0f));
            int cx = x + 2;
            for (int i = 0; i < title.length(); i++) {
                String c = String.valueOf(title.charAt(i));
                ctx.drawText(tr, c, cx, y, Theme.accent(i * 0.06f), true);
                cx += tr.getWidth(c);
            }
            ctx.drawText(tr, ProfileManager.currentId(), cx + 8, y, 0xFFA0A0B0, true);
        }

        if (moduleList.on()) {
            List<Module> list = new ArrayList<>();
            for (Module m : ModuleManager.all()) if (m.isEnabled() && !m.isHidden()) list.add(m);
            list.sort(Comparator.comparingInt((Module m) -> tr.getWidth(label(m))).reversed());

            int sw = ctx.getScaledWindowWidth();
            int y = 4;
            int i = 0;
            for (Module m : list) {
                String text = label(m);
                int w = tr.getWidth(text);
                int x = sw - w - 7;
                int color = Theme.accent(i * 0.07f);
                ctx.fill(x - 3, y - 1, sw, y + 10, 0x80000000);
                ctx.fill(sw - 2, y - 1, sw, y + 10, color);
                ctx.drawText(tr, m.name, x, y, color, true);
                if (m.suffix() != null) {
                    ctx.drawText(tr, " " + m.suffix(), x + tr.getWidth(m.name), y, 0xFF9090A0, true);
                }
                y += 11;
                i++;
            }
        }
    }
}
