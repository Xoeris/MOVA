package com.xoeris.android.app.mova.activity;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.content.Intent;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.SeekBar;

import androidx.activity.OnBackPressedCallback;

import com.google.android.material.switchmaterial.SwitchMaterial;
import com.xoeris.android.app.mova.R;
import com.xoeris.android.app.mova.manager.ThemeManager;

import xime.haptic.HapticEngine;
import xime.haptic.HapticRuntime;
import xime.ui.activity.Activity;
import xime.ui.layout.BlurLayout;
import xime.ui.menu.FooterMenu;
import xime.ui.menu.HeaderMenu;

public abstract class BaseActivity extends Activity {
    private static BaseActivity activeActivity;
    protected HapticEngine engineHaptic;
    protected ThemeManager themeManager;

    // Runtime palette, refreshed on every layout pass so a theme change is picked up instantly.
    protected int primaryColor;
    protected int onPrimaryColor;
    protected int surfaceColor;
    protected int cardColor;
    protected int onSurfaceColor;
    protected int onBackgroundColor;
    protected int textSecondaryColor;
    protected int outlineColor;

    /** Cached state so repeated layout passes stay idempotent. */
    private Boolean mAppliedLightSystemBars;
    private int mAppliedRootBackground = Integer.MIN_VALUE;

    public static BaseActivity getActiveActivity() {
        return activeActivity;
    }

