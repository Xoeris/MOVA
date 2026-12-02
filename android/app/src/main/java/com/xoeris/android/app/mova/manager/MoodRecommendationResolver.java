package com.xoeris.android.app.mova.manager;

/**
 * MoodRecommendationResolver
 *
 * Implements rule-based mapping from detected facial mood label to user-facing UI messages
 * and resulting task surface/sorting actions.
 */
public class MoodRecommendationResolver {

    public static MoodResult resolve(String moodLabel, float confidence) {
        if (moodLabel == null) {
            moodLabel = "NEUTRAL";
        }

        switch (moodLabel.toUpperCase()) {
            case "EXCITED_HAPPY":
                return new MoodResult(
                        "EXCITED_HAPPY",
                        confidence,
                        "Great energy right now — this is a strong window to tackle your hardest task while motivation is high.",
                        "Using naturally elevated dopamine states can help you tackle high-effort work that might otherwise feel overwhelming.",
                        MoodResult.ActionType.SORT_HIGHEST_EFFORT
                );

            case "IRRITATED_FRUSTRATED":
                return new MoodResult(
                        "IRRITATED_FRUSTRATED",
                        confidence,
                        "Frustration can spike when a task feels too big. Try breaking it into one small step — completing it gives your brain a quick reward that makes starting the next step easier.",
                        "Completing a small step provides a quick dopamine reward, making it easier to start the next step and overcome task paralysis.",
                        MoodResult.ActionType.SINGLE_MICRO_TASK
                );

            case "TIRED_SLEEPY":
                return new MoodResult(
                        "TIRED_SLEEPY",
                        confidence,
                        "Low energy can mean your focus systems need a boost. A short burst of movement — even a 5-minute walk or stretch — is one of the better-evidenced ways to naturally lift focus and energy before starting.",
                        "ADHD is linked to differences in dopamine regulation, which affects motivation and focus — physical activity is one of the most consistently supported non-medication ways to support it.",
                        MoodResult.ActionType.WARMUP_CARD
                );

            case "ANXIOUS_OVERWHELMED":
                return new MoodResult(
                        "ANXIOUS_OVERWHELMED",
                        confidence,
                        "When everything feels like too much, your brain does better with one clear target. Pick a single top priority and set everything else aside for now.",
                        "Limiting choices to a single clear target reduces cognitive load and helps your executive function engage without being overwhelmed.",
                        MoodResult.ActionType.SINGLE_TOP_PRIORITY
                );

            case "NEUTRAL":
            default:
                return new MoodResult(
                        "NEUTRAL",
                        confidence,
                        "Steady mood — a good time for routine tasks or planning your next few priorities.",
                        "A steady baseline state provides good conditions for executive function, making it easier to plan and execute routine tasks.",
                        MoodResult.ActionType.NO_CHANGE
                );
        }
    }
}
