package com.xoeris.android.app.mova.activity;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.os.Build;
import android.os.CountDownTimer;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import xime.ui.view.TextView;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.button.MaterialButton;
import com.xoeris.android.app.mova.R;
import com.xoeris.android.app.mova.fragment.DailyMoodFragment;
import com.xoeris.android.app.mova.fragment.TaskManagementFragment;
import com.xoeris.android.app.mova.database.MovaDatabase;
import com.xoeris.android.app.mova.database.TaskEntity;
import com.xoeris.android.app.mova.manager.QuestSchedulerManager;
import com.xoeris.android.app.mova.manager.ThemeManager;
import com.xoeris.android.app.mova.service.PriorityTaskOverlayService;
import com.bumptech.glide.Glide;
import com.xoeris.android.app.mova.view.HomeView;
import com.xoeris.android.app.mova.view.MoodTrendView;
import com.xoeris.android.app.mova.view.SettingsView;
import xime.ui.layout.BlurLayout;
import xime.ui.menu.FooterMenu;
import xime.ui.menu.HeaderMenu;
import xime.ui.menu.SideHeaderMenu;
import xime.ui.common.IconButton;
import xime.ui.utils.Window;
import xime.ui.dialog.Dialog;

public class MainActivity extends BaseActivity {
    public static final String ACTION_HIGH_PRIORITY_ALERT = "com.xoeris.mova.HIGH_PRIORITY_ALERT";
    private static volatile boolean showingPriorityHost;
    public static boolean isShowingPriorityHost() { return showingPriorityHost; }

