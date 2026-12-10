package com.xoeris.android.app.mova.manager.fer;

import android.os.SystemClock;

import com.google.mediapipe.tasks.components.containers.Category;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Neural Blendshape & Temporal Dynamics expression engine backed by MediaPipe Face Landmarker.
 *
 * <p>Replaces brittle 2D ML Kit contour distance heuristics and self-poisoning neutral baselines
 * with MediaPipe's 52 ARKit-compatible neural blendshape coefficients (already pose- and
 * morphology-normalized) plus 3D head pose from the facial transformation matrix and rolling
 * eyelid/yawn/gaze dynamics across the scan window.
 */
public final class FacialExpressionEngine {

    public static final int MOOD_EXCITED = 0;
    public static final int MOOD_IRRITATED = 1;
    public static final int MOOD_TIRED = 2;
    public static final int MOOD_ANXIOUS = 3;
    public static final int MOOD_NEUTRAL = 4;
    public static final int MOOD_COUNT = 5;

    private static final float TEMPERATURE = 0.25f;
    private static final int WINDOW_CAPACITY = 180;
    private static final long SLOW_BLINK_MS = 300L;

    // Rolling temporal buffers
    private final float[] blinkHistory = new float[WINDOW_CAPACITY];
    private final float[] yawnHistory = new float[WINDOW_CAPACITY];
    private final float[] yawHistory = new float[WINDOW_CAPACITY];
    private final float[] pitchHistory = new float[WINDOW_CAPACITY];
    private final float[] rollHistory = new float[WINDOW_CAPACITY];
    private final float[] gazeOffHistory = new float[WINDOW_CAPACITY];

    private int head;
    private int size;
    private long firstSampleAt;

    // Blink state machine driven by MediaPipe's neural eyeBlinkLeft/Right
    private boolean eyeClosed;
    private long closureStartedAt;
    private int blinkCount;
    private int slowClosureCount;
    private long totalClosureMs;

    private float lastQuality = 1f;
    private float lastDrowsiness;

    public void reset() {
        head = 0;
        size = 0;
        firstSampleAt = 0L;
        eyeClosed = false;
        closureStartedAt = 0L;
        blinkCount = 0;
        slowClosureCount = 0;
        totalClosureMs = 0L;
        lastQuality = 1f;
        lastDrowsiness = 0f;
    }

    public boolean isTemporalWarm() {
        return size >= 10 && elapsedMs() >= 1000L;
    }

    public float lastQuality() {
        return lastQuality;
    }

    public float lastDrowsiness() {
        return lastDrowsiness;
    }

