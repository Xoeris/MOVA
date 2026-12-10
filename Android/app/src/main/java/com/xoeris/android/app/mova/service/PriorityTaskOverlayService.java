package com.xoeris.android.app.mova.service;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.os.Build;
import android.os.CountDownTimer;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import xime.ui.view.TextView;
import xime.ui.layout.BlurLayout;
import com.xoeris.android.app.mova.manager.ThemeManager;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.xoeris.android.app.mova.database.MovaDatabase;
import com.xoeris.android.app.mova.database.TaskEntity;
import com.xoeris.android.app.mova.manager.QuestSchedulerManager;

import java.util.List;
import java.util.concurrent.Executors;

/** Dismissible focus prompt shown above other apps for a scheduled high-priority task. */
public class PriorityTaskOverlayService extends Service {
    public static final String ACTION_SHOW = "com.xoeris.mova.SHOW_PRIORITY_TASK";
    public static final String ACTION_DISMISS = "com.xoeris.mova.DISMISS_PRIORITY_TASK";
    public static final String ACTION_DELAYED_REMINDER = "com.xoeris.mova.DELAYED_PRIORITY_REMINDER";
    public static final String[] REMIND_EVERY_OPTIONS = {
            "5 minutes", "10 minutes", "15 minutes", "Custom..."
    };
    private static final String CHANNEL = "mova_focus_overlay";
    private static final String EXTRA_ID = "quest_id";
    private static final String EXTRA_TITLE = "quest_title";
    private WindowManager windowManager;
    private View overlay;
    private CountDownTimer countdown;
    private CountDownTimer completionCountdown;
    private long taskId;
    private String taskTitle;
    private boolean dismissAllowed;

    public static void dismiss(Context context, long taskId) {
        Intent intent = new Intent(context, PriorityTaskOverlayService.class).setAction(ACTION_DISMISS).putExtra(EXTRA_ID, taskId);
        try { context.startService(intent); } catch (RuntimeException ignored) { }
    }

    public static void cancelPendingReminder(Context context, long id) {
        Intent intent = new Intent(context, QuestSchedulerManager.QuestFollowUpReceiver.class).setAction(ACTION_DELAYED_REMINDER);
        PendingIntent pending = PendingIntent.getBroadcast(context, (int) id, intent, PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pending != null) {
            AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (alarms != null) alarms.cancel(pending);
            pending.cancel();
        }
    }

    public static void scheduleFollowUpReminder(Context context, long id, String title) {
        Context app = context.getApplicationContext();
        new Thread(() -> {
            String remindEvery = null;
            try {
                List<TaskEntity> tasks = MovaDatabase.getInstance(app).taskDao().getAllTasksSync();
                for (TaskEntity task : tasks) {
                    if (task.id == id) {
                        remindEvery = task.difficulty;
                        break;
                    }
                }
            } catch (RuntimeException ignored) { }
            scheduleFollowUpAlarm(app, id, title, delayForRemindEvery(remindEvery));
        }, "MOVA-reminder-delay").start();
    }

