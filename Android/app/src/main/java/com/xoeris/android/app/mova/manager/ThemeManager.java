package com.xoeris.android.app.mova.manager;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;

import com.xoeris.android.app.mova.R;

/**
 * Single source of truth for the MOVA appearance.
 *
 * <p>Mirrors the architecture used by Musify: the user picks Light / Dark / Follow System, the
 * choice is persisted in {@link #PREFS_NAME}, and {@link #applyTheme()} pushes it into
 * {@link AppCompatDelegate} so every Activity recreates against the matching resource
 * configuration ({@code values/} vs {@code values-night/}).
 *
 * <p>On top of that this manager also resolves the runtime palette used by the programmatically
 * built viewports, and keeps the shared XIME theme manager in sync so the glass/blur widgets
 * render in the matching style.
 */
public class ThemeManager {

    public static final int THEME_LIGHT = 0;
    public static final int THEME_DARK = 1;
    public static final int THEME_SYSTEM = 2;

    private static final String PREFS_NAME = "mova_theme_prefs";
    private static final String KEY_THEME_MODE = "theme_mode";

    /** Legacy key written by the old settings dropdown that never applied the theme. */
    private static final String LEGACY_PREFS_NAME = "com.xoeris.android.app.mova_preferences";
    private static final String LEGACY_KEY_THEME = "pref_theme";

    private static final int PRIMARY_COLOR = Color.parseColor("#38BDF8");

    private static ThemeManager instance;
    private final Context context;
    private final SharedPreferences prefs;

    private ThemeManager(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static ThemeManager getInstance(Context context) {
        if (instance == null) instance = new ThemeManager(context);
        return instance;
    }

    // ---------------------------------------------------------------------
    // Mode
    // ---------------------------------------------------------------------

    /**
     * @return {@link #THEME_LIGHT}, {@link #THEME_DARK} or {@link #THEME_SYSTEM}.
     */
    public int getThemeMode() {
        if (!prefs.contains(KEY_THEME_MODE)) {
            migrateLegacyThemeMode();
        }
        return prefs.getInt(KEY_THEME_MODE, THEME_SYSTEM);
    }

    public void setThemeMode(int mode) {
        if (mode != THEME_LIGHT && mode != THEME_DARK && mode != THEME_SYSTEM) {
            mode = THEME_SYSTEM;
        }
        prefs.edit().putInt(KEY_THEME_MODE, mode).apply();
    }

    /**
     * Applies the stored mode to the whole process and mirrors it into the shared XIME theme
     * manager so the glass widgets (BlurLayout / HeaderMenu) render in the matching style.
     */
    public void applyTheme() {
        int mode = getThemeMode();
        switch (mode) {
            case THEME_LIGHT:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                break;
            case THEME_DARK:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                break;
            default:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                break;
        }
        syncFrameworkTheme(mode);
    }

    /**
     * Pushes the forced mode into {@code xime.core.theme.ThemeManager}. When following the
     * system the forced mode is cleared so the framework manager keeps tracking the system
     * night-mode configuration on its own.
     */
    private void syncFrameworkTheme(int mode) {
        try {
            // Fully qualified: this class shares its simple name with the framework manager.
            xime.core.theme.ThemeManager.init(context);
            if (mode == THEME_LIGHT) {
                xime.core.theme.ThemeManager.get().setForceMode(xime.core.theme.ThemeManager.Mode.LIGHT);
            } else if (mode == THEME_DARK) {
                xime.core.theme.ThemeManager.get().setForceMode(xime.core.theme.ThemeManager.Mode.DARK);
            } else {
                xime.core.theme.ThemeManager.get().clearForceMode();
            }
        } catch (Exception ignored) {
            // The XIME theme manager is optional — the app degrades to raw uiMode reads.
        }
    }

    /**
     * @return true when the resolved appearance is the dark one.
     */
    public boolean isDarkMode(Context ctx) {
        int mode = getThemeMode();
        if (mode != THEME_SYSTEM) return mode == THEME_DARK;
        Context resolveCtx = ctx != null ? ctx : context;
        return (resolveCtx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    // ---------------------------------------------------------------------
    // Palette
    // ---------------------------------------------------------------------

    public int getPrimaryColor() {
        return PRIMARY_COLOR;
    }

    public int getOnPrimaryColor() {
        return Color.BLACK;
    }

    public int getSurfaceColor(Context ctx) {
        return color(ctx, R.color.mova_surface);
    }

    public int getBackgroundColor(Context ctx) {
        return color(ctx, R.color.mova_background);
    }

    public int getCardColor(Context ctx) {
        return color(ctx, R.color.mova_card);
    }

    public int getCardHighColor(Context ctx) {
        return color(ctx, R.color.mova_card_high);
    }

    public int getOnSurfaceColor(Context ctx) {
        return color(ctx, R.color.mova_text_primary);
    }

    public int getOnBackgroundColor(Context ctx) {
        return color(ctx, R.color.mova_text_primary);
    }

    public int getTextSecondaryColor(Context ctx) {
        return color(ctx, R.color.mova_text_secondary);
    }

    public int getTextTertiaryColor(Context ctx) {
        return color(ctx, R.color.mova_text_tertiary);
    }

    public int getTextDisabledColor(Context ctx) {
        return color(ctx, R.color.mova_text_disabled);
    }

    public int getAccentSecondaryColor(Context ctx) {
        return color(ctx, R.color.mova_accent_secondary);
    }

    public int getTrackSurfaceColor(Context ctx) {
        return color(ctx, R.color.mova_track_surface);
    }

    public int getOutlineColor(Context ctx) {
        return color(ctx, R.color.mova_outline);
    }

    public int getDividerColor(Context ctx) {
        return color(ctx, R.color.mova_divider);
    }

    public int getGlassTint(Context ctx) {
        return color(ctx, R.color.mova_glass_tint);
    }

    public int getStrongGlassTint(Context ctx) {
        return color(ctx, R.color.mova_glass_tint_strong);
    }

    public int getGlassBorderColor(Context ctx) {
        return color(ctx, R.color.mova_glass_border);
    }

    public int getScrimColor(Context ctx) {
        return color(ctx, R.color.mova_scrim);
    }

    /**
     * Resolves a palette resource against the supplied context so the value follows the
     * currently active day/night resource configuration.
     */
    private int color(Context ctx, int resId) {
        Context resolveCtx = ctx != null ? ctx : context;
        return ContextCompat.getColor(resolveCtx, resId);
    }

    // ---------------------------------------------------------------------
    // Migration
    // ---------------------------------------------------------------------

    /**
     * The previous settings screen stored a {@code pref_theme} string but never applied it, so
     * the effective appearance was always "whatever the manager defaulted to". The stored value
     * is adopted here (once) so a user who already picked a theme does not silently lose it.
     */
    private void migrateLegacyThemeMode() {
        int mode = THEME_SYSTEM;
        try {
            SharedPreferences legacy = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE);
            String legacyValue = legacy.getString(LEGACY_KEY_THEME, null);
            if (legacyValue != null) {
                switch (legacyValue) {
                    case "light":
                        mode = THEME_LIGHT;
                        break;
                    case "dark":
                        mode = THEME_DARK;
                        break;
                    default:
                        mode = THEME_SYSTEM;
                        break;
                }
                legacy.edit().remove(LEGACY_KEY_THEME).apply();
            }
        } catch (Exception ignored) {
            // Fall back to the system default.
        }
        prefs.edit().putInt(KEY_THEME_MODE, mode).apply();
    }
}
