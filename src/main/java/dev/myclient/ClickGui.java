package dev.myclient;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** Rounded, draggable columns with icons. Arrows switch page on small screens. */
class ClickGui extends Screen {
    static final int[] ACCENTS = {0xFF7A3DE0, 0xFFE0E0E0, 0xFF2FA8D8, 0xFF2FBF6A, 0xFFD8437A};
    private static final String[] CATEGORIES =
            {"Combat", "Movement", "Visual", "Player", "HUD", "Info", "Misc", "Settings"};
    private static final Item[] ICONS = {Items.DIAMOND_SWORD, Items.FEATHER, Items.ENDER_EYE, Items.GOLDEN_APPLE,
            Items.COMPASS, Items.BOOK, Items.CHEST, Items.COMPARATOR};
    private static final int W = 108, HEAD = 20, ROW = 13, GAP = 6;
    private static final int[][] OFFSET = new int[CATEGORIES.length][2];
    private static int page;

    /** A null click means this row is the range slider. */
    private record Row(String name, String description, BooleanSupplier on, Runnable click) {}

    private final MyClient client;
    private final Map<String, Float> glow = new HashMap<>();
    private final long opened = System.currentTimeMillis();
    private EditBox search;
    private int dragging = -1, dragX, dragY;
    private boolean listening, sliding;

