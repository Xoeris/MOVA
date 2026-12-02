package com.xoeris.android.app.mova.view;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import xime.ui.common.CheckBox;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

import androidx.core.widget.NestedScrollView;
import androidx.lifecycle.LifecycleOwner;
import xime.ui.view.TextView;
import android.widget.ImageView;
import android.widget.Toast;
import com.xoeris.android.app.mova.R;
import com.google.android.material.button.MaterialButton;
import com.xoeris.android.app.mova.database.MovaDatabase;
import com.xoeris.android.app.mova.database.MoodEntity;
import com.xoeris.android.app.mova.database.TaskEntity;
import com.xoeris.android.app.mova.dialog.TaskEditorDialog;
import com.xoeris.android.app.mova.manager.ThemeManager;
import com.xoeris.android.app.mova.manager.QuestSchedulerManager;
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

public class DashboardView extends FrameLayout {

    private final BaseActivity activity;
    private final boolean taskManagementOnly;
    private final LifecycleOwner dataLifecycleOwner;
    private final HapticEngine hapticEngine;
    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private Runnable clockRunnable;

    // Theme palette — resolved once when the view is built (the host Activity is recreated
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
    private TextView todaySummaryValue;
    private TextView activeSummaryValue;
    private TextView reminderSummaryValue;
    private TextView insightContent;
    private final TextView[] insightTabs = new TextView[3];
    private int selectedInsightTab;
    private View dailyProgressBarFill;
    private TextView dateSubtitle;
    private TextView timeSubtitle;
    private TextView prevMonthLabel;
    private TextView currentYearLabel;
    private TextView currentMonthLabel;
    private TextView nextMonthLabel;
    private TextView taskCardUserTitle;
    private TextView taskCardCountText;
    private View taskCardProgressTrack;
    private View taskCardProgressFill;
    private View taskCardProgressKnob;
    private HorizontalScrollView daysScroll;
    private LinearLayout weekDaysContainer;
    private LinearLayout timelineContainer;
    private LinearLayout mainLayout;

    private final Calendar selectedCalendar = Calendar.getInstance();
    private List<TaskEntity> currentTasks = new ArrayList<>();
    private int selectedTaskFilter = 0; // 0 = All, 1 = Active, 2 = Completed

    private boolean isCalendarExpanded = false;
    private int calendarViewLevel = 0; // 0 = Days Grid, 1 = Months Grid, 2 = Years Grid
    private FrameLayout calendarContainer;
    private int savedScrollX = -1;

    public DashboardView(BaseActivity activity) {
        this(activity, false, activity);
    }

    public DashboardView(BaseActivity activity, boolean taskManagementOnly) {
        this(activity, taskManagementOnly, activity);
    }

    public DashboardView(BaseActivity activity, boolean taskManagementOnly, LifecycleOwner dataLifecycleOwner) {
        super(activity);
        this.activity = activity;
        this.taskManagementOnly = taskManagementOnly;
        this.dataLifecycleOwner = dataLifecycleOwner;
        this.hapticEngine = new HapticEngine(activity);
        this.themeManager = ThemeManager.getInstance(activity);
        this.primaryColor = themeManager.getPrimaryColor();
        this.textPrimary = themeManager.getOnSurfaceColor(activity);
        this.textSecondary = themeManager.getTextSecondaryColor(activity);
        this.textDisabled = themeManager.getTextDisabledColor(activity);
        this.cardSurface = themeManager.getCardColor(activity);
        this.cardSurfaceHigh = themeManager.getCardHighColor(activity);
        this.dividerColor = themeManager.getDividerColor(activity);
        this.accentSecondary = themeManager.getAccentSecondaryColor(activity);
        this.trackSurface = themeManager.getTrackSurfaceColor(activity);
        this.glassTint = themeManager.getGlassTint(activity);
        this.strongGlassTint = themeManager.getStrongGlassTint(activity);

        initUI();
        observeData();
        startLiveClock();
    }

    public interface OnScrollListener {
        void onScroll(int scrollY);
    }

    private OnScrollListener scrollListener;

    public void setOnScrollListener(OnScrollListener listener) {
        this.scrollListener = listener;
    }

