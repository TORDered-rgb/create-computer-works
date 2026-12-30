package com.computerworks.blueprint;

public final class BlueprintText {
    public static final int NAME_LIMIT = 48;
    public static final int PIN_NAME_LIMIT = 32;

    private BlueprintText() {
    }

    public static String sanitize(String value, int maxLength) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder(Math.min(value.length(), maxLength));
        value.codePoints().forEach(codePoint -> {
            if (builder.length() >= maxLength) {
                return;
            }
            if (codePoint == '§' || codePoint < 32 || codePoint == 127) {
                return;
            }
            builder.appendCodePoint(codePoint);
        });
        return builder.toString().trim();
    }
}
