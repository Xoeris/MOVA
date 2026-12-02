package com.xoeris.android.app.mova.manager;

import android.content.Context;
import android.graphics.Bitmap;
import androidx.lifecycle.LiveData;
import com.xoeris.android.app.mova.database.MovaDatabase;
import com.xoeris.android.app.mova.database.MoodDao;
import com.xoeris.android.app.mova.database.MoodEntity;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MoodRecognitionManager {

    private static volatile MoodRecognitionManager INSTANCE;

    private final MoodDao moodDao;
    private final MoodClassifier classifier;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private MoodRecognitionManager(Context context) {
        MovaDatabase db = MovaDatabase.getInstance(context);
        this.moodDao = db.moodDao();
        this.classifier = new HeuristicMoodClassifier(context);
    }

    public static MoodRecognitionManager getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (MoodRecognitionManager.class) {
                if (INSTANCE == null) {
                    INSTANCE = new MoodRecognitionManager(context.getApplicationContext());
                }
            }
        }
        return INSTANCE;
    }

    public interface MoodScanCallback {
        void onScanComplete(MoodEntity moodEntity);
    }

    public void processFrame(Bitmap frame, MoodScanCallback callback) {
        classifier.classify(frame, 0, new MoodClassifier.AsyncCallback() {
            @Override
            public void onResult(MoodResult result) {
                executor.execute(() -> saveResultInternal(result, callback));
            }

            @Override
            public void onError(Exception error) {
                if (callback != null) {
                    callback.onScanComplete(null);
                }
            }
        });
    }

    public void saveResult(MoodResult result, MoodScanCallback callback) {
        executor.execute(() -> saveResultInternal(result, callback));
    }

    private void saveResultInternal(MoodResult result, MoodScanCallback callback) {
        MoodEntity entity = new MoodEntity(
                result.getMoodLabel(),
                result.getConfidenceScore(),
                result.getActionType().name(),
                result.getRecommendationMessage()
        );
        long id = moodDao.insert(entity);
        entity.id = id;

        if (callback != null) {
            callback.onScanComplete(entity);
        }
    }

    public LiveData<MoodEntity> getLatestMood() {
        return moodDao.getLatestMood();
    }

    public LiveData<List<MoodEntity>> getFiveDayHistory() {
        long fiveDaysAgo = System.currentTimeMillis() - (5L * 24L * 60L * 60L * 1000L);
        return moodDao.getHistory(fiveDaysAgo);
    }

    /*
     * Extension point for future Smart Reminder feature:
     * Combines recent Mood logs (from MoodDao) and Daily Time Recognition data
     * to schedule contextual, non-intrusive notifications during high-receptivity windows.
     */
}
