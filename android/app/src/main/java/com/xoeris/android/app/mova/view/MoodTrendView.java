package com.xoeris.android.app.mova.view;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import xime.ui.view.TextView;
import android.widget.ImageView;

import androidx.core.widget.NestedScrollView;

import com.xoeris.android.app.mova.R;
import com.google.android.material.button.MaterialButton;
import com.xoeris.android.app.mova.database.MoodEntity;
import com.xoeris.android.app.mova.manager.MoodRecognitionManager;
import com.xoeris.android.app.mova.manager.ThemeManager;
import com.xoeris.android.app.mova.activity.BaseActivity;
import com.xoeris.android.app.mova.activity.MoodScanActivity;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import xime.haptic.HapticEngine;
import xime.ui.view.ChartView;

public class MoodTrendView extends FrameLayout {

    private final BaseActivity activity;
    private final HapticEngine hapticEngine;

    // Theme palette — resolved when the view is built (the host Activity is recreated
    // whenever the appearance changes).
    private final int textPrimary;
    private final int textSecondary;
    private final int textTertiary;
    private final int cardSurface;
    private final int tileTint;
    private final int accentColor;

    private TextView todayMoodView;
    private ImageView todayArt;
    private TextView todaySummaryView;
    private TextView todayConfidenceView;

    private final FrameLayout[] stripTiles = new FrameLayout[5];
    private final TextView[] stripDayViews = new TextView[5];
    private final ImageView[] stripMoodIcons = new ImageView[5];
    private final TextView[] stripMoodViews = new TextView[5];

    private ChartView trendChart;
    private TextView dominantMoodValue;
    private TextView avgEnergyValue;
    private TextView scanCountValue;

    private boolean observersRegistered = false;

    private static final class DayBucket {
        final Calendar calendar;
        final MoodEntity mood;

        DayBucket(Calendar calendar, MoodEntity mood) {
            this.calendar = calendar;
            this.mood = mood;
        }
    }

    public MoodTrendView(BaseActivity activity) {
        super(activity);
        this.activity = activity;
        this.hapticEngine = new HapticEngine(activity);

        ThemeManager themeManager = ThemeManager.getInstance(activity);
        this.textPrimary = themeManager.getOnSurfaceColor(activity);
        this.textSecondary = themeManager.getTextSecondaryColor(activity);
        this.textTertiary = themeManager.getTextTertiaryColor(activity);
        this.cardSurface = themeManager.getCardColor(activity);
        this.tileTint = themeManager.getCardHighColor(activity);
        this.accentColor = themeManager.getPrimaryColor();

        initUI();
        observeData();
    }

    private void initUI() {
        NestedScrollView scrollView = new NestedScrollView(activity);
        scrollView.setOverScrollMode(OVER_SCROLL_NEVER);
        scrollView.setPadding(dpToPx(16), dpToPx(112), dpToPx(16), dpToPx(140));
        scrollView.setOnScrollChangeListener((View v, int scrollX, int scrollY, int oldScrollX, int oldScrollY) ->
                activity.updateHeaderScroll(scrollY));

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);

        root.addView(buildTodayCard());
        root.addView(sectionHeader("5-Day Mood Forecast"));
        root.addView(buildForecastStrip());
        root.addView(sectionHeader("Energy Trend"));
        root.addView(buildTrendChart());
        root.addView(sectionHeader("Weekly Balance"));
        root.addView(buildWeeklyStatsRow());
        root.addView(buildRescanButton());

        scrollView.addView(root);

