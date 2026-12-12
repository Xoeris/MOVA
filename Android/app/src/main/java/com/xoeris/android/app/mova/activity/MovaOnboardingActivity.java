package com.xoeris.android.app.mova.activity;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.xoeris.android.app.mova.R;
import com.xoeris.android.app.mova.database.MovaDatabase;
import com.xoeris.android.app.mova.database.TaskEntity;
import com.xoeris.android.app.mova.manager.QuestSchedulerManager;
import com.xoeris.android.app.mova.manager.SetupPrefs;
import com.xoeris.android.app.mova.worker.MoodReminderWorker;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import xime.ui.onboarding.XoerisOnboardingActivity;

/**
 * MOVA's onboarding: the six introduction pages from XIME, then eight optional setup pages in the
 * same pager, each with its own layout. All of them show on every launch and start blank; a page
 * left blank keeps the earlier setting.
 */
public class MovaOnboardingActivity extends XoerisOnboardingActivity {
    private static final int PAGES = 8;
    private static final int PAGE_NOTIFICATIONS = 6;
    private static final int REQUEST_NOTIFICATIONS = 41;

    private static final String[] SOURCE_IDS = {"friend", "social", "campus", "exhibition", "store", "professional", "other"};
    private static final int[] SOURCE_LABELS = {R.string.setup_source_friend, R.string.setup_source_social,
            R.string.setup_source_campus, R.string.setup_source_exhibition, R.string.setup_source_store,
            R.string.setup_source_professional, R.string.setup_source_other};

    private static final String[] AREA_IDS = {"WORK", "STUDY", "FITNESS", "PERSONAL", "CREATIVE", "MINDSET"};
    private static final int[] AREA_LABELS = {R.string.setup_area_work, R.string.setup_area_study,
            R.string.setup_area_fitness, R.string.setup_area_personal, R.string.setup_area_creative,
            R.string.setup_area_mindset};
    // Soft tints for the area tiles, kept low in contrast.
    private static final int[] AREA_TINTS = {0xFF38BDF8, 0xFF8B9CF7, 0xFF4FD1A5, 0xFFF2B866, 0xFFE58FB1, 0xFF67CFD6};

    private static final String[] ROUTINE_IDS = {"water", "plan", "tidy", "stretch", "read", "breathe"};
    private static final String[] ROUTINE_CATEGORIES = {"PERSONAL", "WORK", "PERSONAL", "FITNESS", "STUDY", "MINDSET"};
    private static final int[] ROUTINE_LABELS = {R.string.setup_routine_water, R.string.setup_routine_plan,
            R.string.setup_routine_tidy, R.string.setup_routine_stretch, R.string.setup_routine_read,
            R.string.setup_routine_breathe};

    private static final int[] TIME_LABELS = {R.string.setup_time_morning, R.string.setup_time_afternoon,
            R.string.setup_time_evening};
    private static final int[] TIME_HOURS = {8, 13, 19};
    private static final int[] FOCUS_MINUTES = {15, 25, 45, 60};
    private static final String[] CHECKIN_VALUES = {"None", "Daily", "Hourly"};
    private static final int[] CHECKIN_LABELS = {R.string.setup_checkin_none, R.string.setup_checkin_daily,
            R.string.setup_checkin_hourly};

    // Answers. Empty means "not answered".
    private String name = "";
    private final Set<Integer> source = new LinkedHashSet<>();
    private final Set<Integer> areas = new LinkedHashSet<>();
    private final Set<Integer> routines = new LinkedHashSet<>();
    private final Set<Integer> routineTime = new LinkedHashSet<>();
    private final Set<Integer> focus = new LinkedHashSet<>();
    private final Set<Integer> checkin = new LinkedHashSet<>();

    private int ink, muted, accent, surface, onAccent;
    private boolean applied;
    private final View[] pages = new View[PAGES];
    private LinearLayout notificationBody;
    private LinearLayout summaryBody;
    private TextView readyTitle;

    @Override protected void attachBaseContext(Context base) {
        // XIME's screen is a plain Activity, so the in-app language has to be applied here.
        super.attachBaseContext(ContextCompat.getContextForLanguage(base));
    }

    @Override protected void onCreate(Bundle state) {
        // Answers must be back before the pages are built.
        // Every launch starts blank; only a recreated screen gets its answers back, before the pages are built.
        if (state != null) restore(state);
        super.onCreate(state);
        int start = state == null ? 0 : state.getInt("page", 0);
        if (start > 0) getWindow().getDecorView().post(() -> goToPage(start));
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("page", pageIndex());
        out.putString("name", name);
        putSet(out, "source", source);
        putSet(out, "areas", areas);
        putSet(out, "routines", routines);
        putSet(out, "routineTime", routineTime);
        putSet(out, "focus", focus);
        putSet(out, "checkin", checkin);
        putSet(out, "asked", asked);
    }

    private void restore(Bundle state) {
        name = state.getString("name", "");
        readSet(state, "source", source);
        readSet(state, "areas", areas);
        readSet(state, "routines", routines);
        readSet(state, "routineTime", routineTime);
        readSet(state, "focus", focus);
        readSet(state, "checkin", checkin);
        readSet(state, "asked", asked);
    }

    private static void putSet(Bundle out, String key, Set<Integer> set) {
        out.putIntegerArrayList(key, new ArrayList<>(set));
    }

    private static void readSet(Bundle in, String key, Set<Integer> set) {
        List<Integer> saved = in.getIntegerArrayList(key);
        if (saved != null) set.addAll(saved);
    }

