package com.xoeris.android.app.mova.activity;

import android.Manifest;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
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

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.xoeris.android.app.mova.R;
import com.xoeris.android.app.mova.database.MovaDatabase;
import com.xoeris.android.app.mova.database.TaskEntity;
import com.xoeris.android.app.mova.manager.QuestSchedulerManager;
import com.xoeris.android.app.mova.manager.SetupPrefs;
import com.xoeris.android.app.mova.widget.SetupMorphView;
import com.xoeris.android.app.mova.worker.MoodReminderWorker;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import xime.ui.auth.XoerisAuthActivity;
import xime.ui.layout.PagerLayout;

/**
 * First-run setup, shown once between the introduction pages and sign-in. Every question is
 * optional; only what the user actually picks is applied.
 */
public class MovaSetupActivity extends AppCompatActivity {
    private static final int PAGES = 8;
    private static final int PAGE_NOTIFICATIONS = 6;

    private static final String[] SOURCE_IDS = {"friend", "social", "campus", "exhibition", "store", "professional", "other"};
    private static final int[] SOURCE_LABELS = {R.string.setup_source_friend, R.string.setup_source_social,
            R.string.setup_source_campus, R.string.setup_source_exhibition, R.string.setup_source_store,
            R.string.setup_source_professional, R.string.setup_source_other};

    private static final String[] AREA_IDS = {"WORK", "STUDY", "FITNESS", "PERSONAL", "CREATIVE", "MINDSET"};
    private static final int[] AREA_LABELS = {R.string.setup_area_work, R.string.setup_area_study,
            R.string.setup_area_fitness, R.string.setup_area_personal, R.string.setup_area_creative,
            R.string.setup_area_mindset};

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

    // Answers. -1 or empty means "not answered".
    private String name = "";
    private final Set<Integer> source = new LinkedHashSet<>();
    private final Set<Integer> areas = new LinkedHashSet<>();
    private final Set<Integer> routines = new LinkedHashSet<>();
    private final Set<Integer> routineTime = new LinkedHashSet<>();
    private final Set<Integer> focus = new LinkedHashSet<>();
    private final Set<Integer> checkin = new LinkedHashSet<>();

    private int ink, muted, accent, backdrop, surface, onAccent;
    private PagerLayout pager;
    private SetupMorphView art;
    private TextView stepLabel, backButton, nextButton;
    private final View[] segments = new View[PAGES];
    private final View[] pages = new View[PAGES];
    private LinearLayout notificationBody;
    private LinearLayout summaryBody;
    private TextView readyTitle;
    private int current;
    private boolean finishing;
    private OnBackPressedCallback backCallback;