    ClickGui(MyClient client) {
        super(Component.literal("Rekt Client"));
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

    private float scale() {
        return Math.max(0.5f, Math.min(1f, (height - 40) / (float) (HEAD + 26 * ROW + 6)));
    }

    private int perPage() {
        return Math.max(1, Math.min(CATEGORIES.length, ((int) (width / scale()) - GAP) / (W + GAP)));
    }

    private int pages() {
        return (CATEGORIES.length + perPage() - 1) / perPage();
    }

    /** Left and top of a panel, or null when it is on another page. */
    private int[] at(int c) {
        int per = perPage();
        page = Math.min(page, pages() - 1);
        if (c / per != page) return null;
        int start = ((int) (width / scale()) - (per * (W + GAP) - GAP)) / 2;
        return new int[]{start + (c % per) * (W + GAP) + OFFSET[c][0], 8 + OFFSET[c][1]};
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
        if (category.equals("Visual")) {
            for (Visual v : Visual.values()) {
                add(rows, new Row(v.label, v.description + " (your world only)", () -> v.on,
                        () -> v.on = !v.on && minecraft.hasSingleplayerServer()));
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
            add(rows, new Row("Panic", "Turns every hack off", () -> false, () -> {
                for (Cheat c : Cheat.values()) c.on = false;
                for (Visual v : Visual.values()) v.on = false;
                for (MyClient.Module m : MyClient.Module.values()) if (m.on) client.toggle(minecraft, m);
            }));
            add(rows, new Row("Reset Layout", "Puts the panels back", () -> false, () -> {
                for (int[] offset : OFFSET) offset[0] = offset[1] = 0;
            }));
        }
        return rows;
    }

    private void add(List<Row> rows, Row row) {
        if (row.name.toLowerCase().contains(search.getValue().toLowerCase())) rows.add(row);
    }

    private static void rounded(GuiGraphics g, int x, int y, int w, int h, int colour) {
        g.fill(x + 3, y, x + w - 3, y + 1, colour);
        g.fill(x + 1, y + 1, x + w - 1, y + 3, colour);
        g.fill(x, y + 3, x + w, y + h - 3, colour);
        g.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, colour);
        g.fill(x + 3, y + h - 1, x + w - 3, y + h, colour);
    }

    private static int fade(int colour, float amount) {
        return (colour & 0xFFFFFF) | ((int) (255 * amount) << 24);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fillGradient(0, 0, width, height, 0x66000000, 0xAA180A30);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        int accent = ACCENTS[Config.accent];
        float s = scale();
        int mx = (int) (mouseX / s), my = (int) (mouseY / s);
        String tip = null;
        float open = Math.min(1, (System.currentTimeMillis() - opened) / 180f);
        int slide = (int) ((1 - open) * (1 - open) * 30);

        g.pose().pushPose();
        g.pose().scale(s, s, 1);
        for (int c = 0; c < CATEGORIES.length; c++) {
            int[] pos = at(c);
            if (pos == null) continue;
            int x = pos[0], y = pos[1] - slide;
            List<Row> rows = rows(CATEGORIES[c]);
            int h = HEAD + rows.size() * ROW + 6;
            rounded(g, x + 2, y + 3, W, h, 0x55000000);
            rounded(g, x, y, W, h, 0xF20C0C16);
            rounded(g, x, y, W, HEAD, 0xFF12121F);
            g.fill(x + 4, y + HEAD - 1, x + W - 4, y + HEAD, accent);
            rounded(g, x + 3, y + 2, 16, 16, fade(accent, 0.45f));
            g.pose().pushPose();
            g.pose().translate(x + 5, y + 4, 0);
            g.pose().scale(0.75f, 0.75f, 1);
            g.renderItem(new ItemStack(ICONS[c]), 0, 0);
            g.pose().popPose();
            g.drawCenteredString(font, CATEGORIES[c], x + W / 2 + 6, y + 6, 0xFFFFFFFF);
            for (int i = 0; i < rows.size(); i++) {
                Row row = rows.get(i);
                int ry = y + HEAD + 2 + i * ROW;
                boolean hover = mx >= x && mx < x + W && my >= ry && my < ry + ROW;
                if (hover) tip = row.description;
                if (row.click == null) {
                    int end = x + 6 + (int) ((client.range - 1) / 5 * (W - 12));
                    g.drawString(font, String.format("Range %.1f", client.range), x + 7, ry + 1, 0xFF9999BB);
                    g.fill(x + 6, ry + 10, x + W - 6, ry + 12, 0xFF33334A);
                    g.fill(x + 6, ry + 10, end, ry + 12, accent);
                    continue;
                }
                boolean on = row.on.getAsBoolean();
                String id = CATEGORIES[c] + row.name;
                float level = glow.getOrDefault(id, on ? 1f : 0f);
                level += ((on ? 1 : 0) - level) * 0.25f;
                glow.put(id, level);
                if (hover) rounded(g, x + 2, ry, W - 4, ROW, 0x22FFFFFF);
                if (level > 0.02f) {
                    rounded(g, x + 2, ry, W - 4, ROW, fade(accent, level * 0.5f));
                    g.fill(x + 2, ry + 3, x + 4, ry + ROW - 3, fade(accent, level));
                }
                g.drawString(font, row.name, x + 8, ry + 3, on ? 0xFFFFFFFF : 0xFFB8B8CC);
            }
        }
        g.pose().popPose();

        if (pages() > 1) {
            rounded(g, width / 2 - 90, height - 19, 24, 16, fade(accent, 0.6f));
            rounded(g, width / 2 + 66, height - 19, 24, 16, fade(accent, 0.6f));
            g.drawCenteredString(font, "<", width / 2 - 78, height - 15, 0xFFFFFFFF);
            g.drawCenteredString(font, ">", width / 2 + 78, height - 15, 0xFFFFFFFF);
        }
        if (tip != null) g.drawCenteredString(font, tip, width / 2, height - 30, 0xFFFFFFFF);
    }

    private void slide(double x, int[] pos) {
        double part = Math.max(0, Math.min(1, (x - pos[0] - 6) / (W - 12)));
        client.range = Math.round((1 + part * 5) * 10) / 10.0;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && pages() > 1 && mouseY >= height - 19) {
            if (mouseX >= width / 2.0 - 90 && mouseX < width / 2.0 - 66) {
                page = (page + pages() - 1) % pages();
                return true;
            }
            if (mouseX >= width / 2.0 + 66 && mouseX < width / 2.0 + 90) {
                page = (page + 1) % pages();
                return true;
            }
        }
        double x = mouseX / scale(), y = mouseY / scale();
        for (int c = CATEGORIES.length - 1; button == 0 && c >= 0; c--) {
            int[] pos = at(c);
            if (pos == null) continue;
            List<Row> rows = rows(CATEGORIES[c]);
            if (x < pos[0] || x >= pos[0] + W || y < pos[1] || y >= pos[1] + HEAD + rows.size() * ROW + 6) continue;
            if (y < pos[1] + HEAD) {
                dragging = c;
                dragX = (int) x - OFFSET[c][0];
                dragY = (int) y - OFFSET[c][1];
                return true;
            }
            int i = (int) (y - pos[1] - HEAD - 2) / ROW;
            if (i >= 0 && i < rows.size()) {
                if (rows.get(i).click == null) {
                    sliding = true;
                    slide(x, pos);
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
            OFFSET[dragging][0] = (int) (mouseX / s) - dragX;
            OFFSET[dragging][1] = Math.max(-8, (int) (mouseY / s) - dragY);
            return true;
        }
        int[] combat = at(0);
        if (sliding && combat != null) {
            slide(mouseX / s, combat);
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
