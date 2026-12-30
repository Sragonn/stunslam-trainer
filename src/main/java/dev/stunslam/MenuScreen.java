package dev.stunslam;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class MenuScreen extends Screen {
    private static final int[] COLORS = {0x55CCFF, 0x55FF55, 0xFFFF55, 0xFFAA00, 0xFF5555, 0xFF55FF, 0xFFFFFF};
    private static final String[] NAMES = {"Light Blue", "Green", "Yellow", "Orange", "Red", "Pink", "White"};

    MenuScreen() {
        super(Component.literal("Spear Mace Trainer"));
    }

    @Override
    protected void init() {
        int l = width / 2 - 154, r = width / 2 + 4, y = height / 6 + 20;
        button(l, y, "Stun Slam: " + onOff(Config.stun), () -> Config.stun = !Config.stun);
        button(r, y, "Spear Swap: " + onOff(Config.spear), () -> Config.spear = !Config.spear);
        button(l, y + 24, "Show ms: " + onOff(Config.ms), () -> Config.ms = !Config.ms);
        button(r, y + 24, "Color: " + colorName(), () -> Config.color = COLORS[(index() + 1) % COLORS.length]);
        button(l, y + 48, "Move left", () -> Config.x = Math.max(0, Config.x - 5));
        button(r, y + 48, "Move right", () -> Config.x = Math.min(100, Config.x + 5));
        button(l, y + 72, "Move up", () -> Config.y = Math.max(0, Config.y - 5));
        button(r, y + 72, "Move down", () -> Config.y = Math.min(100, Config.y + 5));
        String[] modes = {"OFF", "AIM POINT", "FEEDBACK", "POINT + FEEDBACK"};
        button(l, y + 120, "Pearl: " + modes[Math.floorMod(Config.pearl, 4)], () -> Config.pearl = (Config.pearl + 1) % 4);
        button(r, y + 120, "Spear D-Tap: " + onOff(Config.dtap), () -> Config.dtap = !Config.dtap);
        button(l, y + 96, "Reset stats", Trainer::resetStats);
        button(r, y + 96, "Done", this::onClose);
    }

    private void button(int x, int y, String label, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> {
            action.run();
            Config.save();
            if (minecraft.screen == this) rebuildWidgets();
        }).bounds(x, y, 150, 20).build());
    }

    private static String onOff(boolean b) { return b ? "ON" : "OFF"; }

    private static int index() {
        for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == Config.color) return i;
        return -1;
    }

    private static String colorName() { return index() < 0 ? "Custom" : NAMES[index()]; }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, title, width / 2, height / 6, 0xFFFFFFFF);
        // live preview of position and color
        String preview = "PREVIEW: STUN SLAM SUCCESS";
        g.drawString(font, preview, Math.min(width * Config.x / 100, width - font.width(preview) - 2),
            Math.min(height * Config.y / 100, height - 11), 0xFF000000 | Config.color, true);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
