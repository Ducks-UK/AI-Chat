
package dev.example.duckgpt;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class DuckGptScreen extends Screen {
    private Button toggleButton;
    private Button modelButton;

    public DuckGptScreen() {
        super(Component.literal("DuckGPT Chat Settings"));
    }

    @Override
    protected void init() {
        int center = this.width / 2;
        int y = this.height / 4;

        toggleButton = Button.builder(toggleText(), button -> {
            DuckGptConfig.enabled = !DuckGptConfig.enabled;
            DuckGptConfig.save();
            button.setMessage(toggleText());
        }).bounds(center - 150, y, 300, 20).build();

        addRenderableWidget(toggleButton);

        modelButton = Button.builder(modelText(), button -> {
            DuckGptConfig.modelIndex =
                    (DuckGptConfig.modelIndex + 1) % DuckGptConfig.MODELS.size();
            DuckGptConfig.save();
            button.setMessage(modelText());
        }).bounds(center - 150, y + 28, 300, 20).build();

        addRenderableWidget(modelButton);

        addRenderableWidget(Button.builder(
                Component.literal("Done"),
                button -> Minecraft.getInstance().gui.setScreen(null)
        ).bounds(center - 100, y + 100, 200, 20).build());
    }

    private Component toggleText() {
        return Component.literal(
                "AI processing: " + (DuckGptConfig.enabled ? "ON" : "OFF")
        );
    }

    private Component modelText() {
        return Component.literal(
                "Model: " + DuckGptConfig.modelId() + " (click to cycle)"
        );
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        int center = this.width / 2;
        int y = this.height / 4;

        graphics.centeredText(this.font, this.title, center, y - 35, 0xFFFFFFFF);
        graphics.centeredText(
                this.font,
                "Bridge: " + DuckGptConfig.endpoint,
                center,
                y + 62,
                0xFFAAAAAA
        );
        graphics.centeredText(
                this.font,
                "Status: " + DuckGptClient.status(),
                center,
                y + 76,
                0xFFFFFF55
        );
        graphics.centeredText(
                this.font,
                "Type /duckgpt in chat to reopen this screen.",
                center,
                this.height - 24,
                0xFFAAAAAA
        );
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
