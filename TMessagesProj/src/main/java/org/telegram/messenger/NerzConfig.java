package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Stores Nerzgram preferences. SharedPreferences are obtained lazily so loading this class
 * before ApplicationLoader has initialized its context cannot crash application startup.
 */
public final class NerzConfig {
    private static final String PREFERENCES_NAME = "nerzconfig";
    private static volatile SharedPreferences prefs;

    public static volatile boolean ghostMode = true;
    public static volatile boolean hideOnline = true;
    public static volatile boolean hideReadMessages = true;
    public static volatile boolean hideStoryViews = true;
    public static volatile boolean hideChannelViews = true;
    public static volatile boolean hideTyping = true;
    public static volatile boolean bulldozerEnabled = true;
    public static volatile boolean profileBlurAvatar = true;
    public static volatile boolean profileCustomBadge = true;

    private NerzConfig() {
    }

    private static SharedPreferences getPreferences() {
        SharedPreferences localPrefs = prefs;
        if (localPrefs == null) {
            synchronized (NerzConfig.class) {
                localPrefs = prefs;
                if (localPrefs == null) {
                    Context context = ApplicationLoader.applicationContext;
                    if (context == null) {
                        throw new IllegalStateException("Application context is not initialized");
                    }
                    localPrefs = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
                    prefs = localPrefs;
                }
            }
        }
        return localPrefs;
    }

    public static void toggle(String key, boolean value) {
        getPreferences().edit().putBoolean(key, value).apply();
        reload();
    }

    public static void reload() {
        Context context = ApplicationLoader.applicationContext;
        if (context == null) {
            return;
        }
        SharedPreferences preferences = getPreferences();
        ghostMode = preferences.getBoolean("ghostMode", true);
        hideOnline = preferences.getBoolean("hideOnline", true);
        hideReadMessages = preferences.getBoolean("hideReadMessages", true);
        hideStoryViews = preferences.getBoolean("hideStoryViews", true);
        hideChannelViews = preferences.getBoolean("hideChannelViews", true);
        hideTyping = preferences.getBoolean("hideTyping", true);
        bulldozerEnabled = preferences.getBoolean("bulldozerEnabled", true);
        profileBlurAvatar = preferences.getBoolean("profileBlurAvatar", true);
        profileCustomBadge = preferences.getBoolean("profileCustomBadge", true);
    }
}
