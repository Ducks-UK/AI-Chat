package dev.example.duckgpt;

import java.util.regex.Pattern;

public final class ChatText {
    private static final Pattern FORMATTING = Pattern.compile("(?i)§[0-9A-FK-ORX]");
    private ChatText() {}

    public static String clean(String input) {
        if (input == null) return "";
        String noFormatting = FORMATTING.matcher(input).replaceAll("");
        StringBuilder out = new StringBuilder();
        noFormatting.codePoints().forEach(cp -> {
            // Keep printable Unicode text, whitespace and punctuation; remove controls,
            // surrogate code points, private-use/unassigned values and formatting marker.
            if (cp == 0x00A7 || Character.isISOControl(cp)
                    || !Character.isDefined(cp)
                    || (cp >= 0xD800 && cp <= 0xDFFF)) {
                return;
            }
            if (Character.getType(cp) == Character.FORMAT) return;
            out.appendCodePoint(cp);
        });
        String cleaned = out.toString().replaceAll("[\\t\\r\\n]+", " ")
                .replaceAll(" {2,}", " ").trim();
        int count = cleaned.codePointCount(0, cleaned.length());
        if (count > 256) {
            cleaned = cleaned.substring(0, cleaned.offsetByCodePoints(0, 256)).trim();
        }
        return cleaned;
    }
}
