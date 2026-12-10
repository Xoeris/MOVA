package com.xoeris.android.app.mova.manager;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.util.Log;

import androidx.camera.core.ImageProxy;

import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult;
import com.xoeris.android.app.mova.manager.fer.FacialExpressionEngine;
import com.xoeris.android.app.mova.manager.fer.LearnedEmotionModel;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Drives a real-time multi-frame mood scan using a dual-engine SOTA pipeline:
 * <ol>
 *   <li><b>MediaPipe Face Landmarker</b> ({@code RunningMode.VIDEO}): extracts 478 3D landmarks,
 *       52 ARKit-compatible neural blendshapes, 3D head pose, and temporal eyelid/yawn dynamics.</li>
 *   <li><b>EmotiEffLib / HSEmotion AffectNet ONNX</b> ({@code enet_b0_8_va_mtl.onnx}): runs
 *       EfficientNet-B0 Multi-Task (8 emotions + Valence & Arousal) on roll-aligned 224x224 RGB
 *       face crops off the camera thread.</li>
 * </ol>
 */
public class MoodScanSession {

    private static final String TAG = "MoodScan";

    /** Valid frames wanted before concluding. At ~12-15fps this is roughly 2.8–3.2 seconds. */
    private static final int TARGET_FRAME_COUNT = 36;

    /** Minimum valid frames required for a reliable multi-frame verdict. */
    private static final int MIN_VALID_FRAMES = 10;

    /** Minimum wall-clock scan duration so eyelid/blink dynamics have time to register. */
    private static final long MIN_SCAN_DURATION_MS = 2800L;

    /** Ceiling after which the scan concludes with whatever evidence was collected. */
    private static final long MAX_SCAN_DURATION_MS = 8500L;

    /** Maximum age of an asynchronous EmotiEffLib reading before it is considered stale. */
    private static final long LEARNED_MAX_AGE_MS = 1000L;

    /** Submit every Nth valid frame to EmotiEffLib EfficientNet-B0. */
    private static final int LEARNED_EVERY_N_FRAMES = 2;

    private final HeuristicMoodClassifier classifier;
    private final LearnedEmotionModel learned;
    private final ExecutorService inference = Executors.newSingleThreadExecutor();
    private final AtomicBoolean inferring = new AtomicBoolean();

    private final float[] accumulated = new float[HeuristicMoodClassifier.LABELS.length];
    private final int[] winCounts = new int[HeuristicMoodClassifier.LABELS.length];

    private volatile LearnedEmotionModel.Prediction lastLearnedPrediction;
    private volatile long learnedAtMs;

    private float accumulatedWeight;
    private long lastVideoTimestampMs = -1L;
    private int frameCounter;
    private int fusedFrames;
    private int agreeingFrames;
    private int validFrames;
    private long startedAt;
    private volatile boolean isComplete;

    public interface ScanSessionCallback {
        void onProgress(int percentage);

        void onComplete(MoodResult finalResult);

        default void onNoFaceDetected() {
        }
    }

    public MoodScanSession() {
        this(null);
    }

    public MoodScanSession(Context context) {
        this.classifier = new HeuristicMoodClassifier(context, RunningMode.VIDEO);
        LearnedEmotionModel model = null;
        if (context != null) {
            try {
                model = new LearnedEmotionModel(context.getApplicationContext());
                Log.i(TAG, "EmotiEffLib enet_b0_8_va_mtl.onnx + MediaPipe FaceLandmarker loaded");
            } catch (Exception | LinkageError e) {
                Log.w(TAG, "EmotiEffLib model unavailable; running MediaPipe 52-Blendshapes only", e);
            }
        }
        this.learned = model;
    }

    public void processFrame(Bitmap bitmap, int rotationDegrees, ScanSessionCallback callback) {
        if (isComplete || bitmap == null) return;
        markStarted();
        Bitmap upright = HeuristicMoodClassifier.rotateBitmap(bitmap, rotationDegrees);
        try {
            analyzeUprightBitmap(upright, callback);
        } finally {
            if (upright != bitmap && !upright.isRecycled()) {
                upright.recycle();
            }
        }
    }

