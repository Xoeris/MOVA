package com.xoeris.android.app.mova.manager;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import androidx.core.app.NotificationCompat;

import com.xoeris.android.app.mova.database.TaskEntity;
import com.xoeris.android.app.mova.database.MovaDatabase;
import com.xoeris.android.app.mova.activity.MainActivity;
import com.xoeris.android.app.mova.service.PriorityTaskOverlayService;
import java.util.List;
import java.util.concurrent.Executors;

public class QuestSchedulerManager {
    private static final String CHANNEL_ID = "mova_quest_channel";
    private static final String URGENT_CHANNEL_ID = "mova_urgent_task_channel";
    private static final String EXTRA_ID = "quest_id";
    private static final String EXTRA_TITLE = "quest_title";
    private static final String EXTRA_PRIORITY = "quest_priority";
    private static QuestSchedulerManager instance;
    private final Context context;

    private QuestSchedulerManager(Context context) {
        this.context = context.getApplicationContext();
        createNotificationChannels();
    }

    public static synchronized QuestSchedulerManager getInstance(Context context) {
        if (instance == null) instance = new QuestSchedulerManager(context);
        return instance;
    }

    private void createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager == null) return;
            manager.createNotificationChannel(new NotificationChannel(CHANNEL_ID, "Quest Reminders", NotificationManager.IMPORTANCE_HIGH));
            NotificationChannel urgent = new NotificationChannel(URGENT_CHANNEL_ID, "High Priority Tasks", NotificationManager.IMPORTANCE_HIGH);
            urgent.setDescription("Urgent reminders for high priority tasks");
            manager.createNotificationChannel(urgent);
        }
    }

    public void scheduleQuestReminder(TaskEntity task) {
        if (task == null) return;
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;
        Intent intent = new Intent(context, QuestAlarmReceiver.class)
                .putExtra(EXTRA_ID, task.id)
                .putExtra(EXTRA_TITLE, task.title)
                .putExtra(EXTRA_PRIORITY, task.priority);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(context, (int) task.id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long now = System.currentTimeMillis();
        long triggerAt = task.reminderTime;
        if (triggerAt <= now) {
            // A minute-only picker can select the current minute after its zero-second
            // boundary. Treat that selection as due now instead of silently dropping it.
            if (now - triggerAt >= 60_000L) { alarmManager.cancel(pendingIntent); return; }
            triggerAt = now + 250L;
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
            else alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
        } catch (SecurityException exactAlarmDenied) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
            else alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
        }
    }

    public void cancelQuestReminder(long taskId) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, QuestAlarmReceiver.class);
        PendingIntent pending = PendingIntent.getBroadcast(context, (int) taskId, intent, PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pending != null) {
            if (alarms != null) alarms.cancel(pending);
            pending.cancel();
        }
        NotificationManager notifications = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (notifications != null) notifications.cancel((int) taskId);
        PriorityTaskOverlayService.cancelPendingReminder(context, taskId);
        context.stopService(new Intent(context, PriorityTaskOverlayService.class));
    }

    public static class QuestAlarmReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            QuestSchedulerManager.getInstance(context);
            long id = intent.getLongExtra(EXTRA_ID, 0L);
            String title = intent.getStringExtra(EXTRA_TITLE);
            String priority = intent.getStringExtra(EXTRA_PRIORITY);
            boolean highPriority = id != 0 && "HIGH".equalsIgnoreCase(priority);
            if (highPriority && MainActivity.isShowingPriorityHost()) {
                Intent inAppAlert = new Intent(MainActivity.ACTION_HIGH_PRIORITY_ALERT)
                        .setPackage(context.getPackageName()).putExtra(EXTRA_ID, id).putExtra(EXTRA_TITLE, title);
                context.sendBroadcast(inAppAlert);
            } else if (highPriority && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                    && android.provider.Settings.canDrawOverlays(context)) {
                Intent overlay = new Intent(context, PriorityTaskOverlayService.class)
                        .setAction(PriorityTaskOverlayService.ACTION_SHOW)
                        .putExtra(EXTRA_ID, id).putExtra(EXTRA_TITLE, title);
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(overlay);
                    else context.startService(overlay);
                } catch (RuntimeException ignored) { }
            }
            showNotification(context, id, title, priority);
        }

        private void showNotification(Context context, long id, String title, String priority) {
            boolean high = "HIGH".equalsIgnoreCase(priority);
            String channel = high ? URGENT_CHANNEL_ID : CHANNEL_ID;
            Intent open = new Intent(context, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra(EXTRA_ID, id).putExtra(EXTRA_TITLE, title);
            PendingIntent content = PendingIntent.getActivity(context, (int) id, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            NotificationCompat.Builder builder = new NotificationCompat.Builder(context, channel)
                    .setSmallIcon(android.R.drawable.ic_popup_reminder)
                    .setContentTitle(high ? "High priority task" : "Task reminder")
                    .setContentText(title == null ? "Time to focus on your task" : title)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText("Take a breath, then choose one small step for this task."))
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setDefaults(NotificationCompat.DEFAULT_ALL)
                    .setContentIntent(content)
                    .setAutoCancel(true);
            if (high && id != 0) {
                Intent dismissed = new Intent(context, QuestNotificationDismissReceiver.class)
                        .putExtra(EXTRA_ID, id).putExtra(EXTRA_TITLE, title);
                PendingIntent delete = PendingIntent.getBroadcast(context, (int) id, dismissed,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                builder.setDeleteIntent(delete);
            }
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) manager.notify((int) id, builder.build());
        }

        public static void showDelayedReminder(Context context, long id, String title) {
            String channel = URGENT_CHANNEL_ID;
            Intent open = new Intent(context, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra(EXTRA_ID, id).putExtra(EXTRA_TITLE, title);
            PendingIntent content = PendingIntent.getActivity(context, (int) id, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            NotificationCompat.Builder builder = new NotificationCompat.Builder(context, channel)
                    .setSmallIcon(android.R.drawable.ic_popup_reminder)
                    .setContentTitle("Your task is still here")
                    .setContentText(title == null ? "Ready for one small step?" : title)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText("Your reminder is still here when you’re ready. Pick one small next step."))
                    .setCategory(NotificationCompat.CATEGORY_REMINDER).setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setDefaults(NotificationCompat.DEFAULT_ALL).setContentIntent(content).setAutoCancel(true);
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) manager.notify((int) id, builder.build());
        }
    }

    public static class QuestNotificationDismissReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            long id = intent.getLongExtra(EXTRA_ID, 0L);
            if (id != 0) PriorityTaskOverlayService.scheduleFollowUpReminder(context, id, intent.getStringExtra(EXTRA_TITLE));
        }
    }

    public static class QuestFollowUpReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            long id = intent.getLongExtra(EXTRA_ID, 0L);
            String title = intent.getStringExtra(EXTRA_TITLE);
            if (id == 0) return;
            android.content.BroadcastReceiver.PendingResult pendingResult = goAsync();
            Context appContext = context.getApplicationContext();
            Executors.newSingleThreadExecutor().execute(() -> {
                boolean completed = true;
                try {
                    List<TaskEntity> tasks = MovaDatabase.getInstance(appContext).taskDao().getAllTasksSync();
                    for (TaskEntity task : tasks) if (task.id == id) { completed = task.isCompleted; break; }
                } catch (RuntimeException ignored) { completed = false; }
                if (!completed) QuestAlarmReceiver.showDelayedReminder(appContext, id, title);
                pendingResult.finish();
            });
        }
    }
}
