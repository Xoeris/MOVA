package com.xoeris.android.app.mova.activity;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageButton;
import android.widget.RelativeLayout;
import xime.ui.view.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.camera.core.CameraInfo;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.Preview;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import xime.ui.bar.LinearProgressBar;
import com.google.common.util.concurrent.ListenableFuture;
import com.xoeris.android.app.mova.R;
import com.xoeris.android.app.mova.manager.MoodRecognitionManager;
import com.xoeris.android.app.mova.manager.MoodResult;
import com.xoeris.android.app.mova.manager.MoodScanSession;

import android.util.Size;

import java.util.Collections;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import xime.animation.MotionCurve;

public class MoodScanActivity extends BaseActivity {

    private static final int PERMISSION_REQUEST_CAMERA = 101;

    private PreviewView previewView;

    private TextView tvScanTitle;
    private TextView tvScanSubtitle;
    private RelativeLayout reticleBrackets;
    private LinearProgressBar scanProgressBar;

    private TextView btnTryAnotherWay;

    private RelativeLayout resultOverlay;
    private TextView tvResultMood;
    private TextView tvResultRecommendation;
    private TextView tvResultInfo;
    private MaterialButton btnProceed;

    private MoodRecognitionManager moodManager;
    private MoodScanSession scanSession;
    
    private final Handler scanHandler = new Handler(Looper.getMainLooper());
    private ExecutorService analysisExecutor;
    private ProcessCameraProvider cameraProvider;
    private boolean isScanningActive = false;
    private boolean faceMissingHintShown = false;
    
    private enum ScanState {
        LOADING,
        LOCKED,
        PROCESSING,
        RESULT
    }
    
    private ScanState currentState = ScanState.LOADING;

    /**
     * The scanner is always rendered over a black camera preview, so the system bar icons stay
     * light regardless of the selected appearance.
     */
    @Override
    protected boolean useLightSystemBars() {
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mood_scan);


        RelativeLayout scanRootLayout = findViewById(R.id.scanRootLayout);
        if (scanRootLayout != null) {
            ViewCompat.setOnApplyWindowInsetsListener(scanRootLayout, (v, insets) -> {
                int top = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
                int bottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
                v.setPadding(v.getPaddingLeft(), top, v.getPaddingRight(), bottom);
                return insets;
            });
        }

        previewView = findViewById(R.id.previewView);

        tvScanTitle = findViewById(R.id.tvScanTitle);
        tvScanSubtitle = findViewById(R.id.tvScanSubtitle);
        reticleBrackets = findViewById(R.id.reticleBrackets);
        scanProgressBar = findViewById(R.id.scanProgressBar);

        btnTryAnotherWay = findViewById(R.id.btnTryAnotherWay);

        resultOverlay = findViewById(R.id.resultOverlay);
        tvResultMood = findViewById(R.id.tvResultMood);
        tvResultRecommendation = findViewById(R.id.tvResultRecommendation);
        tvResultInfo = findViewById(R.id.tvResultInfo);
        btnProceed = findViewById(R.id.btnProceed);

        moodManager = MoodRecognitionManager.getInstance(this);
        // Passing the activity lets the expression engine persist this user's neutral-face
        // calibration, so each scan starts better calibrated than the last.
        scanSession = new MoodScanSession(this);
        analysisExecutor = Executors.newSingleThreadExecutor();


        btnTryAnotherWay.setOnClickListener(v -> navigateToMain());
        
        btnProceed.setOnClickListener(v -> navigateToMain());

        updateState(ScanState.LOADING);

