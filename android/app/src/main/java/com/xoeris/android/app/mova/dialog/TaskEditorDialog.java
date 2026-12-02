package com.xoeris.android.app.mova.dialog;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import xime.ui.common.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import xime.ui.view.TextView;
import android.widget.Toast;
import xime.ui.common.Dropdown;
import com.google.android.material.button.MaterialButton;
import com.xoeris.android.app.mova.database.MovaDatabase;
import com.xoeris.android.app.mova.database.TaskEntity;
import com.xoeris.android.app.mova.manager.ThemeManager;
import com.xoeris.android.app.mova.manager.QuestSchedulerManager;
import com.xoeris.android.app.mova.service.PriorityTaskOverlayService;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.Executors;
import xime.ui.layout.BlurLayout;
import xime.ui.utils.Window;
import xime.ui.dialog.DatePickerDialog;
import xime.ui.dialog.Dialog;
import xime.ui.dialog.TimePickerDialog;
import xime.ui.dialog.NumberPickerDialog;

public class TaskEditorDialog {

    public interface OnQuestSavedListener {
        void onQuestSaved();
    }

    public static void show(Context context, TaskEntity existingTask, OnQuestSavedListener listener) {
        if (!(context instanceof Activity)) return;
        Activity activity = (Activity) context;
        boolean isEdit = existingTask != null && existingTask.id > 0;

        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        int dialogHeight = (int) (dm.heightPixels * 0.78f);
        int targetWidth = dm.widthPixels - (int) (32 * dm.density); // Full width minus 16dp margins
        int densityPadding = (int) (24 * dm.density);
        int margin8 = (int) (8 * dm.density);

        LinearLayout.LayoutParams matchParentLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        matchParentLp.setMargins(0, 8, 0, 16);

        BlurLayout blurCard = new BlurLayout(context);
        blurCard.setCornerRadius(Dialog.getStandardCardCornerRadiusPx(context));
        blurCard.setBlurRadius(25f);
        blurCard.setGlassTint(ThemeManager.getInstance(context).getStrongGlassTint(context));
        blurCard.setShowBorder(true);
        blurCard.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dialogHeight));

        LinearLayout mainLayout = new LinearLayout(context);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setPadding(densityPadding, densityPadding, densityPadding, densityPadding);
        mainLayout.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView dialogTitle = new TextView(context);
        dialogTitle.setText(isEdit ? "Edit Task" : "Create New Task");
        dialogTitle.setTextSize(22f);
        dialogTitle.setTextColor(ThemeManager.getInstance(context).getAccentSecondaryColor(context));
        dialogTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        dialogTitle.setPadding(0, 0, 0, 16);

        ScrollView scrollView = new ScrollView(context);
        scrollView.setClipToPadding(false);

        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setMinimumWidth(targetWidth - 2 * densityPadding);
        layout.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int inputTextColor = ThemeManager.getInstance(context).getOnSurfaceColor(context);
        android.content.res.ColorStateList inputUnderlineTint = android.content.res.ColorStateList.valueOf(inputTextColor);

        // Title Input
        TextView titleLabel = createLabel(context, "Task Title:");
        EditText titleInput = new EditText(context);
        titleInput.setHint("e.g. Buy groceries");
        titleInput.setTextColor(inputTextColor);
        titleInput.setHintTextColor(inputTextColor);
        titleInput.setBackgroundTintList(inputUnderlineTint);
        titleInput.setLayoutParams(matchParentLp);
        if (isEdit) titleInput.setText(existingTask.title);

        // Description Input
        TextView descLabel = createLabel(context, "Task Details / Notes:");
        EditText descInput = new EditText(context);
        descInput.setHint("Enter task details...");
        descInput.setTextColor(inputTextColor);
        descInput.setHintTextColor(inputTextColor);
        descInput.setBackgroundTintList(inputUnderlineTint);
        descInput.setLayoutParams(matchParentLp);
        if (isEdit && existingTask.description != null) descInput.setText(existingTask.description);

        // Priority Dropdown
        TextView priorityLabel = createLabel(context, "Priority Level:");
        Dropdown prioritySpinner = new Dropdown(context);
        prioritySpinner.setLayoutParams(matchParentLp);
        String[] priorities = new String[]{"HIGH", "MEDIUM", "LOW"};
        prioritySpinner.setItems(priorities);
        if (isEdit && existingTask.priority != null) {
            if ("HIGH".equalsIgnoreCase(existingTask.priority)) prioritySpinner.setSelection(0);
            else if ("LOW".equalsIgnoreCase(existingTask.priority)) prioritySpinner.setSelection(2);
            else prioritySpinner.setSelection(1);
        } else {
            prioritySpinner.setSelection(1);
        }

        // This setting controls how long after dismissal MOVA waits before
        // reminding about the task again. The existing persisted column is
        // retained to avoid a destructive schema migration.
        TextView remindEveryLabel = createLabel(context, "Remind every:");
        Dropdown remindEverySpinner = new Dropdown(context);
        remindEverySpinner.setLayoutParams(matchParentLp);
        String[] remindIntervals = PriorityTaskOverlayService.REMIND_EVERY_OPTIONS.clone();
        int savedInterval = PriorityTaskOverlayService.indexForRemindEvery(existingTask == null ? null : existingTask.difficulty);
        String savedIntervalValue = PriorityTaskOverlayService.remindEveryLabel(existingTask == null ? null : existingTask.difficulty);
        final String[] selectedRemindEvery = {savedIntervalValue};
        if (savedInterval == 3) remindIntervals[3] = savedIntervalValue;
        remindEverySpinner.setItems(remindIntervals);
        remindEverySpinner.setSelection(savedInterval);
        remindEverySpinner.setOnItemSelectedListener((position, item) -> {
            if (position == 3) {
                int initialMinutes = PriorityTaskOverlayService.remindEveryMinutes(selectedRemindEvery[0]);
                showCustomRemindEveryPicker(context, initialMinutes, minutes -> {
                    selectedRemindEvery[0] = minutes + " minutes";
                    String[] updated = PriorityTaskOverlayService.REMIND_EVERY_OPTIONS.clone();
                    updated[3] = PriorityTaskOverlayService.remindEveryLabel(selectedRemindEvery[0]);
                    remindEverySpinner.setItems(updated);
                    remindEverySpinner.setSelection(3);
                }, () -> {
                    String[] restored = PriorityTaskOverlayService.REMIND_EVERY_OPTIONS.clone();
                    int restoreIndex = PriorityTaskOverlayService.indexForRemindEvery(selectedRemindEvery[0]);
                    if (restoreIndex == 3) restored[3] = PriorityTaskOverlayService.remindEveryLabel(selectedRemindEvery[0]);
                    remindEverySpinner.setItems(restored);
                    remindEverySpinner.setSelection(restoreIndex);
                });
            } else {
                selectedRemindEvery[0] = item;
            }
        });

        // Date and time are independently editable for the reminder.
        TextView scheduleLabel = createLabel(context, "Schedule Due / Reminder:");
        ThemeManager theme = ThemeManager.getInstance(context);
        int pickerText = theme.isDarkMode(context) ? Color.WHITE : Color.BLACK;
        LinearLayout reminderPickerRow = new LinearLayout(context);
        reminderPickerRow.setOrientation(LinearLayout.HORIZONTAL);
        reminderPickerRow.setGravity(Gravity.CENTER_VERTICAL);
        int pickerGap = (int) (8 * dm.density);
        MaterialButton datePickerBtn = new MaterialButton(context);
        MaterialButton timePickerBtn = new MaterialButton(context);
        for (MaterialButton pickerButton : new MaterialButton[]{datePickerBtn, timePickerBtn}) {
            pickerButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.TRANSPARENT));
            pickerButton.setElevation(0f);
            pickerButton.setTextColor(pickerText);
            pickerButton.setAllCaps(false);
            pickerButton.setSingleLine(true);
            pickerButton.setTextSize(13f);
            pickerButton.setMinHeight((int) (48 * dm.density));
            pickerButton.setPadding((int) (8 * dm.density), 0, (int) (8 * dm.density), 0);
            pickerButton.setInsetTop(0);
            pickerButton.setInsetBottom(0);
        }
        FrameLayout dateButtonShell = createBlurPickerButton(context, datePickerBtn, theme, activity);
        FrameLayout timeButtonShell = createBlurPickerButton(context, timePickerBtn, theme, activity);
        LinearLayout.LayoutParams dateButtonParams = new LinearLayout.LayoutParams(0, (int) (48 * dm.density), 1f);
        dateButtonParams.setMargins(0, 0, pickerGap / 2, 0);
        LinearLayout.LayoutParams timeButtonParams = new LinearLayout.LayoutParams(0, (int) (48 * dm.density), 1f);
        timeButtonParams.setMargins(pickerGap / 2, 0, 0, 0);
        final Calendar selectedCal = Calendar.getInstance();
        selectedCal.set(Calendar.SECOND, 0);
        selectedCal.set(Calendar.MILLISECOND, 0);
        if (existingTask != null && existingTask.reminderTime > 0) {
            selectedCal.setTimeInMillis(existingTask.reminderTime);
        } else {
            int todayDay = selectedCal.get(Calendar.DAY_OF_YEAR);
            selectedCal.add(Calendar.HOUR_OF_DAY, 1);
            if (selectedCal.get(Calendar.DAY_OF_YEAR) != todayDay) {
                selectedCal.setTimeInMillis(System.currentTimeMillis());
                selectedCal.set(Calendar.HOUR_OF_DAY, 23);
                selectedCal.set(Calendar.MINUTE, 55);
                selectedCal.set(Calendar.SECOND, 0);
                selectedCal.set(Calendar.MILLISECOND, 0);
            }
        }
        updateDateBtnText(datePickerBtn, selectedCal.getTimeInMillis());
        updateTimeBtnText(timePickerBtn, selectedCal.getTimeInMillis());
        datePickerBtn.setOnClickListener(v -> showCustomDatePicker(context, selectedCal, () ->
                updateDateBtnText(datePickerBtn, selectedCal.getTimeInMillis())));
        timePickerBtn.setOnClickListener(v -> showCustomTimePicker(context, selectedCal, () ->
                updateTimeBtnText(timePickerBtn, selectedCal.getTimeInMillis())));
        reminderPickerRow.addView(dateButtonShell, dateButtonParams);
        reminderPickerRow.addView(timeButtonShell, timeButtonParams);
        LinearLayout.LayoutParams reminderPickerRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        reminderPickerRowParams.setMargins(0, (int) (2 * dm.density), 0, (int) (8 * dm.density));

        // Recurring Habit Checkbox Row
        LinearLayout recurringRow = new LinearLayout(context);
        recurringRow.setOrientation(LinearLayout.HORIZONTAL);
        recurringRow.setGravity(Gravity.CENTER_VERTICAL);
        recurringRow.setPadding(0, 16, 0, 8);

        CheckBox recurringCheck = new CheckBox(context);
        TextView recurringLabel = new TextView(context);
        recurringLabel.setText("Daily Recurring Habit");
        recurringLabel.setTextSize(14f);
        recurringLabel.setTextColor(ThemeManager.getInstance(context).getOnSurfaceColor(context));
        recurringLabel.setPadding(16, 0, 0, 0);

        recurringRow.addView(recurringCheck);
        recurringRow.addView(recurringLabel);

        if (isEdit) recurringCheck.setChecked(existingTask.isRecurring || existingTask.isDailyHabit);

        layout.addView(titleLabel);
        layout.addView(titleInput);
        layout.addView(descLabel);
        layout.addView(descInput);
        layout.addView(priorityLabel);
        layout.addView(prioritySpinner);
        layout.addView(remindEveryLabel);
        layout.addView(remindEverySpinner);
        layout.addView(scheduleLabel);
        layout.addView(reminderPickerRow, reminderPickerRowParams);
        layout.addView(recurringRow);
        scrollView.addView(layout);

        // Action Buttons Row
        LinearLayout actionRow = new LinearLayout(context);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setPadding(0, 24, 0, 0);

        MaterialButton saveBtn = new MaterialButton(context);
        saveBtn.setText(isEdit ? "Save" : "Create Task");
        saveBtn.setTextSize(13f);
        saveBtn.setSingleLine(true);
        saveBtn.setPadding(0, 0, 0, 0);
        saveBtn.setInsetTop(0);
        saveBtn.setInsetBottom(0);
        saveBtn.setBackgroundColor(ThemeManager.getInstance(context).getPrimaryColor());
        saveBtn.setTextColor(Color.BLACK);

        MaterialButton cancelBtn = new MaterialButton(context);
        cancelBtn.setText("Cancel");
        cancelBtn.setTextSize(13f);
        cancelBtn.setSingleLine(true);
        cancelBtn.setPadding(0, 0, 0, 0);
        cancelBtn.setInsetTop(0);
        cancelBtn.setInsetBottom(0);
        cancelBtn.setBackgroundColor(ThemeManager.getInstance(context).getCardHighColor(context));
        cancelBtn.setTextColor(ThemeManager.getInstance(context).getOnSurfaceColor(context));

        float density = context.getResources().getDisplayMetrics().density;
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(0, (int) (48 * density), 1f);
        btnLp.setMargins(margin8, 0, margin8, 0);

        actionRow.addView(saveBtn, btnLp);
        final Dialog panel = new Dialog(context);
        panel.setPadding(margin8, 0, margin8, 0);

        if (isEdit) {
            MaterialButton deleteBtn = new MaterialButton(context);
            deleteBtn.setText("Delete");
            deleteBtn.setTextSize(13f);
            deleteBtn.setSingleLine(true);
            deleteBtn.setPadding(0, 0, 0, 0);
            deleteBtn.setInsetTop(0);
            deleteBtn.setInsetBottom(0);
            deleteBtn.setBackgroundColor(Color.parseColor("#FF3B30"));
            deleteBtn.setTextColor(Color.WHITE);
            actionRow.addView(deleteBtn, btnLp);

            deleteBtn.setOnClickListener(v -> {
                Executors.newSingleThreadExecutor().execute(() -> {
                    try {
                        MovaDatabase.getInstance(context).taskDao().deleteTask(existingTask);
                        QuestSchedulerManager.getInstance(context).cancelQuestReminder(existingTask.id);
                    } catch (Exception e) {
                        android.util.Log.e("TaskEditorDialog", "Failed to delete task", e);
                    }
                    activity.runOnUiThread(() -> {
                        Toast.makeText(context, "Task Deleted", Toast.LENGTH_SHORT).show();
                        panel.dismiss();
                        if (listener != null) listener.onQuestSaved();
                    });
                });
            });
        }
        actionRow.addView(cancelBtn, btnLp);

        mainLayout.addView(dialogTitle);
        mainLayout.addView(scrollView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        mainLayout.addView(actionRow);

        blurCard.addView(mainLayout);

        panel.setContentView(blurCard);
        panel.setToken(activity.getWindow().getDecorView().getWindowToken());

        saveBtn.setOnClickListener(v -> {
            String title = titleInput.getText().toString().trim();
            String desc = descInput.getText().toString().trim();
            if (title.isEmpty()) {
                Toast.makeText(context, "Task title required!", Toast.LENGTH_SHORT).show();
                return;
            }

            int priorityIdx = prioritySpinner.getSelectedIndex();
            String priority = priorityIdx == 0 ? "HIGH" : priorityIdx == 1 ? "MEDIUM" : "LOW";
            String remindEvery = selectedRemindEvery[0];
            boolean isRecurring = recurringCheck.isChecked();
            long reminderTime = selectedCal.getTimeInMillis();

            TaskEntity task = isEdit ? existingTask : new TaskEntity();
            task.title = title;
            task.description = desc;
            task.priority = priority;
            task.difficulty = remindEvery;
            task.isRecurring = isRecurring;
            task.isDailyHabit = isRecurring;
            task.reminderTime = reminderTime;
            task.dueDate = reminderTime;

            saveBtn.setEnabled(false);
            Executors.newSingleThreadExecutor().execute(() -> {
                boolean savedOk = false;
                try {
                    MovaDatabase db = MovaDatabase.getInstance(context);
                    if (isEdit) {
                        db.taskDao().updateTask(task);
                        savedOk = true;
                    } else {
                        long id = db.taskDao().insertTask(task);
                        task.id = id;
                        savedOk = id > 0;
                    }
                    if (savedOk) {
                        QuestSchedulerManager.getInstance(context).scheduleQuestReminder(task);
                    }
                } catch (Exception e) {
                    android.util.Log.e("TaskEditorDialog", "Failed to save task", e);
                }

                final boolean ok = savedOk;
                activity.runOnUiThread(() -> {
                    saveBtn.setEnabled(true);
                    if (!ok) {
                        Toast.makeText(context, "Failed to save task", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Toast.makeText(context, isEdit ? "Task Updated!" : "Task Created & Scheduled!", Toast.LENGTH_SHORT).show();
                    panel.dismiss();
                    if ("HIGH".equals(priority) && reminderTime > System.currentTimeMillis()
                            && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M
                            && !android.provider.Settings.canDrawOverlays(context)) {
                        xime.ui.dialog.BlurPopup.show(new android.app.AlertDialog.Builder(context)
                                .setTitle("Show urgent focus alerts")
                                .setMessage("Allow MOVA to display a dismissible focus alert over other apps when this high-priority task is due. You can turn this off later in Android Settings.")
                                .setNegativeButton("Not now", null)
                                .setPositiveButton("Allow", (dialog, which) -> {
                                    android.content.Intent overlaySettings = new android.content.Intent(
                                            android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            android.net.Uri.parse("package:" + context.getPackageName()));
                                    try { context.startActivity(overlaySettings); } catch (RuntimeException ignored) { }
                                }).create());
                    }
                    if (listener != null) listener.onQuestSaved();
                });
            });
        });

        cancelBtn.setOnClickListener(v -> panel.dismiss());

        panel.show();
        Window.applyGlassToPanel(blurCard, activity.getWindow().getDecorView());
    }

    private static void showCustomDatePicker(Context context, Calendar targetCal, Runnable onUpdate) {
        DatePickerDialog datePickerDialog = new DatePickerDialog(context);
        datePickerDialog.showDialog(context, targetCal, (year, month, dayOfMonth) -> {
            targetCal.set(Calendar.YEAR, year);
            targetCal.set(Calendar.MONTH, month);
            targetCal.set(Calendar.DAY_OF_MONTH, dayOfMonth);
            if (onUpdate != null) onUpdate.run();
        });
    }

    private interface OnCustomRemindEverySelected {
        void onSelected(int minutes);
    }

    private static void showCustomRemindEveryPicker(Context context, int initialMinutes,
                                                     OnCustomRemindEverySelected onSelected,
                                                     Runnable onCancelled) {
        if (!(context instanceof Activity)) {
            if (onCancelled != null) onCancelled.run();
            return;
        }
        NumberPickerDialog picker = new NumberPickerDialog(context);
        picker.setOnDismissListener(onCancelled);
        picker.showDialog(context, "Custom reminder interval", "minutes", 1, 1440,
                initialMinutes, minutes -> {
                    if (onSelected != null) onSelected.onSelected(minutes);
                });
    }

    private static void showCustomTimePicker(Context context, Calendar targetCal, Runnable onUpdate) {
        TimePickerDialog timePickerDialog = new TimePickerDialog(context);
        timePickerDialog.showDialog(context, targetCal, (hourOfDay, minute) -> {
            targetCal.set(Calendar.HOUR_OF_DAY, hourOfDay);
            targetCal.set(Calendar.MINUTE, minute);
            targetCal.set(Calendar.SECOND, 0);
            targetCal.set(Calendar.MILLISECOND, 0);
            if (onUpdate != null) onUpdate.run();
        });
    }

    private static boolean isSameDay(Calendar cal1, Calendar cal2) {
        if (cal1 == null || cal2 == null) return false;
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR)
                && cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR);
    }

    private static TextView createLabel(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(ThemeManager.getInstance(ctx).getOnSurfaceColor(ctx));
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        tv.setTextSize(14f);
        tv.setPadding(0, 16, 0, 4);
        return tv;
    }

    private static FrameLayout createBlurPickerButton(Context context, MaterialButton button,
                                                       ThemeManager theme, Activity activity) {
        float density = context.getResources().getDisplayMetrics().density;
        FrameLayout shell = new FrameLayout(context);
        BlurLayout glass = new BlurLayout(context);
        glass.setCornerRadius(50f);
        glass.setBlurRadius(18f);
        glass.setGlassTint(theme.getStrongGlassTint(context));
        glass.setShowBorder(true);
        glass.setBlurRootView(activity.getWindow().getDecorView());
        shell.addView(glass, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams buttonParams = new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER);
        button.setPadding((int) (8 * density), 0, (int) (8 * density), 0);
        button.setCornerRadius((int) (50 * density));
        shell.addView(button, buttonParams);
        shell.post(glass::refreshImmediately);
        return shell;
    }

    private static void updateDateBtnText(MaterialButton btn, long millis) {
        SimpleDateFormat sdf = new SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault());
        btn.setText(sdf.format(new Date(millis)));
    }

    private static void updateTimeBtnText(MaterialButton btn, long millis) {
        SimpleDateFormat sdf = new SimpleDateFormat("hh:mm a", Locale.getDefault());
        btn.setText(sdf.format(new Date(millis)));
    }
}