    /**
     * Analyses one MediaPipe FaceLandmarkerResult and returns a normalized 5-mood distribution.
     */
    public float[] analyze(FaceLandmarkerResult result) {
        if (result == null
                || !result.faceBlendshapes().isPresent()
                || result.faceBlendshapes().get().isEmpty()) {
            lastQuality = 0.3f;
            return uniformNeutralFallback();
        }

        List<Category> categories = result.faceBlendshapes().get().get(0);
        Map<String, Float> bs = new HashMap<>(categories.size() * 2);
        for (Category c : categories) {
            bs.put(c.categoryName(), c.score());
        }

        // Extract 3D head pose (degrees) from MediaPipe's 4x4 transformation matrix if available.
        float yaw = 0f, pitch = 0f, roll = 0f;
        if (result.facialTransformationMatrixes().isPresent()
                && !result.facialTransformationMatrixes().get().isEmpty()) {
            float[] m = result.facialTransformationMatrixes().get().get(0);
            if (m != null && m.length >= 16) {
                // Column-major 4x4 rotation matrix
                float r00 = m[0], r10 = m[1], r20 = m[2];
                float r21 = m[6], r22 = m[10];
                pitch = (float) Math.toDegrees(Math.atan2(r21, r22));
                yaw = (float) Math.toDegrees(Math.atan2(-r20, Math.sqrt(r00 * r00 + r10 * r10)));
                roll = (float) Math.toDegrees(Math.atan2(r10, r00));
            }
        }
        lastQuality = poseQuality(yaw, pitch, roll);

        // ---- Extract key ARKit neural blendshape groups ----
        float smile = avg(bs, "mouthSmileLeft", "mouthSmileRight");
        float cheekSquint = avg(bs, "cheekSquintLeft", "cheekSquintRight");
        float jawOpen = val(bs, "jawOpen");

        float browDown = avg(bs, "browDownLeft", "browDownRight");
        float browInnerUp = val(bs, "browInnerUp");
        float browOuterUp = avg(bs, "browOuterUpLeft", "browOuterUpRight");

        float noseSneer = avg(bs, "noseSneerLeft", "noseSneerRight");
        float mouthFrown = avg(bs, "mouthFrownLeft", "mouthFrownRight");
        float mouthPress = avg(bs, "mouthPressLeft", "mouthPressRight");
        float mouthStretch = avg(bs, "mouthStretchLeft", "mouthStretchRight");
        float mouthShrugLower = val(bs, "mouthShrugLower");
        float mouthUpperUp = avg(bs, "mouthUpperUpLeft", "mouthUpperUpRight");

        float eyeBlink = avg(bs, "eyeBlinkLeft", "eyeBlinkRight");
        float eyeSquint = avg(bs, "eyeSquintLeft", "eyeSquintRight");
        float eyeWide = avg(bs, "eyeWideLeft", "eyeWideRight");

        float gazeOff = Math.max(
                Math.max(avg(bs, "eyeLookOutLeft", "eyeLookOutRight"),
                        avg(bs, "eyeLookInLeft", "eyeLookInRight")),
                Math.max(avg(bs, "eyeLookDownLeft", "eyeLookDownRight"),
                        avg(bs, "eyeLookUpLeft", "eyeLookUpRight"))
        );

        float yawnInstant = clamp01((jawOpen - 0.30f) / 0.45f) * (1f - clamp01(smile * 2.5f));
        recordTemporal(eyeBlink, yawnInstant, yaw, pitch, roll, gazeOff);

        float[] raw = new float[MOOD_COUNT];

        // 1. EXCITED / HAPPY: genuine smile (mouthSmile + cheekSquint Duchenne marker + open laugh)
        float duchenne = 0.65f + 0.35f * cheekSquint;
        raw[MOOD_EXCITED] = (1.30f * smile * duchenne + 0.28f * jawOpen * smile)
                * (1f - 0.55f * browDown)
                * (1f - 0.50f * mouthFrown);

        // 2. IRRITATED / FRUSTRATED: browDown (AU4) + noseSneer (AU9/10) + mouthPress + frown + angry squint
        float angrySquint = eyeSquint * (1f - clamp01(smile * 2.5f));
        raw[MOOD_IRRITATED] = 0.95f * browDown
                + 0.75f * noseSneer
                + 0.55f * mouthPress
                + 0.45f * mouthFrown
                + 0.35f * angrySquint
                + 0.28f * mouthShrugLower
                + 0.22f * mouthUpperUp * (1f - smile);
        raw[MOOD_IRRITATED] *= (1f - 0.65f * smile);

        // 3. ANXIOUS / OVERWHELMED: browInnerUp (AU1) + wide eyes (AU5) + lip stretch (AU20) + worry frown
        float worryCore = browInnerUp * (0.65f + 0.35f * Math.max(browDown, mouthFrown));
        raw[MOOD_ANXIOUS] = 0.95f * worryCore
                + 0.50f * mouthStretch
                + 0.42f * eyeWide * (1f - 0.5f * smile)
                + 0.40f * mouthFrown * (0.4f + 0.6f * browInnerUp)
                + 0.22f * browOuterUp * (1f - smile);

        // 4. TIRED / SLEEPY: neural eyeBlink heaviness + yawn + temporal PERCLOS / slow blinks / head droop
        float staticHeavyLid = clamp01((eyeBlink - 0.28f) / 0.50f);
        raw[MOOD_TIRED] = 0.65f * staticHeavyLid + 0.70f * yawnInstant;

        // Fold in rolling temporal evidence
        float drowsy = computeDrowsiness();
        lastDrowsiness = drowsy;
        if (isTemporalWarm()) {
            float restless = computeRestlessness();
            float gazeAversion = computeGazeAversion();
            float headDroop = clamp01((-mean(pitchHistory) - 8f) / 18f);

            raw[MOOD_TIRED] += 0.90f * drowsy + 0.20f * headDroop * Math.max(drowsy, staticHeavyLid);
            raw[MOOD_TIRED] *= (1f - 0.35f * restless) * (1f - 0.65f * smile);

            raw[MOOD_ANXIOUS] += 0.25f * restless + 0.22f * gazeAversion * (0.4f + 0.6f * restless);
        }

        // 5. NEUTRAL: strictly the absence of expressive activation (never steals clear expressions)
        float maxExpr = Math.max(
                Math.max(raw[MOOD_EXCITED], raw[MOOD_IRRITATED]),
                Math.max(raw[MOOD_TIRED], raw[MOOD_ANXIOUS])
        );
        raw[MOOD_NEUTRAL] = 0.20f * clamp01(1f - maxExpr * 1.6f);

        return softmax(raw);
    }

