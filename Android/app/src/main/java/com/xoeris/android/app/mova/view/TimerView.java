package com.xoeris.android.app.mova.view;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import xime.ui.view.TextView;
import android.widget.Toast;

import androidx.core.widget.NestedScrollView;

import com.google.android.material.button.MaterialButton;
import com.xoeris.android.app.mova.database.MovaDatabase;
import com.xoeris.android.app.mova.database.TaskEntity;
import com.xoeris.android.app.mova.manager.ThemeManager;
import com.xoeris.android.app.mova.manager.QuestSchedulerManager;
import com.xoeris.android.app.mova.activity.BaseActivity;

import java.util.ArrayList;
import java.util.List;

import xime.haptic.HapticEngine;
import xime.ui.layout.BlurLayout;

/**
 * Dedicated Standalone Timer Fragment with preset pills and task selector.
 */
public class TimerView extends FrameLayout {

    private final BaseActivity activity;
    private final HapticEngine hapticEngine;
    private final Handler handler = new Handler(Looper.getMainLooper());

    // Theme palette — resolved when the view is built (the host Activity is recreated
    // whenever the appearance changes).
    private final int primaryColor;
    private final int textPrimary;
    private final int textSecondary;
    private final int cardSurface;
    private final int cardSurfaceHigh;
    private final int glassTint;

    private boolean isRunning = false;
    private long timerTotalMs = 25 * 60 * 1000L;
    private long timerRemainingMs = timerTotalMs;

    private TextView timerDisplay;
    private MaterialButton startPauseBtn;
    private MaterialButton resetBtn;
    private ProgressBar progressBar;
    private xime.ui.common.Dropdown questSpinner;
    private List<TaskEntity> questList = new ArrayList<>();

