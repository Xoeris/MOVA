package com.xoeris.android.app.mova.fragment;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import xime.ui.common.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

import androidx.core.widget.NestedScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.google.android.material.button.MaterialButton;
import com.xoeris.android.app.mova.database.MovaDatabase;
import com.xoeris.android.app.mova.database.MoodEntity;
import com.xoeris.android.app.mova.database.TaskEntity;
import com.xoeris.android.app.mova.dialog.QuestEditorDialog;
import com.xoeris.android.app.mova.manager.ThemeManager;
import com.xoeris.android.app.mova.activity.BaseActivity;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import xime.animation.LayoutMorpher;
import xime.haptic.HapticEngine;
import xime.ui.layout.BlurLayout;
import xime.ui.view.ChartView;
import xime.ui.dialog.DatePickerDialog;
import xime.ui.dialog.Dialog;

public class DashboardFragment extends FrameLayout {

    private final BaseActivity scene;
    private final HapticEngine hapticEngine;
    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private Runnable clockRunnable;

    // Theme palette — resolved once when the viewport is built (the host Activity is recreated
    // whenever the appearance changes, so the values stay in sync with the active theme).
    private final ThemeManager themeManager;
    private final int primaryColor;
    private final int textPrimary;
    private final int textSecondary;
    private final int textDisabled;
    private final int cardSurface;
    private final int cardSurfaceHigh;
    private final int dividerColor;
    private final int accentSecondary;
    private final int trackSurface;
    private final int glassTint;
    private final int strongGlassTint;

    private TextView nameText;
    private TextView activeTasksSubtitle;
    private TextView dailyTaskCounterText;
    private View dailyProgressBarFill;
    private TextView dateSubtitle;
    private TextView timeSubtitle;
    private HorizontalScrollView daysScroll;
    private LinearLayout weekDaysContainer;
    private LinearLayout timelineContainer;
    private LinearLayout mainLayout;

    private final Calendar selectedCalendar = Calendar.getInstance();
    private List<TaskEntity> currentTasks = new ArrayList<>();

    private boolean isCalendarExpanded = false;
    private int calendarViewLevel = 0; // 0 = Days Grid, 1 = Months Grid, 2 = Years Grid
    private FrameLayout calendarContainer;
    private int savedScrollX = -1;

    public DashboardFragment(BaseActivity scene) {
        super(scene);
        this.scene = scene;
        this.hapticEngine = new HapticEngine(scene);
        this.themeManager = ThemeManager.getInstance(scene);
        this.primaryColor = themeManager.getPrimaryColor();
        this.textPrimary = themeManager.getOnSurfaceColor(scene);
        this.textSecondary = themeManager.getTextSecondaryColor(scene);
        this.textDisabled = themeManager.getTextDisabledColor(scene);
        this.cardSurface = themeManager.getCardColor(scene);
        this.cardSurfaceHigh = themeManager.getCardHighColor(scene);
        this.dividerColor = themeManager.getDividerColor(scene);
        this.accentSecondary = themeManager.getAccentSecondaryColor(scene);
        this.trackSurface = themeManager.getTrackSurfaceColor(scene);
        this.glassTint = themeManager.getGlassTint(scene);
        this.strongGlassTint = themeManager.getStrongGlassTint(scene);

        initUI();
        observeData();
        startLiveClock();
    }

    public interface OnViewportScrollListener {
        void onScroll(int scrollY);
    }

    private OnViewportScrollListener scrollListener;

    public void setOnScrollListener(OnViewportScrollListener listener) {
        this.scrollListener = listener;
    }