    /**
     * Analyses a CameraX analysis frame synchronously on the caller's analysis executor thread
     * and closes the proxy immediately after bitmap conversion so CameraX stays responsive.
     */
    public void processFrame(ImageProxy proxy, ScanSessionCallback callback) {
        if (proxy == null) return;
        if (isComplete) {
            proxy.close();
            return;
        }
        markStarted();
        Bitmap upright = null;
        try {
            int rotation = proxy.getImageInfo().getRotationDegrees();
            Bitmap raw = proxy.toBitmap();
            upright = HeuristicMoodClassifier.rotateBitmap(raw, rotation);
            if (upright != raw && !raw.isRecycled()) {
                raw.recycle();
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "Frame bitmap conversion failed", e);
            maybeFinishOnTimeout(callback);
            return;
        } finally {
            proxy.close();
        }

        try {
            analyzeUprightBitmap(upright, callback);
        } finally {
            if (upright != null && !upright.isRecycled()) {
                upright.recycle();
            }
        }
    }

    private void analyzeUprightBitmap(Bitmap upright, ScanSessionCallback callback) {
        if (isComplete || upright == null || upright.isRecycled()) return;
        FaceLandmarker landmarker = classifier.getFaceLandmarker();
        if (landmarker == null) {
            maybeFinishOnTimeout(callback);
            return;
        }

        long ts = SystemClock.uptimeMillis();
        if (ts <= lastVideoTimestampMs) {
            ts = lastVideoTimestampMs + 1L;
        }
        lastVideoTimestampMs = ts;

        FaceLandmarkerResult result;
        try {
            MPImage mpImage = new BitmapImageBuilder(upright).build();
            result = landmarker.detectForVideo(mpImage, ts);
        } catch (Exception e) {
            Log.w(TAG, "MediaPipe detectForVideo error", e);
            maybeFinishOnTimeout(callback);
            return;
        }

        if (isComplete) return;

        if (result == null || result.faceLandmarks().isEmpty()) {
            callback.onNoFaceDetected();
            maybeFinishOnTimeout(callback);
            return;
        }

        // Kick off asynchronous EmotiEffLib AffectNet inference on an aligned RGB face crop.
        if (learned != null && frameCounter++ % LEARNED_EVERY_N_FRAMES == 0) {
            submitLearned(upright, result);
        }

        absorbResult(result, callback);
    }

    private void submitLearned(Bitmap uprightFrame, FaceLandmarkerResult result) {
        if (!inferring.compareAndSet(false, true)) return;
        Bitmap crop = HeuristicMoodClassifier.extractAlignedFaceCrop(
                uprightFrame, result.faceLandmarks().get(0));
        if (crop == null) {
            inferring.set(false);
            return;
        }
        inference.execute(() -> {
            try {
                LearnedEmotionModel.Prediction pred = learned.classifyDetailed(crop);
                if (pred != null) {
                    lastLearnedPrediction = pred;
                    learnedAtMs = SystemClock.elapsedRealtime();
                }
            } finally {
                if (!crop.isRecycled()) crop.recycle();
                inferring.set(false);
            }
        });
    }

    private void absorbResult(FaceLandmarkerResult result, ScanSessionCallback callback) {
        float[] bsDist = classifier.scoreResult(result);
        float[] distribution = fuse(bsDist);
        int winner = HeuristicMoodClassifier.argmax(distribution);

        // Give slightly stronger weight to settled frames (after user positions their face)
        // and frames with clearer expression certainty.
        float maturity = Math.min(1f, validFrames / (float) TARGET_FRAME_COUNT);
        float quality = Math.max(0.35f, classifier.getLastFrameQuality());
        float weight = (0.5f + 0.5f * distribution[winner]) * quality * (0.75f + 0.25f * maturity);

        for (int i = 0; i < accumulated.length; i++) {
            accumulated[i] += distribution[i] * weight;
        }
        accumulatedWeight += weight;
        winCounts[winner]++;
        validFrames++;

        callback.onProgress(progressPercent());

        if (isReadyToConclude()) {
            finish(callback);
        }
    }

    private float[] fuse(float[] bsDist) {
        LearnedEmotionModel.Prediction pred = lastLearnedPrediction;
        if (pred == null || SystemClock.elapsedRealtime() - learnedAtMs > LEARNED_MAX_AGE_MS) {
            return bsDist;
        }
        float[] fused = HeuristicMoodClassifier.blend(
                bsDist, pred.distribution, classifier.getEngine().lastDrowsiness());
        fusedFrames++;
        if (HeuristicMoodClassifier.argmax(bsDist) == HeuristicMoodClassifier.argmax(pred.distribution)) {
            agreeingFrames++;
        }
        return fused;
    }

