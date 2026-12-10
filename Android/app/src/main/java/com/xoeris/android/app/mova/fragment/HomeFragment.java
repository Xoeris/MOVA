package com.xoeris.android.app.mova.fragment;

import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import com.xoeris.android.app.mova.database.MoodEntity;
import com.xoeris.android.app.mova.manager.MoodRecognitionManager;
import com.xoeris.android.app.mova.activity.BaseActivity;

import xime.ui.dialog.PopUpDialog;

public class HomeFragment extends FrameLayout {

    private final BaseActivity scene;
    private final DashboardFragment dashboardViewport;
    private LinearLayout moodCardContainer;
    private MoodEntity currentMood;
    private long lastPopupShownTimestamp = -1;

    public HomeFragment(BaseActivity scene) {
        super(scene);
        this.scene = scene;

        LinearLayout root = new LinearLayout(scene);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Mood Result Card Container (hidden by default since recommendations are presented via PopUpDialog)
        moodCardContainer = new LinearLayout(scene);
        moodCardContainer.setOrientation(LinearLayout.VERTICAL);
        moodCardContainer.setPadding(dpToPx(16), dpToPx(90), dpToPx(16), dpToPx(8));
        moodCardContainer.setVisibility(View.GONE);
        root.addView(moodCardContainer);

        // Dashboard Fragment
        dashboardViewport = new DashboardFragment(scene);
        root.addView(dashboardViewport, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        addView(root);

        observeLatestMood();
    }

    public void setOnScrollListener(DashboardFragment.OnViewportScrollListener listener) {
        if (dashboardViewport != null) {
            dashboardViewport.setOnScrollListener(listener);
        }
    }

    private void observeLatestMood() {
        MoodRecognitionManager.getInstance(scene).getLatestMood().observe(scene, mood -> {
            this.currentMood = mood;
            updateMoodCard(mood);
            if (dashboardViewport != null) {
                dashboardViewport.applyMoodFilter(mood);
            }

            // Pop up PopUpDialog for any detected mood recommendation message
            if (mood != null && mood.recommendationMessage != null && !mood.recommendationMessage.trim().isEmpty()) {
                if (mood.timestamp != lastPopupShownTimestamp) {
                    lastPopupShownTimestamp = mood.timestamp;
                    post(() -> PopUpDialog.show(
                            scene,
                            scene.getWindow().getDecorView().getWindowToken(),
                            "FOCUS RECOMMENDATION",
                            mood.recommendationMessage,
                            "GOT IT",
                            null
                    ));
                }
            }
        });
    }

    private void updateMoodCard(MoodEntity mood) {
        moodCardContainer.removeAllViews();
        moodCardContainer.setVisibility(View.GONE);
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }
}