    private void initUI() {
        NestedScrollView scrollView = new NestedScrollView(scene);
        scrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scrollView.setClipToPadding(false);
        int topPadding = dpToPx(130);
        int bottomPadding = dpToPx(130);
        scrollView.setPadding(dpToPx(16), topPadding, dpToPx(16), bottomPadding);

        scrollView.setOnScrollChangeListener(new NestedScrollView.OnScrollChangeListener() {
            @Override
            public void onScrollChange(NestedScrollView v, int scrollX, int scrollY, int oldScrollX, int oldScrollY) {
                if (scrollListener != null) {
                    scrollListener.onScroll(scrollY);
                }
            }
        });

        mainLayout = new LinearLayout(scene);
        mainLayout.setOrientation(LinearLayout.VERTICAL);

        // ==========================================
        // 1. TOP PROFILE HEADER BAR
        // ==========================================
        LinearLayout topProfileRow = new LinearLayout(scene);
        topProfileRow.setOrientation(LinearLayout.HORIZONTAL);
        topProfileRow.setGravity(Gravity.CENTER_VERTICAL);
        topProfileRow.setPadding(0, dpToPx(8), 0, dpToPx(16));

        FrameLayout avatarFrame = new FrameLayout(scene);
        int avatarSize = dpToPx(50);
        LinearLayout.LayoutParams avatarLp = new LinearLayout.LayoutParams(avatarSize, avatarSize);
        avatarFrame.setLayoutParams(avatarLp);

        GradientDrawable avatarBg = new GradientDrawable();
        avatarBg.setShape(GradientDrawable.OVAL);
        avatarBg.setColors(new int[]{Color.parseColor("#38BDF8"), Color.parseColor("#0284C7")});
        avatarFrame.setBackground(avatarBg);

        android.content.SharedPreferences prefs = scene.getSharedPreferences("mova_prefs", android.content.Context.MODE_PRIVATE);
        String savedName = prefs.getString("user_display_name", "Jackson Ruth");

        TextView avatarText = new TextView(scene);
        avatarText.setText(getInitials(savedName));
        avatarText.setTextSize(18f);
        avatarText.setTextColor(Color.WHITE);
        avatarText.setTypeface(null, android.graphics.Typeface.BOLD);
        avatarText.setGravity(Gravity.CENTER);
        avatarFrame.addView(avatarText, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout nameCol = new LinearLayout(scene);
        nameCol.setOrientation(LinearLayout.VERTICAL);
        nameCol.setPadding(dpToPx(14), 0, dpToPx(14), 0);

        nameText = new TextView(scene);
        nameText.setText(savedName);
        nameText.setTextSize(20f);
        nameText.setTextColor(textPrimary);
        nameText.setTypeface(null, android.graphics.Typeface.BOLD);

        activeTasksSubtitle = new TextView(scene);
        activeTasksSubtitle.setText("Daily Workspace");
        activeTasksSubtitle.setTextSize(14f);
        activeTasksSubtitle.setTextColor(accentSecondary);
        activeTasksSubtitle.setTypeface(null, android.graphics.Typeface.BOLD);

        nameCol.addView(nameText);
        nameCol.addView(activeTasksSubtitle);

        BlurLayout statusPill = new BlurLayout(scene);
        statusPill.setCornerRadius(24f);
        statusPill.setBlurRadius(16f);
        statusPill.setGlassTint(trackSurface);
        statusPill.setShowBorder(true);

        TextView statusPillText = new TextView(scene);
        statusPillText.setText("📅 Today");
        statusPillText.setTextSize(14f);
        statusPillText.setTextColor(textPrimary);
        statusPillText.setTypeface(null, android.graphics.Typeface.BOLD);
        statusPillText.setPadding(dpToPx(16), dpToPx(10), dpToPx(16), dpToPx(10));
        statusPill.addView(statusPillText);

        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        topProfileRow.addView(avatarFrame);
        topProfileRow.addView(nameCol, nameLp);
        topProfileRow.addView(statusPill);

        // ==========================================
        // 2. MAIN FOCUS OVERVIEW CARD
        // ==========================================
        FrameLayout heroCard = new FrameLayout(scene);

        // Illustrated background (xoeris_stay_on_track.svg) with a left scrim so the text stays readable.
        ImageView heroArt = new ImageView(scene);
        heroArt.setImageResource(com.xoeris.android.app.mova.R.drawable.xoeris_stay_on_track);
        heroArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
        heroCard.addView(heroArt, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        View heroScrim = new View(scene);
        GradientDrawable scrim = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.parseColor("#C0062B54"), Color.parseColor("#66062B54"), Color.TRANSPARENT});
        heroScrim.setBackground(scrim);
        heroCard.addView(heroScrim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        heroCard.setClipToOutline(true);
        heroCard.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dpToPx(25));
            }
        });

        LinearLayout heroCardContent = new LinearLayout(scene);
        heroCardContent.setOrientation(LinearLayout.VERTICAL);
        heroCardContent.setPadding(dpToPx(28), dpToPx(24), dpToPx(170), dpToPx(24));

        TextView mainLabelText = new TextView(scene);
        mainLabelText.setText("Daily Focus");
        mainLabelText.setTextSize(14f);
        mainLabelText.setTextColor(Color.parseColor("#E0F2FE"));

        TextView focusHeadlineText = new TextView(scene);
        focusHeadlineText.setText("Stay on Track Today");
        focusHeadlineText.setTextSize(24f);
        focusHeadlineText.setTextColor(Color.WHITE);
        focusHeadlineText.setTypeface(null, android.graphics.Typeface.BOLD);
        focusHeadlineText.setPadding(0, dpToPx(4), 0, dpToPx(12));

        MaterialButton quickAddBtn = new MaterialButton(scene);
        quickAddBtn.setText("+ Add New Task");
        quickAddBtn.setTextSize(15f);
        quickAddBtn.setCornerRadius(dpToPx(100));
        quickAddBtn.setBackgroundColor(Color.WHITE);
        quickAddBtn.setTextColor(Color.parseColor("#0369A1"));
        quickAddBtn.setTypeface(null, android.graphics.Typeface.BOLD);
        quickAddBtn.setPadding(0, 0, 0, 0);
        quickAddBtn.setInsetTop(0);
        quickAddBtn.setInsetBottom(0);
        quickAddBtn.setOnClickListener(v -> {
            hapticEngine.triggerClick();
            showAddTaskDialog(null);
        });

        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(48));

        heroCardContent.addView(mainLabelText);
        heroCardContent.addView(focusHeadlineText);
        // Spacer pushes the button to the bottom of the card.
        heroCardContent.addView(new View(scene), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        heroCardContent.addView(quickAddBtn, addLp);
        heroCard.addView(heroCardContent, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams heroCardLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(225));
        heroCardLp.setMargins(0, 0, 0, dpToPx(20));

        // ==========================================
        // 3. QUICK ACTION SHORTCUTS (PLAN, SPRINT, TIMELINE)
        // ==========================================
        LinearLayout actionGridRow = new LinearLayout(scene);
        actionGridRow.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout.LayoutParams cardColLp = new LinearLayout.LayoutParams(0, dpToPx(88), 1f);
        cardColLp.setMargins(0, 0, dpToPx(8), 0);

        GradientDrawable actionCardBg = new GradientDrawable();
        actionCardBg.setCornerRadius(dpToPx(12));
        actionCardBg.setColor(cardSurface);

        FrameLayout card1 = new FrameLayout(scene);
        card1.setBackground(actionCardBg);
        LinearLayout card1Content = createActionCardContent("📅", "Calendar");
        card1.addView(card1Content);
        card1.setOnClickListener(v -> toggleCalendarExpansion());

        GradientDrawable actionCardBg2 = new GradientDrawable();
        actionCardBg2.setCornerRadius(dpToPx(12));
        actionCardBg2.setColor(cardSurface);

        FrameLayout card2 = new FrameLayout(scene);
        card2.setBackground(actionCardBg2);
        LinearLayout card2Content = createActionCardContent("⚡", "Priority");
        card2.addView(card2Content);
        card2.setOnClickListener(v -> {
            hapticEngine.triggerClick();
            Toast.makeText(scene, "Showing tasks sorted by priority", Toast.LENGTH_SHORT).show();
            renderTimeline();
        });

        GradientDrawable actionCardBg3 = new GradientDrawable();
        actionCardBg3.setCornerRadius(dpToPx(12));
        actionCardBg3.setColor(cardSurface);

        FrameLayout card3 = new FrameLayout(scene);
        card3.setBackground(actionCardBg3);
        LinearLayout card3Content = createActionCardContent("✍️", "New Task");
        card3.addView(card3Content);
        card3.setOnClickListener(v -> showAddTaskDialog(null));

        LinearLayout.LayoutParams card3ColLp = new LinearLayout.LayoutParams(0, dpToPx(88), 1f);

        actionGridRow.addView(card1, cardColLp);
        actionGridRow.addView(card2, cardColLp);
        actionGridRow.addView(card3, card3ColLp);

        LinearLayout.LayoutParams actionGridLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionGridLp.setMargins(0, 0, 0, dpToPx(24));

        // ==========================================
        // 4. DAILY TASKS SECTION (PROGRESS BAR & FRACTION 1/5)
        // ==========================================
        LinearLayout dailyTasksHeaderRow = new LinearLayout(scene);
        dailyTasksHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        dailyTasksHeaderRow.setGravity(Gravity.CENTER_VERTICAL);
        dailyTasksHeaderRow.setPadding(0, 0, 0, dpToPx(8));

        TextView dailyTasksTitle = new TextView(scene);
        dailyTasksTitle.setText("Daily tasks");
        dailyTasksTitle.setTextSize(20f);
        dailyTasksTitle.setTextColor(textPrimary);
        dailyTasksTitle.setTypeface(null, android.graphics.Typeface.BOLD);

        dailyTaskCounterText = new TextView(scene);
        dailyTaskCounterText.setText("1/5");
        dailyTaskCounterText.setTextSize(15f);
        dailyTaskCounterText.setTextColor(textSecondary);
        dailyTaskCounterText.setTypeface(null, android.graphics.Typeface.BOLD);

        LinearLayout.LayoutParams dtTitleLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dailyTasksHeaderRow.addView(dailyTasksTitle, dtTitleLp);
        dailyTasksHeaderRow.addView(dailyTaskCounterText);

        FrameLayout dailyProgressBarContainer = new FrameLayout(scene);
        int barHeight = dpToPx(10);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, barHeight);
        pbLp.setMargins(0, 0, 0, dpToPx(24));
        dailyProgressBarContainer.setLayoutParams(pbLp);

        GradientDrawable pbBg = new GradientDrawable();
        pbBg.setCornerRadius(dpToPx(5));
        pbBg.setColor(trackSurface);
        dailyProgressBarContainer.setBackground(pbBg);

        dailyProgressBarFill = new View(scene);
        FrameLayout.LayoutParams fillLp = new FrameLayout.LayoutParams(dpToPx(70), barHeight);
        dailyProgressBarFill.setLayoutParams(fillLp);

        GradientDrawable fillBg = new GradientDrawable();
        fillBg.setCornerRadius(dpToPx(5));
        fillBg.setColors(new int[]{Color.parseColor("#38BDF8"), Color.parseColor("#0284C7")});
        dailyProgressBarFill.setBackground(fillBg);
        dailyProgressBarContainer.addView(dailyProgressBarFill);

        // ==========================================
        // 5. TASK MANAGEMENT HEADER, REAL CALENDAR & TIMELINE
        // ==========================================
        LinearLayout headerRow = new LinearLayout(scene);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(0, dpToPx(8), 0, dpToPx(12));

        TextView headerTitle = new TextView(scene);
        headerTitle.setText("Task Management");
        headerTitle.setTextSize(24f);
        headerTitle.setTextColor(textPrimary);
        headerTitle.setTypeface(null, android.graphics.Typeface.BOLD);

        MaterialButton addBtn = new MaterialButton(scene);
        addBtn.setText("＋");
        addBtn.setTextSize(20f);
        addBtn.setCornerRadius(dpToPx(24));
        addBtn.setPadding(0, 0, 0, 0);
        addBtn.setMinimumWidth(dpToPx(48));
        addBtn.setMinimumHeight(dpToPx(48));
        addBtn.setBackgroundColor(Color.parseColor("#4F80FF"));
        addBtn.setTextColor(Color.WHITE);
        addBtn.setOnClickListener(v -> showAddTaskDialog(null));

        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        headerRow.addView(headerTitle, titleLp);
        headerRow.addView(addBtn);

        dateSubtitle = new TextView(scene);
        dateSubtitle.setTextSize(14f);
        dateSubtitle.setTextColor(textSecondary);
        dateSubtitle.setTypeface(null, android.graphics.Typeface.BOLD);

        timeSubtitle = new TextView(scene);
        timeSubtitle.setTextSize(14f);
        timeSubtitle.setTextColor(accentSecondary);
        timeSubtitle.setTypeface(null, android.graphics.Typeface.BOLD);
        timeSubtitle.setGravity(Gravity.END);

        calendarContainer = new FrameLayout(scene);

        daysScroll = new HorizontalScrollView(scene);
        daysScroll.setHorizontalScrollBarEnabled(false);

        weekDaysContainer = new LinearLayout(scene);
        weekDaysContainer.setOrientation(LinearLayout.HORIZONTAL);
        weekDaysContainer.setPadding(0, dpToPx(8), 0, dpToPx(12));
        renderWeekDays();
        daysScroll.addView(weekDaysContainer);
        calendarContainer.addView(daysScroll);

        LinearLayout dateRow = new LinearLayout(scene);
        dateRow.setOrientation(LinearLayout.HORIZONTAL);
        dateRow.setPadding(0, dpToPx(8), 0, dpToPx(16));

        dateRow.setOnClickListener(v -> toggleCalendarExpansion());
        dateSubtitle.setOnClickListener(v -> toggleCalendarExpansion());

        LinearLayout.LayoutParams dateLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dateRow.addView(dateSubtitle, dateLp);
        dateRow.addView(timeSubtitle);

        timelineContainer = new LinearLayout(scene);
        timelineContainer.setOrientation(LinearLayout.VERTICAL);
        renderTimeline();

        // Performance & Mood Analytics Chart (Using xime.ui.view.ChartView)
        ChartView chartView = new ChartView(scene);
        chartView.setCornerRadius(25f);
        chartView.setDrawCardBackground(true);

        LinearLayout.LayoutParams chartLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(220));
        chartLp.setMargins(0, 0, 0, dpToPx(24));
        chartView.setLayoutParams(chartLp);

        // Assemble all rows in mainLayout (Top profile header handled by HeaderMenu)
        mainLayout.addView(heroCard, heroCardLp);
        mainLayout.addView(actionGridRow, actionGridLp);
        mainLayout.addView(dailyTasksHeaderRow);
        mainLayout.addView(dailyProgressBarContainer);
        mainLayout.addView(chartView, chartLp);
        mainLayout.addView(headerRow);
        mainLayout.addView(calendarContainer);
        mainLayout.addView(dateRow);
        mainLayout.addView(timelineContainer);

        scrollView.addView(mainLayout);
        xime.ui.layout.ReflectLayout reflectLayout = new xime.ui.layout.ReflectLayout(scene);
        reflectLayout.setReloadUIEnabled(true);
        reflectLayout.setOnReloadListener(() -> {
            observeData();
            reflectLayout.postDelayed(() -> reflectLayout.setReloading(false), 500);
        });
        reflectLayout.addView(scrollView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        addView(reflectLayout, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private LinearLayout createActionCardContent(String iconEmoji, String title) {
        LinearLayout content = new LinearLayout(scene);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER);
        content.setPadding(dpToPx(8), dpToPx(12), dpToPx(8), dpToPx(12));

        TextView iconTv = new TextView(scene);
        iconTv.setText(iconEmoji);
        iconTv.setTextSize(24f);
        iconTv.setGravity(Gravity.CENTER);

        TextView titleTv = new TextView(scene);
        titleTv.setText(title);
        titleTv.setTextSize(13f);
        titleTv.setTextColor(textSecondary);
        titleTv.setGravity(Gravity.CENTER);
        titleTv.setPadding(0, dpToPx(4), 0, 0);

        content.addView(iconTv);
        content.addView(titleTv);
        return content;
    }

    private void toggleCalendarExpansion() {
        hapticEngine.triggerClick();
        if (!isCalendarExpanded && daysScroll != null) {
            savedScrollX = daysScroll.getScrollX();
        }
        isCalendarExpanded = !isCalendarExpanded;
        refreshCalendarView();
    }

    private void refreshCalendarView() {
        if (calendarContainer == null) return;
        LayoutMorpher.morph(calendarContainer, 350, () -> {
            calendarContainer.removeAllViews();
            if (isCalendarExpanded) {
                renderExpandedCalendarGrid();
            } else {
                calendarContainer.addView(daysScroll);
                renderWeekDays();
            }
        });
    }

    private void renderExpandedCalendarGrid() {
        BlurLayout blurCard = new BlurLayout(scene);
        blurCard.setCornerRadius(24f);
        blurCard.setBlurRadius(20f);
        blurCard.setGlassTint(strongGlassTint);
        blurCard.setShowBorder(true);
        blurCard.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        LinearLayout cardLayout = new LinearLayout(scene);
        cardLayout.setOrientation(LinearLayout.VERTICAL);
        cardLayout.setPadding(dpToPx(12), dpToPx(16), dpToPx(12), dpToPx(16));
        cardLayout.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final Calendar pickerCal = (Calendar) selectedCalendar.clone();

        LinearLayout monthHeader = new LinearLayout(scene);
        monthHeader.setOrientation(LinearLayout.HORIZONTAL);
        monthHeader.setGravity(Gravity.CENTER_VERTICAL);
        monthHeader.setPadding(dpToPx(4), 0, dpToPx(4), dpToPx(12));

        MaterialButton prevBtn = new MaterialButton(scene);
        prevBtn.setText("◀");
        prevBtn.setTextSize(14f);
        prevBtn.setTextColor(textPrimary);
        prevBtn.setBackgroundColor(Color.TRANSPARENT);

        TextView monthTitle = new TextView(scene);
        monthTitle.setTextSize(16f);
        monthTitle.setTextColor(textPrimary);
        monthTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        monthTitle.setGravity(Gravity.CENTER);

        MaterialButton nextBtn = new MaterialButton(scene);
        nextBtn.setText("▶");
        nextBtn.setTextSize(14f);
        nextBtn.setTextColor(textPrimary);
        nextBtn.setBackgroundColor(Color.TRANSPARENT);

        TextView collapseBtn = new TextView(scene);
        collapseBtn.setText("▲");
        collapseBtn.setTextSize(14f);
        collapseBtn.setTextColor(textSecondary);
        collapseBtn.setPadding(dpToPx(8), 0, 0, 0);

        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        monthHeader.addView(prevBtn);
        monthHeader.addView(monthTitle, titleLp);
        monthHeader.addView(nextBtn);
        monthHeader.addView(collapseBtn);
        cardLayout.addView(monthHeader);

        LinearLayout daysOfWeekRow = new LinearLayout(scene);
        daysOfWeekRow.setOrientation(LinearLayout.HORIZONTAL);
        daysOfWeekRow.setPadding(0, 0, 0, dpToPx(8));
        String[] daysOfWeek = {"S", "M", "T", "W", "T", "F", "S"};
        for (String d : daysOfWeek) {
            TextView dTv = new TextView(scene);
            dTv.setText(d);
            dTv.setTextSize(12f);
            dTv.setTextColor(textSecondary);
            dTv.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            daysOfWeekRow.addView(dTv, dLp);
        }
        cardLayout.addView(daysOfWeekRow);

        LinearLayout gridContainer = new LinearLayout(scene);
        gridContainer.setOrientation(LinearLayout.VERTICAL);
        cardLayout.addView(gridContainer);

        monthTitle.setOnClickListener(v -> {
            hapticEngine.triggerClick();
            calendarViewLevel = (calendarViewLevel + 1) % 3;
            refreshCalendarView();
        });

        Runnable updateGrid = new Runnable() {
            @Override
            public void run() {
                gridContainer.removeAllViews();

                if (calendarViewLevel == 2) {
                    // --- LEVEL 2: YEARS GRID ---
                    int baseYear = pickerCal.get(Calendar.YEAR);
                    int startYear = baseYear - 6; // 12-year window (3 rows x 4 cols)
                    int endYear = startYear + 11;
                    monthTitle.setText(startYear + " - " + endYear);
                    daysOfWeekRow.setVisibility(View.GONE);

                    for (int row = 0; row < 3; row++) {
                        LinearLayout rowLayout = new LinearLayout(scene);
                        rowLayout.setOrientation(LinearLayout.HORIZONTAL);
                        rowLayout.setPadding(0, dpToPx(6), 0, dpToPx(6));

                        for (int col = 0; col < 4; col++) {
                            int yearVal = startYear + (row * 4 + col);
                            boolean isSelYear = (yearVal == selectedCalendar.get(Calendar.YEAR));

                            TextView yearCell = new TextView(scene);
                            yearCell.setText(String.valueOf(yearVal));
                            yearCell.setTextSize(14f);
                            yearCell.setGravity(Gravity.CENTER);
                            yearCell.setTypeface(null, android.graphics.Typeface.BOLD);

                            int cellHeight = dpToPx(50);
                            LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(0, cellHeight, 1f);
                            cellLp.setMargins(dpToPx(4), 0, dpToPx(4), 0);
                            yearCell.setLayoutParams(cellLp);

                            GradientDrawable bg = new GradientDrawable();
                            bg.setCornerRadius(dpToPx(16));
                            if (isSelYear) {
                                bg.setColors(new int[]{Color.parseColor("#4F80FF"), Color.parseColor("#2550D6")});
                                yearCell.setTextColor(Color.WHITE);
                            } else {
                                bg.setColor(cardSurface);
                                yearCell.setTextColor(textPrimary);
                            }
                            yearCell.setBackground(bg);

                            yearCell.setOnClickListener(yv -> {
                                hapticEngine.triggerClick();
                                pickerCal.set(Calendar.YEAR, yearVal);
                                selectedCalendar.set(Calendar.YEAR, yearVal);
                                calendarViewLevel = 1; // Jump down to Months Grid
                                refreshCalendarView();
                            });

                            rowLayout.addView(yearCell);
                        }
                        gridContainer.addView(rowLayout);
                    }
                } else if (calendarViewLevel == 1) {
                    // --- LEVEL 1: MONTHS GRID ---
                    monthTitle.setText(String.valueOf(pickerCal.get(Calendar.YEAR)));
                    daysOfWeekRow.setVisibility(View.GONE);

                    String[] months = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
                    int curMonth = pickerCal.get(Calendar.MONTH);

                    for (int row = 0; row < 3; row++) {
                        LinearLayout rowLayout = new LinearLayout(scene);
                        rowLayout.setOrientation(LinearLayout.HORIZONTAL);
                        rowLayout.setPadding(0, dpToPx(6), 0, dpToPx(6));

                        for (int col = 0; col < 4; col++) {
                            int mIndex = row * 4 + col;
                            boolean isSelMonth = (mIndex == curMonth);

                            TextView monthCell = new TextView(scene);
                            monthCell.setText(months[mIndex]);
                            monthCell.setTextSize(14f);
                            monthCell.setGravity(Gravity.CENTER);
                            monthCell.setTypeface(null, android.graphics.Typeface.BOLD);

                            int cellHeight = dpToPx(50);
                            LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(0, cellHeight, 1f);
                            cellLp.setMargins(dpToPx(4), 0, dpToPx(4), 0);
                            monthCell.setLayoutParams(cellLp);

                            GradientDrawable bg = new GradientDrawable();
                            bg.setCornerRadius(dpToPx(16));
                            if (isSelMonth) {
                                bg.setColors(new int[]{Color.parseColor("#4F80FF"), Color.parseColor("#2550D6")});
                                monthCell.setTextColor(Color.WHITE);
                            } else {
                                bg.setColor(cardSurface);
                                monthCell.setTextColor(textPrimary);
                            }
                            monthCell.setBackground(bg);

                            monthCell.setOnClickListener(mv -> {
                                hapticEngine.triggerClick();
                                pickerCal.set(Calendar.MONTH, mIndex);
                                selectedCalendar.set(Calendar.YEAR, pickerCal.get(Calendar.YEAR));
                                selectedCalendar.set(Calendar.MONTH, mIndex);
                                calendarViewLevel = 0; // Jump down to Days Grid
                                refreshCalendarView();
                                updateDateLabels();
                                renderTimeline();
                            });

                            rowLayout.addView(monthCell);
                        }
                        gridContainer.addView(rowLayout);
                    }
                } else {
                    // --- LEVEL 0: DAYS GRID ---
                    daysOfWeekRow.setVisibility(View.VISIBLE);
                    SimpleDateFormat monthFmt = new SimpleDateFormat("MMMM yyyy", Locale.getDefault());
                    monthTitle.setText(monthFmt.format(pickerCal.getTime()));

                    Calendar calIter = (Calendar) pickerCal.clone();
                    calIter.set(Calendar.DAY_OF_MONTH, 1);
                    int firstDayOfWeek = calIter.get(Calendar.DAY_OF_WEEK) - 1;

                    calIter.add(Calendar.DAY_OF_MONTH, -firstDayOfWeek);

                    SimpleDateFormat dayKeyFmt = new SimpleDateFormat("yyyyMMdd", Locale.getDefault());

                    for (int row = 0; row < 6; row++) {
                        LinearLayout rowLayout = new LinearLayout(scene);
                        rowLayout.setOrientation(LinearLayout.HORIZONTAL);
                        rowLayout.setPadding(0, dpToPx(3), 0, dpToPx(3));

                        for (int col = 0; col < 7; col++) {
                            final Calendar cellCal = (Calendar) calIter.clone();
                            boolean isSelected = isSameDay(cellCal, selectedCalendar);
                            boolean isCurrentMonth = cellCal.get(Calendar.MONTH) == pickerCal.get(Calendar.MONTH);
                            boolean isToday = isSameDay(cellCal, Calendar.getInstance());

                            LinearLayout dayPillCell = new LinearLayout(scene);
                            dayPillCell.setOrientation(LinearLayout.VERTICAL);
                            dayPillCell.setGravity(Gravity.CENTER);
                            dayPillCell.setTransitionName("date_pill_" + dayKeyFmt.format(cellCal.getTime()));

                            int cellHeight = dpToPx(56);
                            LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(0, cellHeight, 1f);
                            cellLp.setMargins(dpToPx(2), 0, dpToPx(2), 0);
                            dayPillCell.setLayoutParams(cellLp);

                            GradientDrawable bg = new GradientDrawable();
                            bg.setCornerRadius(dpToPx(24));
                            if (isSelected) {
                                bg.setColors(new int[]{Color.parseColor("#4F80FF"), Color.parseColor("#2550D6")});
                            } else if (isToday) {
                                bg.setColor(cardSurfaceHigh);
                                bg.setStroke(dpToPx(2), Color.parseColor("#4F80FF"));
                            } else {
                                bg.setColor(cardSurface);
                            }
                            dayPillCell.setBackground(bg);

                            TextView numText = new TextView(scene);
                            numText.setText(String.valueOf(cellCal.get(Calendar.DAY_OF_MONTH)));
                            numText.setTextSize(14f);
                            numText.setGravity(Gravity.CENTER);
                            numText.setTextColor(isSelected ? Color.WHITE : (isToday ? primaryColor : (isCurrentMonth ? textPrimary : textDisabled)));
                            numText.setTypeface(null, android.graphics.Typeface.BOLD);

                            SimpleDateFormat letterFmt = new SimpleDateFormat("E", Locale.getDefault());
                            TextView letterText = new TextView(scene);
                            letterText.setText(letterFmt.format(cellCal.getTime()).substring(0, 1).toUpperCase());
                            letterText.setTextSize(10f);
                            letterText.setGravity(Gravity.CENTER);
                            letterText.setTextColor(isSelected ? Color.parseColor("#D0E0FF") : (isCurrentMonth ? textSecondary : textDisabled));

                            dayPillCell.addView(numText);
                            dayPillCell.addView(letterText);

                            dayPillCell.setOnClickListener(v -> {
                                hapticEngine.triggerClick();
                                selectedCalendar.setTime(cellCal.getTime());
                                isCalendarExpanded = false;
                                calendarViewLevel = 0;
                                refreshCalendarView();
                                updateDateLabels();
                                renderTimeline();
                            });

                            rowLayout.addView(dayPillCell);
                            calIter.add(Calendar.DAY_OF_MONTH, 1);
                        }
                        gridContainer.addView(rowLayout);
                        if (row > 3 && calIter.get(Calendar.MONTH) != pickerCal.get(Calendar.MONTH)) {
                            break;
                        }
                    }
                }
            }
        };

        prevBtn.setOnClickListener(v -> {
            hapticEngine.triggerClick();
            if (calendarViewLevel == 2) {
                pickerCal.add(Calendar.YEAR, -12);
            } else if (calendarViewLevel == 1) {
                pickerCal.add(Calendar.YEAR, -1);
            } else {
                pickerCal.add(Calendar.MONTH, -1);
            }
            updateGrid.run();
        });

        nextBtn.setOnClickListener(v -> {
            hapticEngine.triggerClick();
            if (calendarViewLevel == 2) {
                pickerCal.add(Calendar.YEAR, 12);
            } else if (calendarViewLevel == 1) {
                pickerCal.add(Calendar.YEAR, 1);
            } else {
                pickerCal.add(Calendar.MONTH, 1);
            }
            updateGrid.run();
        });

        collapseBtn.setOnClickListener(v -> {
            hapticEngine.triggerClick();
            if (calendarViewLevel > 0) {
                calendarViewLevel--;
            } else {
                isCalendarExpanded = false;
            }
            refreshCalendarView();
        });

        updateGrid.run();
        blurCard.addView(cardLayout);
        calendarContainer.addView(blurCard);
    }

    private void renderWeekDays() {
        if (weekDaysContainer == null) return;
        weekDaysContainer.removeAllViews();

        Calendar cal = (Calendar) selectedCalendar.clone();
        cal.add(Calendar.DAY_OF_YEAR, -14); // 2 weeks back to 2 weeks forward (centered around selected date)

        SimpleDateFormat dayNumFormat = new SimpleDateFormat("d", Locale.getDefault());
        SimpleDateFormat dayLetterFormat = new SimpleDateFormat("E", Locale.getDefault());
        SimpleDateFormat dayKeyFmt = new SimpleDateFormat("yyyyMMdd", Locale.getDefault());

        View targetSelectedView = null;

        for (int i = 0; i < 28; i++) {
            final Calendar dayCal = (Calendar) cal.clone();
            boolean isSelected = isSameDay(dayCal, selectedCalendar);
            boolean isToday = isSameDay(dayCal, Calendar.getInstance());

            LinearLayout dayPill = new LinearLayout(scene);
            dayPill.setOrientation(LinearLayout.VERTICAL);
            dayPill.setGravity(Gravity.CENTER);
            dayPill.setTransitionName("date_pill_" + dayKeyFmt.format(dayCal.getTime()));
            int pHorizontal = dpToPx(8);
            int pVertical = dpToPx(6);
            dayPill.setPadding(pHorizontal, pVertical, pHorizontal, pVertical);

            LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(dpToPx(46), dpToPx(56));
            pillLp.setMargins(0, 0, dpToPx(6), 0);
            dayPill.setLayoutParams(pillLp);

            GradientDrawable pillBg = new GradientDrawable();
            pillBg.setCornerRadius(dpToPx(24));
            if (isSelected) {
                pillBg.setColors(new int[]{Color.parseColor("#4F80FF"), Color.parseColor("#2550D6")});
                targetSelectedView = dayPill;
            } else if (isToday) {
                pillBg.setColor(cardSurfaceHigh);
                pillBg.setStroke(dpToPx(2), Color.parseColor("#4F80FF"));
            } else {
                pillBg.setColor(cardSurface);
            }
            dayPill.setBackground(pillBg);

            TextView numText = new TextView(scene);
            numText.setText(dayNumFormat.format(dayCal.getTime()));
            numText.setTextSize(14f);
            numText.setGravity(Gravity.CENTER);
            numText.setTextColor(isSelected ? Color.WHITE : (isToday ? primaryColor : textPrimary));
            numText.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView letterText = new TextView(scene);
            letterText.setText(dayLetterFormat.format(dayCal.getTime()).substring(0, 1).toUpperCase());
            letterText.setTextSize(10f);
            letterText.setGravity(Gravity.CENTER);
            letterText.setTextColor(isSelected ? Color.parseColor("#D0E0FF") : textSecondary);

            dayPill.addView(numText);
            dayPill.addView(letterText);

            dayPill.setOnClickListener(v -> {
                hapticEngine.triggerClick();
                selectedCalendar.setTime(dayCal.getTime());
                renderWeekDays();
                updateDateLabels();
                renderTimeline();
            });

            dayPill.setOnLongClickListener(v -> {
                hapticEngine.onLongPress();
                if (daysScroll != null) {
                    savedScrollX = daysScroll.getScrollX();
                }
                selectedCalendar.setTime(dayCal.getTime());
                isCalendarExpanded = true;
                refreshCalendarView();
                updateDateLabels();
                renderTimeline();
                return true;
            });

            weekDaysContainer.addView(dayPill);
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
        updateDateLabels();

        if (daysScroll != null) {
            final View selView = targetSelectedView;
            daysScroll.post(() -> {
                if (savedScrollX >= 0) {
                    daysScroll.scrollTo(savedScrollX, 0);
                } else if (selView != null) {
                    int scrollX = selView.getLeft() - (daysScroll.getWidth() / 2) + (selView.getWidth() / 2);
                    daysScroll.scrollTo(Math.max(0, scrollX), 0);
                }
            });
        }
    }

    private void updateDateLabels() {
        if (dateSubtitle == null || timeSubtitle == null) return;
        SimpleDateFormat dateFmt = new SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault());
        dateSubtitle.setText(dateFmt.format(selectedCalendar.getTime()));

        SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
        timeSubtitle.setText(timeFmt.format(new Date()));
    }

    private void showDatePickerDialog() {
        DatePickerDialog datePickerDialog = new DatePickerDialog(scene);
        datePickerDialog.showDialog(scene, selectedCalendar, (year, month, dayOfMonth) -> {
            selectedCalendar.set(Calendar.YEAR, year);
            selectedCalendar.set(Calendar.MONTH, month);
            selectedCalendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);
            renderWeekDays();
            updateDateLabels();
            renderTimeline();
        });
    }

    private void renderTimeline() {
        if (timelineContainer == null) return;
        timelineContainer.removeAllViews();
        Calendar now = Calendar.getInstance();
        int currentHour = now.get(Calendar.HOUR_OF_DAY);
        int currentMin = now.get(Calendar.MINUTE);
        boolean isToday = isSameDay(selectedCalendar, now);

        // Render hourly slots from 07:00 to 23:00
        for (int hour = 7; hour <= 23; hour++) {
            String timeLabelStr = String.format(Locale.getDefault(), "%02d:00", hour);

            LinearLayout hourRow = new LinearLayout(scene);
            hourRow.setOrientation(LinearLayout.HORIZONTAL);
            hourRow.setPadding(0, dpToPx(8), 0, dpToPx(8));

            TextView timeLabel = new TextView(scene);
            timeLabel.setText(timeLabelStr);
            timeLabel.setTextSize(12f);
            timeLabel.setTextColor(textSecondary);
            timeLabel.setLayoutParams(new LinearLayout.LayoutParams(dpToPx(55), ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout contentArea = new LinearLayout(scene);
            contentArea.setOrientation(LinearLayout.VERTICAL);
            contentArea.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            // Subtle divider rule line
            View divider = new View(scene);
            divider.setBackgroundColor(dividerColor);
            contentArea.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(1)));

            // Check if current time is within this hour slot to render live indicator line
            if (isToday && hour == currentHour) {
                LinearLayout indicatorRow = new LinearLayout(scene);
                indicatorRow.setOrientation(LinearLayout.HORIZONTAL);
                indicatorRow.setGravity(Gravity.CENTER_VERTICAL);
                indicatorRow.setPadding(0, dpToPx(4), 0, dpToPx(4));

                View dotView = new View(scene);
                GradientDrawable dotDrawable = new GradientDrawable();
                dotDrawable.setShape(GradientDrawable.OVAL);
                dotDrawable.setColor(Color.parseColor("#4F80FF"));
                dotView.setBackground(dotDrawable);
                indicatorRow.addView(dotView, new LinearLayout.LayoutParams(dpToPx(10), dpToPx(10)));

                View lineView = new View(scene);
                lineView.setBackgroundColor(Color.parseColor("#4F80FF"));
                indicatorRow.addView(lineView, new LinearLayout.LayoutParams(0, dpToPx(2), 1f));
                contentArea.addView(indicatorRow);
            }

            List<TaskEntity> tasksInHour = getTasksForHour(hour);
            if (!tasksInHour.isEmpty()) {
                for (TaskEntity task : tasksInHour) {
                    contentArea.addView(createTaskTimelineCard(task));
                }
            }

            final int h = hour;
            hourRow.setOnClickListener(v -> {
                Calendar clickCal = (Calendar) selectedCalendar.clone();
                clickCal.set(Calendar.HOUR_OF_DAY, h);
                clickCal.set(Calendar.MINUTE, 0);
                TaskEntity newTask = new TaskEntity();
                newTask.reminderTime = clickCal.getTimeInMillis();
                showAddTaskDialog(newTask);
            });

            hourRow.addView(timeLabel);
            hourRow.addView(contentArea);
            timelineContainer.addView(hourRow);
        }
    }

    private View createTaskTimelineCard(TaskEntity task) {
        FrameLayout card = new FrameLayout(scene);

        int[] gradColors;
        String priorityStr = task.priority != null ? task.priority.toUpperCase() : "MEDIUM";
        switch (priorityStr) {
            case "HIGH":
                gradColors = new int[]{Color.parseColor("#FFC5001A"), Color.parseColor("#FFE57C00")};
                break;
            case "LOW":
                gradColors = new int[]{Color.parseColor("#FF00C9A7"), Color.parseColor("#FF008477")};
                break;
            default:
                gradColors = new int[]{Color.parseColor("#FF4F80FF"), Color.parseColor("#FF1F40C7")};
                break;
        }

        GradientDrawable solidCardBg = new GradientDrawable();
        solidCardBg.setCornerRadius(dpToPx(18));
        solidCardBg.setColors(gradColors);
        card.setBackground(solidCardBg);

        LinearLayout cardLayout = new LinearLayout(scene);
        cardLayout.setOrientation(LinearLayout.VERTICAL);
        cardLayout.setPadding(dpToPx(16), dpToPx(14), dpToPx(16), dpToPx(14));
        cardLayout.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout topRow = new LinearLayout(scene);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
        String timeStr = task.reminderTime > 0 ? timeFmt.format(new Date(task.reminderTime)) : "Anytime";

        TextView timeTag = new TextView(scene);
        timeTag.setText("⏰ " + timeStr + "  •  " + (task.category != null ? task.category : "DASHBOARD"));
        timeTag.setTextSize(12f);
        timeTag.setTextColor(Color.WHITE);
        timeTag.setSingleLine(true);
        timeTag.setTypeface(null, android.graphics.Typeface.BOLD);

        CheckBox checkBox = new CheckBox(scene);
        checkBox.setChecked(task.isCompleted);
        checkBox.setOnCheckedChangeListener((cb, isChecked) -> {
            hapticEngine.triggerClick();
            task.isCompleted = isChecked;
            task.completedAt = isChecked ? System.currentTimeMillis() : 0;
            new Thread(() -> MovaDatabase.getInstance(scene).taskDao().updateTask(task)).start();
        });

        LinearLayout.LayoutParams timeLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        topRow.addView(timeTag, timeLp);
        topRow.addView(checkBox);

        TextView titleTv = new TextView(scene);
        titleTv.setText(task.title);
        titleTv.setTextSize(15f);
        titleTv.setTextColor(Color.WHITE);
        titleTv.setTypeface(null, android.graphics.Typeface.BOLD);
        titleTv.setPadding(0, dpToPx(4), 0, dpToPx(4));
        titleTv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (task.isCompleted) {
            titleTv.setPaintFlags(titleTv.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        }

        cardLayout.addView(topRow);
        cardLayout.addView(titleTv);

        if (task.description != null && !task.description.trim().isEmpty()) {
            TextView descTv = new TextView(scene);
            descTv.setText(task.description);
            descTv.setTextSize(12f);
            descTv.setTextColor(Color.parseColor("#E0E0E0"));
            descTv.setMaxLines(2);
            descTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            cardLayout.addView(descTv);
        }

        // Progress bar accent line at bottom of card
        View accentBar = new View(scene);
        GradientDrawable accentBg = new GradientDrawable();
        accentBg.setCornerRadius(dpToPx(4));
        accentBg.setColor(Color.WHITE);
        accentBar.setBackground(accentBg);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(dpToPx(60), dpToPx(4));
        barLp.setMargins(0, dpToPx(10), 0, 0);
        cardLayout.addView(accentBar, barLp);

        card.addView(cardLayout);
        card.setOnClickListener(v -> showAddTaskDialog(task));

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(0, dpToPx(8), 0, dpToPx(8));
        card.setLayoutParams(cardLp);

        return card;
    }

    private MoodEntity currentMoodFilter;

    public void applyMoodFilter(MoodEntity mood) {
        this.currentMoodFilter = mood;
        renderTimeline();
    }

    private List<TaskEntity> getTasksForHour(int hour) {
        List<TaskEntity> list = new ArrayList<>();
        Calendar taskCal = Calendar.getInstance();

        for (TaskEntity task : currentTasks) {
            if (task.reminderTime > 0) {
                taskCal.setTimeInMillis(task.reminderTime);
                if (isSameDay(taskCal, selectedCalendar) && taskCal.get(Calendar.HOUR_OF_DAY) == hour) {
                    list.add(task);
                }
            } else if (hour == 9) { // Default anytime tasks to 9 AM slot
                if (isSameDay(selectedCalendar, Calendar.getInstance())) {
                    list.add(task);
                }
            }
        }

        // Apply Mood Filter logic if present
        if (currentMoodFilter != null && currentMoodFilter.recommendedAction != null) {
            String action = currentMoodFilter.recommendedAction;
            if ("SORT_HIGHEST_EFFORT".equals(action)) {
                // Surface HIGH priority first
                java.util.Collections.sort(list, (t1, t2) -> {
                    int p1 = "HIGH".equalsIgnoreCase(t1.priority) ? 1 : "LOW".equalsIgnoreCase(t1.priority) ? 3 : 2;
                    int p2 = "HIGH".equalsIgnoreCase(t2.priority) ? 1 : "LOW".equalsIgnoreCase(t2.priority) ? 3 : 2;
                    return Integer.compare(p1, p2);
                });
            } else if ("SINGLE_MICRO_TASK".equals(action)) {
                // Filter to lowest-effort task
                TaskEntity micro = null;
                for (TaskEntity t : list) {
                    if ("LOW".equalsIgnoreCase(t.priority)) {
                        micro = t;
                        break;
                    }
                }
                list.clear();
                if (micro != null) {
                    list.add(micro);
                } else if (!currentTasks.isEmpty()) {
                    list.add(currentTasks.get(0));
                }
            } else if ("SINGLE_TOP_PRIORITY".equals(action)) {
                // Hide all except 1 top priority
                if (!list.isEmpty()) {
                    TaskEntity top = list.get(0);
                    list.clear();
                    list.add(top);
                }
            }
        }

        return list;
    }

    private boolean isSameDay(Calendar cal1, Calendar cal2) {
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
               cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR);
    }

    private void observeData() {
        MovaDatabase.getInstance(scene).taskDao().getAllTasksLiveData().observe(scene, tasks -> {
            if (tasks != null) {
                this.currentTasks = tasks;
                int completedCount = 0;
                for (TaskEntity t : tasks) {
                    if (t.isCompleted) completedCount++;
                }
                if (dailyTaskCounterText != null) {
                    dailyTaskCounterText.setText(completedCount + "/" + tasks.size());
                }
                if (activeTasksSubtitle != null) {
                    int remaining = tasks.size() - completedCount;
                    activeTasksSubtitle.setText(remaining + " tasks remaining");
                }
                if (dailyProgressBarFill != null && !tasks.isEmpty()) {
                    float ratio = (float) completedCount / tasks.size();
                    int fillWidth = Math.max(dpToPx(12), (int) (ratio * (scene.getResources().getDisplayMetrics().widthPixels - dpToPx(32))));
                    ViewGroup.LayoutParams lp = dailyProgressBarFill.getLayoutParams();
                    lp.width = fillWidth;
                    dailyProgressBarFill.setLayoutParams(lp);
                }
                renderTimeline();
            }
        });
    }

    private void startLiveClock() {
        clockRunnable = new Runnable() {
            @Override
            public void run() {
                updateDateLabels();
                clockHandler.postDelayed(this, 30000); // Refresh every 30 seconds
            }
        };
        clockHandler.post(clockRunnable);
    }

    private void showAddTaskDialog(TaskEntity existingTask) {
        QuestEditorDialog.show(scene, existingTask, () -> {
            hapticEngine.triggerClick();
        });
    }

    private String getInitials(String name) {
        if (name == null || name.trim().isEmpty()) return "JR";
        String[] parts = name.trim().split("\\s+");
        if (parts.length >= 2) {
            return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase();
        } else if (parts[0].length() >= 2) {
            return parts[0].substring(0, 2).toUpperCase();
        } else {
            return parts[0].substring(0, 1).toUpperCase();
        }
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }
}

