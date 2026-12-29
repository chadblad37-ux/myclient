package dev.myclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The client name at the top and the list of enabled hacks down the left side. */
class ArrayHud {
    static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        int accent = ClickGui.ACCENTS[Config.accent];

        String title = "Veltrix Client";
        int tw = mc.font.width(title);
        int tx = (g.guiWidth() - tw) / 2;
        g.fill(tx - 8, 2, tx + tw + 8, 16, 0xE00C0C16);
        g.fill(tx - 8, 16, tx + tw + 8, 17, accent);
        g.drawString(mc.font, title, tx, 5, 0xFFFFFFFF);

        if (mc.screen != null) return;
        List<String> on = new ArrayList<>();
        for (MyClient.Module m : MyClient.Module.values()) if (m.on) on.add(m.label);
        for (Cheat c : Cheat.values()) if (c.on) on.add(c.label);
        for (Visual v : Visual.values()) if (v.on) on.add(v.label);
        on.sort(Comparator.comparingInt((String s) -> mc.font.width(s)).reversed());

        int x = 2, y = 4, column = 0;
        for (String name : on) {
            if (y + 11 > g.guiHeight() - 44) {
                x += column + 6;
                y = 4;
                column = 0;
            }
            int w = mc.font.width(name) + 8;
            column = Math.max(column, w);
            g.fill(x, y, x + w, y + 11, 0xA00C0C16);
            g.fill(x, y, x + 2, y + 11, accent);
            g.drawString(mc.font, name, x + 5, y + 2, 0xFFFFFFFF);
            y += 11;
        }
    }
}