    private void recordTemporal(float blink, float yawn, float yaw, float pitch, float roll, float gazeOff) {
        long now = SystemClock.elapsedRealtime();
        if (size == 0) firstSampleAt = now;

        blinkHistory[head] = blink;
        yawnHistory[head] = yawn;
        yawHistory[head] = yaw;
        pitchHistory[head] = pitch;
        rollHistory[head] = roll;
        gazeOffHistory[head] = gazeOff;

        head = (head + 1) % WINDOW_CAPACITY;
        if (size < WINDOW_CAPACITY) size++;

        // Blink state machine using neural eyeBlink [0..1]
        if (!eyeClosed && blink >= 0.58f) {
            eyeClosed = true;
            closureStartedAt = now;
        } else if (eyeClosed && blink <= 0.35f) {
            eyeClosed = false;
            long dur = now - closureStartedAt;
            if (dur > 40L && dur < 2500L) {
                blinkCount++;
                totalClosureMs += dur;
                if (dur >= SLOW_BLINK_MS) slowClosureCount++;
            }
        }
    }

    private float computeDrowsiness() {
        if (size == 0) return 0f;
        int closedFrames = 0;
        int heavyFrames = 0;
        float maxYawn = 0f;
        for (int i = 0; i < size; i++) {
            if (blinkHistory[i] >= 0.62f) closedFrames++;
            if (blinkHistory[i] >= 0.30f) heavyFrames++;
            if (yawnHistory[i] > maxYawn) maxYawn = yawnHistory[i];
        }
        float perclos = closedFrames / (float) size;
        float heavyRatio = heavyFrames / (float) size;
        float meanBlinkMs = blinkCount > 0 ? totalClosureMs / (float) blinkCount : 0f;
        float slowRatio = blinkCount > 0 ? slowClosureCount / (float) blinkCount : 0f;

        float pScore = clamp01(perclos / 0.25f);
        float heavyScore = clamp01((heavyRatio - 0.35f) / 0.45f);
        float durScore = clamp01((meanBlinkMs - 160f) / 260f);

        return clamp01(0.42f * pScore + 0.28f * heavyScore + 0.15f * durScore + 0.15f * slowRatio + 0.35f * maxYawn);
    }

    private float computeRestlessness() {
        if (size < 6) return 0f;
        float sd = std(yawHistory) + std(pitchHistory) + std(rollHistory);
        return clamp01(sd / 22f);
    }

    private float computeGazeAversion() {
        if (size == 0) return 0f;
        int away = 0;
        for (int i = 0; i < size; i++) {
            if (gazeOffHistory[i] > 0.55f || Math.abs(yawHistory[i]) > 18f) away++;
        }
        return away / (float) size;
    }

    private long elapsedMs() {
        return size == 0 ? 0L : SystemClock.elapsedRealtime() - firstSampleAt;
    }

    private float mean(float[] buf) {
        if (size == 0) return 0f;
        float sum = 0f;
        for (int i = 0; i < size; i++) sum += buf[i];
        return sum / size;
    }

    private float std(float[] buf) {
        if (size < 2) return 0f;
        float m = mean(buf);
        float acc = 0f;
        for (int i = 0; i < size; i++) {
            float d = buf[i] - m;
            acc += d * d;
        }
        return (float) Math.sqrt(acc / size);
    }

    private static float poseQuality(float yaw, float pitch, float roll) {
        float qYaw = 1f - clamp01((Math.abs(yaw) - 12f) / 35f);
        float qPitch = 1f - clamp01((Math.abs(pitch) - 15f) / 32f);
        float qRoll = 1f - clamp01((Math.abs(roll) - 22f) / 45f);
        return clamp01(qYaw * qPitch * qRoll);
    }

    private static float avg(Map<String, Float> bs, String leftKey, String rightKey) {
        return 0.5f * (val(bs, leftKey) + val(bs, rightKey));
    }

    private static float val(Map<String, Float> bs, String key) {
        Float v = bs.get(key);
        return v != null ? v : 0f;
    }

    private static float[] uniformNeutralFallback() {
        return new float[]{0.12f, 0.12f, 0.12f, 0.12f, 0.52f};
    }

    private static float[] softmax(float[] values) {
        float max = Float.NEGATIVE_INFINITY;
        for (float v : values) if (v > max) max = v;
        float sum = 0f;
        float[] out = new float[values.length];
        for (int i = 0; i < values.length; i++) {
            out[i] = (float) Math.exp((values[i] - max) / TEMPERATURE);
            sum += out[i];
        }
        for (int i = 0; i < out.length; i++) out[i] /= sum;
        return out;
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : Math.min(v, 1f);
    }
}
