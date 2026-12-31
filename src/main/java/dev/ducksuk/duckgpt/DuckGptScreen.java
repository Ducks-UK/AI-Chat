package dev.ducksuk.duckgpt;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public final class DuckGptScreen extends Screen {
    private TextFieldWidget apiKeyField;
    private TextFieldWidget modelField;
    private ButtonWidget enabledButton;

    public DuckGptScreen() {
        super(Text.literal("DuckGPT Settings"));
    }

    @Override
    protected void init() {
        DuckGptConfig config = DuckGptConfig.get();
        int left = this.width / 2 - 150;
        int top = this.height / 4;

        apiKeyField = new TextFieldWidget(
                this.textRenderer, left, top + 34, 300, 20,
                Text.literal("Gemini API key"));
        apiKeyField.setMaxLength(300);
        apiKeyField.setText(config.apiKey);
        apiKeyField.setPlaceholder(Text.literal("Paste your Google AI Studio API key"));
        // Mask the value while it is being edited.
        apiKeyField.addFormatter((value, firstCharacterIndex) ->
                Text.literal("•".repeat(value.length())).asOrderedText());
        this.addDrawableChild(apiKeyField);

        modelField = new TextFieldWidget(
                this.textRenderer, left, top + 82, 300, 20,
                Text.literal("Gemini model ID"));
        modelField.setMaxLength(100);
        modelField.setText(config.model);
        modelField.setPlaceholder(Text.literal("gemini-3.8-flash"));
        this.addDrawableChild(modelField);

        enabledButton = ButtonWidget.builder(enabledText(), button -> {
            config.enabled = !config.enabled;
            button.setMessage(enabledText());
        }).dimensions(left, top + 118, 145, 20).build();
        this.addDrawableChild(enabledButton);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Save & Close"), button -> {
            saveAndClose();
        }).dimensions(left + 155, top + 118, 145, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), button -> {
            DuckGptConfig.load();
            this.client.setScreen(null);
        }).dimensions(left, top + 148, 300, 20).build());

        this.setInitialFocus(apiKeyField);
    }

    private Text enabledText() {
        return Text.literal("AI processing: "
                + (DuckGptConfig.get().enabled ? "ON" : "OFF"));
    }

    private void saveAndClose() {
        DuckGptConfig config = DuckGptConfig.get();
        config.apiKey = apiKeyField.getText().trim();
        String model = modelField.getText().trim();
        config.model = model.isBlank() ? "gemini-3.8-flash" : model;
        DuckGptConfig.save();
        DuckGptClient.LOGGER.info("DuckGPT settings saved (API key not logged).");
        this.client.setScreen(null);
    }

    @Override
    public void close() {
        saveAndClose();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        int left = this.width / 2 - 150;
        int top = this.height / 4;
        context.drawTextWithShadow(this.textRenderer, Text.literal("Gemini API key (hidden while typing)"),
                left, top + 21, 0xFFFFFFFF);
        context.drawTextWithShadow(this.textRenderer, Text.literal("Model ID"),
                left, top + 69, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Mention your Minecraft username in chat to ask DuckGPT."),
                this.width / 2, top - 12, 0xFFAAAAAA);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Status: " + DuckGptClient.status()),
                this.width / 2, top + 180, 0xFFFFFF55);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("No browser, Node.js or local bridge is needed."),
                this.width / 2, top + 195, 0xFFAAAAAA);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