    private Dialog priorityAlertDialog;
    private CountDownTimer priorityDismissTimer;
    private CountDownTimer priorityCompleteTimer;
    private long priorityAlertTaskId;
    private String priorityAlertTitle;
    private boolean priorityFollowUpScheduled;
    private final BroadcastReceiver priorityAlertReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            showHighPriorityAlert(intent.getLongExtra("quest_id", 0L), intent.getStringExtra("quest_title"));
        }
    };

    private FrameLayout contentContainer;
    private FooterMenu footerMenu;
    private HeaderMenu headerMenu;
    private SideHeaderMenu sideHeaderMenu;
    private IconButton navExitButton;
    private View staticBottomContainer;

    private HomeView homeView;
    private MoodTrendView moodTrendView;
    private SettingsView settingsView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        xime.ui.menu.BackNavigation.toHomeTab(this, R.id.footerMenu, R.id.nav_home);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        headerMenu = findViewById(R.id.headerMenu);
        sideHeaderMenu = findViewById(R.id.sideHeaderMenu);
        navExitButton = findViewById(R.id.navExitButton);
        footerMenu = findViewById(R.id.footerMenu);
        footerMenu.setItemActiveIndicatorColor(android.content.res.ColorStateList.valueOf(
                androidx.core.content.ContextCompat.getColor(this, R.color.xime_gold_accent)));
        contentContainer = findViewById(R.id.contentContainer);
        staticBottomContainer = findViewById(R.id.staticBottomContainer);

        headerMenu.setTitle("MOVA");
        sideHeaderMenu.dockTo(headerMenu, SideHeaderMenu.Side.RIGHT);
        sideHeaderMenu.setOnClickListener(v ->
                startActivity(new android.content.Intent(this, AccountManagementActivity.class)));
        updateAccountProfileIcon();
        if (navExitButton != null) {
            navExitButton.setOnClickListener(v -> {
                if (currentTabId == R.id.nav_home) {
                    finishAffinity();
                } else if (footerMenu != null) {
                    footerMenu.performItemSelection(R.id.nav_home);
                }
            });
        }

        setupInsets();
        setupGlassBlur();

        footerMenu.setOnItemSelectedListener(new FooterMenu.OnItemSelectedListener() {
            @Override
            public boolean onNavigationItemSelected(MenuItem item) {
                switchView(item.getItemId());
                return true;
            }
        });

        // Init primary tab viewports + settings
        homeView = new HomeView(this);
        moodTrendView = new MoodTrendView(this);
        settingsView = new SettingsView(this);

        int initialTab = R.id.nav_home;
        if (savedInstanceState != null) {
            initialTab = savedInstanceState.getInt("KEY_CURRENT_TAB_ID", R.id.nav_home);
        }
        switchView(initialTab);
        if (footerMenu != null) {
            footerMenu.setSelectedItemId(initialTab);
        }
    }

    private int currentTabId = R.id.nav_home;

    @Override
    protected void onStart() {
        super.onStart();
        showingPriorityHost = true;
        IntentFilter filter = new IntentFilter(ACTION_HIGH_PRIORITY_ALERT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(priorityAlertReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(priorityAlertReceiver, filter);
        }
    }

    @Override
    protected void onStop() {
        showingPriorityHost = false;
        if (priorityAlertDialog != null && priorityAlertDialog.isShowing()) {
            schedulePriorityFollowUp();
            priorityAlertDialog.dismiss();
        }
        try { unregisterReceiver(priorityAlertReceiver); } catch (IllegalArgumentException ignored) { }
        super.onStop();
    }

    private void showHighPriorityAlert(long taskId, String title) {
        if (isFinishing() || taskId == 0 || (priorityAlertDialog != null && priorityAlertDialog.isShowing())) return;
        float density = getResources().getDisplayMetrics().density;
        ThemeManager theme = ThemeManager.getInstance(this);
        BlurLayout blurCard = new BlurLayout(this);
        blurCard.setCornerRadius(Dialog.getStandardCardCornerRadiusPx(this));
        blurCard.setBlurRadius(25f);
        blurCard.setGlassTint(theme.getStrongGlassTint(this));
        blurCard.setShowBorder(true);
        // Dialog is hosted in its own panel window, so explicitly capture the
        // activity underneath it for XIME's glass blur effect.
        blurCard.setBlurRootView(getWindow().getDecorView());
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        blurCard.setLayoutParams(cardParams);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding((int)(24*density), (int)(24*density), (int)(24*density), (int)(20*density));
        TextView label = new TextView(this);
        label.setText("HIGH PRIORITY TASK");
        label.setTextSize(12f);
        label.setTextColor(theme.getPrimaryColor());
        label.setTypeface(null, android.graphics.Typeface.BOLD);
        TextView heading = new TextView(this);
        heading.setText("One task at a time");
        heading.setTextSize(23f);
        heading.setTextColor(theme.getOnSurfaceColor(this));
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        heading.setPadding(0, (int)(8*density), 0, (int)(12*density));
        TextView taskText = new TextView(this);
        taskText.setText((title == null || title.trim().isEmpty() ? "Choose one small next step." : title)
                + "\n\nPause for a breath, then decide what feels manageable.");
        taskText.setTextSize(16f);
        taskText.setTextColor(theme.getOnSurfaceColor(this));
        MaterialButton complete = new MaterialButton(this);
        complete.setText("Complete in 5s");
        complete.setAllCaps(false);
        complete.setTextColor(Color.WHITE);
        complete.setBackgroundColor(Color.parseColor("#00C800"));
        MaterialButton dismiss = new MaterialButton(this);
        dismiss.setText("Dismiss in 10s");
        dismiss.setAllCaps(false);
        dismiss.setTextColor(theme.getOnSurfaceColor(this));
        dismiss.setBackgroundColor(theme.getCardHighColor(this));
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(-1, (int)(50*density));
        buttonParams.topMargin = (int)(12*density);
        content.addView(label);
        content.addView(heading);
        content.addView(taskText);
        content.addView(complete, buttonParams);
        LinearLayout.LayoutParams dismissParams = new LinearLayout.LayoutParams(-1, (int)(48*density));
        dismissParams.topMargin = (int)(8*density);
        content.addView(dismiss, dismissParams);
        blurCard.addView(content);

        Dialog dialog = new Dialog(this);
        dialog.setContentView(blurCard);
        dialog.setToken(getWindow().getDecorView().getWindowToken());
        dialog.setPadding((int)(8*density), 0, (int)(8*density), 0);
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(true);
        priorityAlertTaskId = taskId;
        priorityAlertTitle = title;
        priorityFollowUpScheduled = false;
        priorityAlertDialog = dialog;
        complete.setEnabled(false);
        dismiss.setEnabled(false);
        priorityCompleteTimer = new CountDownTimer(5_000L, 1000L) {
            @Override public void onTick(long left) { complete.setText("Complete in " + ((left + 999L) / 1000L) + "s"); }
            @Override public void onFinish() { complete.setText("Mark as completed"); complete.setEnabled(true); }
        }.start();
        priorityDismissTimer = new CountDownTimer(10_000L, 1000L) {
            @Override public void onTick(long left) { dismiss.setText("Dismiss in " + ((left + 999L) / 1000L) + "s"); }
            @Override public void onFinish() { dismiss.setText("Dismiss reminder"); dismiss.setEnabled(true); }
        }.start();
        dismiss.setOnClickListener(v -> { schedulePriorityFollowUp(); dialog.dismiss(); });
        complete.setOnClickListener(v -> {
            if (priorityCompleteTimer != null) { priorityCompleteTimer.cancel(); priorityCompleteTimer = null; }
            new Thread(() -> {
                for (TaskEntity task : MovaDatabase.getInstance(MainActivity.this).taskDao().getAllTasksSync()) {
                    if (task.id == taskId) {
                        task.isCompleted = true;
                        task.completedAt = System.currentTimeMillis();
                        MovaDatabase.getInstance(MainActivity.this).taskDao().updateTask(task);
                        break;
                    }
                }
                QuestSchedulerManager.getInstance(MainActivity.this).cancelQuestReminder(taskId);
            }).start();
            priorityFollowUpScheduled = true;
            dialog.dismiss();
        });
        dialog.setOnDismissListener(ignored -> {
            if (priorityDismissTimer != null) { priorityDismissTimer.cancel(); priorityDismissTimer = null; }
            if (priorityCompleteTimer != null) { priorityCompleteTimer.cancel(); priorityCompleteTimer = null; }
            if (priorityAlertDialog == dialog) priorityAlertDialog = null;
            if (!priorityFollowUpScheduled) schedulePriorityFollowUp();
        });
        dialog.show();
        blurCard.post(blurCard::refreshImmediately);
    }

    private void schedulePriorityFollowUp() {
        if (priorityFollowUpScheduled || priorityAlertTaskId == 0) return;
        priorityFollowUpScheduled = true;
        PriorityTaskOverlayService.scheduleFollowUpReminder(this, priorityAlertTaskId, priorityAlertTitle);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("KEY_CURRENT_TAB_ID", currentTabId);
    }

    private void setupInsets() {
        if (staticBottomContainer != null) {
            ViewCompat.setOnApplyWindowInsetsListener(staticBottomContainer, (v, insets) -> {
                int navBarHeight = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
                v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), navBarHeight);
                return insets;
            });
        }
    }

    private void setupGlassBlur() {
        View activityRoot = findViewById(android.R.id.content);
        if (activityRoot != null) {
            if (headerMenu != null) {
                headerMenu.setBlurRootView(activityRoot);
                headerMenu.refreshImmediately();
            }
            if (sideHeaderMenu != null) {
                sideHeaderMenu.setBlurRootView(activityRoot);
                sideHeaderMenu.refreshImmediately();
            }
            if (footerMenu != null) {
                footerMenu.setBlurRootView(activityRoot);
                footerMenu.refreshImmediately();
            }
            if (contentContainer != null) {
                setupAllBlurViews(contentContainer, activityRoot);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateAccountProfileIcon();
        setupGlassBlur();
    }

    private void updateAccountProfileIcon() {
        if (sideHeaderMenu == null) return;
        android.content.SharedPreferences prefs = getSharedPreferences("mova_prefs", MODE_PRIVATE);
        boolean loggedIn = prefs.getBoolean("is_logged_in", false);
        String imageUrl = loggedIn ? prefs.getString("profile_image_url", "") : "";
        if (loggedIn && (imageUrl == null || imageUrl.isEmpty())) {
            imageUrl = getSharedPreferences(xime.ui.auth.XoerisAuthActivity.PREFS, MODE_PRIVATE)
                    .getString(xime.ui.auth.XoerisAuthActivity.KEY_PROFILE_IMAGE, "");
        }
        if (loggedIn && (imageUrl == null || imageUrl.isEmpty())) {
            try {
                com.google.android.gms.auth.api.signin.GoogleSignInAccount account =
                        com.google.android.gms.auth.api.signin.GoogleSignIn.getLastSignedInAccount(this);
                if (account != null && account.getPhotoUrl() != null) {
                    imageUrl = account.getPhotoUrl().toString();
                }
            } catch (Exception ignored) { }
        }
        boolean hasImage = imageUrl != null
                && (imageUrl.startsWith("https://") || imageUrl.startsWith("http://"));
        if (hasImage) {
            sideHeaderMenu.setIconPadding(0);
            Glide.with(this).load(imageUrl).circleCrop().into(sideHeaderMenu.getIconView());
        } else {
            Glide.with(this).clear(sideHeaderMenu.getIconView());
            sideHeaderMenu.setIconPadding(Math.round(8 * getResources().getDisplayMetrics().density));
            sideHeaderMenu.setImageResource(R.drawable.ic_person);
        }
    }

    private void switchView(int itemId) {
        this.currentTabId = itemId;
        updateHeaderNavButton(itemId);
        androidx.fragment.app.Fragment taskFragment = getSupportFragmentManager().findFragmentByTag("TaskManagementFragment");
        if (taskFragment != null) {
            getSupportFragmentManager().beginTransaction().remove(taskFragment).commitNow();
        }
        androidx.fragment.app.Fragment dailyMoodFragment = getSupportFragmentManager().findFragmentByTag("DailyMoodFragment");
        if (dailyMoodFragment != null) {
            getSupportFragmentManager().beginTransaction().remove(dailyMoodFragment).commitNow();
        }
        contentContainer.removeAllViews();
        engineHaptic.triggerClick();

        android.content.SharedPreferences prefs = getSharedPreferences("mova_prefs", MODE_PRIVATE);
        String userName = prefs.getString("user_display_name", "Jackson Ruth");

        headerMenu.setVisibility(View.VISIBLE);
        headerMenu.updateScroll(0);

        if (itemId == R.id.nav_home) {
            headerMenu.setTitles("Welcome Back", userName);
            homeView.setOnScrollListener(scrollY -> {
                updateHeaderScroll(scrollY);
            });
            homeView.refreshTasks();
            contentContainer.addView(homeView);
        } else if (itemId == R.id.nav_task_management) {
            headerMenu.setTitles("Task Management", "Task Management");
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.contentContainer, new TaskManagementFragment(), "TaskManagementFragment")
                    .commitNow();
        } else if (itemId == R.id.nav_daily_mood) {
            headerMenu.setTitles("Daily Mood", "Daily Mood");
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.contentContainer, new DailyMoodFragment(), "DailyMoodFragment")
                    .commitNow();
        } else if (itemId == R.id.nav_mood_trend) {
            headerMenu.setTitles("Mood Trend", "Mood Trend");
            contentContainer.addView(moodTrendView);
        } else {
            headerMenu.setTitles("Settings", "Settings");
            contentContainer.addView(settingsView);
        }

        contentContainer.postDelayed(this::setupGlassBlur, 100);
    }

    /** Keeps the shared HeaderMenu title and back affordance in sync with the active page. */
    public void updateHeaderScroll(int scrollY) {
        if (headerMenu != null) headerMenu.updateScroll(scrollY);
    }

    private void updateHeaderNavButton(int itemId) {
        if (navExitButton == null) return;
        boolean isHome = itemId == R.id.nav_home;
        navExitButton.setImageResource(isHome ? R.drawable.ic_exit : R.drawable.ic_arrow_back);
        navExitButton.setContentDescription(isHome ? "Exit App" : "Go to Home");
    }
}
