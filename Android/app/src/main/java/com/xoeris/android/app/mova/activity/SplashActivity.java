package com.xoeris.android.app.mova.activity;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import xime.ui.view.TextView;
import androidx.annotation.NonNull;
import com.xoeris.android.app.mova.R;
import xime.ui.layout.BlurLayout;

public class SplashActivity extends BaseActivity {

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
                // Permissions are asked during onboarding, after the page that explains each one.
                proceedToNextActivity();
            }
        });
        
        animator.start();
    }

    private void proceedToNextActivity() {
        // Show the onboarding flow before the shared login on each launch.
        // MOVA's onboarding adds its setup pages after the introduction the first time.
        startActivity(xime.ui.onboarding.XoerisOnboardingActivity
                .intent(this, MoodScanActivity.class, "MOVA")
                .setClass(this, MovaOnboardingActivity.class));
        finish();
    }
}
