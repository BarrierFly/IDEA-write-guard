package dev.local.writeguard;

import java.util.MissingResourceException;
import java.util.ResourceBundle;

/**
 * 轻量消息读取工具，避免引入额外的平台 API。
 */
public final class WriteConfirmationBundle {
    private static final String BUNDLE_NAME = "dev.local.writeguard.WriteConfirmationBundle";
    private static final ResourceBundle BUNDLE = ResourceBundle.getBundle(BUNDLE_NAME);

    private WriteConfirmationBundle() {
    }

    public static String message(String key, Object... args) {
        String text;
        try {
            text = BUNDLE.getString(key);
        } catch (MissingResourceException e) {
            return key;
        }
        for (int i = 0; i < args.length; i++) {
            text = text.replace("{" + i + "}", String.valueOf(args[i]));
        }
        return text;
    }
}
