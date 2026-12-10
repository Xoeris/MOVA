package com.xoeris.android.app.mova.database;

import xime.persistence.peroom.PeEntity;
import xime.persistence.peroom.PeIgnore;
import xime.persistence.peroom.PeId;

@PeEntity(tableName = "moods")
public class MoodEntity {
    @PeId(autoGenerate = true)
    public long id;

    public long timestamp;
    public String moodLabel; // EXCITED_HAPPY, IRRITATED_FRUSTRATED, TIRED_SLEEPY, ANXIOUS_OVERWHELMED, NEUTRAL
    public float confidenceScore;
    public String recommendedAction; // SORT_HIGHEST_EFFORT, SINGLE_MICRO_TASK, WARMUP_CARD, SINGLE_TOP_PRIORITY, NO_CHANGE
    public String recommendationMessage;

    public MoodEntity() {
        this.timestamp = System.currentTimeMillis();
        this.moodLabel = "NEUTRAL";
        this.confidenceScore = 1.0f;
        this.recommendedAction = "NO_CHANGE";
        this.recommendationMessage = null;
    }

    @PeIgnore
    public MoodEntity(String moodLabel, float confidenceScore, String recommendedAction, String recommendationMessage) {
        this.timestamp = System.currentTimeMillis();
        this.moodLabel = moodLabel;
        this.confidenceScore = confidenceScore;
        this.recommendedAction = recommendedAction;
        this.recommendationMessage = recommendationMessage;
    }
}