    private void initUI() {
        NestedScrollView scrollView = new NestedScrollView(activity);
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

        mainLayout = new LinearLayout(activity);
        mainLayout.setOrientation(LinearLayout.VERTICAL);

        // ==========================================
        // 1. TOP PROFILE HEADER BAR
        // ==========================================
        LinearLayout topProfileRow = new LinearLayout(activity);
        topProfileRow.setOrientation(LinearLayout.HORIZONTAL);
        topProfileRow.setGravity(Gravity.CENTER_VERTICAL);
        topProfileRow.setPadding(0, dpToPx(8), 0, dpToPx(16));

        FrameLayout avatarFrame = new FrameLayout(activity);
        int avatarSize = dpToPx(50);
        LinearLayout.LayoutParams avatarLp = new LinearLayout.LayoutParams(avatarSize, avatarSize);
        avatarFrame.setLayoutParams(avatarLp);

        GradientDrawable avatarBg = new GradientDrawable();
        avatarBg.setShape(GradientDrawable.OVAL);
        avatarBg.setColors(new int[]{Color.parseColor("#38BDF8"), Color.parseColor("#0284C7")});
        avatarFrame.setBackground(avatarBg);

        android.content.SharedPreferences prefs = activity.getSharedPreferences("mova_prefs", android.content.Context.MODE_PRIVATE);
        String savedName = prefs.getString("user_display_name", "Jackson Ruth");

        TextView avatarText = new TextView(activity);
        avatarText.setText(getInitials(savedName));
        avatarText.setTextSize(18f);
        avatarText.setTextColor(Color.WHITE);
        avatarText.setTypeface(null, android.graphics.Typeface.BOLD);
        avatarText.setGravity(Gravity.CENTER);
        avatarFrame.addView(avatarText, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout nameCol = new LinearLayout(activity);
        nameCol.setOrientation(LinearLayout.VERTICAL);
        nameCol.setPadding(dpToPx(14), 0, dpToPx(14), 0);

        nameText = new TextView(activity);
        nameText.setText(savedName);
        nameText.setTextSize(20f);
        nameText.setTextColor(textPrimary);
        nameText.setTypeface(null, android.graphics.Typeface.BOLD);

        activeTasksSubtitle = new TextView(activity);
        activeTasksSubtitle.setText("Daily Workspace");
        activeTasksSubtitle.setTextSize(14f);
        activeTasksSubtitle.setTextColor(accentSecondary);
        activeTasksSubtitle.setTypeface(null, android.graphics.Typeface.BOLD);

        nameCol.addView(nameText);
        nameCol.addView(activeTasksSubtitle);

        BlurLayout statusPill = new BlurLayout(activity);
        statusPill.setCornerRadius(24f);
        statusPill.setBlurRadius(16f);
        statusPill.setGlassTint(trackSurface);
        statusPill.setShowBorder(true);

        LinearLayout statusPillContent = new LinearLayout(activity);
        statusPillContent.setOrientation(LinearLayout.HORIZONTAL);
        statusPillContent.setGravity(Gravity.CENTER_VERTICAL);
        statusPillContent.setPadding(dpToPx(14), dpToPx(10), dpToPx(14), dpToPx(10));
        ImageView todayIcon = icon(R.drawable.ic_mova_calendar, accentSecondary, 18);
        statusPillContent.addView(todayIcon);
        TextView statusPillText = new TextView(activity);
        statusPillText.setText("Today");
        statusPillText.setTextSize(14f);
        statusPillText.setTextColor(textPrimary);
        statusPillText.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams todayTextLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        todayTextLp.leftMargin = dpToPx(7);
        statusPillContent.addView(statusPillText, todayTextLp);
        statusPill.addView(statusPillContent);

        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        topProfileRow.addView(avatarFrame);
        topProfileRow.addView(nameCol, nameLp);
        topProfileRow.addView(statusPill);

        // ==========================================
        // 2. MAIN FOCUS OVERVIEW CARD
        // ==========================================
        FrameLayout heroCard = new FrameLayout(activity);

        // Illustrated background (xoeris_stay_on_track.svg) with a left scrim so the text stays readable.
        ImageView heroArt = new ImageView(activity);
        heroArt.setImageResource(com.xoeris.android.app.mova.R.drawable.xoeris_stay_on_track);
        heroArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
        heroCard.addView(heroArt, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        View heroScrim = new View(activity);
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

        LinearLayout heroCardContent = new LinearLayout(activity);
        heroCardContent.setOrientation(LinearLayout.VERTICAL);
        heroCardContent.setPadding(dpToPx(28), dpToPx(24), dpToPx(170), dpToPx(24));

        TextView mainLabelText = new TextView(activity);
        mainLabelText.setText("Daily Focus");
        mainLabelText.setTextSize(14f);
        mainLabelText.setTextColor(Color.parseColor("#E0F2FE"));

        TextView focusHeadlineText = new TextView(activity);
        focusHeadlineText.setText("Stay on Track Today");
        focusHeadlineText.setTextSize(24f);
        focusHeadlineText.setTextColor(Color.WHITE);
        focusHeadlineText.setTypeface(null, android.graphics.Typeface.BOLD);
        focusHeadlineText.setPadding(0, dpToPx(4), 0, dpToPx(12));

        MaterialButton quickAddBtn = new MaterialButton(activity);
        quickAddBtn.setText("+ Add New Task");
        quickAddBtn.setTextSize(15f);
        quickAddBtn.setCornerRadius(dpToPx(100));
        quickAddBtn.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#00C800")));
        quickAddBtn.setTextColor(Color.WHITE);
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
        heroCardContent.addView(new View(activity), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        heroCardContent.addView(quickAddBtn, addLp);
        heroCard.addView(heroCardContent, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams heroCardLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(225));
        heroCardLp.setMargins(0, 0, 0, dpToPx(20));

        // ==========================================
        // 4. DAILY TASKS SECTION (PROGRESS BAR & FRACTION 1/5)
        // ==========================================
        LinearLayout dailyTasksHeaderRow = new LinearLayout(activity);
        dailyTasksHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        dailyTasksHeaderRow.setGravity(Gravity.CENTER_VERTICAL);
        dailyTasksHeaderRow.setPadding(0, 0, 0, dpToPx(8));

        TextView dailyTasksTitle = new TextView(activity);
        dailyTasksTitle.setText("Daily tasks");
        dailyTasksTitle.setTextSize(20f);
        dailyTasksTitle.setTextColor(textPrimary);
        dailyTasksTitle.setTypeface(null, android.graphics.Typeface.BOLD);

        dailyTaskCounterText = new TextView(activity);
        dailyTaskCounterText.setText("1/5");
        dailyTaskCounterText.setTextSize(15f);
        dailyTaskCounterText.setTextColor(textSecondary);
        dailyTaskCounterText.setTypeface(null, android.graphics.Typeface.BOLD);

        LinearLayout.LayoutParams dtTitleLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dailyTasksHeaderRow.addView(dailyTasksTitle, dtTitleLp);
        dailyTasksHeaderRow.addView(dailyTaskCounterText);

        FrameLayout dailyProgressBarContainer = new FrameLayout(activity);
        int barHeight = dpToPx(10);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, barHeight);
        pbLp.setMargins(0, 0, 0, dpToPx(24));
        dailyProgressBarContainer.setLayoutParams(pbLp);

        GradientDrawable pbBg = new GradientDrawable();
        pbBg.setCornerRadius(dpToPx(5));
        pbBg.setColor(trackSurface);
        dailyProgressBarContainer.setBackground(pbBg);

        dailyProgressBarFill = new View(activity);
        FrameLayout.LayoutParams fillLp = new FrameLayout.LayoutParams(dpToPx(70), barHeight);
        dailyProgressBarFill.setLayoutParams(fillLp);

        GradientDrawable fillBg = new GradientDrawable();
        fillBg.setCornerRadius(dpToPx(5));
        fillBg.setColors(new int[]{Color.parseColor("#38BDF8"), Color.parseColor("#0284C7")});
        dailyProgressBarFill.setBackground(fillBg);
        dailyProgressBarContainer.addView(dailyProgressBarFill);

        // ==========================================
        // 5. TASK MANAGEMENT HEADER, MONTH CAROUSEL, CALENDAR & TASK CARD
        // ==========================================
        LinearLayout headerRow = new LinearLayout(activity);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(0, dpToPx(4), 0, dpToPx(8));

        LinearLayout headerTitleCol = new LinearLayout(activity);
        headerTitleCol.setOrientation(LinearLayout.VERTICAL);
        headerTitleCol.setPadding(0, 0, dpToPx(12), 0);

        TextView headerTitle = new TextView(activity);
        headerTitle.setText("Tasks");
        headerTitle.setTextSize(24f);
        headerTitle.setTextColor(textPrimary);
        headerTitle.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView headerSubtitle = new TextView(activity);
        headerSubtitle.setText("Stay organized and focused.");
        headerSubtitle.setTextSize(13f);
        headerSubtitle.setTextColor(textSecondary);
        headerSubtitle.setPadding(0, dpToPx(2), 0, 0);

        headerTitleCol.addView(headerTitle);
        headerTitleCol.addView(headerSubtitle);

        MaterialButton addBtn = new MaterialButton(activity);
        addBtn.setText("＋  Add Task");
        addBtn.setTextSize(13f);
        addBtn.setAllCaps(false);
        addBtn.setCornerRadius(dpToPx(22));
        addBtn.setPadding(dpToPx(16), 0, dpToPx(16), 0);
        addBtn.setMinimumWidth(dpToPx(48));
        addBtn.setMinimumHeight(dpToPx(40));
        addBtn.setInsetTop(0);
        addBtn.setInsetBottom(0);
        addBtn.setBackgroundTintList(ColorStateList.valueOf(accentSecondary));
        addBtn.setTextColor(Color.WHITE);
        addBtn.setOnClickListener(v -> showAddTaskDialog(createDraftForSelectedDay()));

        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        headerRow.addView(headerTitleCol, titleLp);
        headerRow.addView(addBtn);

        // Month/Year 3-column carousel (Prev Month | Current Year+Month | Next Month)
        LinearLayout monthCarouselRow = new LinearLayout(activity);
        monthCarouselRow.setOrientation(LinearLayout.HORIZONTAL);
        monthCarouselRow.setGravity(Gravity.CENTER_VERTICAL);
        monthCarouselRow.setPadding(0, dpToPx(6), 0, dpToPx(10));

        prevMonthLabel = new TextView(activity);
        prevMonthLabel.setTextSize(13f);
        prevMonthLabel.setTextColor(textSecondary);
        prevMonthLabel.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        prevMonthLabel.setOnClickListener(v -> {
            hapticEngine.triggerClick();
            selectedCalendar.add(Calendar.MONTH, -1);
            savedScrollX = -1;
            renderWeekDays();
            renderTimeline();
        });

        LinearLayout centerMonthCol = new LinearLayout(activity);
        centerMonthCol.setOrientation(LinearLayout.VERTICAL);
        centerMonthCol.setGravity(Gravity.CENTER);
        centerMonthCol.setOnClickListener(v -> toggleCalendarExpansion());

        currentYearLabel = new TextView(activity);
        currentYearLabel.setTextSize(12f);
        currentYearLabel.setTextColor(textSecondary);
        currentYearLabel.setGravity(Gravity.CENTER);

        currentMonthLabel = new TextView(activity);
        currentMonthLabel.setTextSize(19f);
        currentMonthLabel.setTextColor(textPrimary);
        currentMonthLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        currentMonthLabel.setGravity(Gravity.CENTER);

        centerMonthCol.addView(currentYearLabel);
        centerMonthCol.addView(currentMonthLabel);

        nextMonthLabel = new TextView(activity);
        nextMonthLabel.setTextSize(13f);
        nextMonthLabel.setTextColor(textSecondary);
        nextMonthLabel.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        nextMonthLabel.setOnClickListener(v -> {
            hapticEngine.triggerClick();
            selectedCalendar.add(Calendar.MONTH, 1);
            savedScrollX = -1;
            renderWeekDays();
            renderTimeline();
        });

        monthCarouselRow.addView(prevMonthLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        monthCarouselRow.addView(centerMonthCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));
        monthCarouselRow.addView(nextMonthLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        dateSubtitle = new TextView(activity);
        dateSubtitle.setTextSize(13f);
        dateSubtitle.setTextColor(textSecondary);
        dateSubtitle.setTypeface(null, android.graphics.Typeface.BOLD);

        timeSubtitle = new TextView(activity);
        timeSubtitle.setTextSize(13f);
        timeSubtitle.setTextColor(accentSecondary);
        timeSubtitle.setTypeface(null, android.graphics.Typeface.BOLD);
        timeSubtitle.setGravity(Gravity.END);

        calendarContainer = new FrameLayout(activity);

        daysScroll = new HorizontalScrollView(activity);
        daysScroll.setHorizontalScrollBarEnabled(false);

        weekDaysContainer = new LinearLayout(activity);
        weekDaysContainer.setOrientation(LinearLayout.HORIZONTAL);
        weekDaysContainer.setPadding(0, dpToPx(4), 0, dpToPx(8));
        daysScroll.addView(weekDaysContainer);
        calendarContainer.addView(daysScroll);

        LinearLayout dateRow = new LinearLayout(activity);
        dateRow.setOrientation(LinearLayout.HORIZONTAL);
        dateRow.setPadding(dpToPx(4), dpToPx(6), dpToPx(4), dpToPx(12));
        dateRow.setOnClickListener(v -> toggleCalendarExpansion());
        dateSubtitle.setOnClickListener(v -> toggleCalendarExpansion());

        LinearLayout.LayoutParams dateLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dateRow.addView(dateSubtitle, dateLp);
        dateRow.addView(timeSubtitle);

        // Main Dribbble-style Task Card
        LinearLayout taskMainCard = new LinearLayout(activity);
        taskMainCard.setOrientation(LinearLayout.VERTICAL);
        taskMainCard.setPadding(dpToPx(18), dpToPx(18), dpToPx(18), dpToPx(20));
        GradientDrawable taskCardBg = new GradientDrawable();
        taskCardBg.setCornerRadius(dpToPx(26));
        taskCardBg.setColor(cardSurface);
        taskCardBg.setStroke(dpToPx(1), dividerColor);
        taskMainCard.setBackground(taskCardBg);
        LinearLayout.LayoutParams taskMainCardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        taskMainCardLp.setMargins(0, dpToPx(4), 0, dpToPx(20));
        taskMainCard.setLayoutParams(taskMainCardLp);

        // Card Top Header (Avatar + User/Day Title + Progress Bar with Knob)
        LinearLayout cardHeaderRow = new LinearLayout(activity);
        cardHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        cardHeaderRow.setGravity(Gravity.CENTER_VERTICAL);
        cardHeaderRow.setPadding(0, 0, 0, dpToPx(16));

        android.content.SharedPreferences taskCardPrefs = activity.getSharedPreferences("mova_prefs", android.content.Context.MODE_PRIVATE);
        String cardUserName = taskCardPrefs.getString("user_display_name", "MOVA");

        TextView cardAvatarBadge = new TextView(activity);
        cardAvatarBadge.setText(getInitials(cardUserName));
        cardAvatarBadge.setTextSize(14f);
        cardAvatarBadge.setTextColor(Color.WHITE);
        cardAvatarBadge.setTypeface(null, android.graphics.Typeface.BOLD);
        cardAvatarBadge.setGravity(Gravity.CENTER);
        GradientDrawable cardAvatarBg = new GradientDrawable();
        cardAvatarBg.setShape(GradientDrawable.OVAL);
        cardAvatarBg.setColors(new int[]{Color.parseColor("#38BDF8"), Color.parseColor("#0284C7")});
        cardAvatarBadge.setBackground(cardAvatarBg);
        LinearLayout.LayoutParams cardAvatarLp = new LinearLayout.LayoutParams(dpToPx(44), dpToPx(44));
        cardAvatarLp.setMargins(0, 0, dpToPx(12), 0);
        cardHeaderRow.addView(cardAvatarBadge, cardAvatarLp);

        LinearLayout cardHeaderRight = new LinearLayout(activity);
        cardHeaderRight.setOrientation(LinearLayout.VERTICAL);
        cardHeaderRight.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout cardTitleRow = new LinearLayout(activity);
        cardTitleRow.setOrientation(LinearLayout.HORIZONTAL);
        cardTitleRow.setGravity(Gravity.CENTER_VERTICAL);

        taskCardUserTitle = new TextView(activity);
        taskCardUserTitle.setText(cardUserName);
        taskCardUserTitle.setTextSize(16f);
        taskCardUserTitle.setTextColor(textPrimary);
        taskCardUserTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        taskCardUserTitle.setSingleLine(true);

        taskCardCountText = new TextView(activity);
        taskCardCountText.setText("0/0");
        taskCardCountText.setTextSize(12f);
        taskCardCountText.setTextColor(textSecondary);
        taskCardCountText.setTypeface(null, android.graphics.Typeface.BOLD);

        cardTitleRow.addView(taskCardUserTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        cardTitleRow.addView(taskCardCountText);
        cardHeaderRight.addView(cardTitleRow);

        // Progress track with rounded fill + circular knob
        FrameLayout progressHolder = new FrameLayout(activity);
        LinearLayout.LayoutParams progressHolderLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(16));
        progressHolderLp.setMargins(0, dpToPx(6), 0, 0);
        progressHolder.setLayoutParams(progressHolderLp);

        taskCardProgressTrack = new View(activity);
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setCornerRadius(dpToPx(5));
        trackBg.setColor(trackSurface);
        taskCardProgressTrack.setBackground(trackBg);
        FrameLayout.LayoutParams trackLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(8), Gravity.CENTER_VERTICAL);
        progressHolder.addView(taskCardProgressTrack, trackLp);

        taskCardProgressFill = new View(activity);
        GradientDrawable cardFillBg = new GradientDrawable();
        cardFillBg.setCornerRadius(dpToPx(5));
        cardFillBg.setColors(new int[]{Color.parseColor("#38BDF8"), Color.parseColor("#0284C7")});
        taskCardProgressFill.setBackground(cardFillBg);
        FrameLayout.LayoutParams cardFillLp = new FrameLayout.LayoutParams(dpToPx(16), dpToPx(8), Gravity.CENTER_VERTICAL | Gravity.START);
        progressHolder.addView(taskCardProgressFill, cardFillLp);

        taskCardProgressKnob = new View(activity);
        GradientDrawable knobBg = new GradientDrawable();
        knobBg.setShape(GradientDrawable.OVAL);
        knobBg.setColor(Color.WHITE);
        knobBg.setStroke(dpToPx(2), accentSecondary);
        taskCardProgressKnob.setBackground(knobBg);
        FrameLayout.LayoutParams knobLp = new FrameLayout.LayoutParams(dpToPx(14), dpToPx(14), Gravity.CENTER_VERTICAL | Gravity.START);
        progressHolder.addView(taskCardProgressKnob, knobLp);

        cardHeaderRight.addView(progressHolder);
        cardHeaderRow.addView(cardHeaderRight);
        taskMainCard.addView(cardHeaderRow);

        View cardDivider = new View(activity);
        cardDivider.setBackgroundColor(dividerColor);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(1));
        divLp.setMargins(0, 0, 0, dpToPx(12));
        taskMainCard.addView(cardDivider, divLp);

        timelineContainer = new LinearLayout(activity);
        timelineContainer.setOrientation(LinearLayout.VERTICAL);
        taskMainCard.addView(timelineContainer);

        renderWeekDays();
        renderTimeline();

        // Performance & Mood Analytics Chart (Using xime.ui.view.ChartView)
        ChartView chartView = new ChartView(activity);
        chartView.setCornerRadius(25f);
        chartView.setDrawCardBackground(true);

        LinearLayout.LayoutParams chartLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(220));
        chartLp.setMargins(0, 0, 0, dpToPx(24));
        chartView.setLayoutParams(chartLp);
        LinearLayout taskInsights = taskManagementOnly ? null : createTaskInsightsSection();

        // Assemble all rows in mainLayout (Top profile header handled by HeaderMenu)
        if (!taskManagementOnly) {
            mainLayout.addView(dailyTasksHeaderRow);
            mainLayout.addView(dailyProgressBarContainer);
            mainLayout.addView(heroCard, heroCardLp);
            mainLayout.addView(taskInsights);
            mainLayout.addView(chartView, chartLp);
        }
        if (taskManagementOnly) {
            mainLayout.addView(headerRow);
            mainLayout.addView(monthCarouselRow);
            mainLayout.addView(calendarContainer);
            mainLayout.addView(dateRow);
            mainLayout.addView(taskMainCard);
        }

        scrollView.addView(mainLayout);
        xime.ui.layout.ReflectLayout reflectLayout = new xime.ui.layout.ReflectLayout(activity);
        reflectLayout.setReloadUIEnabled(true);
        reflectLayout.setOnReloadListener(() -> {
            observeData();
            reflectLayout.postDelayed(() -> reflectLayout.setReloading(false), 500);
        });
        reflectLayout.addView(scrollView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        addView(reflectLayout, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private ImageView icon(int resource, int tint, int sizeDp) {
        ImageView view = new ImageView(activity);
        view.setImageResource(resource);
        view.setColorFilter(tint);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.setLayoutParams(new LinearLayout.LayoutParams(dpToPx(sizeDp), dpToPx(sizeDp)));
        return view;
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
        BlurLayout blurCard = new BlurLayout(activity);
        blurCard.setCornerRadius(24f);
        blurCard.setBlurRadius(20f);
        blurCard.setGlassTint(strongGlassTint);
        blurCard.setShowBorder(true);
        blurCard.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        LinearLayout cardLayout = new LinearLayout(activity);
        cardLayout.setOrientation(LinearLayout.VERTICAL);
        cardLayout.setPadding(dpToPx(12), dpToPx(16), dpToPx(12), dpToPx(16));
        cardLayout.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final Calendar pickerCal = (Calendar) selectedCalendar.clone();

        LinearLayout monthHeader = new LinearLayout(activity);
        monthHeader.setOrientation(LinearLayout.HORIZONTAL);
        monthHeader.setGravity(Gravity.CENTER_VERTICAL);
        monthHeader.setPadding(dpToPx(4), 0, dpToPx(4), dpToPx(12));

        MaterialButton prevBtn = new MaterialButton(activity);
        prevBtn.setText("◀");
        prevBtn.setTextSize(14f);
        prevBtn.setTextColor(textPrimary);
        prevBtn.setBackgroundColor(Color.TRANSPARENT);

        TextView monthTitle = new TextView(activity);
        monthTitle.setTextSize(16f);
        monthTitle.setTextColor(textPrimary);
        monthTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        monthTitle.setGravity(Gravity.CENTER);

        MaterialButton nextBtn = new MaterialButton(activity);
        nextBtn.setText("▶");
        nextBtn.setTextSize(14f);
        nextBtn.setTextColor(textPrimary);
        nextBtn.setBackgroundColor(Color.TRANSPARENT);

        TextView collapseBtn = new TextView(activity);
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

        LinearLayout daysOfWeekRow = new LinearLayout(activity);
        daysOfWeekRow.setOrientation(LinearLayout.HORIZONTAL);
        daysOfWeekRow.setPadding(0, 0, 0, dpToPx(8));
        String[] daysOfWeek = {"S", "M", "T", "W", "T", "F", "S"};
        for (String d : daysOfWeek) {
            TextView dTv = new TextView(activity);
            dTv.setText(d);
            dTv.setTextSize(12f);
            dTv.setTextColor(textSecondary);
            dTv.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            daysOfWeekRow.addView(dTv, dLp);
        }
        cardLayout.addView(daysOfWeekRow);

        LinearLayout gridContainer = new LinearLayout(activity);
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
                        LinearLayout rowLayout = new LinearLayout(activity);
                        rowLayout.setOrientation(LinearLayout.HORIZONTAL);
                        rowLayout.setPadding(0, dpToPx(6), 0, dpToPx(6));

                        for (int col = 0; col < 4; col++) {
                            int yearVal = startYear + (row * 4 + col);
                            boolean isSelYear = (yearVal == selectedCalendar.get(Calendar.YEAR));

                            TextView yearCell = new TextView(activity);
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
                        LinearLayout rowLayout = new LinearLayout(activity);
                        rowLayout.setOrientation(LinearLayout.HORIZONTAL);
                        rowLayout.setPadding(0, dpToPx(6), 0, dpToPx(6));

                        for (int col = 0; col < 4; col++) {
                            int mIndex = row * 4 + col;
                            boolean isSelMonth = (mIndex == curMonth);

                            TextView monthCell = new TextView(activity);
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
                        LinearLayout rowLayout = new LinearLayout(activity);
                        rowLayout.setOrientation(LinearLayout.HORIZONTAL);
                        rowLayout.setPadding(0, dpToPx(3), 0, dpToPx(3));

                        for (int col = 0; col < 7; col++) {
                            final Calendar cellCal = (Calendar) calIter.clone();
                            boolean isSelected = isSameDay(cellCal, selectedCalendar);
                            boolean isCurrentMonth = cellCal.get(Calendar.MONTH) == pickerCal.get(Calendar.MONTH);
                            boolean isToday = isSameDay(cellCal, Calendar.getInstance());

                            LinearLayout dayPillCell = new LinearLayout(activity);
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

                            TextView numText = new TextView(activity);
                            numText.setText(String.valueOf(cellCal.get(Calendar.DAY_OF_MONTH)));
                            numText.setTextSize(14f);
                            numText.setGravity(Gravity.CENTER);
                            numText.setTextColor(isSelected ? Color.WHITE : (isToday ? primaryColor : (isCurrentMonth ? textPrimary : textDisabled)));
                            numText.setTypeface(null, android.graphics.Typeface.BOLD);

                            SimpleDateFormat letterFmt = new SimpleDateFormat("E", Locale.getDefault());
                            TextView letterText = new TextView(activity);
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

            LinearLayout dayPill = new LinearLayout(activity);
            dayPill.setOrientation(LinearLayout.VERTICAL);
            dayPill.setGravity(Gravity.CENTER);
            dayPill.setTransitionName("date_pill_" + dayKeyFmt.format(dayCal.getTime()));
            int pHorizontal = dpToPx(8);
            int pVertical = dpToPx(6);
            dayPill.setPadding(pHorizontal, pVertical, pHorizontal, pVertical);

            LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(dpToPx(48), dpToPx(64));
            pillLp.setMargins(0, 0, dpToPx(8), 0);
            dayPill.setLayoutParams(pillLp);

            GradientDrawable pillBg = new GradientDrawable();
            pillBg.setCornerRadius(dpToPx(18));
            if (isSelected) {
                pillBg.setColors(new int[]{Color.parseColor("#38BDF8"), Color.parseColor("#0284C7")});
                targetSelectedView = dayPill;
            } else if (isToday) {
                pillBg.setColor(cardSurfaceHigh);
                pillBg.setStroke(dpToPx(2), accentSecondary);
            } else {
                pillBg.setColor(cardSurface);
            }
            dayPill.setBackground(pillBg);

            TextView numText = new TextView(activity);
            numText.setText(dayNumFormat.format(dayCal.getTime()));
            numText.setTextSize(15f);
            numText.setGravity(Gravity.CENTER);
            numText.setTextColor(isSelected ? Color.WHITE : (isToday ? accentSecondary : textPrimary));
            numText.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView letterText = new TextView(activity);
            String dayShort = dayLetterFormat.format(dayCal.getTime());
            if (dayShort.length() > 3) dayShort = dayShort.substring(0, 3);
            letterText.setText(dayShort);
            letterText.setTextSize(11f);
            letterText.setGravity(Gravity.CENTER);
            letterText.setPadding(0, dpToPx(2), 0, 0);
            letterText.setTextColor(isSelected ? Color.parseColor("#E0F2FE") : textSecondary);

            dayPill.addView(numText);
            dayPill.addView(letterText);

            if (hasTasksOnDay(dayCal)) {
                View taskDot = new View(activity);
                GradientDrawable dotDrawable = new GradientDrawable();
                dotDrawable.setShape(GradientDrawable.OVAL);
                dotDrawable.setColor(isSelected ? Color.WHITE : accentSecondary);
                taskDot.setBackground(dotDrawable);
                LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dpToPx(5), dpToPx(5));
                dotLp.topMargin = dpToPx(3);
                dayPill.addView(taskDot, dotLp);
            }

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
        if (dateSubtitle != null && timeSubtitle != null) {
            SimpleDateFormat dateFmt = new SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault());
            dateSubtitle.setText(dateFmt.format(selectedCalendar.getTime()));

            SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
            timeSubtitle.setText(timeFmt.format(new Date()));
        }
        if (currentMonthLabel != null && currentYearLabel != null) {
            SimpleDateFormat monthFmt = new SimpleDateFormat("MMMM", Locale.getDefault());
            SimpleDateFormat yearFmt = new SimpleDateFormat("yyyy", Locale.getDefault());
            currentYearLabel.setText(yearFmt.format(selectedCalendar.getTime()));
            currentMonthLabel.setText(monthFmt.format(selectedCalendar.getTime()));

            Calendar prevCal = (Calendar) selectedCalendar.clone();
            prevCal.add(Calendar.MONTH, -1);
            if (prevMonthLabel != null) {
                prevMonthLabel.setText(yearFmt.format(prevCal.getTime()) + "\n" + monthFmt.format(prevCal.getTime()));
            }

            Calendar nextCal = (Calendar) selectedCalendar.clone();
            nextCal.add(Calendar.MONTH, 1);
            if (nextMonthLabel != null) {
                nextMonthLabel.setText(yearFmt.format(nextCal.getTime()) + "\n" + monthFmt.format(nextCal.getTime()));
            }
        }
    }

    private void showDatePickerDialog() {
        DatePickerDialog datePickerDialog = new DatePickerDialog(activity);
        datePickerDialog.showDialog(activity, selectedCalendar, (year, month, dayOfMonth) -> {
            selectedCalendar.set(Calendar.YEAR, year);
            selectedCalendar.set(Calendar.MONTH, month);
            selectedCalendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);
            renderWeekDays();
            updateDateLabels();
            renderTimeline();
        });
    }

    private boolean hasTasksOnDay(Calendar dayCal) {
        if (currentTasks == null || currentTasks.isEmpty()) return false;
        Calendar taskCal = Calendar.getInstance();
        boolean isDayToday = isSameDay(dayCal, Calendar.getInstance());
        for (TaskEntity task : currentTasks) {
            if (task.reminderTime > 0) {
                taskCal.setTimeInMillis(task.reminderTime);
                if (isSameDay(taskCal, dayCal)) return true;
            } else if (task.dueDate > 0) {
                taskCal.setTimeInMillis(task.dueDate);
                if (isSameDay(taskCal, dayCal)) return true;
            } else if (isDayToday) {
                return true;
            }
        }
        return false;
    }

    private void renderTimeline() {
        if (timelineContainer == null) return;
        timelineContainer.removeAllViews();

        List<TaskEntity> dayTasks = getTasksForSelectedDay();
        int completedForDay = 0;
        for (TaskEntity t : dayTasks) {
            if (t.isCompleted) completedForDay++;
        }
        int activeForDay = dayTasks.size() - completedForDay;
        updateTaskCardProgress(completedForDay, dayTasks.size());

        if (dayTasks.isEmpty()) {
            renderEmptyTaskCardState();
            return;
        }

        // 1. Segmented filter bar (All / Active / Done)
        LinearLayout filterRow = new LinearLayout(activity);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        filterRow.setGravity(Gravity.CENTER_VERTICAL);
        filterRow.setPadding(dpToPx(4), dpToPx(4), dpToPx(4), dpToPx(4));
        GradientDrawable filterBarBg = new GradientDrawable();
        filterBarBg.setCornerRadius(dpToPx(16));
        filterBarBg.setColor(cardSurfaceHigh);
        filterRow.setBackground(filterBarBg);
        LinearLayout.LayoutParams filterRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        filterRowLp.setMargins(0, 0, 0, dpToPx(14));

        String[] filterLabels = {
                "All (" + dayTasks.size() + ")",
                "Active (" + activeForDay + ")",
                "Done (" + completedForDay + ")"
        };
        for (int i = 0; i < filterLabels.length; i++) {
            final int filterIdx = i;
            boolean isSelected = selectedTaskFilter == filterIdx;
            TextView pill = new TextView(activity);
            pill.setText(filterLabels[i]);
            pill.setTextSize(12f);
            pill.setSingleLine(true);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(8));
            pill.setTypeface(null, isSelected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            pill.setTextColor(isSelected ? Color.WHITE : textSecondary);

            GradientDrawable pillBg = new GradientDrawable();
            pillBg.setCornerRadius(dpToPx(12));
            if (isSelected) {
                pillBg.setColors(new int[]{Color.parseColor("#38BDF8"), Color.parseColor("#0284C7")});
            } else {
                pillBg.setColor(Color.TRANSPARENT);
            }
            pill.setBackground(pillBg);
            pill.setOnClickListener(v -> {
                if (selectedTaskFilter != filterIdx) {
                    hapticEngine.triggerClick();
                    selectedTaskFilter = filterIdx;
                    renderTimeline();
                }
            });
            filterRow.addView(pill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        timelineContainer.addView(filterRow, filterRowLp);

        // 2. Partition filtered tasks into Active and Completed
        List<TaskEntity> activeList = new ArrayList<>();
        List<TaskEntity> completedList = new ArrayList<>();
        for (TaskEntity task : dayTasks) {
            if (task.isCompleted) {
                if (selectedTaskFilter == 0 || selectedTaskFilter == 2) completedList.add(task);
            } else {
                if (selectedTaskFilter == 0 || selectedTaskFilter == 1) activeList.add(task);
            }
        }

        SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());

        if (activeList.isEmpty() && completedList.isEmpty()) {
            TextView emptyFilterTv = new TextView(activity);
            emptyFilterTv.setText(selectedTaskFilter == 1
                    ? "All tasks for this day are completed!"
                    : "No completed tasks yet.");
            emptyFilterTv.setTextSize(13f);
            emptyFilterTv.setTextColor(textSecondary);
            emptyFilterTv.setGravity(Gravity.CENTER);
            emptyFilterTv.setPadding(dpToPx(12), dpToPx(24), dpToPx(12), dpToPx(20));
            timelineContainer.addView(emptyFilterTv);
        } else {
            if (!activeList.isEmpty()) {
                if (selectedTaskFilter == 0 && !completedList.isEmpty()) {
                    timelineContainer.addView(createTaskSectionLabel("TO DO", activeList.size()));
                }
                for (TaskEntity task : activeList) {
                    timelineContainer.addView(createTaskListItem(task, timeFmt));
                }
            }
            if (!completedList.isEmpty()) {
                if (selectedTaskFilter == 0) {
                    timelineContainer.addView(createTaskSectionLabel("COMPLETED", completedList.size()));
                }
                for (TaskEntity task : completedList) {
                    timelineContainer.addView(createTaskListItem(task, timeFmt));
                }
            }
        }

        // 3. Footer quick-add button
        LinearLayout quickAddRow = new LinearLayout(activity);
        quickAddRow.setOrientation(LinearLayout.HORIZONTAL);
        quickAddRow.setGravity(Gravity.CENTER);
        quickAddRow.setPadding(dpToPx(14), dpToPx(12), dpToPx(14), dpToPx(12));
        GradientDrawable quickAddBg = new GradientDrawable();
        quickAddBg.setCornerRadius(dpToPx(18));
        quickAddBg.setColor(Color.argb(24, 56, 189, 248));
        quickAddBg.setStroke(dpToPx(1), Color.argb(90, 56, 189, 248));
        quickAddRow.setBackground(quickAddBg);

        TextView quickAddText = new TextView(activity);
        quickAddText.setText("＋  Add another task");
        quickAddText.setTextSize(13f);
        quickAddText.setTextColor(accentSecondary);
        quickAddText.setTypeface(null, android.graphics.Typeface.BOLD);
        quickAddRow.addView(quickAddText);

        quickAddRow.setOnClickListener(v -> {
            hapticEngine.triggerClick();
            showAddTaskDialog(createDraftForSelectedDay());
        });

        LinearLayout.LayoutParams quickAddLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        quickAddLp.setMargins(0, dpToPx(6), 0, 0);
        timelineContainer.addView(quickAddRow, quickAddLp);
    }

    private View createTaskSectionLabel(String title, int count) {
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dpToPx(4), dpToPx(6), dpToPx(4), dpToPx(8));

        TextView label = new TextView(activity);
        label.setText(title);
        label.setTextSize(11f);
        label.setLetterSpacing(0.08f);
        label.setTextColor(textSecondary);
        label.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView badge = new TextView(activity);
        badge.setText(String.valueOf(count));
        badge.setTextSize(11f);
        badge.setTextColor(textSecondary);
        badge.setTypeface(null, android.graphics.Typeface.BOLD);

        header.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(badge);
        return header;
    }

    private List<TaskEntity> getTasksForSelectedDay() {
        List<TaskEntity> list = new ArrayList<>();
        Calendar taskCal = Calendar.getInstance();
        boolean isSelectedToday = isSameDay(selectedCalendar, Calendar.getInstance());

        for (TaskEntity task : currentTasks) {
            if (task.reminderTime > 0) {
                taskCal.setTimeInMillis(task.reminderTime);
                if (isSameDay(taskCal, selectedCalendar)) {
                    list.add(task);
                }
            } else if (task.dueDate > 0) {
                taskCal.setTimeInMillis(task.dueDate);
                if (isSameDay(taskCal, selectedCalendar)) {
                    list.add(task);
                }
            } else if (isSelectedToday) {
                list.add(task);
            }
        }

        if (currentMoodFilter != null && currentMoodFilter.recommendedAction != null) {
            String action = currentMoodFilter.recommendedAction;
            if ("SORT_HIGHEST_EFFORT".equals(action)) {
                java.util.Collections.sort(list, (t1, t2) -> Integer.compare(priorityRank(t1), priorityRank(t2)));
            } else if ("SINGLE_MICRO_TASK".equals(action)) {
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
            } else if ("SINGLE_TOP_PRIORITY".equals(action) && !list.isEmpty()) {
                TaskEntity top = list.get(0);
                list.clear();
                list.add(top);
            }
        } else {
            java.util.Collections.sort(list, (t1, t2) -> {
                if (t1.isCompleted != t2.isCompleted) return t1.isCompleted ? 1 : -1;
                return Long.compare(nextTaskTime(t1), nextTaskTime(t2));
            });
        }
        return list;
    }

    private void updateTaskCardProgress(int completed, int total) {
        if (taskCardCountText != null) {
            taskCardCountText.setText(completed + "/" + total + " done");
        }
        if (taskCardProgressTrack == null || taskCardProgressFill == null || taskCardProgressKnob == null) return;
        taskCardProgressTrack.post(() -> {
            int trackW = taskCardProgressTrack.getWidth();
            if (trackW <= 0) return;
            float ratio = total > 0 ? (float) completed / total : 0f;
            int minFill = dpToPx(12);
            int fillW = total > 0 ? Math.max(minFill, (int) (trackW * ratio)) : minFill;
            ViewGroup.LayoutParams fillLp = taskCardProgressFill.getLayoutParams();
            fillLp.width = fillW;
            taskCardProgressFill.setLayoutParams(fillLp);

            int knobSize = dpToPx(14);
            int maxMargin = Math.max(0, trackW - knobSize);
            int knobMargin = Math.min(maxMargin, Math.max(0, fillW - knobSize / 2));
            FrameLayout.LayoutParams knobLp = (FrameLayout.LayoutParams) taskCardProgressKnob.getLayoutParams();
            knobLp.leftMargin = knobMargin;
            taskCardProgressKnob.setLayoutParams(knobLp);
        });
    }

    private void renderEmptyTaskCardState() {
        LinearLayout emptyBox = new LinearLayout(activity);
        emptyBox.setOrientation(LinearLayout.VERTICAL);
        emptyBox.setGravity(Gravity.CENTER);
        emptyBox.setPadding(dpToPx(16), dpToPx(32), dpToPx(16), dpToPx(24));

        FrameLayout illustrationWrap = new FrameLayout(activity);
        LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(dpToPx(120), dpToPx(110));
        wrapLp.gravity = Gravity.CENTER;
        illustrationWrap.setLayoutParams(wrapLp);

        FrameLayout centerBadge = new FrameLayout(activity);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(dpToPx(28));
        badgeBg.setColors(new int[]{
                Color.argb(45, 56, 189, 248),
                Color.argb(25, 2, 132, 199)
        });
        badgeBg.setStroke(dpToPx(1), Color.argb(80, 56, 189, 248));
        centerBadge.setBackground(badgeBg);
        FrameLayout.LayoutParams centerLp = new FrameLayout.LayoutParams(dpToPx(84), dpToPx(84), Gravity.CENTER);
        ImageView mainIcon = icon(R.drawable.ic_mova_calendar, accentSecondary, 40);
        centerBadge.addView(mainIcon, new FrameLayout.LayoutParams(dpToPx(40), dpToPx(40), Gravity.CENTER));
        illustrationWrap.addView(centerBadge, centerLp);

        FrameLayout floatingChip = new FrameLayout(activity);
        GradientDrawable chipBg = new GradientDrawable();
        chipBg.setShape(GradientDrawable.OVAL);
        chipBg.setColors(new int[]{Color.parseColor("#38BDF8"), Color.parseColor("#0284C7")});
        floatingChip.setBackground(chipBg);
        ImageView chipIcon = icon(R.drawable.ic_mova_edit, Color.WHITE, 16);
        floatingChip.addView(chipIcon, new FrameLayout.LayoutParams(dpToPx(16), dpToPx(16), Gravity.CENTER));
        FrameLayout.LayoutParams chipLp = new FrameLayout.LayoutParams(dpToPx(32), dpToPx(32), Gravity.TOP | Gravity.END);
        chipLp.setMargins(0, dpToPx(6), dpToPx(10), 0);
        illustrationWrap.addView(floatingChip, chipLp);

        TextView emptyTitle = new TextView(activity);
        emptyTitle.setText("There are no items here!");
        emptyTitle.setTextSize(16f);
        emptyTitle.setTextColor(textPrimary);
        emptyTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        emptyTitle.setGravity(Gravity.CENTER);
        emptyTitle.setPadding(0, dpToPx(16), 0, dpToPx(6));

        TextView emptySub = new TextView(activity);
        emptySub.setText("Tap below to schedule a task for this day.");
        emptySub.setTextSize(13f);
        emptySub.setTextColor(textSecondary);
        emptySub.setGravity(Gravity.CENTER);
        emptySub.setPadding(0, 0, 0, dpToPx(18));

        MaterialButton emptyAddBtn = new MaterialButton(activity);
        emptyAddBtn.setText("＋  Schedule Task");
        emptyAddBtn.setTextSize(13f);
        emptyAddBtn.setAllCaps(false);
        emptyAddBtn.setCornerRadius(dpToPx(22));
        emptyAddBtn.setBackgroundTintList(ColorStateList.valueOf(accentSecondary));
        emptyAddBtn.setTextColor(Color.WHITE);
        emptyAddBtn.setPadding(dpToPx(20), dpToPx(10), dpToPx(20), dpToPx(10));
        emptyAddBtn.setOnClickListener(v -> {
            hapticEngine.triggerClick();
            showAddTaskDialog(createDraftForSelectedDay());
        });

        emptyBox.addView(illustrationWrap);
        emptyBox.addView(emptyTitle);
        emptyBox.addView(emptySub);
        emptyBox.addView(emptyAddBtn);
        timelineContainer.addView(emptyBox);
    }

    private View createTaskListItem(TaskEntity task, SimpleDateFormat timeFmt) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dpToPx(14), dpToPx(14), dpToPx(12), dpToPx(14));

        int priorityColor;
        int priorityIconRes;
        String priorityStr = task.priority != null ? task.priority.toUpperCase(Locale.ROOT) : "MEDIUM";
        switch (priorityStr) {
            case "HIGH":
                priorityColor = Color.parseColor("#FF5252");
                priorityIconRes = R.drawable.ic_mova_bolt;
                break;
            case "LOW":
                priorityColor = Color.parseColor("#00C9A7");
                priorityIconRes = R.drawable.ic_mova_edit;
                break;
            default:
                priorityColor = accentSecondary;
                priorityIconRes = R.drawable.ic_mova_calendar;
                break;
        }

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setCornerRadius(dpToPx(20));
        cardBg.setColor(cardSurfaceHigh);
        int borderColor = task.isCompleted
                ? dividerColor
                : Color.argb(65, Color.red(priorityColor), Color.green(priorityColor), Color.blue(priorityColor));
        cardBg.setStroke(dpToPx(1), borderColor);
        card.setBackground(cardBg);
        card.setAlpha(task.isCompleted ? 0.65f : 1.0f);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(0, 0, 0, dpToPx(10));
        card.setLayoutParams(cardLp);

        // Left: Rounded priority icon badge
        FrameLayout iconBadge = new FrameLayout(activity);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(dpToPx(14));
        int badgeColor = task.isCompleted ? textSecondary : priorityColor;
        badgeBg.setColor(Color.argb(34, Color.red(badgeColor), Color.green(badgeColor), Color.blue(badgeColor)));
        badgeBg.setStroke(dpToPx(1), Color.argb(72, Color.red(badgeColor), Color.green(badgeColor), Color.blue(badgeColor)));
        iconBadge.setBackground(badgeBg);

        ImageView badgeIcon = icon(task.isCompleted ? R.drawable.ic_check : priorityIconRes, badgeColor, 20);
        iconBadge.addView(badgeIcon, new FrameLayout.LayoutParams(dpToPx(20), dpToPx(20), Gravity.CENTER));
        LinearLayout.LayoutParams iconBadgeLp = new LinearLayout.LayoutParams(dpToPx(44), dpToPx(44));
        iconBadgeLp.setMargins(0, 0, dpToPx(12), 0);
        card.addView(iconBadge, iconBadgeLp);

        // Middle: Title + Description + Tag Pills Row
        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView titleTv = new TextView(activity);
        titleTv.setText(task.title != null && !task.title.trim().isEmpty() ? task.title : "Untitled Task");
        titleTv.setTextSize(15.5f);
        titleTv.setTextColor(task.isCompleted ? textSecondary : textPrimary);
        titleTv.setTypeface(null, android.graphics.Typeface.BOLD);
        titleTv.setMaxLines(2);
        titleTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if (task.isCompleted) {
            titleTv.setPaintFlags(titleTv.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        }
        textCol.addView(titleTv);

        if (task.description != null && !task.description.trim().isEmpty()) {
            TextView descTv = new TextView(activity);
            descTv.setText(task.description.trim());
            descTv.setTextSize(12.5f);
            descTv.setTextColor(textSecondary);
            descTv.setMaxLines(2);
            descTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            descTv.setPadding(0, dpToPx(3), 0, 0);
            textCol.addView(descTv);
        }

        // Metadata Pill Chips Row
        LinearLayout chipsRow = new LinearLayout(activity);
        chipsRow.setOrientation(LinearLayout.HORIZONTAL);
        chipsRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams chipsRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipsRowLp.topMargin = dpToPx(8);

        String timeStr = task.reminderTime > 0 ? timeFmt.format(new Date(task.reminderTime)) : "Anytime";
        chipsRow.addView(createTaskChip(timeStr, accentSecondary, Color.argb(30, 56, 189, 248)));

        String priorityLabel = priorityStr.charAt(0) + priorityStr.substring(1).toLowerCase(Locale.ROOT);
        chipsRow.addView(createTaskChip(
                priorityLabel,
                priorityColor,
                Color.argb(30, Color.red(priorityColor), Color.green(priorityColor), Color.blue(priorityColor))));

        if (task.isRecurring || task.isDailyHabit) {
            int habitColor = Color.parseColor("#BF5AF2");
            chipsRow.addView(createTaskChip("Daily", habitColor, Color.argb(30, 191, 90, 242)));
        }

        textCol.addView(chipsRow, chipsRowLp);

        // Right: Completion CheckBox
        CheckBox checkBox = new CheckBox(activity);
        checkBox.setChecked(task.isCompleted);
        checkBox.setOnCheckedChangeListener((cb, isChecked) -> {
            hapticEngine.triggerClick();
            task.isCompleted = isChecked;
            task.completedAt = isChecked ? System.currentTimeMillis() : 0;
            MovaDatabase.getInstance(activity).getQueryExecutor().execute(() -> {
                MovaDatabase.getInstance(activity).taskDao().updateTask(task);
                if (isChecked) QuestSchedulerManager.getInstance(activity).cancelQuestReminder(task.id);
                refreshTasks();
            });
        });
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cbLp.leftMargin = dpToPx(8);

        card.addView(textCol);
        card.addView(checkBox, cbLp);
        card.setOnClickListener(v -> showAddTaskDialog(task));
        return card;
    }

    private TextView createTaskChip(String text, int textColor, int bgColor) {
        TextView chip = new TextView(activity);
        chip.setText(text);
        chip.setTextSize(11f);
        chip.setTextColor(textColor);
        chip.setTypeface(null, android.graphics.Typeface.BOLD);
        chip.setSingleLine(true);
        chip.setPadding(dpToPx(9), dpToPx(3), dpToPx(9), dpToPx(3));

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dpToPx(10));
        bg.setColor(bgColor);
        chip.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dpToPx(6);
        chip.setLayoutParams(lp);
        return chip;
    }

    private View createTaskTimelineCard(TaskEntity task) {
        FrameLayout card = new FrameLayout(activity);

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

        LinearLayout cardLayout = new LinearLayout(activity);
        cardLayout.setOrientation(LinearLayout.VERTICAL);
        cardLayout.setPadding(dpToPx(16), dpToPx(14), dpToPx(16), dpToPx(14));
        cardLayout.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout topRow = new LinearLayout(activity);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
        String timeStr = task.reminderTime > 0 ? timeFmt.format(new Date(task.reminderTime)) : "Anytime";

        TextView timeTag = new TextView(activity);
        timeTag.setText("⏰ " + timeStr + "  •  " + (task.category != null ? task.category : "DASHBOARD"));
        timeTag.setTextSize(12f);
        timeTag.setTextColor(Color.WHITE);
        timeTag.setSingleLine(true);
        timeTag.setTypeface(null, android.graphics.Typeface.BOLD);

        CheckBox checkBox = new CheckBox(activity);
        checkBox.setChecked(task.isCompleted);
        checkBox.setOnCheckedChangeListener((cb, isChecked) -> {
            hapticEngine.triggerClick();
            task.isCompleted = isChecked;
            task.completedAt = isChecked ? System.currentTimeMillis() : 0;
            MovaDatabase.getInstance(activity).getQueryExecutor().execute(() -> {
                MovaDatabase.getInstance(activity).taskDao().updateTask(task);
                if (isChecked) QuestSchedulerManager.getInstance(activity).cancelQuestReminder(task.id);
                refreshTasks();
            });
        });

        LinearLayout.LayoutParams timeLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        topRow.addView(timeTag, timeLp);
        topRow.addView(checkBox);

        TextView titleTv = new TextView(activity);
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
            TextView descTv = new TextView(activity);
            descTv.setText(task.description);
            descTv.setTextSize(12f);
            descTv.setTextColor(Color.parseColor("#E0E0E0"));
            descTv.setMaxLines(2);
            descTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            cardLayout.addView(descTv);
        }

        // Progress bar accent line at bottom of card
        View accentBar = new View(activity);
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

    private TaskEntity createDraftForSelectedDay() {
        Calendar clickCal = (Calendar) selectedCalendar.clone();
        Calendar nowCal = Calendar.getInstance();
        int targetDay = clickCal.get(Calendar.DAY_OF_YEAR);
        if (isSameDay(clickCal, nowCal)) {
            clickCal.set(Calendar.HOUR_OF_DAY, nowCal.get(Calendar.HOUR_OF_DAY));
            clickCal.set(Calendar.MINUTE, nowCal.get(Calendar.MINUTE));
            clickCal.add(Calendar.HOUR_OF_DAY, 1);
            if (clickCal.get(Calendar.DAY_OF_YEAR) != targetDay) {
                clickCal.setTimeInMillis(nowCal.getTimeInMillis());
                clickCal.set(Calendar.HOUR_OF_DAY, 23);
                clickCal.set(Calendar.MINUTE, 55);
            }
        } else {
            clickCal.set(Calendar.HOUR_OF_DAY, 9);
            clickCal.set(Calendar.MINUTE, 0);
        }
        clickCal.set(Calendar.SECOND, 0);
        clickCal.set(Calendar.MILLISECOND, 0);
        TaskEntity draft = new TaskEntity();
        draft.id = 0;
        draft.reminderTime = clickCal.getTimeInMillis();
        return draft;
    }

    private void observeData() {
        MovaDatabase.getInstance(activity).taskDao().getAllTasksLiveData().observe(dataLifecycleOwner, tasks -> {
            if (tasks != null) {
                applyTasks(tasks);
            }
        });
    }

    public void refreshTasks() {
        MovaDatabase.getInstance(activity).getQueryExecutor().execute(() -> {
            List<TaskEntity> tasks = MovaDatabase.getInstance(activity).taskDao().getAllTasksSync();
            if (tasks != null) {
                post(() -> applyTasks(tasks));
            }
        });
    }

    private void applyTasks(List<TaskEntity> tasks) {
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
        updateTaskInsights(tasks);
        if (dailyProgressBarFill != null) {
            int trackWidth = activity.getResources().getDisplayMetrics().widthPixels - dpToPx(32);
            int fillWidth = tasks.isEmpty()
                    ? dpToPx(12)
                    : Math.max(dpToPx(12), (int) (((float) completedCount / tasks.size()) * trackWidth));
            ViewGroup.LayoutParams lp = dailyProgressBarFill.getLayoutParams();
            lp.width = fillWidth;
            dailyProgressBarFill.setLayoutParams(lp);
        }
        renderWeekDays();
        renderTimeline();
    }

    private LinearLayout createTaskInsightsSection() {
        LinearLayout section = new LinearLayout(activity);
        section.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams sectionLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sectionLp.setMargins(0, 0, 0, dpToPx(24));
        section.setLayoutParams(sectionLp);

        LinearLayout summaryRow = new LinearLayout(activity);
        summaryRow.setOrientation(LinearLayout.HORIZONTAL);
        summaryRow.addView(createInsightMetric("Tasks Today", R.drawable.ic_mova_edit, Color.parseColor("#E58A38"), 0), insightMetricLp(true));
        summaryRow.addView(createInsightMetric("Active Tasks", R.drawable.ic_mova_bolt, accentSecondary, 1), insightMetricLp(false));
        section.addView(summaryRow);

        LinearLayout.LayoutParams remindersLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        remindersLp.bottomMargin = dpToPx(8);
        section.addView(createInsightMetric("Reminders", R.drawable.ic_mova_calendar, Color.parseColor("#B39B16"), 2), remindersLp);

        LinearLayout tabs = new LinearLayout(activity);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setGravity(Gravity.CENTER);
        tabs.setPadding(dpToPx(4), dpToPx(4), dpToPx(4), dpToPx(4));
        GradientDrawable tabsBg = new GradientDrawable();
        tabsBg.setCornerRadius(dpToPx(18));
        tabsBg.setColor(cardSurfaceHigh);
        tabs.setBackground(tabsBg);
        String[] labels = {"Today’s Focus", "Upcoming Tasks", "Recent Activity"};
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView tab = new TextView(activity);
            tab.setText(labels[i]);
            tab.setTextSize(12f);
            tab.setGravity(Gravity.CENTER);
            tab.setSingleLine(true);
            tab.setEllipsize(android.text.TextUtils.TruncateAt.END);
            tab.setPadding(dpToPx(8), dpToPx(11), dpToPx(8), dpToPx(11));
            tab.setOnClickListener(v -> {
                selectedInsightTab = index;
                renderInsightTabs();
                renderInsightContent();
            });
            insightTabs[i] = tab;
            tabs.addView(tab, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        LinearLayout.LayoutParams tabsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tabsLp.setMargins(0, dpToPx(18), 0, dpToPx(10));
        section.addView(tabs, tabsLp);

        insightContent = new TextView(activity);
        insightContent.setSingleLine(false);
        insightContent.setTextSize(14f);
        insightContent.setTextColor(textPrimary);
        insightContent.setPadding(dpToPx(18), dpToPx(16), dpToPx(18), dpToPx(16));
        GradientDrawable contentBg = new GradientDrawable();
        contentBg.setCornerRadius(dpToPx(18));
        contentBg.setColor(cardSurface);
        insightContent.setBackground(contentBg);
        section.addView(insightContent, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        renderInsightTabs();
        renderInsightContent();
        return section;
    }

    private LinearLayout.LayoutParams insightMetricLp(boolean endGap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dpToPx(112), 1f);
        lp.bottomMargin = dpToPx(10);
        if (endGap) lp.rightMargin = dpToPx(10);
        return lp;
    }

    private View createInsightMetric(String label, int iconRes, int iconColor, int index) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dpToPx(16), dpToPx(14), dpToPx(16), dpToPx(12));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setCornerRadius(dpToPx(18));
        cardBg.setColor(cardSurface);
        card.setBackground(cardBg);

        ImageView metricIcon = icon(iconRes, Color.WHITE, 20);
        GradientDrawable iconBg = new GradientDrawable();
        iconBg.setCornerRadius(dpToPx(11));
        iconBg.setColor(iconColor);
        metricIcon.setBackground(iconBg);
        metricIcon.setPadding(dpToPx(9), dpToPx(9), dpToPx(9), dpToPx(9));
        card.addView(metricIcon, new LinearLayout.LayoutParams(dpToPx(38), dpToPx(38)));

        TextView labelView = new TextView(activity);
        labelView.setText(label);
        labelView.setTextSize(13f);
        labelView.setTextColor(textSecondary);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelLp.topMargin = dpToPx(8);
        card.addView(labelView, labelLp);

        TextView valueView = new TextView(activity);
        valueView.setText("0");
        valueView.setTextSize(23f);
        valueView.setTextColor(textPrimary);
        valueView.setTypeface(null, android.graphics.Typeface.BOLD);
        card.addView(valueView);
        if (index == 0) todaySummaryValue = valueView;
        else if (index == 1) activeSummaryValue = valueView;
        else reminderSummaryValue = valueView;
        return card;
    }

