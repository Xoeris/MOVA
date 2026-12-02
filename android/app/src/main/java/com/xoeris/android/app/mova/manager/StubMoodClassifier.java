package com.xoeris.android.app.mova.manager;

import android.graphics.Bitmap;
import java.util.Random;

/**
 * Stub implementation of MoodClassifier.
 * Serves as a placeholder for a future TFLite neural network face classification model.
 */
public class StubMoodClassifier implements MoodClassifier {

    private static final String[] MOOD_LABELS = {
            "EXCITED_HAPPY",
            "IRRITATED_FRUSTRATED",
            "TIRED_SLEEPY",
            "ANXIOUS_OVERWHELMED",
            "NEUTRAL"
    };

    private final Random random = new Random();

    @Override
    public MoodResult classify(Bitmap frame) {
        // TODO: Replace with TFLite Interpreter invocation (e.g. tfliteInterpreter.run(inputBuffer, outputBuffer))
        // Stub implementation picks a random mood from the exact 5-mood set with a realistic confidence score
        int index = random.nextInt(MOOD_LABELS.length);
        String label = MOOD_LABELS[index];
        float confidence = 0.82f + (random.nextFloat() * 0.16f); // 0.82 .. 0.98

        return MoodRecommendationResolver.resolve(label, confidence);
    }
}