        if (checkCameraPermission()) {
            startCamera();
        } else {
            requestCameraPermission();
        }
    }

    private void updateState(ScanState state) {
        currentState = state;
        switch (state) {
            case LOADING:
                tvScanTitle.setText("Position Your Face");
                tvScanSubtitle.setText("Center your face inside the frame");
                reticleBrackets.setAlpha(0.5f);
                reticleBrackets.setScaleX(1.1f);
                reticleBrackets.setScaleY(1.1f);
                updateProgressUI(0);
                break;
            case LOCKED:
                tvScanTitle.setText("Hold Still");
                tvScanSubtitle.setText("Preparing to scan...");
                reticleBrackets.animate()
                        .alpha(1f)
                        .scaleX(1.0f)
                        .scaleY(1.0f)
                        .setDuration(400)
                        .setInterpolator(MotionCurve.FLUID)
                        .start();
                updateProgressUI(15);
                engineHaptic.triggerSuccess();
                break;
            case PROCESSING:
                tvScanTitle.setText("Processing");
                tvScanSubtitle.setText("Look directly to the camera to verify your mood");
                break;
            case RESULT:
                tvScanTitle.setText("Complete");
                updateProgressUI(100);
                engineHaptic.triggerSuccess();
                break;
        }
    }

    private void updateProgressUI(int percent) {
        scanProgressBar.setProgress(percent);
        scanProgressBar.setProgressStyle(2);

    }

    private boolean checkCameraPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestCameraPermission() {
        ActivityCompat.requestPermissions(
                this,
                new String[]{Manifest.permission.CAMERA},
                PERMISSION_REQUEST_CAMERA
        );
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CAMERA) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startCamera();
            } else {
                Toast.makeText(this, "Camera access denied. Continuing to Home...", Toast.LENGTH_SHORT).show();
                navigateToMain();
            }
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                cameraProvider = cameraProviderFuture.get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                // 480p is ample for contour detection and keeps per-frame cost low enough
                // to sustain the frame rate the eyelid-dynamics signals need.
                ResolutionSelector resolution = new ResolutionSelector.Builder()
                        .setResolutionStrategy(new ResolutionStrategy(
                                new Size(640, 480),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                        .build();

                ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                        .setResolutionSelector(resolution)
                        // Drop stale frames rather than queue them: a backlog would feed the
                        // temporal window frames that no longer describe the user's face.
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                        .build();
                imageAnalysis.setAnalyzer(analysisExecutor, this::analyzeFrame);

                CameraSelector cameraSelector = new CameraSelector.Builder()
                        .addCameraFilter(cameraInfos -> {
                            for (CameraInfo cameraInfo : cameraInfos) {
                                if (cameraInfo.getLensFacing() == CameraSelector.LENS_FACING_FRONT) {
                                    return Collections.singletonList(cameraInfo);
                                }
                            }
                            // Waydroid webcams are often reported as external rather than front-facing.
                            return cameraInfos.isEmpty()
                                    ? cameraInfos
                                    : Collections.singletonList(cameraInfos.get(0));
                        })
                        .build();

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageAnalysis);

                isScanningActive = true;

            } catch (IllegalArgumentException e) {
                // CameraX throws when the requested lens is unavailable, as in
                // Waydroid configurations that expose no camera devices.
                isScanningActive = false;
                Toast.makeText(this, "No camera is available. Continuing to Home...", Toast.LENGTH_SHORT).show();
                navigateToMain();
            } catch (ExecutionException | InterruptedException e) {
                e.printStackTrace();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    /**
     * Receives every camera frame on the analysis thread. The session takes ownership of
     * the proxy and closes it when ML Kit is done, which is what lets the next frame arrive.
     */
    private void analyzeFrame(androidx.camera.core.ImageProxy proxy) {
        if (!isScanningActive || isFinishing() || currentState == ScanState.RESULT) {
            proxy.close();
            return;
        }
        scanSession.processFrame(proxy, scanCallback);
    }

    private final MoodScanSession.ScanSessionCallback scanCallback =
            new MoodScanSession.ScanSessionCallback() {
                @Override
                public void onProgress(int rawPercentage) {
                    runOnUiThread(() -> {
                        if (currentState == ScanState.RESULT) return;

                        if (faceMissingHintShown) {
                            faceMissingHintShown = false;
                            tvScanSubtitle.setText("Look directly to the camera to verify your mood");
                        }

                        if (currentState == ScanState.LOADING) {
                            updateState(ScanState.LOCKED);
                            // Give it a brief moment before jumping to processing
                            scanHandler.postDelayed(() -> {
                                if (currentState == ScanState.LOCKED) {
                                    updateState(ScanState.PROCESSING);
                                }
                            }, 600);
                        }

                        if (currentState == ScanState.PROCESSING) {
                            // Scale 0-100 to 30-95 for the processing phase
                            int displayPercent = 30 + (int) (rawPercentage * 0.65f);
                            updateProgressUI(displayPercent);
                        }
                    });
                }

                @Override
                public void onComplete(MoodResult finalResult) {
                    runOnUiThread(() -> {
                        if (currentState == ScanState.RESULT) return;
                        isScanningActive = false;
                        updateState(ScanState.RESULT);
                        showResultScreen(finalResult);
                    });
                }

                @Override
                public void onNoFaceDetected() {
                    runOnUiThread(() -> {
                        if (currentState == ScanState.RESULT) return;
                        faceMissingHintShown = true;
                        tvScanSubtitle.setText("No face detected — center your face in the frame");
                    });
                }
            };

    private void showResultScreen(MoodResult result) {
        moodManager.saveResult(result, moodEntity -> {
            runOnUiThread(() -> {
                tvResultMood.setText(getFriendlyMoodName(result.getMoodLabel()));
                tvResultRecommendation.setText(result.getRecommendationMessage());
                tvResultInfo.setText(result.getInfoAffordance());
                
                resultOverlay.setAlpha(0f);
                resultOverlay.setVisibility(View.VISIBLE);
                resultOverlay.animate()
                        .alpha(1f)
                        .setDuration(400)
                        .setInterpolator(MotionCurve.FLUID)
                        .start();
            });
        });
    }

    private String getFriendlyMoodName(String rawLabel) {
        switch (rawLabel) {
            case "EXCITED_HAPPY": return "Excited / Happy";
            case "IRRITATED_FRUSTRATED": return "Irritated / Frustrated";
            case "TIRED_SLEEPY": return "Tired / Sleepy";
            case "ANXIOUS_OVERWHELMED": return "Anxious / Overwhelmed";
            case "NEUTRAL": default: return "Neutral";
        }
    }

    private void navigateToMain() {
        isScanningActive = false;
        scanHandler.removeCallbacksAndMessages(null);
        Intent intent = new Intent(MoodScanActivity.this, MainActivity.class);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        isScanningActive = false;
        scanHandler.removeCallbacksAndMessages(null);
        if (cameraProvider != null) {
            cameraProvider.unbindAll();
        }
        if (scanSession != null) {
            scanSession.close();
        }
        if (analysisExecutor != null) {
            analysisExecutor.shutdown();
        }
    }
}
