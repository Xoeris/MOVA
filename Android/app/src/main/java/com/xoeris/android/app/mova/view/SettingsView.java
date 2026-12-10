package com.xoeris.android.app.mova.view;

import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import xime.ui.view.TextView;
import xime.ui.layout.NestedScrollView;
import xime.ui.layout.ReflectLayout;
import com.google.android.material.button.MaterialButton;
import com.xoeris.android.app.mova.manager.ThemeManager;
import com.xoeris.android.app.mova.activity.BaseActivity;
import xime.haptic.HapticEngine;
import xime.ui.layout.BlurLayout;
import xime.ui.dialog.Dialog;

public class SettingsView extends FrameLayout {

    private final BaseActivity activity;
    private final ThemeManager themeManager;
    private final HapticEngine hapticEngine;

    public SettingsView(BaseActivity activity) {
        super(activity);
        this.activity = activity;
        this.themeManager = ThemeManager.getInstance(activity);
        this.hapticEngine = new HapticEngine(activity);

        initUI();
    }

    private void initUI() {
        NestedScrollView scrollView = new NestedScrollView(activity);
        scrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scrollView.setClipToPadding(false);
        int topPadding = dpToPx(105);
        int bottomPadding = dpToPx(140);
        scrollView.setPadding(dpToPx(16), topPadding, dpToPx(16), bottomPadding);
        scrollView.setOnScrollChangeListener((View v, int scrollX, int scrollY, int oldScrollX, int oldScrollY) ->
                activity.updateHeaderScroll(scrollY));

        LinearLayout mainLayout = new LinearLayout(activity);
        mainLayout.setOrientation(LinearLayout.VERTICAL);

        // Embed Settings Fragment Directly

        androidx.fragment.app.FragmentContainerView fragmentContainer = new androidx.fragment.app.FragmentContainerView(activity);
        fragmentContainer.setId(com.xoeris.android.app.mova.R.id.settings_fragment_container);
        
        LinearLayout.LayoutParams fcParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fcParams.setMargins(0, dpToPx(16), 0, 0);
        mainLayout.addView(fragmentContainer, fcParams);

        scrollView.addView(mainLayout);

        ReflectLayout reflectLayout = new ReflectLayout(activity);
        reflectLayout.setReloadUIEnabled(false);
        reflectLayout.addView(scrollView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        addView(reflectLayout, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void observeData() {
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (activity.getSupportFragmentManager().findFragmentByTag("SettingsFragment") == null) {
            activity.getSupportFragmentManager().beginTransaction()
                 .replace(com.xoeris.android.app.mova.R.id.settings_fragment_container, new com.xoeris.android.app.mova.fragment.SettingsFragment(), "SettingsFragment")
                 .commitAllowingStateLoss();
        }
    }



    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }
}

