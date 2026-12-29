package dev.myclient;

import net.minecraft.client.Minecraft;

/** Hacks run in a world you host, or on a server where you are an operator. */
class Gate {
    static boolean allowed(Minecraft mc) {
        return mc.hasSingleplayerServer() || (mc.player != null && mc.player.hasPermissions(2));
    }
}
