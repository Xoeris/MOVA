package com.xoeris.android.app.mova;

import android.app.Application;
import com.xoeris.android.app.mova.database.MovaDatabase;
import com.xoeris.android.app.mova.manager.ThemeManager;

public class MovaApplication extends Application {

    private static MovaApplication instance;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        // Initialise the shared XIME theme manager first so the glass widgets (BlurLayout,
        // HeaderMenu) observe the forced mode instead of falling back to a raw uiMode read.
        xime.core.theme.ThemeManager.init(this);
        ThemeManager.getInstance(this).applyTheme();
        MovaDatabase.getInstance(this);
    }

    public static MovaApplication getInstance() {
        return instance;
    }
}
