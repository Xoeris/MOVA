package com.xoeris.android.app.mova.manager;

public class MoodResult {
    public enum ActionType {
        SORT_HIGHEST_EFFORT,
        SINGLE_MICRO_TASK,
        WARMUP_CARD,
        SINGLE_TOP_PRIORITY,
        NO_CHANGE
    }

    private final String moodLabel; // EXCITED_HAPPY, IRRITATED_FRUSTRATED, TIRED_SLEEPY, ANXIOUS_OVERWHELMED, NEUTRAL
    private final float confidenceScore;
    private final String recommendationMessage;
    private final String infoAffordance;
    private final ActionType actionType;

    public MoodResult(String moodLabel, float confidenceScore, String recommendationMessage, String infoAffordance, ActionType actionType) {
        this.moodLabel = moodLabel;
        this.confidenceScore = confidenceScore;
        this.recommendationMessage = recommendationMessage;
        this.infoAffordance = infoAffordance;
        this.actionType = actionType;
    }

    public String getMoodLabel() {
        return moodLabel;
    }

    public float getConfidenceScore() {
        return confidenceScore;
    }

    public String getRecommendationMessage() {
        return recommendationMessage;
    }

    public String getInfoAffordance() {
        return infoAffordance;
    }

    public ActionType getActionType() {
        return actionType;
    }
}