    private final Runnable timerRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isRunning) return;

            timerRemainingMs -= 1000;
            if (timerRemainingMs <= 0) {
                timerRemainingMs = 0;
                isRunning = false;
                updateUI();
                onTimerCompleted();
                return;
            }

            updateUI();
            handler.postDelayed(this, 1000);
        }
    };

    public TimerView(BaseActivity activity) {
        super(activity);
        this.activity = activity;
        this.hapticEngine = new HapticEngine(activity);

        ThemeManager themeManager = ThemeManager.getInstance(activity);
        this.primaryColor = themeManager.getPrimaryColor();
        this.textPrimary = themeManager.getOnSurfaceColor(activity);
        this.textSecondary = themeManager.getTextSecondaryColor(activity);
        this.cardSurface = themeManager.getCardColor(activity);
        this.cardSurfaceHigh = themeManager.getCardHighColor(activity);
        this.glassTint = themeManager.getGlassTint(activity);

        timerTotalMs = com.xoeris.android.app.mova.manager.SetupPrefs.focusMinutes(activity) * 60 * 1000L;
        timerRemainingMs = timerTotalMs;

        initUI();
        loadQuests();
    }

    private void initUI() {
        NestedScrollView scrollView = new NestedScrollView(activity);
        scrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scrollView.setClipToPadding(false);
        int topPadding = dpToPx(105);
        int bottomPadding = dpToPx(140);
        scrollView.setPadding(32, topPadding, 32, bottomPadding);

        LinearLayout mainLayout = new LinearLayout(activity);
        mainLayout.setOrientation(LinearLayout.VERTICAL);

        // 1. Preset Duration Selector Pills Card
        BlurLayout presetsCard = new BlurLayout(activity);
        presetsCard.setCornerRadius(28f);
        presetsCard.setBlurRadius(20f);
        presetsCard.setGlassTint(glassTint);

        LinearLayout presetsLayout = new LinearLayout(activity);
        presetsLayout.setOrientation(LinearLayout.VERTICAL);
        presetsLayout.setPadding(32, 24, 32, 24);

        TextView presetsLabel = new TextView(activity);
        presetsLabel.setText("SELECT DURATION");
        presetsLabel.setTextSize(12f);
        presetsLabel.setTextColor(textSecondary);
        presetsLabel.setTypeface(null, Typeface.BOLD);
        presetsLayout.addView(presetsLabel);

        LinearLayout pillsRow = new LinearLayout(activity);
        pillsRow.setOrientation(LinearLayout.HORIZONTAL);
        pillsRow.setPadding(0, 16, 0, 0);

        int[] durations = {15, 25, 45, 60};
        for (int min : durations) {
            MaterialButton pillBtn = new MaterialButton(activity);
            pillBtn.setText(min + "m");
            pillBtn.setTextSize(13f);
            pillBtn.setTextColor(textPrimary);
            pillBtn.setCornerRadius(dpToPx(16));
            pillBtn.setBackgroundColor(cardSurfaceHigh);

            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            pLp.setMargins(6, 0, 6, 0);
            pillBtn.setOnClickListener(v -> setDuration(min * 60 * 1000L));
            pillsRow.addView(pillBtn, pLp);
        }

        presetsLayout.addView(pillsRow);
        presetsCard.addView(presetsLayout);
        mainLayout.addView(presetsCard);

        // Spacer
        View spacer1 = new View(activity);
        mainLayout.addView(spacer1, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(16)));

        // 2. Countdown Display Card
        BlurLayout displayCard = new BlurLayout(activity);
        displayCard.setCornerRadius(32f);
        displayCard.setBlurRadius(24f);
        displayCard.setGlassTint(cardSurface);

        LinearLayout displayContent = new LinearLayout(activity);
        displayContent.setOrientation(LinearLayout.VERTICAL);
        displayContent.setGravity(Gravity.CENTER);
        displayContent.setPadding(48, 48, 48, 48);

        timerDisplay = new TextView(activity);
        timerDisplay.setText(String.format("%02d:00", timerTotalMs / 60000));
        timerDisplay.setTextSize(54f);
        timerDisplay.setTextColor(primaryColor);
        timerDisplay.setTypeface(null, Typeface.BOLD);
        timerDisplay.setGravity(Gravity.CENTER);

        progressBar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgress(100);
        progressBar.setProgressTintList(ColorStateList.valueOf(primaryColor));
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(12));
        pLp.setMargins(0, 24, 0, 32);

        // Control Buttons
        LinearLayout controlsLayout = new LinearLayout(activity);
        controlsLayout.setOrientation(LinearLayout.HORIZONTAL);
        controlsLayout.setGravity(Gravity.CENTER);

        startPauseBtn = new MaterialButton(activity);
        startPauseBtn.setText("START TIMER");
        startPauseBtn.setBackgroundColor(primaryColor);
        startPauseBtn.setTextColor(Color.BLACK);
        startPauseBtn.setCornerRadius(dpToPx(24));
        startPauseBtn.setPadding(dpToPx(28), dpToPx(14), dpToPx(28), dpToPx(14));
        startPauseBtn.setOnClickListener(v -> toggleStartPause());

        resetBtn = new MaterialButton(activity);
        resetBtn.setText("RESET");
        resetBtn.setBackgroundColor(cardSurfaceHigh);
        resetBtn.setTextColor(textPrimary);
        resetBtn.setCornerRadius(dpToPx(24));
        resetBtn.setOnClickListener(v -> resetTimer());

        LinearLayout.LayoutParams cLp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f);
        cLp1.setMargins(0, 0, 12, 0);
        LinearLayout.LayoutParams cLp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);

        controlsLayout.addView(startPauseBtn, cLp1);
        controlsLayout.addView(resetBtn, cLp2);

        displayContent.addView(timerDisplay);
        displayContent.addView(progressBar, pLp);
        displayContent.addView(controlsLayout, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        displayCard.addView(displayContent);
        mainLayout.addView(displayCard);

        // Spacer
        View spacer2 = new View(activity);
        mainLayout.addView(spacer2, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(16)));

        // 3. Target Quest Association Card
        BlurLayout questCard = new BlurLayout(activity);
        questCard.setCornerRadius(28f);
        questCard.setBlurRadius(20f);
        questCard.setGlassTint(glassTint);

        LinearLayout questContent = new LinearLayout(activity);
        questContent.setOrientation(LinearLayout.VERTICAL);
        questContent.setPadding(32, 24, 32, 24);

        TextView qTitle = new TextView(activity);
        qTitle.setText("LINK TO QUEST (OPTIONAL)");
        qTitle.setTextSize(12f);
        qTitle.setTextColor(textSecondary);
        qTitle.setTypeface(null, Typeface.BOLD);

        questSpinner = new xime.ui.common.Dropdown(activity);

        questContent.addView(qTitle);
        LinearLayout.LayoutParams questParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        questParams.topMargin = dpToPx(8);
        questContent.addView(questSpinner, questParams);
        questCard.addView(questContent);

        mainLayout.addView(questCard);

        scrollView.addView(mainLayout);
        addView(scrollView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        updateUI();
    }

    private void setDuration(long durationMs) {
        if (isRunning) return;
        this.timerTotalMs = durationMs;
        this.timerRemainingMs = durationMs;
        updateUI();
        hapticEngine.triggerClick();
    }

    private void toggleStartPause() {
        hapticEngine.triggerClick();
        if (isRunning) {
            isRunning = false;
            handler.removeCallbacks(timerRunnable);
        } else {
            if (timerRemainingMs <= 0) {
                timerRemainingMs = timerTotalMs;
            }
            isRunning = true;
            handler.post(timerRunnable);
        }
        updateUI();
    }

    private void resetTimer() {
        hapticEngine.triggerClick();
        isRunning = false;
        handler.removeCallbacks(timerRunnable);
        timerRemainingMs = timerTotalMs;
        updateUI();
    }

    private void updateUI() {
        startPauseBtn.setText(isRunning ? "PAUSE" : "START TIMER");
        startPauseBtn.setBackgroundColor(isRunning ? Color.parseColor("#FF9500") : primaryColor);

        long seconds = timerRemainingMs / 1000;
        long minutes = seconds / 60;
        seconds = seconds % 60;
        timerDisplay.setText(String.format("%02d:%02d", minutes, seconds));

        int progress = (int) ((timerRemainingMs * 100) / timerTotalMs);
        progressBar.setProgress(progress);
    }

    private void onTimerCompleted() {
        hapticEngine.triggerSuccess();
        Toast.makeText(activity, "Focus session completed!", Toast.LENGTH_LONG).show();

        // Complete linked task if selected
        if (questSpinner != null && questSpinner.getSelectedIndex() > 0) {
            int selectedIdx = questSpinner.getSelectedIndex() - 1;
            if (selectedIdx < questList.size()) {
                TaskEntity task = questList.get(selectedIdx);
                if (!task.isCompleted) {
                    task.isCompleted = true;
                    task.completedAt = System.currentTimeMillis();
                    new Thread(() -> {
                        MovaDatabase.getInstance(activity).taskDao().updateTask(task);
                        QuestSchedulerManager.getInstance(activity).cancelQuestReminder(task.id);
                    }).start();
                    Toast.makeText(activity, "Task Completed: " + task.title, Toast.LENGTH_SHORT).show();
                    loadQuests();
                }
            }
        }
    }

    private void loadQuests() {
        new Thread(() -> {
            List<TaskEntity> allTasks = MovaDatabase.getInstance(activity).taskDao().getAllTasksSync();
            List<TaskEntity> activeTasks = new ArrayList<>();
            for (TaskEntity t : allTasks) {
                if (!t.isCompleted) {
                    activeTasks.add(t);
                }
            }
            activity.runOnUiThread(() -> {
                questList = activeTasks;
                List<String> titles = new ArrayList<>();
                titles.add("None (General Focus)");
                for (TaskEntity t : activeTasks) {
                    titles.add(t.title);
                }

                questSpinner.setItems(titles);
                questSpinner.setSelection(0);
            });
        }).start();
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }
}