    private static void scheduleFollowUpAlarm(Context context, long id, String title, long delayMillis) {
        Intent intent = new Intent(context, QuestSchedulerManager.QuestFollowUpReceiver.class)
                .setAction(ACTION_DELAYED_REMINDER).putExtra(EXTRA_ID, id).putExtra(EXTRA_TITLE, title);
        PendingIntent pending = PendingIntent.getBroadcast(context, (int) id, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarms == null) return;
        long when = System.currentTimeMillis() + delayMillis;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pending);
            else alarms.setExact(AlarmManager.RTC_WAKEUP, when, pending);
        } catch (SecurityException denied) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pending);
            else alarms.set(AlarmManager.RTC_WAKEUP, when, pending);
        }
    }

    public static int indexForRemindEvery(String value) {
        if (value == null) return 2;
        for (int i = 0; i < 3; i++) {
            if (REMIND_EVERY_OPTIONS[i].equalsIgnoreCase(value.trim())) return i;
        }
        if ("EASY".equalsIgnoreCase(value) || "MEDIUM".equalsIgnoreCase(value) || "HARD".equalsIgnoreCase(value)) return 2;
        for (int i = 0; i < value.length(); i++) if (Character.isDigit(value.charAt(i))) return 3;
        return value.trim().startsWith("Custom") ? 3 : 2;
    }

    public static int remindEveryMinutes(String value) {
        if (value == null) return 15;
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (Character.isDigit(ch)) digits.append(ch);
            else if (digits.length() > 0) break;
        }
        if (digits.length() == 0) return 15;
        try { return Math.max(1, Math.min(1440, Integer.parseInt(digits.toString()))); }
        catch (NumberFormatException ignored) { return 15; }
    }

    public static String remindEveryLabel(String value) {
        if (value == null || value.trim().isEmpty()) return "15 minutes";
        for (int i = 0; i < 3; i++) {
            if (REMIND_EVERY_OPTIONS[i].equalsIgnoreCase(value.trim())) return REMIND_EVERY_OPTIONS[i];
        }
        int minutes = remindEveryMinutes(value);
        // Legacy EASY/MEDIUM/HARD values resolve to the 15-minute default.
        if ("EASY".equalsIgnoreCase(value) || "MEDIUM".equalsIgnoreCase(value) || "HARD".equalsIgnoreCase(value)) return "15 minutes";
        return "Custom (" + minutes + " minutes)";
    }

    private static long delayForRemindEvery(String value) {
        String normalized = remindEveryLabel(value);
        return (long) remindEveryMinutes(normalized) * 60_000L;
    }

    @Override public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Active task focus", NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) { stopSelf(); return START_NOT_STICKY; }
        if (ACTION_DISMISS.equals(intent.getAction())) {
            if (taskId == 0 || taskId == intent.getLongExtra(EXTRA_ID, 0L)) dismissOverlay(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        taskId = intent.getLongExtra(EXTRA_ID, 0L);
        taskTitle = intent.getStringExtra(EXTRA_TITLE);
        if (taskId == 0 || !Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY; }
        try {
            startForeground(0x4D4F0000 | ((int) taskId & 0xFFFF), buildForegroundNotification());
            showOverlay();
        } catch (RuntimeException serviceUnavailable) {
            // A device policy or OS FGS restriction should fall back to the urgent
            // notification instead of crashing MOVA's process.
            stopSelf(startId);
        }
        return START_NOT_STICKY;
    }

    private Notification buildForegroundNotification() {
        return new NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("MOVA focus prompt is active")
                .setContentText(taskTitle == null ? "High-priority task" : taskTitle)
                .setOngoing(true).setPriority(NotificationCompat.PRIORITY_LOW).build();
    }

    private void showOverlay() {
        if (overlay != null || windowManager == null) return;
        float d = getResources().getDisplayMetrics().density;
        LinearLayout shade = new LinearLayout(this);
        shade.setGravity(Gravity.CENTER);
        shade.setOrientation(LinearLayout.VERTICAL);
        shade.setPadding((int) (24*d), (int) (24*d), (int) (24*d), (int) (24*d));
        // Keep the scrim translucent so Android's cross-window blur behind this
        // overlay can actually be seen through it.
        shade.setBackgroundColor(0x55000000);
        shade.setFocusableInTouchMode(true);
        shade.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP) {
                if (dismissAllowed) { dismissOverlay(true); stopSelf(); }
                return true;
            }
            return keyCode == KeyEvent.KEYCODE_BACK;
        });

        ThemeManager theme = ThemeManager.getInstance(this);
        FrameLayout card = new FrameLayout(this);
        BlurLayout glass = new BlurLayout(this);
        glass.setCornerRadius(50f);
        glass.setBlurRadius(25f);
        glass.setGlassTint(theme.getStrongGlassTint(this));
        glass.setShowBorder(true);
        card.addView(glass, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout cardContent = new LinearLayout(this);
        cardContent.setOrientation(LinearLayout.VERTICAL);
        cardContent.setPadding((int) (24*d), (int) (24*d), (int) (24*d), (int) (20*d));
        TextView eyebrow = text("HIGH PRIORITY", 12, theme.getPrimaryColor(), true);
        TextView heading = text("Pause. One task at a time.", 23, theme.getOnSurfaceColor(this), true);
        TextView title = text(taskTitle == null ? "Your task is ready when you are." : taskTitle, 17, theme.getOnSurfaceColor(this), true);
        TextView description = text("Take one breath, then choose the smallest next step. You can leave this reminder whenever you’re ready.", 15, theme.getOnSurfaceColor(this), false);
        cardContent.addView(eyebrow); addGap(cardContent, (int)(10*d)); cardContent.addView(heading); addGap(cardContent, (int)(12*d)); cardContent.addView(title); addGap(cardContent, (int)(8*d)); cardContent.addView(description);

        Button complete = new Button(this);
        complete.setText("Complete in 5s");
        complete.setAllCaps(false);
        complete.setTextColor(Color.WHITE);
        complete.setBackground(roundedButtonBackground(0xFF00C800, (int) (50 * d)));
        LinearLayout.LayoutParams actionLp = new LinearLayout.LayoutParams(-1, (int)(52*d));
        actionLp.topMargin = (int)(18*d);
        cardContent.addView(complete, actionLp);

        Button dismiss = new Button(this);
        dismiss.setAllCaps(false);
        dismiss.setTextColor(theme.getOnSurfaceColor(this));
        dismiss.setBackground(roundedButtonBackground(theme.getCardHighColor(this), (int) (50 * d)));
        LinearLayout.LayoutParams dismissLp = new LinearLayout.LayoutParams(-1, (int)(48*d));
        dismissLp.topMargin = (int)(8*d);
        cardContent.addView(dismiss, dismissLp);
        card.addView(cardContent, new FrameLayout.LayoutParams(-1, -2));
        shade.addView(card, new LinearLayout.LayoutParams(-1, -2));

        complete.setEnabled(false);
        completionCountdown = new CountDownTimer(5_000L, 1000L) {
            @Override public void onTick(long left) { complete.setText("Complete in " + ((left + 999L) / 1000L) + "s"); }
            @Override public void onFinish() { complete.setText("Mark as completed"); complete.setEnabled(true); }
        }.start();
        complete.setOnClickListener(v -> completeTask());
        dismissAllowed = false;
        dismiss.setEnabled(false);
        dismiss.setAlpha(0.65f);
        countdown = new CountDownTimer(10_000, 1000) {
            @Override public void onTick(long left) { dismiss.setText("Dismiss reminder in " + ((left + 999) / 1000) + "s"); }
            @Override public void onFinish() {
                dismissAllowed = true;
                dismiss.setText("Dismiss reminder"); dismiss.setEnabled(true); dismiss.setAlpha(1f);
                dismiss.setOnClickListener(v -> { dismissOverlay(true); stopSelf(); });
            }
        }.start();

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_DIM_BEHIND | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.CENTER;
        params.dimAmount = 0.24f;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
            params.setBlurBehindRadius((int)(50*d));
        }
        overlay = shade;
        try {
            windowManager.addView(overlay, params);
            // The overlay window itself is blurred by FLAG_BLUR_BEHIND on
            // Android 12+; XIME BlurLayout supplies the branded glass card.
            overlay.requestFocus();
        }
        catch (RuntimeException error) { overlay = null; stopSelf(); }
    }

    private TextView text(String value, int sp, int color, boolean bold) {
        TextView view = new TextView(this); view.setText(value); view.setTextSize(sp); view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }
    private android.graphics.drawable.GradientDrawable roundedButtonBackground(int color, int radiusPx) {
        android.graphics.drawable.GradientDrawable background = new android.graphics.drawable.GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(radiusPx);
        return background;
    }
    private void addGap(LinearLayout parent, int height) { View gap = new View(this); parent.addView(gap, new LinearLayout.LayoutParams(1, height)); }

    private void completeTask() {
        long id = taskId;
        if (completionCountdown != null) { completionCountdown.cancel(); completionCountdown = null; }
        Executors.newSingleThreadExecutor().execute(() -> {
            List<TaskEntity> tasks = MovaDatabase.getInstance(this).taskDao().getAllTasksSync();
            for (TaskEntity task : tasks) if (task.id == id) {
                task.isCompleted = true; task.completedAt = System.currentTimeMillis();
                MovaDatabase.getInstance(this).taskDao().updateTask(task); break;
            }
            QuestSchedulerManager.getInstance(this).cancelQuestReminder(id);
            runOnUiThreadCompat(() -> { dismissOverlay(false); stopSelf(); });
        });
    }

    private void runOnUiThreadCompat(Runnable action) { android.os.Handler h = new android.os.Handler(getMainLooper()); h.post(action); }

    private void dismissOverlay(boolean remindAgain) {
        if (countdown != null) { countdown.cancel(); countdown = null; }
        if (completionCountdown != null) { completionCountdown.cancel(); completionCountdown = null; }
        if (overlay != null && windowManager != null) {
            try { windowManager.removeView(overlay); } catch (RuntimeException ignored) { }
            overlay = null;
        }
        if (remindAgain && taskId != 0) scheduleFollowUp();
    }

    private void scheduleFollowUp() {
        scheduleFollowUpReminder(this, taskId, taskTitle);
    }

    @Override public void onTaskRemoved(Intent rootIntent) { dismissOverlay(false); stopSelf(); super.onTaskRemoved(rootIntent); }
    @Override public void onDestroy() { dismissOverlay(false); super.onDestroy(); }
    @Nullable @Override public IBinder onBind(Intent intent) { return null; }
}
