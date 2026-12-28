package dev.myclient;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

class ClickGui extends Screen {
    static final int[] ACCENTS = {0xFFA970FF, 0xFFFFFFFF, 0xFF55D6FF, 0xFF55FF99, 0xFFFF6B9A};
    private static final String[] CATEGORIES = {"Combat", "Movement", "Player", "HUD", "Settings"};
    private static final int W = 320, H = 210, ROW = 24, ROWS = 6;
    private static String category = "Combat";

    private record Row(String name, String description, BooleanSupplier on, Runnable click) {}

    private final MyClient client;
    private EditBox search;
    private int left, top, scroll;
    private boolean listening, draggingRange;

    ClickGui(MyClient client) {
        super(Component.literal("My Client"));
        this.client = client;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        String old = search == null ? "" : search.getValue();
        search = new EditBox(font, left + 90, top + 8, W - 98, 16, Component.literal("Search"));
        search.setHint(Component.literal("Search..."));
        search.setValue(old);
        search.setResponder(text -> scroll = 0);
        addRenderableWidget(search);
    }

    private List<Row> rows() {
        String query = search.getValue().toLowerCase();
        List<Row> rows = new ArrayList<>();
        for (MyClient.Module m : MyClient.Module.values()) {
            String cat = switch (m) {
                case KILL_AURA, AUTO_HIT -> "Combat";
                case SPRINT, FLY, NO_FALL -> "Movement";
                case FULLBRIGHT -> "Player";
            };
            String info = m.ownWorldOnly ? "Own world only" : "Key: " + m.key.getTranslatedKeyMessage().getString();
            add(rows, query, cat, new Row(m.label, info, () -> m.on, () -> client.toggle(minecraft, m)));
        }
        for (Extra e : Extra.values()) {
            add(rows, query, e.category, new Row(e.label, e.description, () -> e.on, () -> e.on = !e.on));
        }
        add(rows, query, "Settings", new Row("Accent colour", "Click to change", () -> false,
                () -> Config.accent = (Config.accent + 1) % ACCENTS.length));
        String key = listening ? "Press a key (Esc cancels)" : ClientExtras.guiKey.getTranslatedKeyMessage().getString();
        add(rows, query, "Settings", new Row("Menu key", key, () -> false, () -> listening = true));
        add(rows, query, "Settings", new Row("Reset settings", "Turns HUD modules off", () -> false, () -> {
            for (Extra e : Extra.values()) e.on = false;
            Config.accent = 0;
            client.range = 4;
            bind(InputConstants.getKey(GLFW.GLFW_KEY_RIGHT_SHIFT, 0));
        }));
        return rows;
    }

    // A search looks through every category
    private void add(List<Row> rows, String query, String rowCategory, Row row) {
        boolean match = query.isEmpty() ? rowCategory.equals(category) : row.name.toLowerCase().contains(query);
        if (match) rows.add(row);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x88000000);
        g.fill(left, top, left + W, top + H, 0xF01A1A20);
        g.fill(left, top, left + 82, top + H, 0xFF121217);
        g.fill(left, top, left + W, top + 2, ACCENTS[Config.accent]);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        int accent = ACCENTS[Config.accent];
        g.drawString(font, "My Client", left + 10, top + 12, accent);
        for (int i = 0; i < CATEGORIES.length; i++) {
            g.drawString(font, CATEGORIES[i], left + 10, top + 36 + i * 18,
                    CATEGORIES[i].equals(category) ? accent : 0xFFAAAAAA);
        }
        List<Row> rows = rows();
        for (int i = 0; i < ROWS && i + scroll < rows.size(); i++) {
            Row row = rows.get(i + scroll);
            int y = top + 30 + i * ROW;
            g.fill(left + 90, y, left + W - 8, y + ROW - 2, 0xFF25252E);
            g.drawString(font, row.name, left + 96, y + 3, 0xFFFFFFFF);
            g.drawString(font, row.description, left + 96, y + 13, 0xFF888899);
            boolean on = row.on.getAsBoolean();
            g.fill(left + W - 34, y + 7, left + W - 14, y + 15, on ? accent : 0xFF44444F);
            int knob = on ? left + W - 22 : left + W - 34;
            g.fill(knob, y + 5, knob + 8, y + 17, 0xFFDDDDDD);
        }
        if (category.equals("Combat") && search.getValue().isEmpty()) {
            int y = top + H - 24;
            g.drawString(font, "Kill Aura range: " + String.format("%.1f", client.range), left + 96, y, 0xFFFFFFFF);
            g.fill(left + 96, y + 12, left + W - 14, y + 15, 0xFF44444F);
            int x = left + 96 + (int) ((client.range - 1) / 5 * (W - 110));
            g.fill(x - 2, y + 9, x + 3, y + 18, accent);
        }
    }

    private void slide(double mouseX) {
        double part = Math.max(0, Math.min(1, (mouseX - left - 96) / (W - 110)));
        client.range = Math.round((1 + part * 5) * 10) / 10.0;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0) {
            for (int i = 0; i < CATEGORIES.length; i++) {
                if (x >= left && x < left + 82 && y >= top + 32 + i * 18 && y < top + 50 + i * 18) {
                    category = CATEGORIES[i];
                    search.setValue("");
                    scroll = 0;
                    return true;
                }
            }
            List<Row> rows = rows();
            for (int i = 0; i < ROWS && i + scroll < rows.size(); i++) {
                int rowY = top + 30 + i * ROW;
                if (x >= left + 90 && x < left + W - 8 && y >= rowY && y < rowY + ROW - 2) {
                    rows.get(i + scroll).click.run();
                    Config.save(client);
                    return true;
                }
            }
            if (category.equals("Combat") && search.getValue().isEmpty()
                    && x >= left + 90 && x < left + W - 8 && y >= top + H - 18 && y < top + H) {
                draggingRange = true;
                slide(x);
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (draggingRange) {
            slide(x);
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        draggingRange = false;
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        scroll = Math.max(0, Math.min(Math.max(0, rows().size() - ROWS), scroll - (int) Math.signum(vertical)));
        return true;
    }

    private void bind(InputConstants.Key key) {
        ClientExtras.guiKey.setKey(key);
        KeyMapping.resetMapping();
        minecraft.options.save();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (listening) {
            if (key != GLFW.GLFW_KEY_ESCAPE) bind(InputConstants.getKey(key, scan));
            listening = false;
            return true;
        }
        if (ClientExtras.guiKey.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void onClose() {
        Config.save(client);
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
