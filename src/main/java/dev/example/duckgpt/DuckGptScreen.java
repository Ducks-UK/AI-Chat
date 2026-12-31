package dev.example.duckgpt;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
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
            DuckGptConfig.modelIndex = (DuckGptConfig.modelIndex + 1) % DuckGptConfig.MODELS.size();
            DuckGptConfig.save();
            button.setMessage(modelText());
        }).bounds(center - 150, y + 28, 300, 20).build();
        addRenderableWidget(modelButton);

        addRenderableWidget(Button.builder(Component.literal("Done"), button ->
                Minecraft.getInstance().setScreen(null))
                .bounds(center - 100, y + 100, 200, 20).build());
    }

    private Component toggleText() {
        return Component.literal("AI processing: " + (DuckGptConfig.enabled ? "ON" : "OFF"));
    }

    private Component modelText() {
        return Component.literal("Model: " + DuckGptConfig.modelId() + "  (click to cycle)");
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        int center = this.width / 2;
        int y = this.height / 4;
        graphics.drawCenteredString(this.font, this.title, center, y - 35, 0xFFFFFF);
        graphics.drawCenteredString(this.font,
                "Bridge: " + DuckGptConfig.endpoint, center, y + 62, 0xAAAAAA);
        graphics.drawCenteredString(this.font,
                "Status: " + DuckGptClient.status(), center, y + 76, 0xFFFF55);
        graphics.drawCenteredString(this.font,
                "Type /duckgpt in chat to reopen this screen.", center, this.height - 24, 0xAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
