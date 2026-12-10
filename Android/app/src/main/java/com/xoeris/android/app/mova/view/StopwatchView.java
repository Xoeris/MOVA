package com.xoeris.android.app.mova.view;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import xime.ui.view.TextView;

import androidx.core.widget.NestedScrollView;

import com.google.android.material.button.MaterialButton;
import com.xoeris.android.app.mova.manager.ThemeManager;
import com.xoeris.android.app.mova.activity.BaseActivity;

import java.util.ArrayList;
import java.util.List;

import xime.haptic.HapticEngine;
import xime.ui.layout.BlurLayout;

public class StopwatchView extends FrameLayout {

    private final BaseActivity activity;
    private final HapticEngine hapticEngine;
    private final Handler handler = new Handler(Looper.getMainLooper());

    // Theme palette — resolved when the view is built (the host Activity is recreated
    // whenever the appearance changes).
    private final int textPrimary;
    private final int textSecondary;
    private final int textDisabled;
    private final int cardSurface;
    private final int cardSurfaceHigh;
    private final int glassTint;

    private boolean isRunning = false;
    private long stopwatchElapsedMs = 0L;
    private long startTimeMs = 0L;
    private final List<String> laps = new ArrayList<>();

    private TextView stopwatchDisplay;
    private MaterialButton startPauseBtn;
    private MaterialButton resetBtn;
    private MaterialButton lapBtn;
    private LinearLayout lapsContainer;

