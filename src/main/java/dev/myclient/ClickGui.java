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

/** One draggable column per category. */
class ClickGui extends Screen {
    static final int[] ACCENTS = {0xFF7A3DE0, 0xFFE0E0E0, 0xFF2FA8D8, 0xFF2FBF6A, 0xFFD8437A};
    private static final String[] CATEGORIES = {"Combat", "Movement", "Player", "HUD", "Info", "Misc", "Settings"};
    private static final int W = 92, HEAD = 16, ROW = 13;
    private static final int[][] POS = new int[CATEGORIES.length][2];
    static {
        for (int i = 0; i < POS.length; i++) POS[i] = new int[]{4 + i * (W + 4), 6};
    }

    /** A null click means this row is the range slider. */
    private record Row(String name, String description, BooleanSupplier on, Runnable click) {}

    private final MyClient client;
    private EditBox search;
    private int dragging = -1, dragX, dragY;
    private boolean listening, sliding;

    ClickGui(MyClient client) {
        super(Component.literal("Racket Client"));
        this.client = client;
    }

    @Override
    protected void init() {
        String old = search == null ? "" : search.getValue();
        search = new EditBox(font, width / 2 - 60, height - 18, 120, 14, Component.literal("Search"));
        search.setHint(Component.literal("Search..."));
        search.setValue(old);
        addRenderableWidget(search);
    }

    /** Shrinks the columns so they fit small screens. */
    private float scale() {
        return Math.min(1f, Math.min(width / (float) (CATEGORIES.length * (W + 4) + 4), (height - 34) / 300f));
    }

    private List<Row> rows(String category) {
        List<Row> rows = new ArrayList<>();
        for (MyClient.Module m : MyClient.Module.values()) {
            String cat = switch (m) {
                case KILL_AURA, AUTO_HIT -> "Combat";
                case SPRINT, FLY, NO_FALL -> "Movement";
                case FULLBRIGHT -> "Player";
            };
            if (!cat.equals(category)) continue;
            String info = m.ownWorldOnly ? "Own world only" : "Key: " + m.key.getTranslatedKeyMessage().getString();
            add(rows, new Row(m.label, info, () -> m.on, () -> client.toggle(minecraft, m)));
            if (m == MyClient.Module.KILL_AURA) {
                add(rows, new Row("Range", "Kill Aura range in blocks", () -> false, null));
            }
        }
        for (Cheat c : Cheat.values()) {
            if (c.category.equals(category)) {
                add(rows, new Row(c.label, c.description + " (your world only)", () -> c.on,
                        () -> c.on = !c.on && minecraft.hasSingleplayerServer()));
            }
        }
        for (Extra e : Extra.values()) {
            if (e.category.equals(category)) add(rows, new Row(e.label, e.description, () -> e.on, () -> e.on = !e.on));
        }
        if (category.equals("Settings")) {
            add(rows, new Row("Accent Colour", "Click to change", () -> false,
                    () -> Config.accent = (Config.accent + 1) % ACCENTS.length));
            String key = listening ? "Press a key..." : ClientExtras.guiKey.getTranslatedKeyMessage().getString();
            add(rows, new Row("Menu Key", "Now: " + key, () -> listening, () -> listening = true));
            add(rows, new Row("Reset", "Turns HUD modules off and restores defaults", () -> false, () -> {
                for (Extra e : Extra.values()) e.on = false;
                for (Cheat c : Cheat.values()) c.on = false;
                Config.accent = 0;
                client.range = 4;
                for (int i = 0; i < POS.length; i++) POS[i] = new int[]{4 + i * (W + 4), 6};
                bind(InputConstants.getKey(GLFW.GLFW_KEY_RIGHT_SHIFT, 0));
            }));
        }
        return rows;
    }

    private void add(List<Row> rows, Row row) {
        if (row.name.toLowerCase().contains(search.getValue().toLowerCase())) rows.add(row);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x55000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        int accent = ACCENTS[Config.accent];
        int highlight = 0xFF000000 | ((accent & 0xFEFEFE) >> 1);
        float s = scale();
        int mx = (int) (mouseX / s), my = (int) (mouseY / s);
        String tip = null;

        g.pose().pushPose();
        g.pose().scale(s, s, 1);
        for (int c = 0; c < CATEGORIES.length; c++) {
            int x = POS[c][0], y = POS[c][1];
            List<Row> rows = rows(CATEGORIES[c]);
            g.fill(x, y, x + W, y + HEAD + rows.size() * ROW + 3, 0xF00B0B14);
            g.fill(x, y + HEAD - 1, x + W, y + HEAD, accent);
            g.drawCenteredString(font, CATEGORIES[c], x + W / 2, y + 4, 0xFFFFFFFF);
            for (int i = 0; i < rows.size(); i++) {
                Row row = rows.get(i);
                int ry = y + HEAD + 1 + i * ROW;
                boolean hover = mx >= x && mx < x + W && my >= ry && my < ry + ROW;
                if (hover) tip = row.description;
                if (row.click == null) {
                    int end = x + 4 + (int) ((client.range - 1) / 5 * (W - 8));
                    g.fill(x + 4, ry + 10, x + W - 4, ry + 12, 0xFF44444F);
                    g.fill(x + 4, ry + 10, end, ry + 12, accent);
                    g.drawString(font, String.format("Range %.1f", client.range), x + 5, ry + 1, 0xFFBBBBCC);
                    continue;
                }
                if (row.on.getAsBoolean()) g.fill(x + 1, ry, x + W - 1, ry + ROW, highlight);
                else if (hover) g.fill(x + 1, ry, x + W - 1, ry + ROW, 0xFF22222E);
                g.drawString(font, row.name, x + 5, ry + 3, 0xFFDDDDEE);
            }
        }
        g.pose().popPose();
        if (tip != null) g.drawCenteredString(font, tip, width / 2, height - 30, 0xFFFFFFFF);
    }

    private void slide(double x, int column) {
        double part = Math.max(0, Math.min(1, (x - POS[column][0] - 4) / (W - 8)));
        client.range = Math.round((1 + part * 5) * 10) / 10.0;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double x = mouseX / scale(), y = mouseY / scale();
        for (int c = CATEGORIES.length - 1; button == 0 && c >= 0; c--) {
            int left = POS[c][0], top = POS[c][1];
            List<Row> rows = rows(CATEGORIES[c]);
            if (x < left || x >= left + W || y < top || y >= top + HEAD + rows.size() * ROW + 3) continue;
            if (y < top + HEAD) {
                dragging = c;
                dragX = (int) x - left;
                dragY = (int) y - top;
                return true;
            }
            int i = (int) (y - top - HEAD - 1) / ROW;
            if (i >= 0 && i < rows.size()) {
                if (rows.get(i).click == null) {
                    sliding = true;
                    slide(x, c);
                } else {
                    rows.get(i).click.run();
                    Config.save(client);
                }
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        float s = scale();
        if (dragging >= 0) {
            POS[dragging][0] = Math.max(0, Math.min((int) (width / s) - W, (int) (mouseX / s) - dragX));
            POS[dragging][1] = Math.max(0, Math.min((int) (height / s) - HEAD, (int) (mouseY / s) - dragY));
            return true;
        }
        if (sliding) {
            slide(mouseX / s, 0);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        dragging = -1;
        sliding = false;
        return super.mouseReleased(x, y, button);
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
