package com.xoeris.android.app.mova.dialog;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.ViewGroup;

import xime.ui.common.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import xime.ui.common.Dropdown;
import com.google.android.material.button.MaterialButton;
import com.xoeris.android.app.mova.database.MovaDatabase;
import com.xoeris.android.app.mova.database.TaskEntity;
import com.xoeris.android.app.mova.manager.ThemeManager;
import com.xoeris.android.app.mova.manager.QuestSchedulerManager;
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

public class QuestEditorDialog {

    public interface OnQuestSavedListener {
        void onQuestSaved();
    }

    public static void show(Context context, TaskEntity existingTask, OnQuestSavedListener listener) {
        if (!(context instanceof Activity)) return;
        Activity activity = (Activity) context;
        boolean isEdit = existingTask != null;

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
        blurCard.setCornerRadius(100f);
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

        // Category Dropdown
        TextView catLabel = createLabel(context, "Category:");
        Dropdown catSpinner = new Dropdown(context);
        catSpinner.setLayoutParams(matchParentLp);
        String[] categories = new String[]{"WORK", "FITNESS", "STUDY", "PERSONAL", "CREATIVE", "MINDSET"};
        catSpinner.setItems(categories);
        if (isEdit) {
            for (int i = 0; i < categories.length; i++) {
                if (categories[i].equalsIgnoreCase(existingTask.category)) {
                    catSpinner.setSelection(i);
                    break;
                }
            }
        }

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

        // Difficulty Dropdown
        TextView diffLabel = createLabel(context, "Difficulty Level:");
        Dropdown diffSpinner = new Dropdown(context);
        diffSpinner.setLayoutParams(matchParentLp);
        String[] difficulties = new String[]{"EASY", "MEDIUM", "HARD"};
        diffSpinner.setItems(difficulties);
        if (isEdit && existingTask.difficulty != null) {
            for (int i = 0; i < difficulties.length; i++) {
                if (difficulties[i].equalsIgnoreCase(existingTask.difficulty)) {
                    diffSpinner.setSelection(i);
                    break;
                }
            }
        }

        // Schedule Reminder Time Picker Button
        TextView scheduleLabel = createLabel(context, "Schedule Due / Reminder Time:");
        MaterialButton datePickerBtn = new MaterialButton(context);
        datePickerBtn.setLayoutParams(matchParentLp);
        datePickerBtn.setBackgroundColor(ThemeManager.getInstance(context).getCardHighColor(context));
        datePickerBtn.setTextColor(ThemeManager.getInstance(context).getOnSurfaceColor(context));
        final Calendar selectedCal = Calendar.getInstance();
        if (isEdit && existingTask.reminderTime > 0) {
            selectedCal.setTimeInMillis(existingTask.reminderTime);
        } else {
            selectedCal.add(Calendar.HOUR_OF_DAY, 2);
        }
        updateDateBtnText(datePickerBtn, selectedCal.getTimeInMillis());

        datePickerBtn.setOnClickListener(v -> showCustomDatePicker(context, selectedCal, () -> {
            updateDateBtnText(datePickerBtn, selectedCal.getTimeInMillis());
        }));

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
        layout.addView(catLabel);
        layout.addView(catSpinner);
        layout.addView(priorityLabel);
        layout.addView(prioritySpinner);
        layout.addView(diffLabel);
        layout.addView(diffSpinner);
        layout.addView(scheduleLabel);
        layout.addView(datePickerBtn);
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
                    MovaDatabase.getInstance(context).taskDao().deleteTask(existingTask);
                    QuestSchedulerManager.getInstance(context).cancelQuestReminder(existingTask.id);
                });
                Toast.makeText(context, "Task Deleted", Toast.LENGTH_SHORT).show();
                panel.dismiss();
                if (listener != null) listener.onQuestSaved();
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

            String cat = categories[catSpinner.getSelectedIndex()];
            int priorityIdx = prioritySpinner.getSelectedIndex();
            String priority = priorityIdx == 0 ? "HIGH" : priorityIdx == 1 ? "MEDIUM" : "LOW";
            String diff = difficulties[diffSpinner.getSelectedIndex()];
            boolean isRecurring = recurringCheck.isChecked();
            long reminderTime = selectedCal.getTimeInMillis();

            TaskEntity task = isEdit ? existingTask : new TaskEntity();
            task.title = title;
            task.description = desc;
            task.category = cat;
            task.priority = priority;
            task.difficulty = diff;
            task.isRecurring = isRecurring;
            task.isDailyHabit = isRecurring;
            task.reminderTime = reminderTime;
            task.dueDate = reminderTime;

            Executors.newSingleThreadExecutor().execute(() -> {
                MovaDatabase db = MovaDatabase.getInstance(context);
                if (isEdit) {
                    db.taskDao().updateTask(task);
                } else {
                    long id = db.taskDao().insertTask(task);
                    task.id = id;
                }
                QuestSchedulerManager.getInstance(context).scheduleQuestReminder(task);
            });

            Toast.makeText(context, isEdit ? "Task Updated!" : "Task Created & Scheduled!", Toast.LENGTH_SHORT).show();
            panel.dismiss();
            if (listener != null) listener.onQuestSaved();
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
            showCustomTimePicker(context, targetCal, onUpdate);
        });
    }

    private static void showCustomTimePicker(Context context, Calendar targetCal, Runnable onUpdate) {
        TimePickerDialog timePickerDialog = new TimePickerDialog(context);
        timePickerDialog.showDialog(context, targetCal, (hourOfDay, minute) -> {
            targetCal.set(Calendar.HOUR_OF_DAY, hourOfDay);
            targetCal.set(Calendar.MINUTE, minute);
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

    private static void updateDateBtnText(MaterialButton btn, long millis) {
        SimpleDateFormat sdf = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm", Locale.getDefault());
        btn.setText(sdf.format(new Date(millis)));
    }
}