    private final Runnable stopwatchRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isRunning) return;
            long now = System.currentTimeMillis();
            stopwatchElapsedMs = now - startTimeMs;
            updateUI();
            handler.postDelayed(this, 30); // 30ms updates for smooth millisecond display
        }
    };

    public StopwatchView(BaseActivity activity) {
        super(activity);
        this.activity = activity;
        this.hapticEngine = new HapticEngine(activity);

        ThemeManager themeManager = ThemeManager.getInstance(activity);
        this.textPrimary = themeManager.getOnSurfaceColor(activity);
        this.textSecondary = themeManager.getTextSecondaryColor(activity);
        this.textDisabled = themeManager.getTextDisabledColor(activity);
        this.cardSurface = themeManager.getCardColor(activity);
        this.cardSurfaceHigh = themeManager.getCardHighColor(activity);
        this.glassTint = themeManager.getGlassTint(activity);

        initUI();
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

        // 1. Digital Stopwatch Readout Display Card
        BlurLayout displayCard = new BlurLayout(activity);
        displayCard.setCornerRadius(32f);
        displayCard.setBlurRadius(24f);
        displayCard.setGlassTint(cardSurface);

        LinearLayout displayContent = new LinearLayout(activity);
        displayContent.setOrientation(LinearLayout.VERTICAL);
        displayContent.setGravity(Gravity.CENTER);
        displayContent.setPadding(48, 48, 48, 48);

        TextView label = new TextView(activity);
        label.setText("STOPWATCH");
        label.setTextSize(12f);
        label.setTextColor(textSecondary);
        label.setTypeface(null, Typeface.BOLD);
        displayContent.addView(label);

        stopwatchDisplay = new TextView(activity);
        stopwatchDisplay.setText("00:00.00");
        stopwatchDisplay.setTextSize(52f);
        stopwatchDisplay.setTextColor(Color.parseColor("#34C759"));
        stopwatchDisplay.setTypeface(null, Typeface.BOLD);
        stopwatchDisplay.setGravity(Gravity.CENTER);
        stopwatchDisplay.setPadding(0, 16, 0, 32);
        displayContent.addView(stopwatchDisplay);

        // Controls (Start/Pause, Lap, Reset)
        LinearLayout controlsRow = new LinearLayout(activity);
        controlsRow.setOrientation(LinearLayout.HORIZONTAL);
        controlsRow.setGravity(Gravity.CENTER);

        startPauseBtn = new MaterialButton(activity);
        startPauseBtn.setText("START");
        startPauseBtn.setBackgroundColor(Color.parseColor("#34C759"));
        startPauseBtn.setTextColor(Color.WHITE);
        startPauseBtn.setCornerRadius(dpToPx(24));
        startPauseBtn.setOnClickListener(v -> toggleStartPause());

        lapBtn = new MaterialButton(activity);
        lapBtn.setText("LAP");
        lapBtn.setBackgroundColor(cardSurfaceHigh);
        lapBtn.setTextColor(textPrimary);
        lapBtn.setCornerRadius(dpToPx(24));
        lapBtn.setOnClickListener(v -> recordLap());

        resetBtn = new MaterialButton(activity);
        resetBtn.setText("RESET");
        resetBtn.setBackgroundColor(cardSurfaceHigh);
        resetBtn.setTextColor(textPrimary);
        resetBtn.setCornerRadius(dpToPx(24));
        resetBtn.setOnClickListener(v -> resetStopwatch());

        LinearLayout.LayoutParams btnLp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f);
        btnLp1.setMargins(0, 0, 8, 0);
        LinearLayout.LayoutParams btnLp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btnLp2.setMargins(4, 0, 4, 0);
        LinearLayout.LayoutParams btnLp3 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btnLp3.setMargins(8, 0, 0, 0);

        controlsRow.addView(startPauseBtn, btnLp1);
        controlsRow.addView(lapBtn, btnLp2);
        controlsRow.addView(resetBtn, btnLp3);

        displayContent.addView(controlsRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        displayCard.addView(displayContent);
        mainLayout.addView(displayCard);

        // Spacer
        View spacer = new View(activity);
        mainLayout.addView(spacer, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(16)));

        // 2. Lap Splits History Card
        BlurLayout lapsCard = new BlurLayout(activity);
        lapsCard.setCornerRadius(28f);
        lapsCard.setBlurRadius(20f);
        lapsCard.setGlassTint(glassTint);

        lapsContainer = new LinearLayout(activity);
        lapsContainer.setOrientation(LinearLayout.VERTICAL);
        lapsContainer.setPadding(32, 24, 32, 24);

        TextView lapsHeader = new TextView(activity);
        lapsHeader.setText("LAP HISTORY");
        lapsHeader.setTextSize(12f);
        lapsHeader.setTextColor(textSecondary);
        lapsHeader.setTypeface(null, Typeface.BOLD);
        lapsContainer.addView(lapsHeader);

        lapsCard.addView(lapsContainer);
        mainLayout.addView(lapsCard);

        scrollView.addView(mainLayout);
        addView(scrollView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        updateUI();
    }

    private void toggleStartPause() {
        hapticEngine.triggerClick();
        if (isRunning) {
            isRunning = false;
            handler.removeCallbacks(stopwatchRunnable);
        } else {
            isRunning = true;
            startTimeMs = System.currentTimeMillis() - stopwatchElapsedMs;
            handler.post(stopwatchRunnable);
        }
        updateUI();
    }

    private void recordLap() {
        if (!isRunning && stopwatchElapsedMs == 0) return;
        hapticEngine.triggerClick();
        long millis = stopwatchElapsedMs % 1000 / 10;
        long seconds = (stopwatchElapsedMs / 1000) % 60;
        long minutes = (stopwatchElapsedMs / (1000 * 60)) % 60;

        String lapTime = String.format("Lap %d: %02d:%02d.%02d", laps.size() + 1, minutes, seconds, millis);
        laps.add(0, lapTime); // Most recent lap at top

        renderLaps();
    }

    private void resetStopwatch() {
        hapticEngine.triggerClick();
        isRunning = false;
        handler.removeCallbacks(stopwatchRunnable);
        stopwatchElapsedMs = 0L;
        laps.clear();
        renderLaps();
        updateUI();
    }

    private void updateUI() {
        startPauseBtn.setText(isRunning ? "PAUSE" : "START");
        startPauseBtn.setBackgroundColor(isRunning ? Color.parseColor("#FF9500") : Color.parseColor("#34C759"));

        long millis = stopwatchElapsedMs % 1000 / 10;
        long seconds = (stopwatchElapsedMs / 1000) % 60;
        long minutes = (stopwatchElapsedMs / (1000 * 60)) % 60;

        stopwatchDisplay.setText(String.format("%02d:%02d.%02d", minutes, seconds, millis));
    }

    private void renderLaps() {
        lapsContainer.removeAllViews();

        TextView lapsHeader = new TextView(activity);
        lapsHeader.setText("LAP HISTORY");
        lapsHeader.setTextSize(12f);
        lapsHeader.setTextColor(textSecondary);
        lapsHeader.setTypeface(null, Typeface.BOLD);
        lapsContainer.addView(lapsHeader);

        if (laps.isEmpty()) {
            TextView emptyText = new TextView(activity);
            emptyText.setText("No lap records yet.");
            emptyText.setTextSize(14f);
            emptyText.setTextColor(textDisabled);
            emptyText.setPadding(0, 16, 0, 0);
            lapsContainer.addView(emptyText);
            return;
        }

        for (String lap : laps) {
            TextView lapView = new TextView(activity);
            lapView.setText(lap);
            lapView.setTextSize(15f);
            lapView.setTextColor(textPrimary);
            lapView.setPadding(0, 12, 0, 12);
            lapsContainer.addView(lapView);
        }
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }
}
