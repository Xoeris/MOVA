package com.xoeris.android.app.mova.view;

import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import com.xoeris.android.app.mova.database.MoodEntity;
import com.xoeris.android.app.mova.manager.MoodRecognitionManager;
import com.xoeris.android.app.mova.activity.BaseActivity;

import xime.ui.dialog.PopupDialog;

public class HomeView extends FrameLayout {

    private final BaseActivity activity;
    private final DashboardView dashboardView;
    private LinearLayout moodCardContainer;
    private MoodEntity currentMood;
    private long lastPopupShownTimestamp = -1;

    public HomeView(BaseActivity activity) {
        super(activity);
        this.activity = activity;

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Mood Result Card Container (hidden by default since recommendations are presented via PopupDialog)
        moodCardContainer = new LinearLayout(activity);
        moodCardContainer.setOrientation(LinearLayout.VERTICAL);
        moodCardContainer.setPadding(dpToPx(16), dpToPx(90), dpToPx(16), dpToPx(8));
        moodCardContainer.setVisibility(View.GONE);
        root.addView(moodCardContainer);

        // Dashboard Fragment
        dashboardView = new DashboardView(activity);
        root.addView(dashboardView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        addView(root);

        observeLatestMood();
    }

    public void setOnScrollListener(DashboardView.OnScrollListener listener) {
        if (dashboardView != null) {
            dashboardView.setOnScrollListener(listener);
        }
    }

    public void refreshTasks() {
        if (dashboardView != null) {
            dashboardView.refreshTasks();
        }
    }

    private void observeLatestMood() {
        MoodRecognitionManager.getInstance(activity).getLatestMood().observe(activity, mood -> {
            this.currentMood = mood;
            updateMoodCard(mood);
            if (dashboardView != null) {
                dashboardView.applyMoodFilter(mood);
            }

            // Pop up PopupDialog for any detected mood recommendation message
            if (mood != null && mood.recommendationMessage != null && !mood.recommendationMessage.trim().isEmpty()) {
                if (mood.timestamp != lastPopupShownTimestamp) {
                    lastPopupShownTimestamp = mood.timestamp;
                    post(() -> PopupDialog.show(
                            activity,
                            activity.getWindow().getDecorView().getWindowToken(),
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
