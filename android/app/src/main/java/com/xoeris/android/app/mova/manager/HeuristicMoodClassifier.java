package com.xoeris.android.app.mova.manager;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;

import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult;
import com.xoeris.android.app.mova.manager.fer.FacialExpressionEngine;
import com.xoeris.android.app.mova.manager.fer.LearnedEmotionModel;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Mood classifier backed by Google MediaPipe Face Landmarker (478 3D landmarks + 52 ARKit neural
 * blendshapes) fused with EmotiEffLib / HSEmotion EfficientNet-B0 AffectNet Multi-Task ONNX.
 */
public class HeuristicMoodClassifier implements MoodClassifier {

    public static final String LABEL_EXCITED_HAPPY = "EXCITED_HAPPY";
    public static final String LABEL_IRRITATED_FRUSTRATED = "IRRITATED_FRUSTRATED";
    public static final String LABEL_TIRED_SLEEPY = "TIRED_SLEEPY";
    public static final String LABEL_ANXIOUS_OVERWHELMED = "ANXIOUS_OVERWHELMED";
    public static final String LABEL_NEUTRAL = "NEUTRAL";

    /** Ordered to match the {@code MOOD_*} indices in {@link FacialExpressionEngine}. */
    public static final String[] LABELS = {
            LABEL_EXCITED_HAPPY,
            LABEL_IRRITATED_FRUSTRATED,
            LABEL_TIRED_SLEEPY,
            LABEL_ANXIOUS_OVERWHELMED,
            LABEL_NEUTRAL
    };

    private static final String MODEL_ASSET = "face_landmarker.task";
    private static final float LEARNED_WEIGHT = 0.62f;

    private final FaceLandmarker faceLandmarker;
    private final FacialExpressionEngine engine = new FacialExpressionEngine();
    private final LearnedEmotionModel learnedModel;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public HeuristicMoodClassifier() {
        this(null, RunningMode.IMAGE);
    }

    public HeuristicMoodClassifier(Context context) {
        this(context, RunningMode.IMAGE);
    }

    public HeuristicMoodClassifier(Context context, RunningMode mode) {
        FaceLandmarker landmarker = null;
        LearnedEmotionModel learned = null;
        if (context != null) {
            Context appCtx = context.getApplicationContext();
            try {
                BaseOptions baseOptions = BaseOptions.builder()
                        .setModelAssetPath(MODEL_ASSET)
                        .build();
                FaceLandmarker.FaceLandmarkerOptions options =
                        FaceLandmarker.FaceLandmarkerOptions.builder()
                                .setBaseOptions(baseOptions)
                                .setRunningMode(mode)
                                .setNumFaces(1)
                                .setMinFaceDetectionConfidence(0.45f)
                                .setMinFacePresenceConfidence(0.45f)
                                .setMinTrackingConfidence(0.45f)
                                .setOutputFaceBlendshapes(true)
                                .setOutputFacialTransformationMatrixes(true)
                                .build();
                landmarker = FaceLandmarker.createFromOptions(appCtx, options);
            } catch (Exception | LinkageError e) {
                android.util.Log.e("MoodScan", "Failed to initialize MediaPipe FaceLandmarker", e);
            }
            if (mode == RunningMode.IMAGE) {
                try {
                    learned = new LearnedEmotionModel(appCtx);
                } catch (Exception | LinkageError e) {
                    android.util.Log.w("MoodScan", "EmotiEffLib model unavailable for single-frame classifier", e);
                }
            }
        }
        this.faceLandmarker = landmarker;
        this.learnedModel = learned;
    }

    public FaceLandmarker getFaceLandmarker() {
        return faceLandmarker;
    }

    public FacialExpressionEngine getEngine() {
        return engine;
    }

    public void resetSession() {
        engine.reset();
    }

    @Override
    public MoodResult classify(Bitmap frame) {
        if (frame == null || faceLandmarker == null) {
            return MoodRecommendationResolver.resolve(LABEL_NEUTRAL, 0.5f);
        }
        MPImage mpImage = new BitmapImageBuilder(frame).build();
        FaceLandmarkerResult result = faceLandmarker.detect(mpImage);
        if (result == null || result.faceLandmarks().isEmpty()) {
            return MoodRecommendationResolver.resolve(LABEL_NEUTRAL, 0.5f);
        }
        float[] dist = scoreResult(result);
        if (learnedModel != null) {
            Bitmap crop = extractAlignedFaceCrop(frame, result.faceLandmarks().get(0));
            if (crop != null) {
                float[] cnn = learnedModel.classify(crop);
                crop.recycle();
                if (cnn != null) {
                    dist = blend(dist, cnn, engine.lastDrowsiness());
                }
            }
        }
        int best = argmax(dist);
        return MoodRecommendationResolver.resolve(LABELS[best], Math.max(0.55f, Math.min(0.95f, dist[best])));
    }

