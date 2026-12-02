package com.xoeris.android.app.mova.adapter;

import android.graphics.Color;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import xime.ui.common.CheckBox;
import android.widget.LinearLayout;
import xime.ui.view.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.xoeris.android.app.mova.database.TaskEntity;
import com.xoeris.android.app.mova.dialog.TaskEditorDialog;
import com.xoeris.android.app.mova.manager.ThemeManager;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import xime.ui.layout.BlurLayout;

public class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.TaskViewHolder> {

    public interface OnTaskClickListener {
        void onTaskCheckChanged(TaskEntity task, boolean isChecked);
        void onTaskSaved();
    }

    private List<TaskEntity> tasks = new ArrayList<>();
    private final OnTaskClickListener listener;

    public TaskAdapter(OnTaskClickListener listener) {
        this.listener = listener;
    }

    public void setTasks(List<TaskEntity> newTasks) {
        this.tasks = newTasks != null ? newTasks : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TaskViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        android.content.Context ctx = parent.getContext();
        ThemeManager themeManager = ThemeManager.getInstance(ctx);

        BlurLayout blurCard = new BlurLayout(ctx);
        blurCard.setCornerRadius(24f);
        blurCard.setBlurRadius(16f);
        blurCard.setGlassTint(themeManager.getCardColor(ctx));
        blurCard.setShowBorder(true);

        RecyclerView.LayoutParams rlp = new RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        rlp.setMargins(0, 0, 0, 16);
        blurCard.setLayoutParams(rlp);

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(24, 24, 24, 24);

        CheckBox checkBox = new CheckBox(ctx);

        LinearLayout textLayout = new LinearLayout(ctx);
        textLayout.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMargins(16, 0, 16, 0);

        TextView titleView = new TextView(ctx);
        titleView.setTextSize(16f);
        titleView.setTextColor(themeManager.getOnSurfaceColor(ctx));
        titleView.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView descView = new TextView(ctx);
        descView.setTextSize(13f);
        descView.setTextColor(themeManager.getTextTertiaryColor(ctx));

        textLayout.addView(titleView);
        textLayout.addView(descView);

        TextView badgeView = new TextView(ctx);
        badgeView.setTextSize(12f);
        badgeView.setTypeface(null, android.graphics.Typeface.BOLD);
        badgeView.setPadding(16, 8, 16, 8);

        row.addView(checkBox);
        row.addView(textLayout, tlp);
        row.addView(badgeView);

        blurCard.addView(row);

        return new TaskViewHolder(blurCard, checkBox, titleView, descView, badgeView);
    }

    @Override
    public void onBindViewHolder(@NonNull TaskViewHolder holder, int position) {
        TaskEntity task = tasks.get(position);
        holder.titleView.setText(task.title);

        String desc = task.description != null ? task.description : "";
        String dateStr = "";
        if (task.reminderTime > 0) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd MMM HH:mm", Locale.getDefault());
            dateStr = " • ⏰ " + sdf.format(new Date(task.reminderTime));
        }

        holder.descView.setText(desc + dateStr);
        holder.checkBox.setOnCheckedChangeListener(null);
        holder.checkBox.setChecked(task.isCompleted);

        if (task.isCompleted) {
            holder.titleView.setPaintFlags(holder.titleView.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            holder.titleView.setTextColor(ThemeManager.getInstance(holder.itemView.getContext())
                    .getTextDisabledColor(holder.itemView.getContext()));
        } else {
            holder.titleView.setPaintFlags(holder.titleView.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
            holder.titleView.setTextColor(ThemeManager.getInstance(holder.itemView.getContext())
                    .getOnSurfaceColor(holder.itemView.getContext()));
        }

        String priority = task.priority != null ? task.priority.toUpperCase() : "MEDIUM";
        holder.badgeView.setText(priority);
        switch (priority) {
            case "HIGH":
                holder.badgeView.setTextColor(Color.parseColor("#FF453A"));
                break;
            case "LOW":
                holder.badgeView.setTextColor(Color.parseColor("#30D158"));
                break;
            default:
                holder.badgeView.setTextColor(Color.parseColor("#0A84FF"));
                break;
        }

        holder.checkBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (listener != null) {
                listener.onTaskCheckChanged(task, isChecked);
            }
        });

        holder.itemView.setOnClickListener(v -> {
            TaskEditorDialog.show(holder.itemView.getContext(), task, () -> {
                if (listener != null) listener.onTaskSaved();
            });
        });
    }

    @Override
    public int getItemCount() {
        return tasks.size();
    }

    static class TaskViewHolder extends RecyclerView.ViewHolder {
        CheckBox checkBox;
        TextView titleView;
        TextView descView;
        TextView badgeView;

        public TaskViewHolder(@NonNull View itemView, CheckBox checkBox, TextView titleView, TextView descView, TextView badgeView) {
            super(itemView);
            this.checkBox = checkBox;
            this.titleView = titleView;
            this.descView = descView;
            this.badgeView = badgeView;
        }
    }
}
