package com.xoeris.android.app.mova.database;

import xime.persistence.peroom.PeEntity;
import xime.persistence.peroom.PeId;

@PeEntity(tableName = "tasks")
public class TaskEntity {
    @PeId(autoGenerate = true)
    public long id;

    public String title;
    public String description;
    public String category; // WORK, FITNESS, STUDY, PERSONAL, CREATIVE, MINDSET
    public String priority; // HIGH, MEDIUM, LOW
    // Reuses the legacy persisted column for the post-dismiss reminder interval.
    public String difficulty;
    public boolean isCompleted;
    public long dueDate;
    public long reminderTime;
    public boolean isRecurring;
    public long createdAt;
    public long completedAt;
    public boolean isDailyHabit;

    public TaskEntity() {
        this.createdAt = System.currentTimeMillis();
        this.isCompleted = false;
        this.category = null;
        this.priority = "MEDIUM";
        this.difficulty = "15 minutes";
        this.dueDate = 0;
        this.reminderTime = 0;
        this.isRecurring = false;
    }
}