    /** Keeps a view's scroll position reflected by the shared HeaderMenu when available. */
    public void updateHeaderScroll(int scrollY) {
        HeaderMenu headerMenu = findViewById(R.id.headerMenu);
        if (headerMenu != null) headerMenu.updateScroll(scrollY);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        this.themeManager = ThemeManager.getInstance(this);
        this.themeManager.applyTheme();
        updateColors();
        setStatusBarColor(0);
        setNavigationBarColor(0);
        super.onCreate(savedInstanceState);

        this.engineHaptic = new HapticEngine(this);
        HapticRuntime.getInstance(this).setEnabled(true);

        getWindow().getDecorView().getViewTreeObserver().addOnGlobalLayoutListener(this::applyDynamicColors);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
                setEnabled(true);
            }
        });
    }

    // ---------------------------------------------------------------------
    // Content view hooks — re-tint as soon as the tree is available.
    // ---------------------------------------------------------------------

    @Override
    public void setContentView(int layoutResID) {
        super.setContentView(layoutResID);
        applyDynamicColors();
    }

    @Override
    public void setContentView(View view) {
        super.setContentView(view);
        applyDynamicColors();
    }

    @Override
    public void setContentView(View view, ViewGroup.LayoutParams params) {
        super.setContentView(view, params);
        applyDynamicColors();
    }

    // ---------------------------------------------------------------------
    // Dynamic theming
    // ---------------------------------------------------------------------

    /** Resolves the runtime palette from the currently active day/night configuration. */
    private void updateColors() {
        this.primaryColor = this.themeManager.getPrimaryColor();
        this.onPrimaryColor = this.themeManager.getOnPrimaryColor();
        this.surfaceColor = this.themeManager.getSurfaceColor(this);
        this.cardColor = this.themeManager.getCardColor(this);
        this.onSurfaceColor = this.themeManager.getOnSurfaceColor(this);
        this.onBackgroundColor = this.themeManager.getOnBackgroundColor(this);
        this.textSecondaryColor = this.themeManager.getTextSecondaryColor(this);
        this.outlineColor = this.themeManager.getOutlineColor(this);
    }

    /**
     * Re-applies the theme across the view tree. Called on every content view change, on resume
     * and after each layout pass — the same "re-tint on demand" strategy Musify uses.
     */
    public void applyDynamicColors() {
        updateColors();
        applyStatusBarColors();
        applyRootBackground();
        applyHeaderColors();
        applySwitchColors();
        applyCheckBoxColors();
        applyEditTextColors();
        applySeekBarColors();
        applyBottomNavigationColors();
    }

    /**
     * Light surfaces need dark system bar icons, dark surfaces need light ones.
     *
     * <p>The last applied value is cached so repeated layout passes never push the same
     * appearance back into the window and trigger another layout pass.
     */
    private void applyStatusBarColors() {
        boolean lightBars = useLightSystemBars();
        if (mAppliedLightSystemBars != null && mAppliedLightSystemBars == lightBars) {
            return;
        }
        mAppliedLightSystemBars = lightBars;
        setSystemBarsAppearance(lightBars);
    }

    /**
     * @return true when the system bar icons should be dark (light surface behind them).
     * Screens that are always dark — the camera scanner — override this.
     */
    protected boolean useLightSystemBars() {
        return !this.themeManager.isDarkMode(this);
    }

    /**
     * Paints the window background with the themed background colour so the translucent window
     * never shows a stale dark surface in light mode.
     */
    private void applyRootBackground() {
        int background = this.themeManager.getBackgroundColor(this);
        if (background == mAppliedRootBackground) {
            return;
        }
        mAppliedRootBackground = background;
        View content = findViewById(android.R.id.content);
        if (content != null) {
            content.setBackgroundColor(background);
        }
        View mainRoot = findViewById(R.id.mainRoot);
        if (mainRoot != null) {
            mainRoot.setBackgroundColor(background);
        }
    }

    private void applyHeaderColors() {
        HeaderMenu headerMenu = findViewById(R.id.headerMenu);
        if (headerMenu != null) {
            headerMenu.setTitleColor(this.onBackgroundColor);
        }
    }

    private void applySwitchColors() {
        applySwitchColorsToViewGroup((ViewGroup) findViewById(android.R.id.content));
    }

    private void applySwitchColorsToViewGroup(ViewGroup viewGroup) {
        if (viewGroup == null) return;
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View child = viewGroup.getChildAt(i);
            if (child instanceof SwitchMaterial) {
                SwitchMaterial switchMaterial = (SwitchMaterial) child;
                switchMaterial.setThumbTintList(ColorStateList.valueOf(this.primaryColor));
                switchMaterial.setTrackTintList(ColorStateList.valueOf(this.surfaceColor));
                switchMaterial.setTextColor(this.onSurfaceColor);
            } else if (child instanceof ViewGroup) {
                applySwitchColorsToViewGroup((ViewGroup) child);
            }
        }
    }

    private void applyCheckBoxColors() {
        applyCheckBoxColorsToViewGroup((ViewGroup) findViewById(android.R.id.content));
    }

    private void applyCheckBoxColorsToViewGroup(ViewGroup viewGroup) {
        if (viewGroup == null) return;
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View child = viewGroup.getChildAt(i);
            if (child instanceof CheckBox && !child.getClass().getSimpleName().contains("Chip")) {
                CheckBox checkBox = (CheckBox) child;
                checkBox.setButtonTintList(ColorStateList.valueOf(this.primaryColor));
                checkBox.setTextColor(this.onSurfaceColor);
            } else if (child instanceof RadioButton) {
                RadioButton radioButton = (RadioButton) child;
                radioButton.setButtonTintList(ColorStateList.valueOf(this.primaryColor));
                radioButton.setTextColor(this.onSurfaceColor);
            } else if (child instanceof ViewGroup) {
                applyCheckBoxColorsToViewGroup((ViewGroup) child);
            }
        }
    }

    private void applyEditTextColors() {
        applyEditTextColorsToViewGroup((ViewGroup) findViewById(android.R.id.content));
    }

    private void applyEditTextColorsToViewGroup(ViewGroup viewGroup) {
        if (viewGroup == null) return;
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View child = viewGroup.getChildAt(i);
            if (child instanceof EditText) {
                EditText editText = (EditText) child;
                editText.setTextColor(this.onSurfaceColor);
                editText.setHintTextColor(this.textSecondaryColor);
                editText.setBackgroundTintList(ColorStateList.valueOf(this.primaryColor));
            } else if (child instanceof ViewGroup) {
                applyEditTextColorsToViewGroup((ViewGroup) child);
            }
        }
    }

    private void applySeekBarColors() {
        applySeekBarColorsToViewGroup((ViewGroup) findViewById(android.R.id.content));
    }

    private void applySeekBarColorsToViewGroup(ViewGroup viewGroup) {
        if (viewGroup == null) return;
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View child = viewGroup.getChildAt(i);
            if (child instanceof SeekBar) {
                SeekBar seekBar = (SeekBar) child;
                seekBar.setProgressTintList(ColorStateList.valueOf(this.primaryColor));
                seekBar.setThumbTintList(ColorStateList.valueOf(this.primaryColor));
                seekBar.setProgressBackgroundTintList(ColorStateList.valueOf(this.surfaceColor));
            } else if (child instanceof ViewGroup) {
                applySeekBarColorsToViewGroup((ViewGroup) child);
            }
        }
    }

    /**
     * Accent buttons carry their own brand colours (see the viewports), so nothing is tinted
     * here — the viewports resolve their colours from the theme when they are built.
     */
    private void applyBottomNavigationColors() {
        FooterMenu bottomNav = findViewById(R.id.footerMenu);
        if (bottomNav != null) {
            bottomNav.setBackgroundColor(0);
        }
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    public int getPrimaryColor() { return this.primaryColor; }
    public int getOnPrimaryColor() { return this.onPrimaryColor; }
    public int getSurfaceColor() { return this.surfaceColor; }
    public int getCardColor() { return this.cardColor; }
    public int getOnSurfaceColor() { return this.onSurfaceColor; }

    public void setupAllBlurViews(ViewGroup root, View blurTarget) {
        if (root == null || blurTarget == null) return;
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (child instanceof BlurLayout) {
                ((BlurLayout) child).setBlurRootView(blurTarget);
                ((BlurLayout) child).refreshImmediately();
            }
            if (child instanceof ViewGroup) {
                setupAllBlurViews((ViewGroup) child, blurTarget);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        activeActivity = this;
        applyDynamicColors();
        View activityRoot = findViewById(android.R.id.content);
        if (activityRoot != null) {
            activityRoot.postDelayed(this::applyDynamicColors, 100L);
            activityRoot.postDelayed(this::applyDynamicColors, 500L);
        }
        if (activityRoot instanceof ViewGroup) {
            setupAllBlurViews((ViewGroup) activityRoot, activityRoot);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (activeActivity == this) {
            activeActivity = null;
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN
                && event.getKeyCode() == KeyEvent.KEYCODE_R
                && event.getRepeatCount() == 0) {
            Intent launchIntent = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(launchIntent);
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }
}
