package com.xoeris.android.app.mova.activity;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Toast;


import com.xoeris.android.app.mova.R;
import com.xoeris.android.app.mova.api.MovaApi;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.material.button.MaterialButton;

import org.json.JSONObject;

public class AccountManagementActivity extends BaseActivity {

    private EditText inputUsername, inputEmail, inputPassword;
    private MaterialButton btnSave, btnLogout;
    private ProgressBar progressSave;
    private View labelPassword, cardPassword, labelEmail, cardEmail, textAccountInfo, textGoogleNote, textSubtitle;

    private String currentEmail;
    private String currentName;
    private boolean isGoogleAccount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_account_management);

        // Inset the content because BaseActivity draws edge-to-edge.
        try {
            final View content = findViewById(android.R.id.content);
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
                int top = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars()).top;
                int bottom = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars()).bottom;
                v.setPadding(0, top, 0, bottom);
                return insets;
            });
        } catch (Exception ignored) {}

        inputUsername = findViewById(R.id.input_username);
        inputEmail = findViewById(R.id.input_email);
        inputPassword = findViewById(R.id.input_password);
        btnSave = findViewById(R.id.btn_save);
        btnLogout = findViewById(R.id.btn_logout);
        progressSave = findViewById(R.id.progress_save);
        labelPassword = findViewById(R.id.label_password);
        cardPassword = findViewById(R.id.card_password);
        labelEmail = findViewById(R.id.label_email);
        cardEmail = findViewById(R.id.card_email);
        textAccountInfo = findViewById(R.id.text_account_info);
        textGoogleNote = findViewById(R.id.text_google_note);
        textSubtitle = findViewById(R.id.text_subtitle);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        SharedPreferences prefs = getSharedPreferences("mova_prefs", Context.MODE_PRIVATE);
        currentEmail = prefs.getString("user_email", "");
        currentName = prefs.getString("user_display_name", "");
        isGoogleAccount = "google".equals(
                prefs.getString("login_method", "password"));

        applyLoginMethodUi();

        btnSave.setOnClickListener(v -> saveChanges());
        btnLogout.setOnClickListener(v -> confirmLogout());
    }

    /** Google accounts have no local password and their email is owned by Google:
     *  only the display name stays editable. */
    private void applyLoginMethodUi() {
        if (!isGoogleAccount) return;
        if (textSubtitle instanceof xime.ui.view.TextView) {
            ((xime.ui.view.TextView) textSubtitle).setText(
                    "Update your display name below. Your email and sign-in are managed by Google.");
        }
        if (textAccountInfo != null) {
            textAccountInfo.setVisibility(View.VISIBLE);
            String info = "Signed in with Google";
            if (!currentName.isEmpty() || !currentEmail.isEmpty()) {
                info += " as\n" + currentName
                        + (currentName.isEmpty() || currentEmail.isEmpty() ? "" : " (")
                        + currentEmail
                        + (currentName.isEmpty() || currentEmail.isEmpty() ? "" : ")");
            }
            if (textAccountInfo instanceof xime.ui.view.TextView) {
                ((xime.ui.view.TextView) textAccountInfo).setText(info);
            }
        }
        if (labelPassword != null) labelPassword.setVisibility(View.GONE);
        if (cardPassword != null) cardPassword.setVisibility(View.GONE);
        if (inputEmail != null) {
            inputEmail.setEnabled(false);
            inputEmail.setAlpha(0.5f);
            inputEmail.setHint(currentEmail.isEmpty() ? "Google-managed email" : currentEmail);
        }
        if (textGoogleNote != null) textGoogleNote.setVisibility(View.VISIBLE);
    }

    private void saveChanges() {
        String newUsername = inputUsername.getText().toString().trim();
        String newEmail = inputEmail.getText().toString().trim();
        String newPassword = inputPassword.getText().toString().trim();

        if (isGoogleAccount) {
            if (newUsername.isEmpty()) {
                Toast.makeText(this, "Enter a new display name to save.", Toast.LENGTH_SHORT).show();
                return;
            }
            // Email/password are Google-managed: username-only update, still OTP-verified.
            newEmail = "";
            newPassword = "";
        }

        if (newUsername.isEmpty() && newEmail.isEmpty() && newPassword.isEmpty()) {
            Toast.makeText(this, "No changes to save.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (currentEmail.isEmpty()) {
            Toast.makeText(this, "Error: Unknown current email.", Toast.LENGTH_SHORT).show();
            return;
        }

        setLoading(true);

        // Final copies: captured by the callback below, must stay effectively final.
        final String finalNewUsername = newUsername;
        final String finalNewEmail = newEmail;
        final String finalNewPassword = newPassword;

        MovaApi.requestOtp(currentEmail, new MovaApi.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                setLoading(false);
                showOtpDialog(finalNewUsername, finalNewEmail, finalNewPassword);
            }

            @Override
            public void onError(String error) {
                setLoading(false);
                Toast.makeText(AccountManagementActivity.this, "Failed to send OTP: " + error, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showOtpDialog(String newUsername, String newEmail, String newPassword) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Verify Identity");
        builder.setMessage("Enter the 6-digit OTP sent to " + currentEmail);

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT);
        input.setLayoutParams(lp);
        builder.setView(input);

        builder.setPositiveButton("Verify", (dialog, which) -> {
            String otp = input.getText().toString().trim();
            if (!otp.isEmpty()) {
                submitProfileUpdate(otp, newUsername, newEmail, newPassword);
            } else {
                Toast.makeText(this, "OTP cannot be empty", Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());
        xime.ui.dialog.BlurPopup.show(builder.create());
    }

    private void submitProfileUpdate(String otp, String newUsername, String newEmail, String newPassword) {
        setLoading(true);
        MovaApi.updateProfile(currentEmail, otp, newUsername, newEmail, newPassword, new MovaApi.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                setLoading(false);
                try {
                    String finalUsername = response.optString("username", newUsername);
                    String finalEmail = response.optString("email", newEmail);

                    // Update session
                    SharedPreferences prefs = getSharedPreferences("mova_prefs", Context.MODE_PRIVATE);
                    SharedPreferences.Editor editor = prefs.edit();
                    if (!finalUsername.isEmpty()) {
                        editor.putString("user_display_name", finalUsername);
                    }
                    if (!finalEmail.isEmpty()) {
                        editor.putString("user_email", finalEmail);
                        currentEmail = finalEmail; 
                    }
                    editor.apply();

                    Toast.makeText(AccountManagementActivity.this, "Profile updated successfully!", Toast.LENGTH_SHORT).show();
                    finish();
                } catch (Exception e) {
                    Toast.makeText(AccountManagementActivity.this, "Error parsing response.", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onError(String error) {
                setLoading(false);
                Toast.makeText(AccountManagementActivity.this, "Failed to update profile: " + error, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setLoading(boolean isLoading) {
        if (isLoading) {
            btnSave.setVisibility(View.GONE);
            if (btnLogout != null) btnLogout.setVisibility(View.GONE);
            progressSave.setVisibility(View.VISIBLE);
        } else {
            btnSave.setVisibility(View.VISIBLE);
            if (btnLogout != null) btnLogout.setVisibility(View.VISIBLE);
            progressSave.setVisibility(View.GONE);
        }
    }

    private void confirmLogout() {
        xime.ui.dialog.BlurPopup.show(new AlertDialog.Builder(this)
                .setTitle("Log Out")
                .setMessage("Log out of " + (currentEmail.isEmpty() ? "your account" : currentEmail) + "?")
                .setPositiveButton("Log Out", (dialog, which) -> performLogout())
                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                .create());
    }

    private void performLogout() {
        // Clear the local session before returning to the shared XIME login flow.
        try {
            getSharedPreferences("mova_prefs", Context.MODE_PRIVATE).edit()
                    .putBoolean("is_logged_in", false)
                    .remove("user_email")
                    .remove("login_method")
                    .remove("user_display_name")
                    .remove("profile_image_url")
                    .remove("xoeris_token")
                    .apply();
        } catch (Exception ignored) {}

        // 2. Sign out of Google so the next launch shows the account picker
        //    instead of silently reusing this account.
        try {
            String webId = "";
            try {
                webId = getString(R.string.google_web_client_id);
            } catch (Exception ignored) {}
            if (webId == null || webId.contains("YOUR_GOOGLE") || webId.trim().isEmpty()) {
                webId = "YOUR_GOOGLE_WEB_CLIENT_ID.apps.googleusercontent.com";
            }
            GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                    .requestIdToken(webId)
                    .requestEmail()
                    .build();
            GoogleSignInClient client = GoogleSignIn.getClient(this, gso);
            client.signOut();
        } catch (Exception ignored) {}

        // 3. Return to login, clearing the back stack.
        try {
            xime.ui.auth.XoerisAuthActivity.clearAccess(this);
            Intent intent = xime.ui.auth.XoerisAuthActivity.loginIntent(this, MoodScanActivity.class, "MOVA");
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Logged out. Please restart the app.", Toast.LENGTH_LONG).show();
        }
        finish();
    }
}
