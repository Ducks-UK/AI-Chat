
package dev.example.duckgpt;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class DuckGptClientStatus {
    private DuckGptClientStatus() {}

    static void log(String message) {
        Minecraft mc = Minecraft.getInstance();

        if (mc.player != null) {
            mc.execute(() -> mc.gui.hud.getChat().addMessage(
                    Component.literal("[DuckGPT] " + message)
            ));
        }
    }
}