    private void markStarted() {
        if (startedAt == 0L) {
            startedAt = SystemClock.elapsedRealtime();
        }
    }

    private int progressPercent() {
        float byFrames = validFrames / (float) TARGET_FRAME_COUNT;
        float byTime = elapsedMs() / (float) MIN_SCAN_DURATION_MS;
        int percent = (int) (Math.min(byFrames, byTime) * 100f);
        return Math.max(0, Math.min(100, percent));
    }

    private boolean isReadyToConclude() {
        if (elapsedMs() >= MAX_SCAN_DURATION_MS && validFrames >= MIN_VALID_FRAMES) {
            return true;
        }
        return validFrames >= TARGET_FRAME_COUNT
                && elapsedMs() >= MIN_SCAN_DURATION_MS
                && classifier.getEngine().isTemporalWarm();
    }

    private void maybeFinishOnTimeout(ScanSessionCallback callback) {
        if (!isComplete && elapsedMs() >= MAX_SCAN_DURATION_MS) {
            finish(callback);
        }
    }

    private void finish(ScanSessionCallback callback) {
        isComplete = true;
        MoodResult result = buildFinalResult();
        callback.onComplete(result);
    }

    private long elapsedMs() {
        return startedAt == 0L ? 0L : SystemClock.elapsedRealtime() - startedAt;
    }

    private MoodResult buildFinalResult() {
        if (accumulatedWeight <= 0f || validFrames < MIN_VALID_FRAMES) {
            return MoodRecommendationResolver.resolve(HeuristicMoodClassifier.LABEL_NEUTRAL, 0.5f);
        }

        int bestIndex = 0;
        for (int i = 1; i < accumulated.length; i++) {
            if (accumulated[i] > accumulated[bestIndex]) bestIndex = i;
        }
        int runnerUpIndex = -1;
        for (int i = 0; i < accumulated.length; i++) {
            if (i == bestIndex) continue;
            if (runnerUpIndex == -1 || accumulated[i] > accumulated[runnerUpIndex]) {
                runnerUpIndex = i;
            }
        }

        float topProb = accumulated[bestIndex] / accumulatedWeight;
        float runnerProb = accumulated[runnerUpIndex] / accumulatedWeight;
        float margin = topProb - runnerProb;
        float agreement = winCounts[bestIndex] / (float) validFrames;
        float modelAgreement = fusedFrames > 0 ? agreeingFrames / (float) fusedFrames : 0.6f;

        float confidence = topProb
                * (0.62f + 0.20f * clamp01(margin * 3.5f) + 0.18f * agreement)
                * (0.88f + 0.12f * modelAgreement);
        confidence = clamp(confidence, 0.52f, 0.96f);

        String verdict = HeuristicMoodClassifier.LABELS[bestIndex];
        LearnedEmotionModel.Prediction pred = lastLearnedPrediction;
        Log.i(TAG, String.format(Locale.US,
                "Verdict=%s (conf=%.2f, frames=%d, fused=%d) dist=[E=%.2f I=%.2f T=%.2f A=%.2f N=%.2f] cnn=%s(V=%.2f,A=%.2f)",
                verdict, confidence, validFrames, fusedFrames,
                accumulated[0] / accumulatedWeight,
                accumulated[1] / accumulatedWeight,
                accumulated[2] / accumulatedWeight,
                accumulated[3] / accumulatedWeight,
                accumulated[4] / accumulatedWeight,
                pred != null ? pred.rawTopEmotion : "none",
                pred != null ? pred.valence : 0f,
                pred != null ? pred.arousal : 0f));

        return MoodRecommendationResolver.resolve(verdict, confidence);
    }

    public void close() {
        isComplete = true;
        inference.shutdownNow();
        if (learned != null) learned.close();
        classifier.close();
    }

    private static float clamp01(float v) {
        return clamp(v, 0f, 1f);
    }

    private static float clamp(float v, float min, float max) {
        return v < min ? min : Math.min(v, max);
    }
}