    @Override protected void onResume() {
        super.onResume();
        if (waitingForSettings) {
            waitingForSettings = false;
            getWindow().getDecorView().post(this::nextPrompt);
        }
        // The user may be coming back from a system settings screen.
        fillNotifications();
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == REQUEST_PROMPT) {
            fillNotifications();
            nextPrompt();
            return;
        }
        if (request != REQUEST_NOTIFICATIONS) return;
        if (results.length > 0 && results[0] != PackageManager.PERMISSION_GRANTED) openNotificationSettings();
        fillNotifications();
    }

    @Override public void onBackPressed() {
        if (pageIndex() > 0) goToPage(pageIndex() - 1);
        else super.onBackPressed();
    }

    // ------------------------------------------------------------------ XIME hooks

    // ------------------------------------------------------------------ permission prompts

    private static final int PROMPT_CAMERA = 0, PROMPT_NOTIFICATIONS = 1, PROMPT_OVERLAY = 2, PROMPT_ALARMS = 3;
    private static final int REQUEST_PROMPT = 42;
    private final Set<Integer> asked = new java.util.LinkedHashSet<>();
    private final java.util.ArrayDeque<Integer> prompts = new java.util.ArrayDeque<>();
    private boolean prompting, waitingForSettings;
    private Runnable afterPrompts;

    /** Skipping still asks for whatever has not been asked yet, then leaves. */
    @Override protected void onBeforeFinish(Runnable proceed) {
        afterPrompts = proceed;
        ask(PROMPT_CAMERA, PROMPT_NOTIFICATIONS, PROMPT_OVERLAY, PROMPT_ALARMS);
    }

    private void ask(int... wanted) {
        for (int prompt : wanted) {
            if (asked.add(prompt)) prompts.add(prompt);
        }
        if (!prompting) nextPrompt();
    }

    private void nextPrompt() {
        Integer prompt = prompts.poll();
        while (prompt != null && granted(prompt)) prompt = prompts.poll();
        prompting = prompt != null;
        if (prompt == null) {
            Runnable then = afterPrompts;
            afterPrompts = null;
            if (then != null) then.run();
            return;
        }
        hideKeyboard();
        if (prompt == PROMPT_CAMERA) {
            requestPermissions(new String[] {Manifest.permission.CAMERA}, REQUEST_PROMPT);
        } else if (prompt == PROMPT_NOTIFICATIONS) {
            requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, REQUEST_PROMPT);
        } else if (prompt == PROMPT_OVERLAY) {
            explain(R.string.setup_notify_overlay, R.string.setup_notify_overlay_sub,
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
        } else {
            explain(R.string.setup_alarm_title, R.string.setup_alarm_sub,
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
        }
    }

    private boolean granted(int prompt) {
        if (prompt == PROMPT_CAMERA) {
            return checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
        }
        if (prompt == PROMPT_NOTIFICATIONS) {
            return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                    || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        }
        if (prompt == PROMPT_OVERLAY) return Settings.canDrawOverlays(this);
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                || getSystemService(android.app.AlarmManager.class).canScheduleExactAlarms();
    }

    /** These two can only be switched on in system settings, so say why before going there. */
    private void explain(int title, int message, String action) {
        // The same popup as the rest of MOVA, so it follows the Crystal or Glass blur style.
        xime.ui.dialog.PopupDialog.showChoice(this, getString(title), getString(message),
                getString(R.string.setup_turn_on), () -> {
                    try {
                        startActivity(new Intent(action, Uri.parse("package:" + getPackageName())));
                        waitingForSettings = true;
                    } catch (android.content.ActivityNotFoundException e) {
                        nextPrompt();
                    }
                },
                getString(R.string.setup_not_now), this::nextPrompt);
    }

    @Override protected int hostPageCount() {
        return PAGES;
    }

    @Override protected View createHostPage(int index) {
        ink = color(R.color.mova_text_primary);
        muted = color(R.color.mova_text_secondary);
        accent = color(R.color.mova_accent);
        surface = color(R.color.mova_card_high);
        onAccent = color(R.color.mova_on_primary);
        switch (index) {
            case 0: pages[0] = namePage(); break;
            case 1: pages[1] = sourcePage(); break;
            case 2: pages[2] = areasPage(); break;
            case 3: pages[3] = routinePage(); break;
            case 4: pages[4] = focusPage(); break;
            case 5: pages[5] = checkinPage(); break;
            case 6: pages[6] = notificationPage(); break;
            default: pages[7] = readyPage(); break;
        }
        decorate(pages[index], index);
        addPressAnimation(pages[index]);
        return pages[index];
    }

    // Like the six introduction pages, no two setup pages share a header, footer or backdrop.

    private void decorate(View page, int index) {
        GradientDrawable bg = null;
        switch (index) {
            case 0: // light falling from the top
                bg = fade(GradientDrawable.Orientation.TOP_BOTTOM, tint(accent, 70), 36);
                break;
            case 2: // glow rising from the bottom
                bg = fade(GradientDrawable.Orientation.BOTTOM_TOP, tint(0xFF8B9CF7, 60), 36);
                break;
            case 3: // one tall card
                bg = round(tint(muted, 20), 32);
                break;
            case 4: // large soft circle behind the dial
                bg = new GradientDrawable();
                bg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
                bg.setColors(new int[] {tint(accent, 60), tint(accent, 0)});
                bg.setGradientRadius(dp(300));
                break;
            case 5: // diagonal wash
                bg = fade(GradientDrawable.Orientation.TL_BR, tint(0xFF4FD1A5, 55), 36);
                break;
            case 7: // accent frame
                bg = round(tint(accent, 28), 36);
                bg.setStroke(dp(2), accent);
                break;
            default: // plain
                break;
        }
        if (bg != null) {
            page.setBackground(bg);
            page.setPadding(dp(10), 0, dp(10), 0);
        }
    }

    private GradientDrawable fade(GradientDrawable.Orientation from, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable(from, new int[] {color, color & 0x00FFFFFF});
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    @Override protected void bindHostHeader(LinearLayout header, int index) {
        if (index != 0) hideKeyboard();
        if (index == PAGE_NOTIFICATIONS) fillNotifications();
        if (index == PAGES - 1) fillSummary();
        // Each permission is asked once the user has moved past the page that explains it.
        if (index >= PAGE_NOTIFICATIONS) ask(PROMPT_CAMERA);
        if (index > PAGE_NOTIFICATIONS) ask(PROMPT_NOTIFICATIONS, PROMPT_OVERLAY, PROMPT_ALARMS);
        enter(pages[index]);

        int total = totalPageCount();
        int step = total - PAGES + index + 1;
        String count = getString(R.string.setup_step, step, total);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(10));
        header.addView(row, new LinearLayout.LayoutParams(-1, -2));

        switch (index) {
            case 0: // count on the left, outlined Skip pill
                row.addView(text(count, 13, muted, true), weighted());
                row.addView(skipPill(true), new LinearLayout.LayoutParams(-2, dp(38)));
                break;
            case 1: // round back button, slim bar, Skip
                row.addView(circle("←", surface, ink, v -> goToPage(pageIndex() - 1), R.string.setup_back),
                        new LinearLayout.LayoutParams(dp(42), dp(42)));
                LinearLayout.LayoutParams barP = new LinearLayout.LayoutParams(0, dp(6), 1f);
                barP.setMarginStart(dp(14));
                barP.setMarginEnd(dp(6));
                row.addView(bar(step, total), barP);
                row.addView(skipPill(false), new LinearLayout.LayoutParams(-2, dp(42)));
                break;
            case 2: // count in a centred chip
                row.addView(new View(this), new LinearLayout.LayoutParams(dp(72), 1));
                row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
                TextView chip = text(count, 13, onAccent, true);
                chip.setPadding(dp(16), dp(8), dp(16), dp(8));
                chip.setBackground(round(accent, 20));
                row.addView(chip);
                row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
                TextView narrowSkip = skipPill(false);
                narrowSkip.setMaxLines(2);
                narrowSkip.setPadding(0, 0, 0, 0);
                row.addView(narrowSkip, new LinearLayout.LayoutParams(dp(72), dp(42)));
                break;
            case 3: // one segment per page
                LinearLayout segments = new LinearLayout(this);
                for (int i = 0; i < total; i++) {
                    View segment = new View(this);
                    segment.setBackground(round(i < step ? accent : surface, 3));
                    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(6), 1f);
                    p.setMarginEnd(dp(4));
                    segments.addView(segment, p);
                }
                segments.setContentDescription(count);
                row.addView(segments, weighted());
                row.addView(skipPill(false), new LinearLayout.LayoutParams(-2, dp(42)));
                break;
            case 4: // large numeral
                TextView numeral = text(step + " / " + total, 30, accent, true);
                numeral.setContentDescription(count);
                row.addView(numeral, weighted());
                row.addView(skipPill(false), new LinearLayout.LayoutParams(-2, dp(42)));
                break;
            case 5: // Skip on the left, count on the right, bar underneath
                row.addView(skipPill(true), new LinearLayout.LayoutParams(-2, dp(38)));
                TextView right = text(count, 13, muted, true);
                right.setGravity(Gravity.END);
                row.addView(right, weighted());
                LinearLayout.LayoutParams under = new LinearLayout.LayoutParams(-1, dp(3));
                under.topMargin = dp(10);
                header.addView(bar(step, total), under);
                break;
            case 6: // dots
                LinearLayout dots = new LinearLayout(this);
                dots.setGravity(Gravity.CENTER_VERTICAL);
                for (int i = 0; i < total; i++) {
                    View dot = new View(this);
                    dot.setBackground(oval(i + 1 <= step ? accent : surface));
                    int size = dp(i + 1 == step ? 12 : 7);
                    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(size, size);
                    p.setMarginEnd(dp(7));
                    dots.addView(dot, p);
                }
                dots.setContentDescription(count);
                row.addView(dots, weighted());
                row.addView(skipPill(false), new LinearLayout.LayoutParams(-2, dp(42)));
                break;
            default: // just the count, centred
                TextView last = text(count, 13, accent, true);
                last.setGravity(Gravity.CENTER);
                last.setPadding(0, dp(10), 0, dp(6));
                row.addView(last, weighted());
                break;
        }
    }

    @Override protected void bindHostFooter(LinearLayout footer, int index) {
        View.OnClickListener back = v -> goToPage(pageIndex() - 1);
        View.OnClickListener next = v -> nextPage();
        String go = getString(index == PAGES - 1 ? R.string.setup_start : R.string.setup_continue);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int height = 66;

        switch (index) {
            case 0: // Back link and a round arrow
                row.addView(link(back), weighted());
                row.addView(circle("→", accent, onAccent, next, R.string.setup_continue),
                        new LinearLayout.LayoutParams(dp(64), dp(64)));
                height = 74;
                break;
            case 1: // one wide light pill; Back is in the header
                row.addView(button(go, ink, color(R.color.mova_background), next),
                        new LinearLayout.LayoutParams(-1, dp(56)));
                break;
            case 2: // accent sheet holding a black pill
                row.setBackground(round(accent, 28));
                row.setPadding(dp(12), dp(12), dp(12), dp(12));
                LinearLayout pill = new LinearLayout(this);
                pill.setGravity(Gravity.CENTER_VERTICAL);
                pill.setPadding(dp(7), 0, dp(7), 0);
                pill.setBackground(round(0xFF0D0D10, 32));
                pill.addView(circle("←", 0xFF2C2C2E, 0xFFFFFFFF, back, R.string.setup_back),
                        new LinearLayout.LayoutParams(dp(46), dp(46)));
                TextView label = button(go, 0, 0xFFFFFFFF, next);
                pill.addView(label, new LinearLayout.LayoutParams(0, -1, 1f));
                pill.addView(new View(this), new LinearLayout.LayoutParams(dp(46), 1));
                row.addView(pill, new LinearLayout.LayoutParams(-1, -1));
                height = 88;
                break;
            case 3: // Back link and a small pill
                row.addView(link(back), weighted());
                row.addView(chevronAfter(button(go, accent, onAccent, next), onAccent),
                        new LinearLayout.LayoutParams(dp(160), dp(48)));
                break;
            case 4: // large centred circle with Back underneath
                row.setOrientation(LinearLayout.VERTICAL);
                row.setGravity(Gravity.CENTER_HORIZONTAL);
                row.addView(circle("→", accent, onAccent, next, R.string.setup_continue),
                        new LinearLayout.LayoutParams(dp(76), dp(76)));
                row.addView(link(back), new LinearLayout.LayoutParams(-2, dp(36)));
                height = 118;
                break;
            case 5: // two equal buttons, Back outlined
                TextView outline = button(getString(R.string.setup_back), 0, ink, back);
                GradientDrawable ring = round(0, 16);
                ring.setStroke(dp(2), accent);
                outline.setBackground(ring);
                row.addView(outline, new LinearLayout.LayoutParams(0, dp(56), 1f));
                TextView filled = button(go, accent, onAccent, next);
                filled.setBackground(round(accent, 16));
                LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, dp(56), 1f);
                half.setMarginStart(dp(12));
                row.addView(filled, half);
                break;
            case 6: // stacked
                row.setOrientation(LinearLayout.VERTICAL);
                row.setGravity(Gravity.CENTER_HORIZONTAL);
                row.addView(button(go, accent, onAccent, next), new LinearLayout.LayoutParams(-1, dp(54)));
                row.addView(link(back), new LinearLayout.LayoutParams(-2, dp(42)));
                height = 100;
                break;
            default: // black bar with a wide button
                row.setBackground(round(0xFF000000, 36));
                row.setPadding(dp(14), dp(14), dp(14), dp(14));
                row.addView(circle("←", 0xFF2C2C2E, 0xFFFFFFFF, back, R.string.setup_back),
                        new LinearLayout.LayoutParams(dp(54), dp(54)));
                LinearLayout.LayoutParams wide = new LinearLayout.LayoutParams(0, dp(58), 1f);
                wide.setMarginStart(dp(10));
                row.addView(button(go, accent, onAccent, next), wide);
                height = 90;
                break;
        }
        // XIME paints over the panel's own background while morphing, so the style lives in this child.
        footer.getLayoutParams().height = dp(height + 6);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(height));
        p.topMargin = dp(6);
        footer.addView(row, p);
    }

    private LinearLayout.LayoutParams weighted() {
        return new LinearLayout.LayoutParams(0, -2, 1f);
    }

    private TextView button(String label, int background, int foreground, View.OnClickListener click) {
        TextView view = text(label, 16, foreground, true);
        view.setGravity(Gravity.CENTER);
        if (background != 0) view.setBackground(round(background, 30));
        view.setOnClickListener(click);
        return view;
    }

    /** A round button holding MOVA's chevron: pointing right for "next", turned round for "back". */
    private View circle(String arrow, int background, int foreground, View.OnClickListener click, int describe) {
        android.widget.FrameLayout view = new android.widget.FrameLayout(this);
        view.setBackground(oval(background));
        view.setContentDescription(getString(describe));
        view.setOnClickListener(click);
        android.widget.ImageView icon = new android.widget.ImageView(this);
        icon.setImageResource(R.drawable.ic_mova_chevron);
        icon.setColorFilter(foreground);
        icon.setRotation("\u2190".equals(arrow) ? 180f : 0f);
        icon.setPadding(dp(14), dp(14), dp(14), dp(14));
        view.addView(icon, new android.widget.FrameLayout.LayoutParams(-1, -1));
        return view;
    }

    /** Puts the chevron after a button's label. */
    private TextView chevronAfter(TextView view, int color) {
        android.graphics.drawable.Drawable chevron = getDrawable(R.drawable.ic_mova_chevron).mutate();
        chevron.setTint(color);
        chevron.setBounds(0, 0, dp(18), dp(18));
        // An inline image sits right after the label; compound drawables would stick to the button's edge.
        android.text.SpannableStringBuilder label = new android.text.SpannableStringBuilder(view.getText());
        label.append("  ");
        label.setSpan(new android.text.style.ImageSpan(chevron, android.text.style.ImageSpan.ALIGN_BOTTOM),
                label.length() - 1, label.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        view.setText(label);
        return view;
    }

    private TextView link(View.OnClickListener click) {
        TextView view = text(getString(R.string.setup_back), 15, ink, true);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setPadding(dp(12), 0, dp(12), 0);
        view.setMinHeight(dp(44));
        view.setOnClickListener(click);
        return view;
    }

    private TextView skipPill(boolean outlined) {
        TextView skip = text(getString(R.string.setup_skip), 13, muted, true);
        skip.setGravity(Gravity.CENTER);
        skip.setPadding(dp(12), 0, dp(12), 0);
        if (outlined) {
            GradientDrawable ring = round(0, 20);
            ring.setStroke(dp(1), tint(muted, 110));
            skip.setBackground(ring);
        }
        skip.setOnClickListener(v -> finishOnboarding());
        return skip;
    }

    private View bar(int step, int total) {
        LinearLayout track = new LinearLayout(this);
        track.setBackground(round(surface, 3));
        track.setWeightSum(total);
        View fill = new View(this);
        fill.setBackground(round(accent, 3));
        track.addView(fill, new LinearLayout.LayoutParams(0, -1, step));
        track.setContentDescription(getString(R.string.setup_step, step, total));
        return track;
    }

    /** Each time a page opens its pieces slide in one after another, alternating sides on some pages. */
    private void enter(View page) {
        if (!(page instanceof ScrollView)) return;
        ViewGroup column = (ViewGroup) ((ScrollView) page).getChildAt(0);
        int order = 0;
        for (int i = 0; i < column.getChildCount(); i++) {
            View child = column.getChildAt(i);
            // Rows of tiles and lists animate item by item.
            boolean group = child instanceof LinearLayout && ((LinearLayout) child).getChildCount() > 1;
            if (group) {
                ViewGroup items = (ViewGroup) child;
                for (int k = 0; k < items.getChildCount(); k++) arrive(items.getChildAt(k), order++, k % 2 == 0 ? -1 : 1);
            } else {
                arrive(child, order++, 0);
            }
        }
    }

    private final java.util.Map<View, Float> restingAlpha = new java.util.WeakHashMap<>();

    private void arrive(View view, int order, int side) {
        view.animate().cancel();
        // Remember the designed opacity, so reopening a page mid-animation does not leave it faded.
        Float resting = restingAlpha.get(view);
        if (resting == null) {
            resting = view.getAlpha();
            restingAlpha.put(view, resting);
        }
        view.setAlpha(0f);
        view.setTranslationX(side * dp(36));
        view.setTranslationY(dp(30));
        view.setScaleX(.9f);
        view.setScaleY(.9f);
        view.animate().alpha(resting).translationX(0f).translationY(0f).scaleX(1f).scaleY(1f)
                .setStartDelay(80L + 55L * order).setDuration(430)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.2f))
                .withEndAction(() -> view.animate().setStartDelay(0)).start();
    }

    /** Morph transition: each setup page shrinks and fades as it leaves. */
    @Override protected void onHostScroll(float position) {
        for (int i = 0; i < PAGES; i++) {
            if (pages[i] == null) continue;
            float d = Math.min(1f, Math.abs(position - i));
            pages[i].setAlpha(1f - .8f * d);
            pages[i].setScaleX(1f - .07f * d);
            pages[i].setScaleY(1f - .07f * d);
        }
    }

    @Override protected void onOnboardingFinished() {
        if (applied) return;
        applied = true;
        hideKeyboard();
        apply();
    }

    // ------------------------------------------------------------------ Pages

    /** A scrolling column with a heading. holder[0] gets the page, holder[1] the heading. */
    private LinearLayout page(int title, int mark, int sub, int gravity, View[] holder) {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(4), dp(16), dp(4), dp(8));
        TextView heading = text("", 28, ink, true);
        heading.setText(highlight(getString(title), mark == 0 ? "" : getString(mark)));
        heading.setLineSpacing(0, 1.05f);
        heading.setGravity(gravity);
        column.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        TextView subtitle = text(getString(sub), 15, muted, false);
        subtitle.setGravity(gravity);
        column.addView(subtitle, below(8));
        scroll.addView(column, new FrameLayout.LayoutParams(-1, -2));
        holder[0] = scroll;
        if (holder.length > 1) holder[1] = heading;
        return column;
    }

    /** Name: a large greeting that writes itself as you type. */
    private View namePage() {
        View[] holder = new View[1];
        LinearLayout column = page(R.string.setup_name_title, R.string.setup_name_mark,
                R.string.setup_name_sub, Gravity.START, holder);
        TextView hello = text("", 38, ink, true);
        hello.setGravity(Gravity.CENTER);
        hello.setPadding(dp(16), dp(36), dp(16), dp(36));
        hello.setBackground(round(tint(accent, 40), 36));
        column.addView(hello, below(24));
        EditText input = new EditText(this);
        input.setHint(R.string.setup_name_hint);
        input.setText(name);
        input.setTextSize(20);
        input.setGravity(Gravity.CENTER);
        input.setTextColor(ink);
        input.setHintTextColor(muted);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setFilters(new InputFilter[] {new InputFilter.LengthFilter(30)});
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setBackgroundTintList(ColorStateList.valueOf(accent));
        Runnable greet = () -> hello.setText(name.isEmpty() ? getString(R.string.setup_hello)
                : getString(R.string.setup_hello_name, name));
        greet.run();
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) {
                name = s.toString().trim();
                greet.run();
                bounce(hello);
            }
        });
        input.setOnEditorActionListener((v, action, event) -> {
            hideKeyboard();
            nextPage();
            return true;
        });
        column.addView(input, below(20));
        return holder[0];
    }

    /** Discovery: one full-width row per answer, with a round marker at the end. */
    private View sourcePage() {
        View[] holder = new View[1];
        LinearLayout column = page(R.string.setup_source_title, R.string.setup_source_mark,
                R.string.setup_source_sub, Gravity.START, holder);
        LinearLayout[] rows = new LinearLayout[SOURCE_LABELS.length];
        View[] dots = new View[SOURCE_LABELS.length];
        Runnable paint = () -> {
            for (int k = 0; k < rows.length; k++) {
                boolean on = source.contains(k);
                rows[k].setSelected(on);
                GradientDrawable bg = round(on ? tint(accent, 46) : surface, 16);
                if (on) bg.setStroke(dp(2), accent);
                rows[k].setBackground(bg);
                GradientDrawable dot = oval(on ? accent : 0);
                if (!on) dot.setStroke(dp(2), tint(muted, 120));
                dots[k].setBackground(dot);
            }
        };
        for (int i = 0; i < rows.length; i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(18), dp(8), dp(16), dp(8));
            row.setMinimumHeight(dp(50));
            row.addView(text(getString(SOURCE_LABELS[i]), 15, ink, true), new LinearLayout.LayoutParams(0, -2, 1f));
            dots[i] = new View(this);
            row.addView(dots[i], new LinearLayout.LayoutParams(dp(20), dp(20)));
            row.setOnClickListener(v -> {
                choose(source, index);
                paint.run();
            });
            rows[i] = row;
            column.addView(row, below(i == 0 ? 18 : 8));
        }
        paint.run();
        return holder[0];
    }

    /** Areas: a two-column wall of soft pebbles; a chosen one fills with its colour. */
    private View areasPage() {
        View[] holder = new View[1];
        LinearLayout column = page(R.string.setup_areas_title, R.string.setup_areas_mark,
                R.string.setup_areas_sub, Gravity.CENTER_HORIZONTAL, holder);
        LinearLayout row = null;
        for (int i = 0; i < AREA_LABELS.length; i++) {
            final int index = i;
            TextView tile = text(getString(AREA_LABELS[i]), 17, ink, true);
            tile.setGravity(Gravity.CENTER);
            Runnable paint = () -> {
                boolean on = areas.contains(index);
                tile.setSelected(on);
                tile.setTextColor(on ? 0xFF10202B : ink);
                GradientDrawable bg = round(on ? AREA_TINTS[index] : tint(AREA_TINTS[index], 44), 0);
                float big = dp(48), small = dp(16);
                bg.setCornerRadii(index % 3 == 0
                        ? new float[] {big, big, small, small, big, big, small, small}
                        : new float[] {small, small, big, big, small, small, big, big});
                tile.setBackground(bg);
            };
            paint.run();
            tile.setOnClickListener(v -> {
                if (!areas.remove(index)) areas.add(index);
                paint.run();
            });
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                column.addView(row, below(i == 0 ? 20 : 12));
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(96), 1f);
            if (i % 2 == 1) p.setMarginStart(dp(12));
            row.addView(tile, p);
        }
        return holder[0];
    }

    /** Routines: a checklist, then a three-part switch for the time of day. */
    private View routinePage() {
        View[] holder = new View[1];
        LinearLayout column = page(R.string.setup_routines_title, R.string.setup_routines_mark,
                R.string.setup_routines_sub, Gravity.START, holder);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(6), dp(16), dp(6));
        list.setBackground(round(surface, 24));
        for (int i = 0; i < ROUTINE_LABELS.length; i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView box = text("", 14, onAccent, true);
            box.setGravity(Gravity.CENTER);
            box.setIncludeFontPadding(false);
            row.addView(box, new LinearLayout.LayoutParams(dp(24), dp(24)));
            LinearLayout.LayoutParams labelP = new LinearLayout.LayoutParams(0, -2, 1f);
            labelP.setMarginStart(dp(14));
            row.addView(text(getString(ROUTINE_LABELS[i]), 15, ink, false), labelP);
            Runnable paint = () -> {
                boolean on = routines.contains(index);
                row.setSelected(on);
                box.setText(on ? "✓" : "");
                GradientDrawable bg = round(on ? accent : 0, 8);
                if (!on) bg.setStroke(dp(2), tint(muted, 140));
                box.setBackground(bg);
            };
            paint.run();
            row.setOnClickListener(v -> {
                if (!routines.remove(index)) routines.add(index);
                paint.run();
            });
            list.addView(row, new LinearLayout.LayoutParams(-1, dp(46)));
        }
        column.addView(list, below(16));
        column.addView(text(getString(R.string.setup_routines_when), 14, ink, true), below(14));
        column.addView(timeSwitch(), below(8));
        return holder[0];
    }

    private View timeSwitch() {
        LinearLayout bar = new LinearLayout(this);
        bar.setPadding(dp(4), dp(4), dp(4), dp(4));
        bar.setBackground(round(surface, 28));
        TextView[] parts = new TextView[TIME_LABELS.length];
        Runnable paint = () -> {
            for (int k = 0; k < parts.length; k++) {
                boolean on = routineTime.contains(k);
                parts[k].setSelected(on);
                parts[k].setTextColor(on ? onAccent : ink);
                parts[k].setBackground(on ? round(accent, 24) : null);
            }
        };
        for (int i = 0; i < parts.length; i++) {
            final int index = i;
            parts[i] = text(getString(TIME_LABELS[i]), 14, ink, true);
            parts[i].setGravity(Gravity.CENTER);
            parts[i].setOnClickListener(v -> {
                routineTime.clear();
                routineTime.add(index);
                paint.run();
            });
            bar.addView(parts[i], new LinearLayout.LayoutParams(0, dp(44), 1f));
        }
        paint.run();
        return bar;
    }

    /** Focus: a large dial whose arc shows the chosen length. */
    private View focusPage() {
        View[] holder = new View[1];
        LinearLayout column = page(R.string.setup_focus_title, R.string.setup_focus_mark,
                R.string.setup_focus_sub, Gravity.CENTER_HORIZONTAL, holder);
        DialView dial = new DialView(this);
        column.addView(dial, new LinearLayout.LayoutParams(-1, dp(240)));
        TextView[] stops = new TextView[FOCUS_MINUTES.length];
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        Runnable paint = () -> {
            int minutes = focus.isEmpty() ? 25 : FOCUS_MINUTES[first(focus)];
            dial.show(minutes, getString(R.string.setup_minutes, minutes));
            for (int k = 0; k < stops.length; k++) {
                boolean on = focus.contains(k);
                stops[k].setSelected(on);
                stops[k].setTextColor(on ? onAccent : ink);
                stops[k].setBackground(oval(on ? accent : surface));
            }
        };
        for (int i = 0; i < stops.length; i++) {
            final int index = i;
            stops[i] = text(String.valueOf(FOCUS_MINUTES[i]), 16, ink, true);
            stops[i].setGravity(Gravity.CENTER);
            stops[i].setContentDescription(getString(R.string.setup_minutes, FOCUS_MINUTES[i]));
            stops[i].setOnClickListener(v -> {
                choose(focus, index);
                paint.run();
                bounce(dial);
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(58), dp(58));
            p.setMarginStart(dp(7));
            p.setMarginEnd(dp(7));
            row.addView(stops[i], p);
        }
        column.addView(row, below(8));
        paint.run();
        return holder[0];
    }

    /** Check-ins: three circles that grow with how often MOVA will ask. */
    private View checkinPage() {
        View[] holder = new View[1];
        LinearLayout column = page(R.string.setup_checkin_title, R.string.setup_checkin_mark,
                R.string.setup_checkin_sub, Gravity.CENTER_HORIZONTAL, holder);
        TextView[] circles = new TextView[CHECKIN_LABELS.length];
        Runnable paint = () -> {
            for (int k = 0; k < circles.length; k++) {
                boolean on = checkin.contains(k);
                circles[k].setSelected(on);
                circles[k].setTextColor(on ? onAccent : ink);
                circles[k].setBackground(oval(on ? accent : tint(accent, 30 + 18 * k)));
            }
        };
        int[] sizes = {104, 128, 150};
        int[] side = {Gravity.START, Gravity.END, Gravity.CENTER_HORIZONTAL};
        for (int i = 0; i < circles.length; i++) {
            final int index = i;
            circles[i] = text(getString(CHECKIN_LABELS[i]), 15, ink, true);
            circles[i].setGravity(Gravity.CENTER);
            circles[i].setPadding(dp(12), dp(12), dp(12), dp(12));
            circles[i].setOnClickListener(v -> {
                choose(checkin, index);
                paint.run();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(sizes[i]), dp(sizes[i]));
            p.gravity = side[i];
            p.setMarginStart(dp(36));
            p.setMarginEnd(dp(36));
            p.topMargin = dp(i == 0 ? 16 : -24);
            column.addView(circles[i], p);
        }
        paint.run();
        TextView privacy = text(getString(R.string.setup_checkin_privacy), 13, muted, false);
        privacy.setGravity(Gravity.CENTER);
        column.addView(privacy, below(14));
        return holder[0];
    }

    /** Notifications: a preview of what arrives, then the two switches. */
    private View notificationPage() {
        View[] holder = new View[1];
        LinearLayout column = page(R.string.setup_notify_title, R.string.setup_notify_mark,
                R.string.setup_notify_sub, Gravity.START, holder);
        FrameLayout preview = new FrameLayout(this);
        View behind = sample(R.string.setup_routine_stretch, R.string.setup_time_afternoon);
        behind.setAlpha(.4f);
        behind.setScaleX(.9f);
        preview.addView(behind, new FrameLayout.LayoutParams(-1, dp(68), Gravity.TOP));
        FrameLayout.LayoutParams front = new FrameLayout.LayoutParams(-1, dp(68), Gravity.TOP);
        front.topMargin = dp(40);
        preview.addView(sample(R.string.setup_routine_plan, R.string.setup_time_morning), front);
        column.addView(preview, below(20));
        notificationBody = new LinearLayout(this);
        notificationBody.setOrientation(LinearLayout.VERTICAL);
        column.addView(notificationBody, below(22));
        fillNotifications();
        return holder[0];
    }

    private View sample(int title, int time) {
        LinearLayout card = new LinearLayout(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable bg = round(surface, 22);
        bg.setStroke(dp(1), tint(accent, 90));
        card.setBackground(bg);
        TextView badge = text("M", 16, onAccent, true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(round(accent, 12));
        card.addView(badge, new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(dp(12), 0, dp(12), 0);
        words.addView(text(getString(title), 15, ink, true));
        words.addView(text("MOVA · " + getString(time), 12, muted, false));
        card.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
        return card;
    }

    private void fillNotifications() {
        if (notificationBody == null) return;
        notificationBody.removeAllViews();
        notificationBody.post(() -> addPressAnimation(notificationBody));
        boolean allowed = NotificationManagerCompat.from(this).areNotificationsEnabled();
        notificationBody.addView(row(R.string.setup_notify_reminders, R.string.setup_notify_reminders_sub, allowed, v -> {
            if (!allowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
            } else {
                openNotificationSettings();
            }
        }), below(0));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            notificationBody.addView(row(R.string.setup_notify_overlay, R.string.setup_notify_overlay_sub,
                    Settings.canDrawOverlays(this), v -> open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName())))), below(10));
        }
    }

    private View row(int title, int sub, boolean on, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(14), dp(14));
        row.setBackground(round(surface, 20));
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(text(getString(title), 15, ink, true));
        column.addView(text(getString(sub), 13, muted, false), below(2));
        row.addView(column, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView state = text(getString(on ? R.string.setup_on : R.string.setup_turn_on), 13, on ? ink : onAccent, true);
        state.setGravity(Gravity.CENTER);
        state.setPadding(dp(14), dp(8), dp(14), dp(8));
        if (!on) state.setBackground(round(accent, 18));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMarginStart(dp(10));
        row.addView(state, p);
        row.setOnClickListener(click);
        return row;
    }

    private void openNotificationSettings() {
        Intent intent = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
                : new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
        open(intent);
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException e) {
            android.util.Log.w("MovaSetup", "No settings screen for " + intent.getAction(), e);
        }
    }

    /** Ready: the choices laid out as a short timeline. */
    private View readyPage() {
        View[] holder = new View[2];
        LinearLayout column = page(R.string.setup_ready_title, 0, R.string.setup_ready_sub, Gravity.START, holder);
        readyTitle = (TextView) holder[1];
        summaryBody = new LinearLayout(this);
        summaryBody.setOrientation(LinearLayout.VERTICAL);
        column.addView(summaryBody, below(24));
        return holder[0];
    }

    private void fillSummary() {
        if (name.isEmpty()) readyTitle.setText(R.string.setup_ready_title);
        else readyTitle.setText(highlight(getString(R.string.setup_ready_title_name, name), name));
        summaryBody.removeAllViews();
        List<String[]> items = new ArrayList<>();
        if (!areas.isEmpty()) items.add(new String[] {getString(R.string.setup_summary_areas), join(AREA_LABELS, areas)});
        if (!routines.isEmpty()) {
            String value = join(ROUTINE_LABELS, routines);
            if (!routineTime.isEmpty()) value += " · " + getString(TIME_LABELS[first(routineTime)]);
            items.add(new String[] {getString(R.string.setup_summary_routines), value});
        }
        if (!focus.isEmpty()) items.add(new String[] {getString(R.string.setup_summary_focus),
                getString(R.string.setup_minutes, FOCUS_MINUTES[first(focus)])});
        if (!checkin.isEmpty()) items.add(new String[] {getString(R.string.setup_summary_checkin),
                getString(CHECKIN_LABELS[first(checkin)])});
        for (int i = 0; i < items.size(); i++) {
            LinearLayout row = new LinearLayout(this);
            FrameLayout rail = new FrameLayout(this);
            if (i < items.size() - 1) {
                View line = new View(this);
                line.setBackgroundColor(tint(accent, 90));
                FrameLayout.LayoutParams lineP = new FrameLayout.LayoutParams(dp(2), -1, Gravity.CENTER_HORIZONTAL);
                lineP.topMargin = dp(18);
                rail.addView(line, lineP);
            }
            View dot = new View(this);
            dot.setBackground(oval(accent));
            FrameLayout.LayoutParams dotP = new FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER_HORIZONTAL);
            dotP.topMargin = dp(4);
            rail.addView(dot, dotP);
            row.addView(rail, new LinearLayout.LayoutParams(dp(20), -1));
            LinearLayout words = new LinearLayout(this);
            words.setOrientation(LinearLayout.VERTICAL);
            words.setPadding(dp(14), 0, 0, dp(22));
            words.addView(text(items.get(i)[0], 13, muted, true));
            words.addView(text(items.get(i)[1], 17, ink, true), below(3));
            row.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
            summaryBody.addView(row, below(0));
        }
    }

    private String join(int[] labels, Set<Integer> chosen) {
        StringBuilder out = new StringBuilder();
        for (int i : chosen) {
            if (out.length() > 0) out.append(", ");
            out.append(getString(labels[i]));
        }
        return out.toString();
    }

    // ------------------------------------------------------------------ Applying the answers

    private void apply() {
        SharedPreferences saved = SetupPrefs.get(this);
        // Routines that already became tasks, so showing the pages again never duplicates them.
        Set<String> created = new LinkedHashSet<>(saved.getStringSet(SetupPrefs.KEY_ROUTINES, new LinkedHashSet<>()));
        List<Integer> added = new ArrayList<>();
        for (int i : routines) {
            if (created.add(ROUTINE_IDS[i])) added.add(i);
        }
        SharedPreferences.Editor editor = saved.edit();
        if (!name.isEmpty()) editor.putString(SetupPrefs.KEY_NAME, name);
        if (!source.isEmpty()) editor.putString(SetupPrefs.KEY_SOURCE, SOURCE_IDS[first(source)]);
        if (!areas.isEmpty()) editor.putStringSet(SetupPrefs.KEY_AREAS, ids(AREA_IDS, areas));
        if (!added.isEmpty()) editor.putStringSet(SetupPrefs.KEY_ROUTINES, created);
        if (!routineTime.isEmpty()) editor.putInt(SetupPrefs.KEY_ROUTINE_TIME, first(routineTime));
        if (!focus.isEmpty()) editor.putInt(SetupPrefs.KEY_FOCUS_MINUTES, FOCUS_MINUTES[first(focus)]);
        editor.apply();
        String previousCheckin = androidx.preference.PreferenceManager
                .getDefaultSharedPreferences(this).getString("pref_mood_reminder", "");
        if (!checkin.isEmpty() && !CHECKIN_VALUES[first(checkin)].equals(previousCheckin)) {
            applyCheckin(CHECKIN_VALUES[first(checkin)]);
        }
        if (!added.isEmpty()) createRoutineTasks(added);
    }

    private static Set<String> ids(String[] all, Set<Integer> chosen) {
        Set<String> out = new LinkedHashSet<>();
        for (int i : chosen) out.add(all[i]);
        return out;
    }

    /** Same preference and unique work as the mood reminder dropdown in Settings. */
    private void applyCheckin(String value) {
        androidx.preference.PreferenceManager.getDefaultSharedPreferences(this).edit()
                .putString("pref_mood_reminder", value).apply();
        WorkManager work = WorkManager.getInstance(getApplicationContext());
        if ("None".equals(value)) {
            work.cancelUniqueWork("mood_reminder_work");
            return;
        }
        long hours = "Hourly".equals(value) ? 1 : 24;
        // The first reminder waits one interval instead of firing during setup.
        work.enqueueUniquePeriodicWork("mood_reminder_work", ExistingPeriodicWorkPolicy.UPDATE,
                new PeriodicWorkRequest.Builder(MoodReminderWorker.class, hours, TimeUnit.HOURS)
                        .setInitialDelay(hours, TimeUnit.HOURS).build());
    }

    /** Each chosen routine becomes an ordinary daily task the user can edit or delete. */
    private void createRoutineTasks(List<Integer> chosen) {
        Context app = getApplicationContext();
        Calendar at = Calendar.getInstance();
        at.set(Calendar.HOUR_OF_DAY, TIME_HOURS[routineTime.isEmpty() ? 0 : first(routineTime)]);
        at.set(Calendar.MINUTE, 0);
        at.set(Calendar.SECOND, 0);
        at.set(Calendar.MILLISECOND, 0);
        if (at.getTimeInMillis() <= System.currentTimeMillis()) at.add(Calendar.DAY_OF_YEAR, 1);
        List<TaskEntity> tasks = new ArrayList<>();
        for (int i : chosen) {
            TaskEntity task = new TaskEntity();
            task.title = getString(ROUTINE_LABELS[i]);
            task.description = "";
            task.category = ROUTINE_CATEGORIES[i];
            task.priority = "LOW";
            task.isRecurring = true;
            task.isDailyHabit = true;
            task.reminderTime = at.getTimeInMillis();
            task.dueDate = at.getTimeInMillis();
            tasks.add(task);
        }
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                for (TaskEntity task : tasks) {
                    task.id = MovaDatabase.getInstance(app).taskDao().insertTask(task);
                    if (task.id > 0) QuestSchedulerManager.getInstance(app).scheduleQuestReminder(task);
                }
            } catch (Exception e) {
                android.util.Log.e("MovaSetup", "Could not create routine tasks", e);
            }
        });
    }

    // ------------------------------------------------------------------ Helpers

    /** Single choice that can be tapped again to clear it. */
    private static void choose(Set<Integer> set, int index) {
        if (!set.remove(index)) {
            set.clear();
            set.add(index);
        }
    }

    private static int first(Set<Integer> set) {
        return set.iterator().next();
    }

    private void hideKeyboard() {
        View focused = getCurrentFocus();
        if (focused == null) return;
        InputMethodManager keyboard = getSystemService(InputMethodManager.class);
        if (keyboard != null) keyboard.hideSoftInputFromWindow(focused.getWindowToken(), 0);
        focused.clearFocus();
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create("sans-serif-rounded", bold ? Typeface.BOLD : Typeface.NORMAL));
        return view;
    }

    private CharSequence highlight(String text, String fragment) {
        SpannableString result = new SpannableString(text);
        int start = fragment.isEmpty() ? -1 : text.indexOf(fragment);
        if (start >= 0) {
            result.setSpan(new ForegroundColorSpan(accent), start, start + fragment.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return result;
    }

    private GradientDrawable round(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private static GradientDrawable oval(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    private static int tint(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private LinearLayout.LayoutParams below(int marginDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(marginDp);
        return p;
    }

    private int color(int id) {
        return ContextCompat.getColor(this, id);
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + .5f);
    }

    /** A ring that fills to the chosen share of an hour, with the length written inside. */
    private final class DialView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float sweep;
        private String label = "";

        DialView(Context context) {
            super(context);
        }

        void show(int minutes, String text) {
            label = text;
            setContentDescription(text);
            android.animation.ValueAnimator turn = android.animation.ValueAnimator.ofFloat(sweep, minutes * 6f);
            turn.setDuration(420);
            turn.addUpdateListener(a -> {
                sweep = (float) a.getAnimatedValue();
                invalidate();
            });
            turn.start();
        }

        @Override protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float r = Math.min(cx, cy) - dp(22);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(20));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(surface);
            c.drawCircle(cx, cy, r, paint);
            paint.setColor(accent);
            c.drawArc(cx - r, cy - r, cx + r, cy + r, -90, sweep, false, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(ink);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(dp(34));
            paint.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
            c.drawText(label, cx, cy + dp(12), paint);
        }
    }
}
