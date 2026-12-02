package com.xoeris.android.app.mova.fragment;

import android.app.Activity;
import android.content.Intent;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import xime.ui.manager.BlurManager;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import com.xoeris.android.app.mova.R;
import com.xoeris.android.app.mova.BuildConfig;
import com.xoeris.android.app.mova.activity.AccountManagementActivity;
import com.xoeris.android.app.mova.manager.ThemeManager;
import com.xoeris.android.app.mova.worker.MoodReminderWorker;
import java.util.concurrent.TimeUnit;
import xime.haptic.HapticEngine;
import xime.ui.common.Dropdown;
import xime.ui.common.Switch;

public class SettingsFragment extends Fragment {

    private HapticEngine hapticEngine;
    private ThemeManager themeManager;
    private Switch switchHaptic;
    private Dropdown dropdownLanguage;
    private Dropdown dropdownTheme, dropdownBlurStyle;
    private xime.ui.view.TextView textBlurStyle;
    private BlurManager blurManager;
    private Switch switchDisableBlur;
    private Dropdown dropdownMood;
    private SharedPreferences prefs;

    private static final String WORK_NAME_MOOD_REMINDER = "mood_reminder_work";

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings_mova, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        hapticEngine = new HapticEngine(requireContext());
        themeManager = ThemeManager.getInstance(requireContext());
        prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(requireContext());

        switchHaptic = view.findViewById(R.id.switch_haptic);
        dropdownLanguage = view.findViewById(R.id.dropdown_language);
        dropdownTheme = view.findViewById(R.id.dropdown_theme);
        switchDisableBlur = view.findViewById(R.id.switch_disable_blur);
        textBlurStyle = view.findViewById(R.id.text_blur_style);
        dropdownMood = view.findViewById(R.id.dropdown_mood);
        dropdownBlurStyle = view.findViewById(R.id.dropdown_blur_style);

        xime.ui.view.TextView versionView = view.findViewById(R.id.text_app_version);
        if (versionView != null) {
            versionView.setText(getString(R.string.app_version_format, BuildConfig.VERSION_NAME));
        }

        View cardAccountManagement = view.findViewById(R.id.card_account_management);
        if (cardAccountManagement != null) {
            cardAccountManagement.setOnClickListener(v -> {
                hapticEngine.triggerClick();
                Intent intent = new Intent(requireContext(), AccountManagementActivity.class);
                startActivity(intent);
            });
        }

