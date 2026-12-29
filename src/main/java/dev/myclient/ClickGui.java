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

/** Right click or hold a module for its settings.
 * Rounded, draggable columns with icons. Arrows switch page on small screens. */
class ClickGui extends Screen {
    static final int[] ACCENTS = {0xFF7A3DE0, 0xFFE0E0E0, 0xFF2FA8D8, 0xFF2FBF6A, 0xFFD8437A};
    private static final String[] CATEGORIES =
            {"Combat", "Movement", "Visual", "Player", "HUD", "Info", "Misc", "Settings"};
    private static final Item[] ICONS = {Items.DIAMOND_SWORD, Items.FEATHER, Items.ENDER_EYE, Items.GOLDEN_APPLE,
            Items.COMPASS, Items.BOOK, Items.CHEST, Items.COMPARATOR};
    private static final int W = 108, HEAD = 18, ROW = 15, GAP = 6;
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
    // Settings popup
    private Row popup;
    private boolean binding;
    private Options.Setting adjusting;
    // Long press does the same as right click, for touch screens
    private Row pressedRow;
    private long pressedAt;

    ClickGui(MyClient client) {
        super(Component.literal("Veltrix Client"));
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
        return Math.max(0.5f, Math.min(1f, (height - 58) / (float) (HEAD + 22 * ROW + 6)));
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
        return new int[]{start + (c % per) * (W + GAP) + OFFSET[c][0], (int) (22 / scale()) + OFFSET[c][1]};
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
            String info = m.ownWorldOnly ? "Own world or op" : "Key: " + m.key.getTranslatedKeyMessage().getString();
            add(rows, new Row(m.label, info, () -> m.on, () -> client.toggle(minecraft, m)));
            if (m == MyClient.Module.KILL_AURA) {
                add(rows, new Row("Range", "Kill Aura range in blocks", () -> false, null));
            }
        }
        for (Cheat c : Cheat.values()) {
            if (c.category.equals(category)) {
                add(rows, new Row(c.label, c.description + " (own world or op)", () -> c.on,
                        () -> c.on = !c.on && Gate.allowed(minecraft)));
            }
        }
        if (category.equals("Visual")) {
            for (Visual v : Visual.values()) {
                add(rows, new Row(v.label, v.description + " (own world or op)", () -> v.on,
                        () -> v.on = !v.on && Gate.allowed(minecraft)));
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
            add(rows, new Row("Reset Layout", "Restores panels and module settings", () -> false, () -> {
                for (int[] offset : OFFSET) offset[0] = offset[1] = 0;
                Options.values.clear();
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
        g.fill(0, 0, width, height, 0x55000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        if (pressedRow != null && System.currentTimeMillis() - pressedAt > 450) {
            popup = pressedRow;
            pressedRow = null;
        }
        if (popup != null) {
            popup(g, mouseX, mouseY);
            return;
        }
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
            int h = rows.size() * ROW + 6;
            rounded(g, x, y + HEAD - 2, W, h, 0xF00A0A14);
            rounded(g, x, y, W, HEAD, 0xFF07070F);
            rounded(g, x + 2, y + 2, 14, 14, fade(accent, 0.6f));
            g.pose().pushPose();
            g.pose().translate(x + 3, y + 3, 0);
            g.pose().scale(0.75f, 0.75f, 1);
            g.renderItem(new ItemStack(ICONS[c]), 0, 0);
            g.pose().popPose();
            g.drawCenteredString(font, CATEGORIES[c], x + W / 2 + 6, y + 5, 0xFFFFFFFF);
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
                if (hover) g.fill(x, ry, x + W, ry + ROW, 0x1AFFFFFF);
                if (level > 0.02f) g.fill(x, ry, x + W, ry + ROW, fade(accent, level * 0.55f));
                g.drawString(font, row.name, x + 6, ry + 4, on ? 0xFFFFFFFF : 0xFFC4C4D4);
            }
        }
        g.pose().popPose();

        int tw = font.width("Veltrix Client");
        rounded(g, (width - tw) / 2 - 10, 3, tw + 20, 15, 0xF007070F);
        g.fill((width - tw) / 2 - 6, 17, (width + tw) / 2 + 6, 18, accent);
        g.drawString(font, "Veltrix Client", (width - tw) / 2, 7, 0xFFFFFFFF);

        if (pages() > 1) {
            rounded(g, width / 2 - 90, height - 19, 24, 16, fade(accent, 0.6f));
            rounded(g, width / 2 + 66, height - 19, 24, 16, fade(accent, 0.6f));
            g.drawCenteredString(font, "<", width / 2 - 78, height - 15, 0xFFFFFFFF);
            g.drawCenteredString(font, ">", width / 2 + 78, height - 15, 0xFFFFFFFF);
        }
        if (tip != null) g.drawCenteredString(font, tip, width / 2, height - 30, 0xFFFFFFFF);
    }

    private static final int PW = 190;

    private int popupHeight() {
        return 62 + 18 * (Options.of(popup.name).size());
    }

    private String format(Options.Setting s, double value) {
        if (s.name().equals("Colour")) return Options.COLOURS[(int) value];
        if (s.min() == 0 && s.max() == 1) return value > 0.5 ? "On" : "Off";
        return s.step() >= 1 ? String.valueOf((int) value) : String.format("%.2f", value);
    }

    private MyClient.Module original() {
        for (MyClient.Module m : MyClient.Module.values()) if (m.label.equals(popup.name)) return m;
        return null;
    }

    private String keyName() {
        if (binding) return "Press a key...";
        if (original() != null) return original().key.getTranslatedKeyMessage().getString();
        int key = Options.key(popup.name);
        return key < 0 ? "None" : InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString();
    }

    private void popup(GuiGraphics g, int mouseX, int mouseY) {
        int accent = ACCENTS[Config.accent];
        int h = popupHeight(), x = (width - PW) / 2, y = (height - h) / 2;
        rounded(g, x, y, PW, h, 0xF50C0C16);
        g.fill(x + 6, y + 18, x + PW - 6, y + 19, accent);
        g.drawCenteredString(font, popup.name, x + PW / 2, y + 6, 0xFFFFFFFF);
        g.drawString(font, "x", x + PW - 14, y + 6, 0xFFFF6677);
        int ry = y + 24;
        g.drawString(font, "Enabled", x + 8, ry + 4, 0xFFB8B8CC);
        g.drawString(font, popup.on.getAsBoolean() ? "On" : "Off", x + PW - 60, ry + 4, accent);
        ry += 18;
        g.drawString(font, "Keybind", x + 8, ry + 4, 0xFFB8B8CC);
        g.drawString(font, keyName(), x + PW - 60, ry + 4, accent);
        ry += 18;
        for (Options.Setting s : Options.of(popup.name)) {
            double value = Options.get(popup.name, s.name());
            g.drawString(font, s.name(), x + 8, ry + 4, 0xFFB8B8CC);
            g.drawString(font, format(s, value), x + PW - 46, ry + 4, 0xFFFFFFFF);
            g.fill(x + 90, ry + 7, x + PW - 52, ry + 9, 0xFF33334A);
            g.fill(x + 90, ry + 7, x + 90 + (int) ((value - s.min()) / (s.max() - s.min()) * (PW - 142)), ry + 9, accent);
            ry += 18;
        }
    }

    private void adjust(Options.Setting s, double mouseX) {
        double part = Math.max(0, Math.min(1, (mouseX - (width - PW) / 2.0 - 90) / (PW - 142)));
        double value = s.min() + Math.round(part * (s.max() - s.min()) / s.step()) * s.step();
        Options.values.put(popup.name + "." + s.name(), value);
        if (popup.name.equals("Kill Aura") && s.name().equals("Range")) client.range = value;
    }

    private void closePopup() {
        popup = null;
        binding = false;
        adjusting = null;
        Config.save(client);
    }

    private boolean popupClicked(double mouseX, double mouseY, int button) {
        int h = popupHeight(), x = (width - PW) / 2, y = (height - h) / 2;
        boolean outside = mouseX < x || mouseX >= x + PW || mouseY < y || mouseY >= y + h;
        if (button == 1 || outside || (mouseY < y + 20 && mouseX >= x + PW - 22)) {
            closePopup();
            return true;
        }
        int row = (int) Math.floor((mouseY - y - 24) / 18);
        if (row == 0) popup.click.run();
        if (row == 1) binding = true;
        List<Options.Setting> settings = Options.of(popup.name);
        if (row >= 2 && row - 2 < settings.size()) {
            Options.Setting s = settings.get(row - 2);
            if (s.name().equals("Colour") || (s.min() == 0 && s.max() == 1)) {
                Options.values.put(popup.name + "." + s.name(), (Options.get(popup.name, s.name()) + 1) % (s.max() + 1));
            } else {
                adjusting = s;
                adjust(s, mouseX);
            }
        }
        Config.save(client);
        return true;
    }

    /** Settings rows are buttons, not modules. */
    private boolean isModule(Row row) {
        return row.click != null && !row.name.equals("Accent Colour") && !row.name.equals("Menu Key")
                && !row.name.equals("Panic") && !row.name.equals("Reset Layout");
    }

    private void slide(double x, int[] pos) {
        double part = Math.max(0, Math.min(1, (x - pos[0] - 6) / (W - 12)));
        client.range = Math.round((1 + part * 5) * 10) / 10.0;
        Options.values.put("Kill Aura.Range", client.range);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (popup != null) return popupClicked(mouseX, mouseY, button);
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
        for (int c = CATEGORIES.length - 1; button <= 1 && c >= 0; c--) {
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
                } else if (button == 1) {
                    if (isModule(rows.get(i))) popup = rows.get(i);
                } else if (isModule(rows.get(i))) {
                    // Toggles on release, so holding can open settings instead
                    pressedRow = rows.get(i);
                    pressedAt = System.currentTimeMillis();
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
        if (popup != null) {
            if (adjusting != null) adjust(adjusting, mouseX);
            return true;
        }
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
        if (pressedRow != null) {
            pressedRow.click.run();
            pressedRow = null;
            Config.save(client);
        }
        adjusting = null;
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
        if (popup != null) {
            if (binding) {
                binding = false;
                MyClient.Module m = original();
                if (m != null) {
                    m.key.setKey(key == GLFW.GLFW_KEY_ESCAPE ? InputConstants.UNKNOWN : InputConstants.getKey(key, scan));
                    KeyMapping.resetMapping();
                    minecraft.options.save();
                } else {
                    Options.values.put(popup.name + ".key", key == GLFW.GLFW_KEY_ESCAPE ? -1.0 : key);
                }
                Config.save(client);
            } else if (key == GLFW.GLFW_KEY_ESCAPE) {
                closePopup();
            }
            return true;
        }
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