    @Override
    public void classify(Bitmap frame, int rotationDegrees, AsyncCallback callback) {
        if (frame == null || faceLandmarker == null) {
            if (callback != null) callback.onNoFaceDetected();
            return;
        }
        executor.execute(() -> {
            try {
                Bitmap upright = rotateBitmap(frame, rotationDegrees);
                MPImage mpImage = new BitmapImageBuilder(upright).build();
                FaceLandmarkerResult result = faceLandmarker.detect(mpImage);
                if (result == null || result.faceLandmarks().isEmpty()) {
                    if (upright != frame) upright.recycle();
                    if (callback != null) callback.onNoFaceDetected();
                    return;
                }
                float[] dist = scoreResult(result);
                if (learnedModel != null) {
                    Bitmap crop = extractAlignedFaceCrop(upright, result.faceLandmarks().get(0));
                    if (crop != null) {
                        float[] cnn = learnedModel.classify(crop);
                        crop.recycle();
                        if (cnn != null) {
                            dist = blend(dist, cnn, engine.lastDrowsiness());
                        }
                    }
                }
                if (upright != frame) upright.recycle();
                int best = argmax(dist);
                MoodResult moodResult = MoodRecommendationResolver.resolve(
                        LABELS[best], Math.max(0.55f, Math.min(0.95f, dist[best])));
                if (callback != null) callback.onResult(moodResult);
            } catch (Exception e) {
                if (callback != null) callback.onError(e);
            }
        });
    }

    public float[] scoreResult(FaceLandmarkerResult result) {
        return engine.analyze(result);
    }

    public float getLastFrameQuality() {
        return engine.lastQuality();
    }

    public void close() {
        executor.shutdownNow();
        if (faceLandmarker != null) {
            try {
                faceLandmarker.close();
            } catch (Exception ignored) {
            }
        }
        if (learnedModel != null) {
            learnedModel.close();
        }
    }

    /**
     * Extracts a roll-aligned, tightly padded RGB face crop from MediaPipe's 478 normalized landmarks
     * in the format expected by AffectNet / EmotiEffLib models.
     */
    public static Bitmap extractAlignedFaceCrop(Bitmap frame, List<NormalizedLandmark> landmarks) {
        if (frame == null || frame.isRecycled() || landmarks == null || landmarks.size() < 264) {
            return null;
        }
        int w = frame.getWidth();
        int h = frame.getHeight();
        float minX = 1f, minY = 1f, maxX = 0f, maxY = 0f;
        for (NormalizedLandmark lm : landmarks) {
            float x = lm.x();
            float y = lm.y();
            if (x < minX) minX = x;
            if (x > maxX) maxX = x;
            if (y < minY) minY = y;
            if (y > maxY) maxY = y;
        }
        float boxW = (maxX - minX) * w;
        float boxH = (maxY - minY) * h;
        if (boxW < 32f || boxH < 32f) return null;

        float cx = (minX + maxX) * 0.5f * w;
        float cy = (minY + maxY) * 0.5f * h;
        // Include slight forehead/chin context matching AffectNet crops
        float half = Math.max(boxW, boxH) * 0.56f;

        int left = Math.max(0, Math.round(cx - half));
        int top = Math.max(0, Math.round(cy - half * 1.05f));
        int right = Math.min(w, Math.round(cx + half));
        int bottom = Math.min(h, Math.round(cy + half * 0.98f));
        int cropW = right - left;
        int cropH = bottom - top;
        if (cropW < 32 || cropH < 32) return null;

        // Compute eye-line roll angle (landmark 33 = left eye outer, landmark 263 = right eye outer)
        NormalizedLandmark leftEye = landmarks.get(33);
        NormalizedLandmark rightEye = landmarks.get(263);
        float dx = (rightEye.x() - leftEye.x()) * w;
        float dy = (rightEye.y() - leftEye.y()) * h;
        float rollDeg = (float) Math.toDegrees(Math.atan2(dy, dx));

        Bitmap rawCrop = Bitmap.createBitmap(frame, left, top, cropW, cropH);
        if (Math.abs(rollDeg) < 4f || Math.abs(rollDeg) > 45f) {
            return rawCrop;
        }
        Matrix m = new Matrix();
        m.postRotate(-rollDeg);
        Bitmap aligned = Bitmap.createBitmap(rawCrop, 0, 0, rawCrop.getWidth(), rawCrop.getHeight(), m, true);
        if (aligned != rawCrop) {
            rawCrop.recycle();
        }
        return aligned;
    }

    public static float[] blend(float[] blendshapeDist, float[] cnnDist, float drowsiness) {
        float[] out = new float[FacialExpressionEngine.MOOD_COUNT];
        float sum = 0f;
        for (int i = 0; i < out.length; i++) {
            if (i == FacialExpressionEngine.MOOD_TIRED) {
                // Eyelid dynamics (PERCLOS, slow blinks, yawn) from MediaPipe complement CNN low-arousal
                float bsWeight = drowsiness > 0.30f ? 0.68f : 0.50f;
                out[i] = bsWeight * blendshapeDist[i] + (1f - bsWeight) * cnnDist[i];
            } else {
                out[i] = (1f - LEARNED_WEIGHT) * blendshapeDist[i] + LEARNED_WEIGHT * cnnDist[i];
            }
            sum += out[i];
        }
        if (sum > 0f) {
            for (int i = 0; i < out.length; i++) out[i] /= sum;
        }
        return out;
    }

    public static Bitmap rotateBitmap(Bitmap source, int rotationDegrees) {
        if (rotationDegrees == 0) return source;
        Matrix m = new Matrix();
        m.postRotate(rotationDegrees);
        return Bitmap.createBitmap(source, 0, 0, source.getWidth(), source.getHeight(), m, true);
    }

    public static int argmax(float[] values) {
        int best = 0;
        for (int i = 1; i < values.length; i++) {
            if (values[i] > values[best]) best = i;
        }
        return best;
    }
}
