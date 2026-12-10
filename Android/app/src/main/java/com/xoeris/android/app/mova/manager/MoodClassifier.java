package com.xoeris.android.app.mova.manager;

import android.graphics.Bitmap;

/**
 * Interface for Mood Face Recognition classification.
 * Implementations process raw camera frames and return classified mood results.
 */
public interface MoodClassifier {
    MoodResult classify(Bitmap frame);

    default void classify(Bitmap frame, int rotationDegrees, AsyncCallback callback) {
        callback.onResult(classify(frame));
    }

    interface AsyncCallback {
        void onResult(MoodResult result);

        default void onNoFaceDetected() {
        }

        default void onError(Exception error) {
        }
    }
}
