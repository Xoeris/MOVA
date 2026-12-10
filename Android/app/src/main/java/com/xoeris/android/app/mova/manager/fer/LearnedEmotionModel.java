package com.xoeris.android.app.mova.manager.fer;

import android.content.Context;
import android.graphics.Bitmap;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.FloatBuffer;
import java.util.Collections;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;

/**
 * SOTA facial-expression neural network backed by EmotiEffLib / HSEmotion
 * ({@code enet_b0_8_va_mtl.onnx}, EfficientNet-B0 Multi-Task trained on AffectNet).
 *
 * <p>Unlike older 64x64 grayscale FER2013/FER+ models that suffer from heavy neutral bias on live
 * smartphone cameras, {@code enet_b0_8_va_mtl} operates on 224x224 RGB aligned face crops with
 * standard ImageNet normalization and predicts BOTH:
 * <ul>
 *   <li>8 discrete emotion logits: Anger, Contempt, Disgust, Fear, Happiness, Neutral, Sadness, Surprise</li>
 *   <li>Continuous Valence (-1..+1) and Arousal (-1..+1)</li>
 * </ul>
 *
 * <p>Valence and Arousal are particularly valuable for MOVA because low arousal directly detects
 * fatigue/tiredness and negative valence separates real irritation/anxiety from neutral faces.
 */
public final class LearnedEmotionModel {

    private static final String ASSET = "enet_b0_8_va_mtl.onnx";
    private static final int SIZE = 224;

    private static final float MEAN_R = 0.485f;
    private static final float MEAN_G = 0.456f;
    private static final float MEAN_B = 0.406f;
    private static final float STD_R = 0.229f;
    private static final float STD_G = 0.224f;
    private static final float STD_B = 0.225f;

    /**
     * Gentle calibration offset applied to the raw AffectNet Neutral logit before softmax.
     * Live front-camera faces express subtler emotions than posed AffectNet portraits, so a
     * mild neutral de-bias prevents subtle genuine expressions from collapsing into Neutral.
     */
    private static final float NEUTRAL_LOGIT_BIAS = -0.45f;
    private static final float SOFTMAX_TEMP = 0.85f;

    private static final String[] AFFECTNET_LABELS = {
            "Anger", "Contempt", "Disgust", "Fear", "Happiness", "Neutral", "Sadness", "Surprise"
    };

    public static final class Prediction {
        public final float[] distribution;
        public final float valence;
        public final float arousal;
        public final String rawTopEmotion;
        public final float rawTopProb;

        Prediction(float[] distribution, float valence, float arousal, String rawTopEmotion, float rawTopProb) {
            this.distribution = distribution;
            this.valence = valence;
            this.arousal = arousal;
            this.rawTopEmotion = rawTopEmotion;
            this.rawTopProb = rawTopProb;
        }
    }

    private final OrtEnvironment env;
    private final OrtSession session;
    private final String inputName;

