package dev.wrench.gui;

import dev.wrench.config.ProfileManager;
import dev.wrench.core.Category;
import dev.wrench.core.Keys;
import dev.wrench.core.Module;
import dev.wrench.core.ModuleManager;
import dev.wrench.module.combat.KillAura;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Draggable category panels.
 * Left click: toggle / change. Right click: open settings (modules), previous value (modes), collapse (header).
 * Middle click on a module: set its key. Backspace or Delete while binding clears the key, Esc cancels.
 * Mouse and keys are polled from GLFW each frame so the screen needs no version-specific input overrides.
 */
public final class ClickGui extends Screen {
    private final List<Panel> panels = new ArrayList<>();
    private final boolean[] mouseDown = new boolean[3];
    private final boolean[] keyDown = new boolean[GLFW.GLFW_KEY_LAST + 1];
    private Panel dragging;
    private int dragDx;
    private int dragDy;
    private Module bindTarget;
    private boolean primed;
    private boolean laidOut;

    public ClickGui() {
        super(Text.literal("Wrench"));
        for (Category c : Category.values()) {
            Panel p = new Panel(c.label);
            for (Module m : ModuleManager.all()) {
                if (m.category == c) p.rows.add(new Rows.ModuleRow(m, this));
            }
            if (!p.rows.isEmpty()) panels.add(p);
        }
        panels.add(profilesPanel());
        panels.add(presetsPanel());
    }

    private Panel profilesPanel() {
        Panel p = new Panel("Profiles");
        p.rows.add(new Rows.LabelRow(() -> "Server: " + ProfileManager.currentId()));
        p.rows.add(new Rows.ButtonRow("Save for this server",
                () -> ProfileManager.save(ProfileManager.currentId()) ? "Saved" : "Save failed"));
        p.rows.add(new Rows.ButtonRow("Load this server",
                () -> ProfileManager.load(ProfileManager.currentId()) ? "Loaded" : "No profile yet"));
        p.rows.add(new Rows.ButtonRow("Save as default",
                () -> ProfileManager.save(ProfileManager.DEFAULT) ? "Saved" : "Save failed"));
        p.rows.add(new Rows.ButtonRow("Reset all settings", () -> {
            ModuleManager.resetAll();
            return "Reset";
        }));
        return p;
    }

    private Panel presetsPanel() {
        Panel p = new Panel("KillAura presets");
        p.rows.add(new Rows.LabelRow(() -> "Untuned starting points"));
        for (String name : KillAura.PRESETS) {
            p.rows.add(new Rows.ButtonRow(name, () -> {
                ModuleManager.killAura().applyPreset(name);
                return "Applied";
            }));
        }
        return p;
    }

    void beginBind(Module m) { bindTarget = m; }

    boolean isBinding(Module m) { return bindTarget == m; }

    @Override
    protected void init() {
        if (laidOut) return;
        laidOut = true;
        int x = 8;
        int y = 8;
        for (Panel p : panels) {
            if (x + Panel.W > width - 4) {
                x = 8;
                y += 112;
            }
            p.x = x;
            p.y = y;
            x += Panel.W + 8;
        }
    }

    @Override public boolean shouldPause() { return false; }

    @Override public boolean shouldCloseOnEsc() { return bindTarget == null; }

    @Override
    public void close() {
        ProfileManager.save(ProfileManager.currentId());
        super.close();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        MinecraftClient mc = MinecraftClient.getInstance();
        long handle = mc.getWindow().getHandle();
        if (!primed) prime(handle);

        GuiInput in = pollMouse(handle, mouseX, mouseY);
        if (pollKeys(handle)) return;

        Panel hit = null;
        for (int i = panels.size() - 1; i >= 0; i--) {
            if (panels.get(i).contains(in.mx, in.my)) {
                hit = panels.get(i);
                break;
            }
        }
        if (hit != null && in.leftPressed && panels.get(panels.size() - 1) != hit) {
            panels.remove(hit);
            panels.add(hit);
        }
        if (hit != null && hit.inHeader(in.mx, in.my)) {
            if (in.leftPressed) {
                dragging = hit;
                dragDx = in.mx - hit.x;
                dragDy = in.my - hit.y;
            }
            if (in.rightPressed) hit.collapsed = !hit.collapsed;
        }
        if (dragging != null) {
            if (!in.left) {
                dragging = null;
            } else {
                dragging.x = Math.max(0, Math.min(width - Panel.W, in.mx - dragDx));
                dragging.y = Math.max(0, Math.min(height - Panel.HEADER, in.my - dragDy));
            }
        }

        TextRenderer tr = mc.textRenderer;
        for (Panel p : panels) p.render(ctx, tr, in, p == hit);

        String hint = bindTarget != null
                ? "Press a key for " + bindTarget.name + "   (Backspace: clear, Esc: cancel)"
                : "Left: toggle   Right: settings   Middle: bind key";
        ctx.drawText(tr, hint, (width - tr.getWidth(hint)) / 2, height - 12, Theme.TEXT_DIM, true);
    }

    private void prime(long handle) {
        for (int k = GLFW.GLFW_KEY_SPACE; k <= GLFW.GLFW_KEY_LAST; k++) {
            keyDown[k] = GLFW.glfwGetKey(handle, k) == GLFW.GLFW_PRESS;
        }
        mouseDown[0] = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        mouseDown[1] = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        mouseDown[2] = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_MIDDLE) == GLFW.GLFW_PRESS;
        primed = true;
    }

    private GuiInput pollMouse(long handle, int mx, int my) {
        GuiInput in = new GuiInput();
        in.mx = mx;
        in.my = my;
        boolean l = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean r = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        boolean m = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_MIDDLE) == GLFW.GLFW_PRESS;
        in.left = l;
        in.right = r;
        in.middle = m;
        in.leftPressed = l && !mouseDown[0];
        in.rightPressed = r && !mouseDown[1];
        in.middlePressed = m && !mouseDown[2];
        mouseDown[0] = l;
        mouseDown[1] = r;
        mouseDown[2] = m;
        return in;
    }

    /** Handles key binding capture and the menu key. Returns true if the screen was closed. */
    private boolean pollKeys(long handle) {
        int guiKey = ModuleManager.clickGui().getKey();
        for (int k = GLFW.GLFW_KEY_SPACE; k <= GLFW.GLFW_KEY_LAST; k++) {
            boolean down = GLFW.glfwGetKey(handle, k) == GLFW.GLFW_PRESS;
            boolean edge = down && !keyDown[k];
            keyDown[k] = down;
            if (!edge) continue;

            if (bindTarget != null) {
                if (k != GLFW.GLFW_KEY_ESCAPE) {
                    boolean clear = k == GLFW.GLFW_KEY_BACKSPACE || k == GLFW.GLFW_KEY_DELETE;
                    bindTarget.setKey(clear ? GLFW.GLFW_KEY_UNKNOWN : k);
                }
                bindTarget = null;
                return false;
            }
            if (k == guiKey) {
                close();
                return true;
            }
        }
        return false;
    }
}
