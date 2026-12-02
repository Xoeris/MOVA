package com.xoeris.android.app.mova.view;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.core.widget.NestedScrollView;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.material.button.MaterialButton;
import com.xoeris.android.app.mova.R;
import com.xoeris.android.app.mova.activity.BaseActivity;
import com.xoeris.android.app.mova.activity.MoodScanActivity;
import com.xoeris.android.app.mova.database.MoodEntity;
import com.xoeris.android.app.mova.database.MovaDatabase;
import com.xoeris.android.app.mova.manager.ThemeManager;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import xime.haptic.HapticEngine;
import xime.ui.view.TextView;

/**
 * Daily Mood / Smarter Mood Tracking Viewport.
 * Uses a color-psychology-aligned 5-mood palette matched to MOVA's custom Xoeris emotes:
 * Irritated (#EF4444), Tired (#818CF8), Happy (#FFC93C), Anxious (#FB923C), Calm (#38BDF8).
 */
public class DailyMoodView extends FrameLayout {

    private final BaseActivity activity;
    private final LifecycleOwner lifecycleOwner;
    private final HapticEngine hapticEngine;
    private final ThemeManager themeManager;

    private final int textPrimary;
    private final int textSecondary;
    private final int cardSurface;
    private final int cardSurfaceHigh;
    private final int dividerColor;
    private final int primaryColor;

    private MoodRingView moodRing;
    private MoodDialOuterRingView outerDial;
    private TextView centerMoodTitle;
    private TextView centerMoodSubtitle;
    private TextView scanNowBtn;
    private LinearLayout historyListContainer;

    private final FrameLayout[] emoteBadges = new FrameLayout[5];
    private final int[] emoteColors = {
            MoodRingView.COLOR_IRRITATED, // 0: Irritated
            MoodRingView.COLOR_TIRED,     // 1: Tired
            MoodRingView.COLOR_HAPPY,     // 2: Happy
            MoodRingView.COLOR_ANXIOUS,   // 3: Anxious
            MoodRingView.COLOR_CALM       // 4: Calm
    };
    private int selectedBadgeIndex = 2; // Happy default until real mood loads

    public interface OnScrollListener {
        void onScroll(int scrollY);
    }

    private OnScrollListener scrollListener;

    public void setOnScrollListener(OnScrollListener listener) {
        this.scrollListener = listener;
    }

    public DailyMoodView(BaseActivity activity, LifecycleOwner lifecycleOwner) {
        super(activity);
        this.activity = activity;
        this.lifecycleOwner = lifecycleOwner;
        this.hapticEngine = new HapticEngine(activity);
        this.themeManager = ThemeManager.getInstance(activity);

        this.textPrimary = themeManager.getOnSurfaceColor(activity);
        this.textSecondary = themeManager.getTextSecondaryColor(activity);
        this.cardSurface = themeManager.getCardColor(activity);
        this.cardSurfaceHigh = themeManager.getCardHighColor(activity);
        this.dividerColor = themeManager.getDividerColor(activity);
        this.primaryColor = themeManager.getPrimaryColor();

        initUI();
        observeMoods();
    }

    private void initUI() {
        NestedScrollView scrollView = new NestedScrollView(activity);
        scrollView.setOverScrollMode(OVER_SCROLL_NEVER);
        scrollView.setClipToPadding(false);
        int topPadding = dpToPx(130);
        int bottomPadding = dpToPx(140);
        scrollView.setPadding(dpToPx(16), topPadding, dpToPx(16), bottomPadding);
        scrollView.setOnScrollChangeListener((NestedScrollView v, int scrollX, int scrollY, int oldScrollX, int oldScrollY) -> {
            if (scrollListener != null) {
                scrollListener.onScroll(scrollY);
            }
        });

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);

        // ==========================================
        // 1. HEADER ROW: Title + Subtitle + Camera Scan Quick Button
        // ==========================================
        LinearLayout titleRow = new LinearLayout(activity);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.setPadding(0, 0, 0, dpToPx(12));