        xime.ui.layout.ReflectLayout reflectLayout = new xime.ui.layout.ReflectLayout(activity);
        reflectLayout.setReloadUIEnabled(true);
        reflectLayout.setOnReloadListener(() -> {
            observeData();
            reflectLayout.postDelayed(() -> reflectLayout.setReloading(false), 500);
        });
        reflectLayout.addView(scrollView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        addView(reflectLayout, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private View buildTodayCard() {
        FrameLayout todayCard = new FrameLayout(activity);
        todayCard.setBackground(roundedCard(cardSurface, 24));
        todayCard.setClipToOutline(true);

        LinearLayout cardContent = new LinearLayout(activity);
        cardContent.setOrientation(LinearLayout.VERTICAL);
        cardContent.setPadding(dpToPx(20), dpToPx(20), dpToPx(20), dpToPx(20));

        TextView eyebrow = new TextView(activity);
        eyebrow.setText("TODAY'S STATUS");
        eyebrow.setTextSize(10f);
        eyebrow.setTextColor(accentColor);
        eyebrow.setTypeface(null, Typeface.BOLD);
        eyebrow.setLetterSpacing(0.15f);

        todayMoodView = new TextView(activity);
        todayMoodView.setText("Neutral");
        todayMoodView.setTextSize(24f);
        todayMoodView.setTextColor(textPrimary);
        todayMoodView.setTypeface(null, Typeface.BOLD);

        todaySummaryView = new TextView(activity);
        todaySummaryView.setText("No scan yet — tap the button below to read your mood.");
        todaySummaryView.setTextSize(13f);
        todaySummaryView.setTextColor(textTertiary);
        todaySummaryView.setPadding(0, dpToPx(4), 0, 0);

        todayConfidenceView = new TextView(activity);
        todayConfidenceView.setText("AWAITING FIRST SCAN");
        todayConfidenceView.setTextSize(10f);
        todayConfidenceView.setTextColor(textSecondary);
        todayConfidenceView.setTypeface(null, Typeface.BOLD);
        todayConfidenceView.setLetterSpacing(0.1f);
        todayConfidenceView.setPadding(0, dpToPx(8), 0, 0);

        cardContent.addView(eyebrow);
        cardContent.addView(todayMoodView);
        cardContent.addView(todaySummaryView);
        cardContent.addView(todayConfidenceView);

        // Mood illustration sits on the right of the status text.
        LinearLayout todayRow = new LinearLayout(activity);
        todayRow.setOrientation(LinearLayout.HORIZONTAL);
        todayRow.setGravity(Gravity.CENTER_VERTICAL);
        todayRow.addView(cardContent, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        todayArt = new ImageView(activity);
        todayArt.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams todayArtLp = new LinearLayout.LayoutParams(dpToPx(130), dpToPx(130));
        todayArtLp.setMargins(0, 0, dpToPx(12), 0);
        todayRow.addView(todayArt, todayArtLp);
        todayCard.addView(todayRow);
        return todayCard;
    }

    private View buildForecastStrip() {
        LinearLayout stripRow = new LinearLayout(activity);
        stripRow.setOrientation(LinearLayout.HORIZONTAL);
        stripRow.setGravity(Gravity.CENTER_VERTICAL);

        for (int i = 0; i < 5; i++) {
            FrameLayout tile = new FrameLayout(activity);
            tile.setBackground(roundedCard(tileTint, 16));
            tile.setClipToOutline(true);

            LinearLayout tileCol = new LinearLayout(activity);
            tileCol.setOrientation(LinearLayout.VERTICAL);
            tileCol.setGravity(Gravity.CENTER);
            tileCol.setPadding(dpToPx(8), dpToPx(14), dpToPx(8), dpToPx(14));

            TextView dayTv = new TextView(activity);
            dayTv.setTextSize(11f);
            dayTv.setTextColor(textSecondary);
            dayTv.setTypeface(null, Typeface.BOLD);

            ImageView emojiTv = new ImageView(activity);
            emojiTv.setImageResource(moodIcon("NEUTRAL"));
            emojiTv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams moodIconLp = new LinearLayout.LayoutParams(dpToPx(36), dpToPx(36));
            moodIconLp.setMargins(0, dpToPx(4), 0, dpToPx(4));

            TextView moodTv = new TextView(activity);
            moodTv.setTextSize(10f);
            moodTv.setTextColor(textTertiary);
            moodTv.setTypeface(null, Typeface.BOLD);

            tileCol.addView(dayTv);
            tileCol.addView(emojiTv, moodIconLp);
            tileCol.addView(moodTv);
            tile.addView(tileCol);

            stripTiles[i] = tile;
            stripDayViews[i] = dayTv;
            stripMoodIcons[i] = emojiTv;
            stripMoodViews[i] = moodTv;

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dpToPx(3), 0, dpToPx(3), 0);
            stripRow.addView(tile, lp);
        }
        return stripRow;
    }

    private View buildTrendChart() {
        trendChart = new ChartView(activity);
        trendChart.setCornerRadius(20f);
        trendChart.setDrawCardBackground(true);
        trendChart.setShowLabels(true);
        trendChart.setShowBorder(true);
        trendChart.setLineColor(accentColor);
        trendChart.setChartMode(ChartView.ChartMode.LINE_CURVE);

        LinearLayout.LayoutParams chartLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(200));
        trendChart.setLayoutParams(chartLp);
        return trendChart;
    }

    private View buildWeeklyStatsRow() {
        LinearLayout statsRow = new LinearLayout(activity);
        statsRow.setOrientation(LinearLayout.HORIZONTAL);

        FrameLayout dominantTile = new FrameLayout(activity);
        dominantMoodValue = statTile(dominantTile, "DOMINANT MOOD");
        addTile(statsRow, dominantTile);

        FrameLayout energyTile = new FrameLayout(activity);
        avgEnergyValue = statTile(energyTile, "AVG ENERGY");
        addTile(statsRow, energyTile);

        FrameLayout scanTile = new FrameLayout(activity);
        scanCountValue = statTile(scanTile, "SCANS LOGGED");
        addTile(statsRow, scanTile);
        return statsRow;
    }

    private void addTile(LinearLayout row, FrameLayout tile) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dpToPx(3), 0, dpToPx(3), 0);
        row.addView(tile, lp);
    }

    private TextView statTile(FrameLayout tile, String label) {
        tile.setBackground(roundedCard(tileTint, 16));
        tile.setClipToOutline(true);

        LinearLayout tileCol = new LinearLayout(activity);
        tileCol.setOrientation(LinearLayout.VERTICAL);
        tileCol.setGravity(Gravity.CENTER);
        tileCol.setPadding(dpToPx(8), dpToPx(16), dpToPx(8), dpToPx(16));

        TextView valueTv = new TextView(activity);
        valueTv.setText("—");
        valueTv.setTextSize(16f);
        valueTv.setTextColor(textPrimary);
        valueTv.setTypeface(null, Typeface.BOLD);
        valueTv.setGravity(Gravity.CENTER);

        TextView labelTv = new TextView(activity);
        labelTv.setText(label);
        labelTv.setTextSize(9f);
        labelTv.setTextColor(textSecondary);
        labelTv.setTypeface(null, Typeface.BOLD);
        labelTv.setLetterSpacing(0.1f);
        labelTv.setGravity(Gravity.CENTER);
        labelTv.setPadding(0, dpToPx(4), 0, 0);

        tileCol.addView(valueTv);
        tileCol.addView(labelTv);
        tile.addView(tileCol);
        return valueTv;
    }

    private View buildRescanButton() {
        MaterialButton btnRescan = new MaterialButton(activity);
        btnRescan.setText("RE-SCAN MOOD NOW");
        btnRescan.setIconResource(R.drawable.ic_mova_camera);
        btnRescan.setIconTint(android.content.res.ColorStateList.valueOf(Color.BLACK));
        btnRescan.setIconPadding(dpToPx(10));
        btnRescan.setTextSize(15f);
        btnRescan.setCornerRadius(dpToPx(27));
        btnRescan.setBackgroundColor(accentColor);
        btnRescan.setTextColor(Color.BLACK);
        btnRescan.setTypeface(null, Typeface.BOLD);

        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(54));
        btnLp.setMargins(0, dpToPx(28), 0, dpToPx(8));

        btnRescan.setOnClickListener(v -> {
            hapticEngine.triggerClick();
            activity.startActivity(new Intent(activity, MoodScanActivity.class));
        });
        btnRescan.setLayoutParams(btnLp);
        return btnRescan;
    }

    private TextView sectionHeader(String text) {
        TextView header = new TextView(activity);
        header.setText(text);
        header.setTextSize(18f);
        header.setTextColor(textPrimary);
        header.setTypeface(null, Typeface.BOLD);
        header.setPadding(dpToPx(4), dpToPx(24), dpToPx(4), dpToPx(12));
        return header;
    }

    private void observeData() {
        if (observersRegistered) return;
        observersRegistered = true;

        MoodRecognitionManager manager = MoodRecognitionManager.getInstance(activity);

        manager.getFiveDayHistory().observe(activity, history -> {
            List<DayBucket> buckets = buildDayBuckets(history);
            updateForecastStrip(buckets);
            updateTrendChart(buckets);
            updateWeeklyStats(history);
        });

        manager.getLatestMood().observe(activity, latest -> updateTodayCard(latest));
    }

    private List<DayBucket> buildDayBuckets(List<MoodEntity> history) {
        Map<Integer, MoodEntity> latestPerDay = new HashMap<>();
        if (history != null) {
            Calendar cal = Calendar.getInstance();
            for (MoodEntity m : history) {
                cal.setTimeInMillis(m.timestamp);
                latestPerDay.put(dayKey(cal), m);
            }
        }

        List<DayBucket> buckets = new ArrayList<>();
        Calendar today = Calendar.getInstance();
        for (int i = 4; i >= 0; i--) {
            Calendar day = (Calendar) today.clone();
            day.add(Calendar.DAY_OF_YEAR, -i);
            buckets.add(new DayBucket(day, latestPerDay.get(dayKey(day))));
        }
        return buckets;
    }

    private static int dayKey(Calendar cal) {
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR);
    }

    private void updateTodayCard(MoodEntity mood) {
        String label = (mood != null && mood.moodLabel != null) ? mood.moodLabel : "NEUTRAL";
        todayMoodView.setText(friendlyName(label));
        updateTodayArt(label);
        if (mood != null && mood.recommendationMessage != null) {
            todaySummaryView.setText(mood.recommendationMessage);
        } else {
            todaySummaryView.setText("No scan yet — tap the button below to read your mood.");
        }
        todayConfidenceView.setText(mood != null
                ? Math.round(mood.confidenceScore * 100f) + "% CONFIDENCE"
                : "AWAITING FIRST SCAN");
    }

    /** Shows the illustration that matches the exact mood condition. */
    private void updateTodayArt(String label) {
        int art = R.drawable.xoeris_mood_neutral;
        String key = label == null ? "NEUTRAL" : label.toUpperCase();
        switch (key) {
            case "EXCITED_HAPPY":
                art = R.drawable.xoeris_mood_happy;
                break;
            case "IRRITATED_FRUSTRATED":
                art = R.drawable.xoeris_mood_irritated;
                break;
            case "TIRED_SLEEPY":
                art = R.drawable.xoeris_mood_tired;
                break;
            case "ANXIOUS_OVERWHELMED":
                art = R.drawable.xoeris_mood_anxious;
                break;
            default:
                break;
        }
        if (todayArt == null) return;
        if (art != 0) {
            todayArt.setImageResource(art);
            todayArt.setVisibility(View.VISIBLE);
        } else {
            todayArt.setImageDrawable(null);
            todayArt.setVisibility(View.GONE);
        }
    }

    private void updateForecastStrip(List<DayBucket> buckets) {
        for (int i = 0; i < 5; i++) {
            DayBucket bucket = buckets.get(i);
            boolean isToday = i == 4;

            stripDayViews[i].setText(isToday ? "Today" : dayLabel(bucket.calendar));
            stripDayViews[i].setTextColor(isToday ? accentColor : textSecondary);

            stripTiles[i].setBackground(roundedCard(isToday ? blendColors(tileTint, accentColor, 0.14f) : tileTint, 16));

            if (bucket.mood != null && bucket.mood.moodLabel != null) {
                stripMoodIcons[i].setImageResource(moodIcon(bucket.mood.moodLabel));
                stripMoodViews[i].setText(shortName(bucket.mood.moodLabel));
                stripMoodViews[i].setTextColor(textPrimary);
            } else {
                stripMoodIcons[i].setImageResource(R.drawable.ic_mova_mood_calm);
                stripMoodViews[i].setText("—");
                stripMoodViews[i].setTextColor(textSecondary);
            }
        }
    }

    private void updateTrendChart(List<DayBucket> buckets) {
        List<ChartView.DataPoint> points = new ArrayList<>();
        for (int i = 0; i < buckets.size(); i++) {
            DayBucket bucket = buckets.get(i);
            float value = bucket.mood != null ? getMoodLevelNorm(bucket.mood.moodLabel) : 0.5f;
            String label = i == 4 ? "Today" : dayLabel(bucket.calendar);
            points.add(new ChartView.DataPoint(value, label, i == 4));
        }
        trendChart.setDataPoints(points);
    }

    private void updateWeeklyStats(List<MoodEntity> history) {
        if (history == null || history.isEmpty()) {
            dominantMoodValue.setText("—");
            avgEnergyValue.setText("—");
            scanCountValue.setText("0");
            return;
        }

        Map<String, Integer> counts = new HashMap<>();
        float energySum = 0f;
        for (MoodEntity m : history) {
            String label = m.moodLabel != null ? m.moodLabel : "NEUTRAL";
            counts.put(label, counts.getOrDefault(label, 0) + 1);
            energySum += getMoodLevelNorm(label);
        }

        String dominant = "NEUTRAL";
        int maxCount = 0;
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > maxCount) {
                maxCount = entry.getValue();
                dominant = entry.getKey();
            }
        }

        dominantMoodValue.setText(shortName(dominant));
        avgEnergyValue.setText(Math.round(energySum / history.size() * 100f) + "%");
        scanCountValue.setText(String.valueOf(history.size()));
    }

    private float getMoodLevelNorm(String moodLabel) {
        if (moodLabel == null) return 0.5f;
        switch (moodLabel.toUpperCase()) {
            case "EXCITED_HAPPY":
                return 0.95f;
            case "NEUTRAL":
                return 0.65f;
            case "TIRED_SLEEPY":
                return 0.35f;
            case "ANXIOUS_OVERWHELMED":
                return 0.20f;
            case "IRRITATED_FRUSTRATED":
                return 0.05f;
            default:
                return 0.50f;
        }
    }

    private String dayLabel(Calendar calendar) {
        return new java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault())
                .format(calendar.getTime());
    }

    private int moodIcon(String moodLabel) {
        if (moodLabel == null) return R.drawable.ic_mova_mood_calm;
        switch (moodLabel.toUpperCase()) {
            case "EXCITED_HAPPY":
                return R.drawable.ic_mova_mood_happy;
            case "IRRITATED_FRUSTRATED":
                return R.drawable.ic_mova_mood_irritated;
            case "TIRED_SLEEPY":
                return R.drawable.ic_mova_mood_tired;
            case "ANXIOUS_OVERWHELMED":
                return R.drawable.ic_mova_mood_anxious;
            default:
                return R.drawable.ic_mova_mood_calm;
        }
    }

    private static String friendlyName(String moodLabel) {
        if (moodLabel == null) return "Neutral";
        switch (moodLabel.toUpperCase()) {
            case "EXCITED_HAPPY":
                return "Excited / Happy";
            case "IRRITATED_FRUSTRATED":
                return "Irritated / Frustrated";
            case "TIRED_SLEEPY":
                return "Tired / Sleepy";
            case "ANXIOUS_OVERWHELMED":
                return "Anxious / Overwhelmed";
            default:
                return "Neutral";
        }
    }

    private static String shortName(String moodLabel) {
        if (moodLabel == null) return "—";
        switch (moodLabel.toUpperCase()) {
            case "EXCITED_HAPPY":
                return "HYPE";
            case "IRRITATED_FRUSTRATED":
                return "TENSE";
            case "TIRED_SLEEPY":
                return "LOW";
            case "ANXIOUS_OVERWHELMED":
                return "STRESS";
            default:
                return "CALM";
        }
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable roundedCard(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dpToPx(radiusDp));
        return drawable;
    }

    private static int blendColors(int base, int overlay, float amount) {
        float t = Math.max(0f, Math.min(1f, amount));
        return Color.rgb(
                Math.round(Color.red(base) * (1f - t) + Color.red(overlay) * t),
                Math.round(Color.green(base) * (1f - t) + Color.green(overlay) * t),
                Math.round(Color.blue(base) * (1f - t) + Color.blue(overlay) * t));
    }
}