        loadSettings();
        setupListeners();
    }

    private void loadSettings() {
        switchHaptic.setChecked(prefs.getBoolean("pref_haptic", true));
        
        final String[] langCodes = {"", "en", "ar", "de", "es", "fr", "hi", "in", "it", "ja", "ko", "pt", "ru", "zh-CN"};
        String[] langOptions = {"System Auto", "English", "العربية (Arabic)", "Deutsch (German)", "Español (Spanish)", "Français (French)", "हिन्दी (Hindi)", "Bahasa Indonesia (Indonesian)", "Italiano (Italian)", "日本語 (Japanese)", "한국어 (Korean)", "Português (Portuguese)", "Русский (Russian)", "中文 (Chinese)"};
        dropdownLanguage.setItems(langOptions);
        String currentLang = prefs.getString("pref_language", "");
        int langSel = 0;
        for (int i = 0; i < langCodes.length; i++) {
            if (langCodes[i].equals(currentLang)) {
                langSel = i;
                break;
            }
        }
        dropdownLanguage.setSelection(langSel);
        
        String[] themeOptions = {
            getString(R.string.theme_system_auto),
            getString(R.string.theme_dark_night),
            getString(R.string.theme_light_day)
        };
        dropdownTheme.setItems(themeOptions);
        dropdownTheme.setSelection(themeSelectionFor(themeManager.getThemeMode()));

        String[] moodOptions = {
            getString(R.string.mood_reminder_none),
            getString(R.string.mood_reminder_hourly),
            getString(R.string.mood_reminder_daily)
        };
        dropdownMood.setItems(moodOptions);
        String currentMood = prefs.getString("pref_mood_reminder", "None");
        int moodSel = 0;
        if (currentMood.equals("Hourly")) moodSel = 1;
        else if (currentMood.equals("Daily")) moodSel = 2;
        dropdownMood.setSelection(moodSel);
        
        blurManager = new BlurManager(requireContext());
        if (switchDisableBlur != null) {
            switchDisableBlur.setChecked(blurManager.isBlurDisabled());
        }

        // Blur version is always Legacy (version selector removed); style stays user-configurable
        blurManager.setBlurVersion(BlurManager.VERSION_LEGACY);
        if (dropdownBlurStyle != null) {
            updateBlurStyleDropdown();
            updateBlurDropdownsState(blurManager.isBlurDisabled());
        }
    }

    private void updateBlurDropdownsState(boolean isBlurDisabled) {
        boolean enabled = !isBlurDisabled;
        if (dropdownBlurStyle != null) dropdownBlurStyle.setEnabled(enabled);
        if (textBlurStyle != null) textBlurStyle.setAlpha(enabled ? 1.0f : 0.4f);
    }

    /** Maps a dropdown position onto the {@link ThemeManager} mode it represents. */
    private static int themeModeFor(int position) {
        if (position == 1) return ThemeManager.THEME_DARK;
        if (position == 2) return ThemeManager.THEME_LIGHT;
        return ThemeManager.THEME_SYSTEM;
    }

    /** Maps a {@link ThemeManager} mode back onto its dropdown position. */
    private static int themeSelectionFor(int mode) {
        if (mode == ThemeManager.THEME_DARK) return 1;
        if (mode == ThemeManager.THEME_LIGHT) return 2;
        return 0;
    }

    /** Legacy string representation kept in the default preferences for backwards compatibility. */
    private static String legacyThemeValue(int mode) {
        if (mode == ThemeManager.THEME_DARK) return "dark";
        if (mode == ThemeManager.THEME_LIGHT) return "light";
        return "auto";
    }

    private void setupListeners() {
        switchHaptic.setOnCheckedChangeListener((v, isChecked) -> {
            prefs.edit().putBoolean("pref_haptic", isChecked).apply();
            if (isChecked) hapticEngine.triggerClick();
        });

        final String[] langCodes = {"", "en", "ar", "de", "es", "fr", "hi", "in", "it", "ja", "ko", "pt", "ru", "zh-CN"};
        dropdownLanguage.setOnItemSelectedListener((position, item) -> {
            String selectedCode = langCodes[position];
            prefs.edit().putString("pref_language", selectedCode).apply();
            hapticEngine.triggerClick();
            
            LocaleListCompat appLocale = selectedCode.isEmpty() ? LocaleListCompat.getEmptyLocaleList() : LocaleListCompat.forLanguageTags(selectedCode);
            AppCompatDelegate.setApplicationLocales(appLocale);
        });

        dropdownTheme.setOnItemSelectedListener((position, item) -> {
            int mode = themeModeFor(position);
            if (mode == themeManager.getThemeMode()) return;
            themeManager.setThemeMode(mode);
            themeManager.applyTheme();
            // Keep the legacy key in sync so nothing else in the app reads a stale value.
            prefs.edit().putString("pref_theme", legacyThemeValue(mode)).apply();
            hapticEngine.triggerClick();
            Activity activity = getActivity();
            if (activity != null && !activity.isFinishing()) {
                activity.recreate();
            }
        });

        if (switchDisableBlur != null) {
            switchDisableBlur.setOnCheckedChangeListener((v, isChecked) -> {
                blurManager.setBlurDisabled(isChecked);
                updateBlurDropdownsState(isChecked);
                if (getActivity() != null && getActivity().getWindow() != null) {
                    getActivity().getWindow().getDecorView().invalidate();
                }
            });
        }

        dropdownMood.setOnItemSelectedListener((position, item) -> {
            String val = "None";
            if (position == 1) val = "Hourly";
            else if (position == 2) val = "Daily";
            prefs.edit().putString("pref_mood_reminder", val).apply();
            updateMoodReminderSchedule(val);
            hapticEngine.triggerClick();
        });
        
        if (dropdownBlurStyle != null) {
            dropdownBlurStyle.setOnItemSelectedListener((position, item) -> {
                boolean isAdaptive = blurManager.isAdaptive();
                String newStyle = isAdaptive ? (position == 1 ? "aura" : "obscura") : (position == 1 ? "crystal" : "glass");
                if (!newStyle.equals(blurManager.getBlurStyle())) {
                    blurManager.setBlurStyle(newStyle);
                    if (getActivity() != null) getActivity().recreate();
                }
            });
        }
    }

    private void updateBlurStyleDropdown() {
        if (dropdownBlurStyle == null) return;
        boolean isAdaptive = blurManager.isAdaptive();
        String[] styleOptions = isAdaptive ? new String[]{"Obscura", "Aura"} : new String[]{"Glass", "Crystal"};
        dropdownBlurStyle.setItems(styleOptions);
        
        String currentStyle = blurManager.getBlurStyle();
        int sel = 0;
        if (isAdaptive && "aura".equals(currentStyle)) sel = 1;
        if (!isAdaptive && "crystal".equals(currentStyle)) sel = 1;
        dropdownBlurStyle.setSelection(sel);
    }

    private void updateMoodReminderSchedule(String interval) {
        WorkManager workManager = WorkManager.getInstance(requireContext());
        if (interval.equals("None")) {
            workManager.cancelUniqueWork(WORK_NAME_MOOD_REMINDER);
        } else {
            long repeatInterval = interval.equals("Hourly") ? 1 : 24;
            TimeUnit timeUnit = TimeUnit.HOURS;
            
            PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(MoodReminderWorker.class, repeatInterval, timeUnit)
                    .build();
            
            workManager.enqueueUniquePeriodicWork(
                    WORK_NAME_MOOD_REMINDER,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request
            );
        }
    }
}
