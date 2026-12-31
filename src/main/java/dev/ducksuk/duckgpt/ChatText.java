package dev.ducksuk.duckgpt;

final class ChatText {
    private ChatText() {}

    static String clean(String input) {
        if (input == null) return "";

        // Strip Minecraft formatting pairs, control characters and edge whitespace.
        String value = input.replaceAll("(?i)\\u00A7[0-9A-FK-OR]", "");
        StringBuilder cleaned = new StringBuilder(value.length());
        value.codePoints().filter(codePoint -> !Character.isISOControl(codePoint))
                .forEach(cleaned::appendCodePoint);
        value = cleaned.toString().trim();
        value = value.replaceFirst("^[\\s:;,\\-–—]+", "").trim();

        // Minecraft player chat is limited; truncate on a character boundary.
        if (value.length() > 256) value = value.substring(0, 256);
        return value;
    }
}