    private final ActivityResultLauncher<String> notificationRequest = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted) openNotificationSettings();
                fillNotifications();
            });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ink = color(R.color.mova_text_primary);
        muted = color(R.color.mova_text_secondary);
        accent = color(R.color.mova_accent);
        backdrop = color(R.color.mova_background);
        surface = color(R.color.mova_card_high);
        onAccent = color(R.color.mova_on_primary);
        if (state != null) restore(state);
        else routineTime.add(0);

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        boolean light = Color.luminance(backdrop) > .5f;
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(light);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightNavigationBars(light);

        setContentView(build());
        backCallback = new OnBackPressedCallback(false) {
            @Override public void handleOnBackPressed() {
                pager.setCurrentPage(current - 1);
            }
        };
        getOnBackPressedDispatcher().addCallback(this, backCallback);
        int start = state == null ? 0 : state.getInt("page", 0);
        if (start > 0) pager.post(() -> pager.setCurrentPageInstant(start));
        showPage(start);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("page", current);
        out.putString("name", name);
        putSet(out, "source", source);
        putSet(out, "areas", areas);
        putSet(out, "routines", routines);
        putSet(out, "routineTime", routineTime);
        putSet(out, "focus", focus);
        putSet(out, "checkin", checkin);
    }

    private void restore(Bundle state) {
        name = state.getString("name", "");
        readSet(state, "source", source);
        readSet(state, "areas", areas);
        readSet(state, "routines", routines);
        readSet(state, "routineTime", routineTime);
        readSet(state, "focus", focus);
        readSet(state, "checkin", checkin);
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
        // The user may be coming back from a system settings screen.
        fillNotifications();
    }

    private View build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(backdrop);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
                            | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left + dp(18), bars.top + dp(14), bars.right + dp(18), bars.bottom + dp(14));
            // The picture makes room for the keyboard.
            art.setVisibility(insets.isVisible(WindowInsetsCompat.Type.ime()) ? View.GONE : View.VISIBLE);
            return insets;
        });

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        stepLabel = text("", 13, muted, true);
        header.addView(stepLabel, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView skip = text(getString(R.string.setup_skip), 13, muted, true);
        skip.setGravity(Gravity.CENTER);
        skip.setPadding(dp(12), 0, dp(4), 0);
        skip.setMinHeight(dp(44));
        skip.setOnClickListener(v -> finishSetup());
        header.addView(skip, new LinearLayout.LayoutParams(-2, -2));
        root.addView(header, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout bar = new LinearLayout(this);
        for (int i = 0; i < PAGES; i++) {
            segments[i] = new View(this);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(6), 1f);
            p.setMarginEnd(i == PAGES - 1 ? 0 : dp(6));
            bar.addView(segments[i], p);
        }
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        art = new SetupMorphView(this, accent, ink);
        root.addView(art, new LinearLayout.LayoutParams(-1, dp(148)));

        pager = new PagerLayout(this);
        pager.setPagingEnabled(true);
        pages[0] = namePage();
        pages[1] = choicePage(R.string.setup_source_title, R.string.setup_source_mark, R.string.setup_source_sub,
                SOURCE_LABELS, source, false);
        pages[2] = choicePage(R.string.setup_areas_title, R.string.setup_areas_mark, R.string.setup_areas_sub,
                AREA_LABELS, areas, true);
        pages[3] = routinePage();
        pages[4] = focusPage();
        pages[5] = checkinPage();
        pages[6] = notificationPage();
        pages[7] = readyPage();
        for (View page : pages) {
            page.setLayoutParams(new ViewGroup.LayoutParams(-1, -1));
            pager.addPage(page);
        }
        pager.setOnScrollListener(this::onScroll);
        pager.setOnPageChangeListener(this::showPage);
        root.addView(pager, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout footer = new LinearLayout(this);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setPadding(0, dp(10), 0, 0);
        backButton = text(getString(R.string.setup_back), 15, ink, true);
        backButton.setGravity(Gravity.CENTER);
        backButton.setOnClickListener(v -> pager.setCurrentPage(current - 1));
        footer.addView(backButton, new LinearLayout.LayoutParams(dp(88), dp(56)));
        nextButton = text("", 16, onAccent, true);
        nextButton.setGravity(Gravity.CENTER);
        nextButton.setBackground(round(accent, 28));
        nextButton.setOnClickListener(v -> {
            if (current < PAGES - 1) pager.setCurrentPage(current + 1);
            else finishSetup();
        });
        footer.addView(nextButton, new LinearLayout.LayoutParams(0, dp(56), 1f));
        root.addView(footer, new LinearLayout.LayoutParams(-1, -2));
        return root;
    }

    /** Morph transition: the shared shape follows the finger and each page eases in and out. */
    private void onScroll(float position) {
        art.setPosition(position);
        for (int i = 0; i < PAGES; i++) {
            float d = Math.min(1f, Math.abs(position - i));
            pages[i].setAlpha(1f - .8f * d);
            pages[i].setScaleX(1f - .07f * d);
            pages[i].setScaleY(1f - .07f * d);
        }
    }

    private void showPage(int page) {
        boolean changed = page != current;
        current = page;
        backCallback.setEnabled(page > 0);
        stepLabel.setText(getString(R.string.setup_step, page + 1, PAGES));
        for (int i = 0; i < PAGES; i++) segments[i].setBackground(round(i <= page ? accent : surface, 3));
        backButton.setVisibility(page == 0 ? View.GONE : View.VISIBLE);
        nextButton.setText(page == PAGES - 1 ? R.string.setup_start : R.string.setup_continue);
        art.setPosition(page);
        if (page != 0) hideKeyboard();
        if (page == PAGE_NOTIFICATIONS) fillNotifications();
        if (page == PAGES - 1) fillSummary();
        if (changed) {
            ValueAnimator pop = ValueAnimator.ofFloat(.94f, 1f);
            pop.setDuration(380);
            pop.addUpdateListener(a -> {
                nextButton.setScaleX((float) a.getAnimatedValue());
                nextButton.setScaleY((float) a.getAnimatedValue());
            });
            pop.start();
        }
    }

    private LinearLayout page(CharSequence title, int mark, int sub, View[] holder) {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(4), dp(8), dp(4), dp(8));
        TextView heading = text("", 28, ink, true);
        heading.setText(highlight(title.toString(), mark == 0 ? "" : getString(mark)));
        heading.setLineSpacing(0, 1.05f);
        column.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        TextView subtitle = text(getString(sub), 15, muted, false);
        column.addView(subtitle, below(8));
        scroll.addView(column, new FrameLayout.LayoutParams(-1, -2));
        holder[0] = scroll;
        if (holder.length > 1) holder[1] = heading;
        return column;
    }

    private View namePage() {
        View[] holder = new View[1];
        LinearLayout column = page(getString(R.string.setup_name_title), R.string.setup_name_mark,
                R.string.setup_name_sub, holder);
        EditText input = new EditText(this);
        input.setHint(R.string.setup_name_hint);
        input.setText(name);
        input.setTextSize(18);
        input.setTextColor(ink);
        input.setHintTextColor(muted);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setFilters(new InputFilter[] {new InputFilter.LengthFilter(30)});
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setBackground(round(surface, 20));
        input.setPadding(dp(18), dp(16), dp(18), dp(16));
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) { name = s.toString().trim(); }
        });
        input.setOnEditorActionListener((v, action, event) -> {
            hideKeyboard();
            pager.setCurrentPage(1);
            return true;
        });
        column.addView(input, below(20));
        return holder[0];
    }

    private View choicePage(int title, int mark, int sub, int[] labels, Set<Integer> chosen, boolean multi) {
        View[] holder = new View[1];
        LinearLayout column = page(getString(title), mark, sub, holder);
        column.addView(chips(labels, chosen, multi), below(18));
        return holder[0];
    }

    private View routinePage() {
        View[] holder = new View[1];
        LinearLayout column = page(getString(R.string.setup_routines_title), R.string.setup_routines_mark,
                R.string.setup_routines_sub, holder);
        column.addView(chips(ROUTINE_LABELS, routines, true), below(18));
        column.addView(text(getString(R.string.setup_routines_when), 14, ink, true), below(14));
        column.addView(chips(TIME_LABELS, routineTime, false), below(10));
        return holder[0];
    }

    private View focusPage() {
        View[] holder = new View[1];
        LinearLayout column = page(getString(R.string.setup_focus_title), R.string.setup_focus_mark,
                R.string.setup_focus_sub, holder);
        String[] labels = new String[FOCUS_MINUTES.length];
        for (int i = 0; i < labels.length; i++) labels[i] = getString(R.string.setup_minutes, FOCUS_MINUTES[i]);
        column.addView(chips(labels, focus, false), below(18));
        return holder[0];
    }

    private View checkinPage() {
        View[] holder = new View[1];
        LinearLayout column = page(getString(R.string.setup_checkin_title), R.string.setup_checkin_mark,
                R.string.setup_checkin_sub, holder);
        column.addView(chips(CHECKIN_LABELS, checkin, false), below(18));
        column.addView(text(getString(R.string.setup_checkin_privacy), 13, muted, false), below(14));
        return holder[0];
    }

    private View notificationPage() {
        View[] holder = new View[1];
        LinearLayout column = page(getString(R.string.setup_notify_title), R.string.setup_notify_mark,
                R.string.setup_notify_sub, holder);
        notificationBody = new LinearLayout(this);
        notificationBody.setOrientation(LinearLayout.VERTICAL);
        column.addView(notificationBody, below(18));
        return holder[0];
    }

    private void fillNotifications() {
        if (notificationBody == null) return;
        notificationBody.removeAllViews();
        boolean allowed = NotificationManagerCompat.from(this).areNotificationsEnabled();
        notificationBody.addView(row(R.string.setup_notify_reminders, R.string.setup_notify_reminders_sub, allowed, v -> {
            if (!allowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notificationRequest.launch(Manifest.permission.POST_NOTIFICATIONS);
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

    private View readyPage() {
        View[] holder = new View[2];
        LinearLayout column = page(getString(R.string.setup_ready_title), 0, R.string.setup_ready_sub, holder);
        readyTitle = (TextView) holder[1];
        summaryBody = new LinearLayout(this);
        summaryBody.setOrientation(LinearLayout.VERTICAL);
        column.addView(summaryBody, below(18));
        return holder[0];
    }

    private void fillSummary() {
        String title = name.isEmpty() ? getString(R.string.setup_ready_title)
                : getString(R.string.setup_ready_title_name, name);
        readyTitle.setText(name.isEmpty() ? title : highlight(title, name));
        summaryBody.removeAllViews();
        if (!areas.isEmpty()) summary(R.string.setup_summary_areas, join(AREA_LABELS, areas));
        if (!routines.isEmpty()) {
            String value = join(ROUTINE_LABELS, routines);
            if (!routineTime.isEmpty()) value += " · " + getString(TIME_LABELS[first(routineTime)]);
            summary(R.string.setup_summary_routines, value);
        }
        if (!focus.isEmpty()) summary(R.string.setup_summary_focus,
                getString(R.string.setup_minutes, FOCUS_MINUTES[first(focus)]));
        if (!checkin.isEmpty()) summary(R.string.setup_summary_checkin, getString(CHECKIN_LABELS[first(checkin)]));
    }

    private void summary(int label, String value) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(12), dp(16), dp(12));
        box.setBackground(round(surface, 18));
        box.addView(text(getString(label), 12, muted, true));
        box.addView(text(value, 15, ink, false), below(2));
        summaryBody.addView(box, below(summaryBody.getChildCount() == 0 ? 0 : 8));
    }

    private String join(int[] labels, Set<Integer> chosen) {
        StringBuilder out = new StringBuilder();
        for (int i : chosen) {
            if (out.length() > 0) out.append(", ");
            out.append(getString(labels[i]));
        }
        return out.toString();
    }

    private static int first(Set<Integer> set) {
        return set.iterator().next();
    }

    private View chips(int[] labels, Set<Integer> chosen, boolean multi) {
        String[] text = new String[labels.length];
        for (int i = 0; i < labels.length; i++) text[i] = getString(labels[i]);
        return chips(text, chosen, multi);
    }

    private View chips(String[] labels, Set<Integer> chosen, boolean multi) {
        ChipFlow flow = new ChipFlow(this, dp(8));
        TextView[] views = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView chip = text(labels[i], 15, ink, true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(18), dp(12), dp(18), dp(12));
            chip.setMinHeight(dp(48));
            views[i] = chip;
            chip.setOnClickListener(v -> {
                if (!chosen.remove(index)) {
                    if (!multi) chosen.clear();
                    chosen.add(index);
                }
                for (int k = 0; k < views.length; k++) paintChip(views[k], chosen.contains(k));
            });
            paintChip(chip, chosen.contains(i));
            flow.addView(chip);
        }
        return flow;
    }

    private void paintChip(TextView chip, boolean on) {
        chip.setSelected(on);
        chip.setTextColor(on ? onAccent : ink);
        chip.setBackground(round(on ? accent : surface, 24));
    }

    private void finishSetup() {
        if (finishing) return;
        finishing = true;
        hideKeyboard();
        apply();
        Intent login = XoerisAuthActivity.loginIntent(this, MoodScanActivity.class, "MOVA");
        login.putExtra(XoerisAuthActivity.EXTRA_RESTART_ON_R, true);
        startActivity(login);
        finish();
    }

    private void apply() {
        SharedPreferences.Editor editor = SetupPrefs.get(this).edit().putBoolean(SetupPrefs.KEY_DONE, true);
        if (!name.isEmpty()) editor.putString(SetupPrefs.KEY_NAME, name);
        if (!source.isEmpty()) editor.putString(SetupPrefs.KEY_SOURCE, SOURCE_IDS[first(source)]);
        if (!areas.isEmpty()) editor.putStringSet(SetupPrefs.KEY_AREAS, ids(AREA_IDS, areas));
        if (!routines.isEmpty()) editor.putStringSet(SetupPrefs.KEY_ROUTINES, ids(ROUTINE_IDS, routines));
        if (!focus.isEmpty()) editor.putInt(SetupPrefs.KEY_FOCUS_MINUTES, FOCUS_MINUTES[first(focus)]);
        editor.apply();
        if (!checkin.isEmpty()) applyCheckin(CHECKIN_VALUES[first(checkin)]);
        if (!routines.isEmpty()) createRoutineTasks();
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
    private void createRoutineTasks() {
        Context app = getApplicationContext();
        Calendar at = Calendar.getInstance();
        at.set(Calendar.HOUR_OF_DAY, TIME_HOURS[routineTime.isEmpty() ? 0 : first(routineTime)]);
        at.set(Calendar.MINUTE, 0);
        at.set(Calendar.SECOND, 0);
        at.set(Calendar.MILLISECOND, 0);
        if (at.getTimeInMillis() <= System.currentTimeMillis()) at.add(Calendar.DAY_OF_YEAR, 1);
        List<TaskEntity> tasks = new ArrayList<>();
        for (int i : routines) {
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

    /** Lays chips out in rows, wrapping to the next row when one is full. */
    private static final class ChipFlow extends ViewGroup {
        private final int gap;

        ChipFlow(Context context, int gap) {
            super(context);
            this.gap = gap;
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            int x = 0, y = 0, rowHeight = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                child.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                if (x > 0 && x + child.getMeasuredWidth() > width) {
                    x = 0;
                    y += rowHeight + gap;
                    rowHeight = 0;
                }
                x += child.getMeasuredWidth() + gap;
                rowHeight = Math.max(rowHeight, child.getMeasuredHeight());
            }
            setMeasuredDimension(width, y + rowHeight);
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int width = r - l, x = 0, y = 0, rowHeight = 0;
            boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                int w = child.getMeasuredWidth(), h = child.getMeasuredHeight();
                if (x > 0 && x + w > width) {
                    x = 0;
                    y += rowHeight + gap;
                    rowHeight = 0;
                }
                int left = rtl ? width - x - w : x;
                child.layout(left, y, left + w, y + h);
                x += w + gap;
                rowHeight = Math.max(rowHeight, h);
            }
        }
    }
}