    private void renderInsightTabs() {
        for (int i = 0; i < insightTabs.length; i++) {
            TextView tab = insightTabs[i];
            if (tab == null) continue;
            boolean selected = i == selectedInsightTab;
            GradientDrawable background = new GradientDrawable();
            background.setCornerRadius(dpToPx(14));
            background.setColor(selected ? cardSurface : Color.TRANSPARENT);
            tab.setBackground(background);
            tab.setTextColor(selected ? accentSecondary : textSecondary);
            tab.setTypeface(null, selected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
    }

    private void updateTaskInsights(List<TaskEntity> tasks) {
        int todayCount = 0;
        int activeCount = 0;
        int reminderCount = 0;
        Calendar start = Calendar.getInstance();
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);
        long dayStart = start.getTimeInMillis();
        long dayEnd = dayStart + 24L * 60L * 60L * 1000L;
        long now = System.currentTimeMillis();
        for (TaskEntity task : tasks) {
            if (!task.isCompleted) activeCount++;
            long scheduled = task.reminderTime > 0 ? task.reminderTime : task.dueDate;
            if (scheduled >= dayStart && scheduled < dayEnd) todayCount++;
            if (task.reminderTime > now) reminderCount++;
        }
        if (todaySummaryValue != null) todaySummaryValue.setText(String.valueOf(todayCount));
        if (activeSummaryValue != null) activeSummaryValue.setText(String.valueOf(activeCount));
        if (reminderSummaryValue != null) reminderSummaryValue.setText(String.valueOf(reminderCount));
        renderInsightContent();
    }

    private void renderInsightContent() {
        if (insightContent == null) return;
        List<TaskEntity> items = new ArrayList<>(currentTasks);
        long now = System.currentTimeMillis();
        if (selectedInsightTab == 0) {
            for (java.util.Iterator<TaskEntity> iterator = items.iterator(); iterator.hasNext();) {
                if (iterator.next().isCompleted) iterator.remove();
            }
            java.util.Collections.sort(items, (a, b) -> Integer.compare(priorityRank(a), priorityRank(b)));
        } else if (selectedInsightTab == 1) {
            for (java.util.Iterator<TaskEntity> iterator = items.iterator(); iterator.hasNext();) {
                TaskEntity task = iterator.next();
                if (task.isCompleted || (task.dueDate <= now && task.reminderTime <= now)) iterator.remove();
            }
            java.util.Collections.sort(items, (a, b) -> Long.compare(nextTaskTime(a), nextTaskTime(b)));
        } else {
            java.util.Collections.sort(items, (a, b) -> Long.compare(b.createdAt, a.createdAt));
        }
        if (items.isEmpty()) {
            insightContent.setText(selectedInsightTab == 2
                    ? "Your recent task activity will appear here."
                    : "No tasks to show yet. Add a task to get started.");
            return;
        }
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < Math.min(2, items.size()); i++) {
            TaskEntity task = items.get(i);
            if (i > 0) text.append("\n\n");
            if (selectedInsightTab == 2) text.append(task.isCompleted ? "Completed: " : "Added: ");
            else if (selectedInsightTab == 1) text.append("Upcoming: ");
            else text.append("Focus: ");
            text.append(task.title != null ? task.title : "Untitled task");
            if (task.category != null && !task.category.trim().isEmpty()) text.append("\n").append(task.category);
        }
        insightContent.setText(text.toString());
    }

    private int priorityRank(TaskEntity task) {
        if ("HIGH".equalsIgnoreCase(task.priority)) return 0;
        if ("LOW".equalsIgnoreCase(task.priority)) return 2;
        return 1;
    }

    private long nextTaskTime(TaskEntity task) {
        if (task.dueDate > 0) return task.dueDate;
        if (task.reminderTime > 0) return task.reminderTime;
        return Long.MAX_VALUE;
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
        TaskEditorDialog.show(activity, existingTask, () -> {
            hapticEngine.triggerClick();
            refreshTasks();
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

