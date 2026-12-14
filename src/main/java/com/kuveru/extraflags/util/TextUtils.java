package com.kuveru.extraflags.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

public final class TextUtils {
    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private TextUtils() {}
    public static Component parse(String text) {
        return MINI.deserialize(text == null ? "" : text);
    }
    public static String replace(String text, String key, String value) {
        return text.replace("%" + key + "%", value == null ? "" : value);
    }
}