    public LearnedEmotionModel(Context context) throws Exception {
        byte[] model = readAsset(context);
        env = OrtEnvironment.getEnvironment();
        OrtSession.SessionOptions options = new OrtSession.SessionOptions();
        options.setIntraOpNumThreads(3);
        options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT);
        session = env.createSession(model, options);
        inputName = session.getInputNames().iterator().next();
    }

    /**
     * Classifies one upright, aligned RGB face crop.
     *
     * @return a {@link Prediction} containing the 5-mood MOVA distribution plus raw Valence/Arousal,
     *         or {@code null} if inference failed.
     */
    public Prediction classifyDetailed(Bitmap faceCrop) {
        if (faceCrop == null || faceCrop.isRecycled()) return null;
        Bitmap scaled = null;
        try {
            scaled = (faceCrop.getWidth() == SIZE && faceCrop.getHeight() == SIZE)
                    ? faceCrop
                    : Bitmap.createScaledBitmap(faceCrop, SIZE, SIZE, true);

            int area = SIZE * SIZE;
            int[] pixels = new int[area];
            scaled.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE);

            float[] nchw = new float[3 * area];
            for (int i = 0; i < area; i++) {
                int p = pixels[i];
                float r = ((p >> 16) & 0xFF) / 255f;
                float g = ((p >> 8) & 0xFF) / 255f;
                float b = (p & 0xFF) / 255f;
                nchw[i] = (r - MEAN_R) / STD_R;
                nchw[area + i] = (g - MEAN_G) / STD_G;
                nchw[2 * area + i] = (b - MEAN_B) / STD_B;
            }

            FloatBuffer input = FloatBuffer.wrap(nchw);
            try (OnnxTensor tensor = OnnxTensor.createTensor(env, input, new long[]{1, 3, SIZE, SIZE});
                 OrtSession.Result result = session.run(Collections.singletonMap(inputName, tensor))) {
                float[] raw = ((float[][]) result.get(0).getValue())[0];
                if (raw == null || raw.length < 8) return null;

                float[] logits = new float[8];
                System.arraycopy(raw, 0, logits, 0, 8);
                logits[5] += NEUTRAL_LOGIT_BIAS; // De-bias AffectNet Neutral prior

                float[] probs = softmax(logits, SOFTMAX_TEMP);
                float valence = raw.length >= 10 ? clamp(raw[8], -1f, 1f) : 0f;
                float arousal = raw.length >= 10 ? clamp(raw[9], -1f, 1f) : 0f;

                int topIdx = 0;
                for (int i = 1; i < probs.length; i++) {
                    if (probs[i] > probs[topIdx]) topIdx = i;
                }

                float[] movaDist = fold(probs, valence, arousal);
                return new Prediction(movaDist, valence, arousal, AFFECTNET_LABELS[topIdx], probs[topIdx]);
            }
        } catch (Exception e) {
            android.util.Log.w("MoodScan", "EmotiEffLib inference failed", e);
            return null;
        } finally {
            if (scaled != null && scaled != faceCrop) {
                scaled.recycle();
            }
        }
    }

    /** Convenience method returning only the normalized 5-mood MOVA distribution. */
    public float[] classify(Bitmap faceCrop) {
        Prediction p = classifyDetailed(faceCrop);
        return p != null ? p.distribution : null;
    }

    public void close() {
        try {
            session.close();
        } catch (Exception ignored) {
        }
    }

    /**
     * Maps AffectNet 8-class probabilities + Valence/Arousal to MOVA's 5 states:
     * 0: Anger, 1: Contempt, 2: Disgust, 3: Fear, 4: Happiness, 5: Neutral, 6: Sadness, 7: Surprise.
     */
    private static float[] fold(float[] p, float valence, float arousal) {
        float anger = p[0];
        float contempt = p[1];
        float disgust = p[2];
        float fear = p[3];
        float happy = p[4];
        float neutral = p[5];
        float sad = p[6];
        float surprise = p[7];

        float posValence = clamp01((valence - 0.10f) / 0.65f);
        float negValence = clamp01((-valence - 0.10f) / 0.65f);
        float highArousal = clamp01((arousal - 0.05f) / 0.65f);
        float lowArousal = clamp01((-arousal - 0.08f) / 0.55f);

        float[] out = new float[FacialExpressionEngine.MOOD_COUNT];
        out[FacialExpressionEngine.MOOD_EXCITED] =
                happy + 0.35f * surprise + 0.20f * posValence * (0.5f + 0.5f * highArousal);
        out[FacialExpressionEngine.MOOD_IRRITATED] =
                anger + disgust + 0.85f * contempt + 0.18f * negValence * (0.4f + 0.6f * highArousal);
        out[FacialExpressionEngine.MOOD_ANXIOUS] =
                fear + 0.72f * sad + 0.40f * surprise + 0.16f * negValence;
        out[FacialExpressionEngine.MOOD_TIRED] =
                0.28f * sad + 0.42f * lowArousal * (1f - 0.8f * posValence);
        // Never dump sadness into Neutral; attenuate Neutral when Valence or low-Arousal is active.
        out[FacialExpressionEngine.MOOD_NEUTRAL] =
                neutral * (1f - 0.55f * clamp01(Math.abs(valence) * 1.35f)) * (1f - 0.38f * lowArousal);

        float sum = 0f;
        for (float v : out) sum += v;
        if (sum > 0f) {
            for (int i = 0; i < out.length; i++) out[i] /= sum;
        }
        return out;
    }

    private static float[] softmax(float[] logits, float temp) {
        float max = Float.NEGATIVE_INFINITY;
        for (float v : logits) max = Math.max(max, v);
        float sum = 0f;
        float[] out = new float[logits.length];
        for (int i = 0; i < logits.length; i++) {
            out[i] = (float) Math.exp((logits[i] - max) / temp);
            sum += out[i];
        }
        for (int i = 0; i < out.length; i++) out[i] /= sum;
        return out;
    }

    private static float clamp01(float v) {
        return clamp(v, 0f, 1f);
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : Math.min(v, hi);
    }

    private static byte[] readAsset(Context context) throws Exception {
        try (InputStream in = context.getAssets().open(ASSET);
             ByteArrayOutputStream out = new ByteArrayOutputStream(16 << 20)) {
            byte[] buffer = new byte[1 << 16];
            int n;
            while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
            return out.toByteArray();
        }
    }
}