        LinearLayout titleCol = new LinearLayout(activity);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleColLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);

        TextView heading = new TextView(activity);
        heading.setText("Your Daily Mood");
        heading.setTextSize(24f);
        heading.setTextColor(textPrimary);
        heading.setTypeface(null, Typeface.BOLD);

        TextView subHeading = new TextView(activity);
        subHeading.setText("Smarter Mood Tracking.");
        subHeading.setTextSize(13f);
        subHeading.setTextColor(textSecondary);
        subHeading.setPadding(0, dpToPx(2), 0, 0);

        titleCol.addView(heading);
        titleCol.addView(subHeading);
        titleRow.addView(titleCol, titleColLp);

        FrameLayout scanQuickBtn = new FrameLayout(activity);
        GradientDrawable quickBg = new GradientDrawable();
        quickBg.setCornerRadius(dpToPx(21));
        quickBg.setColor(cardSurfaceHigh);
        quickBg.setStroke(dpToPx(1), dividerColor);
        scanQuickBtn.setBackground(quickBg);
        ImageView camIcon = new ImageView(activity);
        camIcon.setImageResource(R.drawable.ic_mova_camera);
        camIcon.setColorFilter(primaryColor);
        camIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        scanQuickBtn.addView(camIcon, new FrameLayout.LayoutParams(dpToPx(20), dpToPx(20), Gravity.CENTER));
        scanQuickBtn.setOnClickListener(v -> {
            hapticEngine.triggerClick();
            activity.startActivity(new Intent(activity, MoodScanActivity.class));
        });
        titleRow.addView(scanQuickBtn, new LinearLayout.LayoutParams(dpToPx(44), dpToPx(44)));
        root.addView(titleRow);

        // ==========================================
        // 2. DIAL & WHEEL CARD
        // ==========================================
        LinearLayout dialCard = new LinearLayout(activity);
        dialCard.setOrientation(LinearLayout.VERTICAL);
        dialCard.setGravity(Gravity.CENTER_HORIZONTAL);
        dialCard.setPadding(dpToPx(12), dpToPx(14), dpToPx(12), dpToPx(16));
        GradientDrawable dialCardBg = new GradientDrawable();
        dialCardBg.setCornerRadius(dpToPx(26));
        dialCardBg.setColor(cardSurface);
        dialCardBg.setStroke(dpToPx(1), dividerColor);
        dialCard.setBackground(dialCardBg);
        LinearLayout.LayoutParams dialCardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dialCardLp.setMargins(0, dpToPx(6), 0, dpToPx(20));
        dialCard.setLayoutParams(dialCardLp);

        // Dial container
        FrameLayout dialContainer = new FrameLayout(activity);
        LinearLayout.LayoutParams dialLp = new LinearLayout.LayoutParams(dpToPx(296), dpToPx(296));
        dialLp.gravity = Gravity.CENTER_HORIZONTAL;
        dialContainer.setLayoutParams(dialLp);

        // Layer A: Outer ring and top pointer
        outerDial = new MoodDialOuterRingView(activity);
        outerDial.setRingColor(primaryColor);
        dialContainer.addView(outerDial, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer B: Center colored breakdown ring (drawn below emote badges)
        moodRing = new MoodRingView(activity);
        FrameLayout.LayoutParams ringLp = new FrameLayout.LayoutParams(dpToPx(168), dpToPx(168), Gravity.CENTER);
        dialContainer.addView(moodRing, ringLp);

        // Layer C: Orbiting custom Xoeris emote badges with psychology-matched color tints
        addOrbitingEmote(dialContainer, 0, R.drawable.ic_mova_mood_irritated, "Irritated", dpToPx(6), dpToPx(124), 46);
        addOrbitingEmote(dialContainer, 1, R.drawable.ic_mova_mood_tired, "Tired", dpToPx(50), dpToPx(44), 46);
        addOrbitingEmote(dialContainer, 2, R.drawable.ic_mova_mood_happy, "Happy", dpToPx(123), dpToPx(6), 50);
        addOrbitingEmote(dialContainer, 3, R.drawable.ic_mova_mood_anxious, "Anxious", dpToPx(200), dpToPx(44), 46);
        addOrbitingEmote(dialContainer, 4, R.drawable.ic_mova_mood_calm, "Calm", dpToPx(244), dpToPx(124), 46);

        // Layer D: Center label badge ("Mood")
        LinearLayout centerBadge = new LinearLayout(activity);
        centerBadge.setOrientation(LinearLayout.VERTICAL);
        centerBadge.setGravity(Gravity.CENTER);

        centerMoodTitle = new TextView(activity);
        centerMoodTitle.setText("Calm");
        centerMoodTitle.setTextSize(20f);
        centerMoodTitle.setTextColor(textPrimary);
        centerMoodTitle.setTypeface(null, Typeface.BOLD);
        centerMoodTitle.setGravity(Gravity.CENTER);

        centerMoodSubtitle = new TextView(activity);
        centerMoodSubtitle.setText("Today");
        centerMoodSubtitle.setTextSize(11.5f);
        centerMoodSubtitle.setTextColor(textSecondary);
        centerMoodSubtitle.setGravity(Gravity.CENTER);

        centerBadge.addView(centerMoodTitle);
        centerBadge.addView(centerMoodSubtitle);
        dialContainer.addView(centerBadge, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        dialCard.addView(dialContainer);

        // Clean 5-mood legend row below the dial (no overlap with emotes or ring)
        LinearLayout legendRow = new LinearLayout(activity);
        legendRow.setOrientation(LinearLayout.HORIZONTAL);
        legendRow.setGravity(Gravity.CENTER);
        legendRow.setPadding(dpToPx(4), dpToPx(8), dpToPx(4), 0);
        addLegendItem(legendRow, "Happy", MoodRingView.COLOR_HAPPY, 2);
        addLegendItem(legendRow, "Calm", MoodRingView.COLOR_CALM, 4);
        addLegendItem(legendRow, "Tired", MoodRingView.COLOR_TIRED, 1);
        addLegendItem(legendRow, "Anxious", MoodRingView.COLOR_ANXIOUS, 3);
        addLegendItem(legendRow, "Irritated", MoodRingView.COLOR_IRRITATED, 0);
        dialCard.addView(legendRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        applySelectedBadgeVisuals(selectedBadgeIndex);
        root.addView(dialCard);

        // ==========================================
        // 3. MOOD HISTORY SECTION
        // ==========================================
        LinearLayout historyHeader = new LinearLayout(activity);
        historyHeader.setOrientation(LinearLayout.HORIZONTAL);
        historyHeader.setGravity(Gravity.CENTER_VERTICAL);
        historyHeader.setPadding(0, dpToPx(4), 0, dpToPx(12));

        TextView historyTitle = new TextView(activity);
        historyTitle.setText("Mood History");
        historyTitle.setTextSize(18f);
        historyTitle.setTextColor(textPrimary);
        historyTitle.setTypeface(null, Typeface.BOLD);

        scanNowBtn = new TextView(activity);
        scanNowBtn.setText("Scan Now");
        scanNowBtn.setTextSize(13f);
        scanNowBtn.setTextColor(primaryColor);
        scanNowBtn.setTypeface(null, Typeface.BOLD);
        scanNowBtn.setGravity(Gravity.END);
        scanNowBtn.setOnClickListener(v -> {
            hapticEngine.triggerClick();
            activity.startActivity(new Intent(activity, MoodScanActivity.class));
        });

        historyHeader.addView(historyTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        historyHeader.addView(scanNowBtn);
        root.addView(historyHeader);

        historyListContainer = new LinearLayout(activity);
        historyListContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(historyListContainer);

        // ==========================================
        // 4. BOTTOM ACTION BUTTON ("Scan mood")
        // ==========================================
        MaterialButton findMoodBtn = new MaterialButton(activity);
        findMoodBtn.setText("Scan mood");
        findMoodBtn.setTextSize(15f);
        findMoodBtn.setTypeface(null, Typeface.BOLD);
        findMoodBtn.setAllCaps(false);
        findMoodBtn.setCornerRadius(dpToPx(24));
        findMoodBtn.setInsetTop(0);
        findMoodBtn.setInsetBottom(0);
        findMoodBtn.setBackgroundTintList(ColorStateList.valueOf(primaryColor));
        findMoodBtn.setTextColor(Color.WHITE);
        findMoodBtn.setOnClickListener(v -> {
            hapticEngine.triggerClick();
            activity.startActivity(new Intent(activity, MoodScanActivity.class));
        });
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(52));
        btnLp.setMargins(0, dpToPx(16), 0, dpToPx(8));
        root.addView(findMoodBtn, btnLp);

        scrollView.addView(root);

        xime.ui.layout.ReflectLayout reflectLayout = new xime.ui.layout.ReflectLayout(activity);
        reflectLayout.setReloadUIEnabled(true);
        reflectLayout.setOnReloadListener(() -> {
            observeMoods();
            reflectLayout.postDelayed(() -> reflectLayout.setReloading(false), 500);
        });
        reflectLayout.addView(scrollView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        addView(reflectLayout, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void addOrbitingEmote(FrameLayout container, int index, int drawableRes, String moodLabel,
                                  int leftMargin, int topMargin, int sizeDp) {
        FrameLayout badge = new FrameLayout(activity);
        emoteBadges[index] = badge;

        ImageView iv = new ImageView(activity);
        iv.setImageResource(drawableRes);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int pad = dpToPx(6);
        iv.setPadding(pad, pad, pad, pad);
        badge.addView(iv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dpToPx(sizeDp), dpToPx(sizeDp));
        lp.leftMargin = leftMargin;
        lp.topMargin = topMargin;
        container.addView(badge, lp);

        badge.setOnClickListener(v -> {
            hapticEngine.triggerClick();
            selectedBadgeIndex = index;
            applySelectedBadgeVisuals(index);
            centerMoodTitle.setText(moodLabel);
            centerMoodSubtitle.setText("Selected");
        });
    }

    private void addLegendItem(LinearLayout row, String label, int color, int badgeIndex) {
        LinearLayout item = new LinearLayout(activity);
        item.setOrientation(LinearLayout.HORIZONTAL);
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(dpToPx(5), dpToPx(4), dpToPx(5), dpToPx(4));

        View dot = new View(activity);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(color);
        dot.setBackground(dotBg);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dpToPx(7), dpToPx(7));
        dotLp.rightMargin = dpToPx(4);
        item.addView(dot, dotLp);

        TextView tv = new TextView(activity);
        tv.setText(label);
        tv.setTextSize(10.5f);
        tv.setTextColor(textSecondary);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setSingleLine(true);
        item.addView(tv);

        item.setOnClickListener(v -> {
            hapticEngine.triggerClick();
            selectedBadgeIndex = badgeIndex;
            applySelectedBadgeVisuals(badgeIndex);
            centerMoodTitle.setText(label);
            centerMoodSubtitle.setText("Selected");
        });

        row.addView(item);
    }

    private void applySelectedBadgeVisuals(int activeIndex) {
        int activeColor = (activeIndex >= 0 && activeIndex < emoteColors.length)
                ? emoteColors[activeIndex]
                : primaryColor;

        if (outerDial != null) {
            outerDial.setRingColor(activeColor);
        }
        if (centerMoodTitle != null) {
            centerMoodTitle.setTextColor(textPrimary);
        }

        for (int i = 0; i < emoteBadges.length; i++) {
            FrameLayout badge = emoteBadges[i];
            if (badge == null) continue;
            int color = emoteColors[i];
            boolean selected = (i == activeIndex);

            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dpToPx(15));
            // Translucent mood-matched tint keeps the colorful emote artwork crisp and legible in both Dark & Light mode
            int fillAlpha = selected ? 76 : 36;
            int strokeAlpha = selected ? 235 : 95;
            bg.setColor(Color.argb(fillAlpha, Color.red(color), Color.green(color), Color.blue(color)));
            bg.setStroke(dpToPx(selected ? 2 : 1), Color.argb(strokeAlpha, Color.red(color), Color.green(color), Color.blue(color)));
            badge.setBackground(bg);

            float scale = selected ? 1.08f : 1.0f;
            badge.animate().scaleX(scale).scaleY(scale).setDuration(180).start();
        }
    }

    private void observeMoods() {
        long sevenDaysAgo = System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L;
        MovaDatabase.getInstance(activity).moodDao().getHistory(sevenDaysAgo).observe(lifecycleOwner, moods -> {
            if (moods == null || moods.isEmpty()) {
                renderEmptyMoodState();
            } else {
                renderRealMoods(moods);
            }
        });
    }

    private void renderEmptyMoodState() {
        if (moodRing != null) {
            moodRing.setMoodWeights(0.25f, 0.25f, 0.20f, 0.15f, 0.15f);
        }
        selectedBadgeIndex = 4; // Calm
        applySelectedBadgeVisuals(selectedBadgeIndex);
        if (centerMoodTitle != null) {
            centerMoodTitle.setText("Calm");
            centerMoodSubtitle.setText("No scans yet");
        }
        if (historyListContainer != null) {
            historyListContainer.removeAllViews();
            TextView empty = new TextView(activity);
            empty.setText("No mood scans recorded yet. Tap \"Scan mood\" below to check in.");
            empty.setTextSize(13f);
            empty.setTextColor(textSecondary);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dpToPx(16), dpToPx(24), dpToPx(16), dpToPx(20));
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dpToPx(20));
            bg.setColor(cardSurface);
            bg.setStroke(dpToPx(1), dividerColor);
            empty.setBackground(bg);
            historyListContainer.addView(empty, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private void renderRealMoods(List<MoodEntity> moods) {
        int happyCount = 0;
        int calmCount = 0;
        int tiredCount = 0;
        int anxiousCount = 0;
        int irritatedCount = 0;

        historyListContainer.removeAllViews();
        SimpleDateFormat diffFmt = new SimpleDateFormat("hh:mm a", Locale.getDefault());

        for (int i = moods.size() - 1; i >= 0; i--) {
            MoodEntity m = moods.get(i);
            String label = m.moodLabel != null ? m.moodLabel : "NEUTRAL";
            int color = colorForMood(label);
            float progress = m.confidenceScore > 0 ? m.confidenceScore : 0.75f;

            if (label.contains("HAPPY") || label.contains("EXCITED")) {
                happyCount++;
            } else if (label.contains("IRRITATED") || label.contains("FRUSTRATED")) {
                irritatedCount++;
            } else if (label.contains("TIRED") || label.contains("SLEEP")) {
                tiredCount++;
            } else if (label.contains("ANXIOUS") || label.contains("OVERWHELMED")) {
                anxiousCount++;
            } else {
                calmCount++;
            }

            if (historyListContainer.getChildCount() < 6) {
                String friendlyTitle = formatMoodLabel(label);
                String sub = diffFmt.format(new Date(m.timestamp));
                historyListContainer.addView(createHistoryItem(m.timestamp, friendlyTitle, sub, color, progress));
            }
        }

        if (moodRing != null) {
            moodRing.setMoodWeights(happyCount, calmCount, tiredCount, anxiousCount, irritatedCount);
        }

        MoodEntity latest = moods.get(moods.size() - 1);
        if (latest != null) {
            selectedBadgeIndex = badgeIndexForMood(latest.moodLabel);
            applySelectedBadgeVisuals(selectedBadgeIndex);
            if (centerMoodTitle != null) {
                centerMoodTitle.setText(formatMoodShort(latest.moodLabel));
                centerMoodSubtitle.setText("Latest");
            }
        }
    }

    private View createHistoryItem(long timestamp, String title, String subtitle, int arcColor, float progress) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dpToPx(14), dpToPx(12), dpToPx(14), dpToPx(12));

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dpToPx(20));
        bg.setColor(cardSurface);
        bg.setStroke(dpToPx(1), dividerColor);
        row.setBackground(bg);

        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.setMargins(0, 0, 0, dpToPx(10));
        row.setLayoutParams(rowLp);

        LinearLayout dateBox = new LinearLayout(activity);
        dateBox.setOrientation(LinearLayout.VERTICAL);
        dateBox.setGravity(Gravity.CENTER);
        dateBox.setPadding(dpToPx(8), dpToPx(6), dpToPx(8), dpToPx(6));

        GradientDrawable dateBoxBg = new GradientDrawable();
        dateBoxBg.setCornerRadius(dpToPx(14));
        dateBoxBg.setColor(cardSurfaceHigh);
        dateBox.setBackground(dateBoxBg);

        SimpleDateFormat monthFmt = new SimpleDateFormat("MMM", Locale.getDefault());
        SimpleDateFormat dayFmt = new SimpleDateFormat("dd", Locale.getDefault());
        Date dateObj = new Date(timestamp);

        TextView monthTv = new TextView(activity);
        monthTv.setText(monthFmt.format(dateObj));
        monthTv.setTextSize(11f);
        monthTv.setTextColor(textSecondary);
        monthTv.setGravity(Gravity.CENTER);

        TextView dayTv = new TextView(activity);
        dayTv.setText(dayFmt.format(dateObj));
        dayTv.setTextSize(15f);
        dayTv.setTextColor(textPrimary);
        dayTv.setTypeface(null, Typeface.BOLD);
        dayTv.setGravity(Gravity.CENTER);

        dateBox.addView(monthTv);
        dateBox.addView(dayTv);
        row.addView(dateBox, new LinearLayout.LayoutParams(dpToPx(48), dpToPx(48)));

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setPadding(dpToPx(14), 0, dpToPx(8), 0);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);

        TextView titleTv = new TextView(activity);
        titleTv.setText(title);
        titleTv.setTextSize(15f);
        titleTv.setTextColor(textPrimary);
        titleTv.setTypeface(null, Typeface.BOLD);

        TextView subTv = new TextView(activity);
        subTv.setText(subtitle);
        subTv.setTextSize(12f);
        subTv.setTextColor(textSecondary);
        subTv.setPadding(0, dpToPx(3), 0, 0);

        textCol.addView(titleTv);
        textCol.addView(subTv);
        row.addView(textCol, textLp);

        CircularArcView arcView = new CircularArcView(activity);
        arcView.setArcColor(arcColor);
        arcView.setProgress(progress);
        row.addView(arcView, new LinearLayout.LayoutParams(dpToPx(44), dpToPx(44)));

        return row;
    }

    private static int colorForMood(String raw) {
        if (raw == null) return MoodRingView.COLOR_CALM;
        if (raw.contains("HAPPY") || raw.contains("EXCITED")) return MoodRingView.COLOR_HAPPY;
        if (raw.contains("IRRITATED") || raw.contains("FRUSTRATED")) return MoodRingView.COLOR_IRRITATED;
        if (raw.contains("TIRED") || raw.contains("SLEEP")) return MoodRingView.COLOR_TIRED;
        if (raw.contains("ANXIOUS") || raw.contains("OVERWHELMED")) return MoodRingView.COLOR_ANXIOUS;
        return MoodRingView.COLOR_CALM;
    }

    private static int badgeIndexForMood(String raw) {
        if (raw == null) return 4;
        if (raw.contains("IRRITATED") || raw.contains("FRUSTRATED")) return 0;
        if (raw.contains("TIRED") || raw.contains("SLEEP")) return 1;
        if (raw.contains("HAPPY") || raw.contains("EXCITED")) return 2;
        if (raw.contains("ANXIOUS") || raw.contains("OVERWHELMED")) return 3;
        return 4;
    }

    private String formatMoodLabel(String raw) {
        if (raw == null) return "Calm & Balanced";
        if (raw.contains("HAPPY") || raw.contains("EXCITED")) return "Excited / Happy";
        if (raw.contains("IRRITATED") || raw.contains("FRUSTRATED")) return "Irritated / Frustrated";
        if (raw.contains("TIRED") || raw.contains("SLEEP")) return "Tired / Sleepy";
        if (raw.contains("ANXIOUS") || raw.contains("OVERWHELMED")) return "Anxious / Overwhelmed";
        return "Calm & Balanced";
    }

    private String formatMoodShort(String raw) {
        if (raw == null) return "Calm";
        if (raw.contains("HAPPY") || raw.contains("EXCITED")) return "Happy";
        if (raw.contains("IRRITATED") || raw.contains("FRUSTRATED")) return "Irritated";
        if (raw.contains("TIRED") || raw.contains("SLEEP")) return "Tired";
        if (raw.contains("ANXIOUS") || raw.contains("OVERWHELMED")) return "Anxious";
        return "Calm";
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }
}
