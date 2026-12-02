package com.xoeris.android.app.mova.view;

import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Switch;
import xime.ui.view.TextView;
import android.widget.Toast;

import androidx.core.widget.NestedScrollView;

import com.google.android.material.button.MaterialButton;
import com.xoeris.android.app.mova.manager.ThemeManager;
import com.xoeris.android.app.mova.activity.BaseActivity;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

import xime.haptic.HapticEngine;
import xime.ui.layout.BlurLayout;
import xime.ui.dialog.TimePickerDialog;

/**
 * Dedicated Standalone Alarm Fragment with scheduled alarms, custom TimePicker triggers, and active toggles.
 */
public class AlarmView extends FrameLayout {

    public static class AlarmItem {
        public String title;
        public int hour;
        public int minute;
        public boolean enabled;

        public AlarmItem(String title, int hour, int minute, boolean enabled) {
            this.title = title;
            this.hour = hour;
            this.minute = minute;
            this.enabled = enabled;
        }

        public String getFormattedTime() {
            int h = hour % 12;
            if (h == 0) h = 12;
            String ampm = hour >= 12 ? "PM" : "AM";
            return String.format("%02d:%02d %s", h, minute, ampm);
        }
    }

    private final BaseActivity activity;
    private final HapticEngine hapticEngine;
    private final List<AlarmItem> mAlarms = new ArrayList<>();
    private LinearLayout mAlarmsContainer;

    // Theme palette — resolved when the view is built (the host Activity is recreated
    // whenever the appearance changes).
    private final int textPrimary;
    private final int textSecondary;
    private final int textDisabled;
    private final int cardSurface;
    private final int glassTint;

    public AlarmView(BaseActivity activity) {
        super(activity);
        this.activity = activity;
        this.hapticEngine = new HapticEngine(activity);

        ThemeManager themeManager = ThemeManager.getInstance(activity);
        this.textPrimary = themeManager.getOnSurfaceColor(activity);
        this.textSecondary = themeManager.getTextSecondaryColor(activity);
        this.textDisabled = themeManager.getTextDisabledColor(activity);
        this.cardSurface = themeManager.getCardColor(activity);
        this.glassTint = themeManager.getGlassTint(activity);

        // Pre-populate default alarms
        mAlarms.add(new AlarmItem("Morning Daily Reset", 7, 0, true));
        mAlarms.add(new AlarmItem("Afternoon Focus Sprint", 14, 30, true));
        mAlarms.add(new AlarmItem("Evening Wind-down", 21, 0, false));

        initUI();
    }

    private void initUI() {
        NestedScrollView scrollView = new NestedScrollView(activity);
        scrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scrollView.setClipToPadding(false);
        int topPadding = dpToPx(105);
        int bottomPadding = dpToPx(140);
        scrollView.setPadding(32, topPadding, 32, bottomPadding);

        LinearLayout mainLayout = new LinearLayout(activity);
        mainLayout.setOrientation(LinearLayout.VERTICAL);

        // 1. Header Card + Add Alarm Button
        BlurLayout topCard = new BlurLayout(activity);
        topCard.setCornerRadius(28f);
        topCard.setBlurRadius(20f);
        topCard.setGlassTint(glassTint);

        LinearLayout topContent = new LinearLayout(activity);
        topContent.setOrientation(LinearLayout.HORIZONTAL);
        topContent.setGravity(Gravity.CENTER_VERTICAL);
        topContent.setPadding(32, 24, 32, 24);

        TextView headerTitle = new TextView(activity);
        headerTitle.setText("SCHEDULED ALARMS");
        headerTitle.setTextSize(14f);
        headerTitle.setTextColor(textPrimary);
        headerTitle.setTypeface(null, Typeface.BOLD);

        MaterialButton addAlarmBtn = new MaterialButton(activity);
        addAlarmBtn.setText("+ Add Alarm");
        addAlarmBtn.setBackgroundColor(Color.parseColor("#0A84FF"));
        addAlarmBtn.setTextColor(Color.WHITE);
        addAlarmBtn.setCornerRadius(dpToPx(16));
        addAlarmBtn.setOnClickListener(v -> showAddAlarmPicker());

        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        topContent.addView(headerTitle, tLp);
        topContent.addView(addAlarmBtn);
        topCard.addView(topContent);

        mainLayout.addView(topCard);

        // Spacer
        View spacer = new View(activity);
        mainLayout.addView(spacer, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(16)));

        // 2. Alarms List Container
        mAlarmsContainer = new LinearLayout(activity);
        mAlarmsContainer.setOrientation(LinearLayout.VERTICAL);
        mainLayout.addView(mAlarmsContainer);

        scrollView.addView(mainLayout);
        addView(scrollView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        renderAlarms();
    }

    private void renderAlarms() {
        mAlarmsContainer.removeAllViews();

        for (int i = 0; i < mAlarms.size(); i++) {
            AlarmItem alarm = mAlarms.get(i);
            int index = i;

            BlurLayout itemCard = new BlurLayout(activity);
            itemCard.setCornerRadius(24f);
            itemCard.setBlurRadius(20f);
            itemCard.setGlassTint(cardSurface);

            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(32, 24, 32, 24);

            LinearLayout textCol = new LinearLayout(activity);
            textCol.setOrientation(LinearLayout.VERTICAL);

            TextView timeView = new TextView(activity);
            timeView.setText(alarm.getFormattedTime());
            timeView.setTextSize(26f);
            timeView.setTextColor(alarm.enabled ? textPrimary : textDisabled);
            timeView.setTypeface(null, Typeface.BOLD);

            TextView titleView = new TextView(activity);
            titleView.setText(alarm.title);
            titleView.setTextSize(13f);
            titleView.setTextColor(textSecondary);

            textCol.addView(timeView);
            textCol.addView(titleView);

            Switch toggle = new Switch(activity);
            toggle.setChecked(alarm.enabled);
            toggle.setOnCheckedChangeListener((buttonView, isChecked) -> {
                alarm.enabled = isChecked;
                hapticEngine.triggerClick();
                timeView.setTextColor(isChecked ? textPrimary : textDisabled);
            });

            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            row.addView(textCol, tLp);
            row.addView(toggle);

            itemCard.addView(row);

            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.setMargins(0, 0, 0, dpToPx(12));
            mAlarmsContainer.addView(itemCard, cLp);
        }
    }

    private void showAddAlarmPicker() {
        hapticEngine.triggerClick();
        TimePickerDialog timePicker = new TimePickerDialog(activity);
        Calendar now = Calendar.getInstance();
        timePicker.showDialog(activity, now, (hourOfDay, minute) -> {
            AlarmItem newAlarm = new AlarmItem("Focus Quest Alarm", hourOfDay, minute, true);
            mAlarms.add(0, newAlarm);
            renderAlarms();
            hapticEngine.triggerSuccess();
            Toast.makeText(activity, "Alarm set for " + newAlarm.getFormattedTime(), Toast.LENGTH_SHORT).show();
        });
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }
}
