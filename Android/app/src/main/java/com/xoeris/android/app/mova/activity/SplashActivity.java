package com.xoeris.android.app.mova.activity;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import xime.ui.view.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import com.xoeris.android.app.mova.R;
import java.util.ArrayList;
import java.util.List;
import xime.ui.layout.BlurLayout;

public class SplashActivity extends BaseActivity {

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                boolean allGranted = true;
                for (Boolean granted : result.values()) {
                    if (!granted) {
                        allGranted = false;
                        break;
                    }
                }

                if (allGranted) {
                    proceedToNextActivity();
                } else {
                    // Always recheck and ask permissions if not granted
                    showPermissionsRequiredDialog();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_splash);

        TextView loadingText = findViewById(R.id.splash_status);
        xime.ui.bar.LinearProgressBar loadingIndicator = findViewById(R.id.splash_indicator);

        android.animation.ValueAnimator animator = android.animation.ValueAnimator.ofInt(0, 100);
        animator.setDuration(1200);
        animator.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        animator.addUpdateListener(animation -> {
            int progress = (int) animation.getAnimatedValue();
            if (loadingIndicator != null) {
                loadingIndicator.setProgress(progress);
                loadingIndicator.setProgressStyle(2); // Enforce style2
            }
            if (loadingText != null) {
                String status;
                if (progress < 30) status = "Initializing core modules...";
                else if (progress < 60) status = "Preparing your workspace...";
                else if (progress < 90) status = "Preparing tasks...";
                else status = "Ready!";
                loadingText.setText(status);
            }
        });

        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                checkPermissions();
            }
        });
        
        animator.start();
    }

    private void checkPermissions() {
        String[] requiredPermissions = getRequiredPermissions();
        List<String> permissionsToRequest = new ArrayList<>();
        for (String permission : requiredPermissions) {
            if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(permission);
            }
        }

        if (!permissionsToRequest.isEmpty()) {
            permissionLauncher.launch(permissionsToRequest.toArray(new String[0]));
        } else {
            proceedToNextActivity();
        }
    }

    private String[] getRequiredPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return new String[]{
                    Manifest.permission.CAMERA,
                    Manifest.permission.POST_NOTIFICATIONS
            };
        } else {
            return new String[]{
                    Manifest.permission.CAMERA
            };
        }
    }

    private void showPermissionsRequiredDialog() {
        xime.ui.dialog.BlurPopup.show(new android.app.AlertDialog.Builder(this)
                .setTitle("Permissions Required")
                .setMessage("This app requires Camera and Notification permissions to function properly. Please grant them to continue.")
                .setPositiveButton("Try Again", (dialog, which) -> checkPermissions())
                .setNegativeButton("Exit", (dialog, which) -> finish())
                .setCancelable(false)
                .create());
    }

    private void proceedToNextActivity() {
        // Show the onboarding flow before the shared login on each launch.
        // The first time, the introduction continues into MOVA's setup questions, then sign-in.
        startActivity(com.xoeris.android.app.mova.manager.SetupPrefs.isDone(this)
                ? xime.ui.onboarding.XoerisOnboardingActivity.intent(this, MoodScanActivity.class, "MOVA")
                : xime.ui.onboarding.XoerisOnboardingActivity.appLoginIntent(this, MovaSetupActivity.class, "MOVA"));
        finish();
    }
}
