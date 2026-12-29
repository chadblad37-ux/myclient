package dev.myclient;

import net.minecraft.client.Minecraft;

/** Hacks run in a world you host, on a server where you are an operator, or on one that has opted in with a
 * displayed scoreboard objective called veltrix_allowed. */
class Gate {
    static boolean allowed(Minecraft mc) {
        return mc.hasSingleplayerServer() || (mc.player != null && mc.player.hasPermissions(2))
                || (mc.level != null && mc.level.getScoreboard().getObjective("veltrix_allowed") != null);
    }
}
