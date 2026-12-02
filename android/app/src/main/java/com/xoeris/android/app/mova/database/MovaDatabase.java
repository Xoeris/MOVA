package com.xoeris.android.app.mova.database;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.annotation.NonNull;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import xime.persistence.peroom.PeDatabase;
import xime.persistence.peroom.PeMigration;
import xime.persistence.peroom.PeroomDatabase;

@PeDatabase(entities = {TaskEntity.class, MoodEntity.class}, version = 3)
public class MovaDatabase extends PeroomDatabase {

    private static volatile MovaDatabase INSTANCE;

    public TaskDao taskDao() { return createDao(TaskDao.class); }
    public MoodDao moodDao() { return createDao(MoodDao.class); }

    public static final PeMigration MIGRATION_1_2 = new PeMigration(1, 2) {
        @Override
        public void migrate(@NonNull SQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `moods` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`timestamp` INTEGER NOT NULL, " +
                    "`moodLabel` TEXT, " +
                    "`confidenceScore` REAL NOT NULL, " +
                    "`recommendedAction` TEXT, " +
                    "`recommendationMessage` TEXT)");
        }
    };

    public static final PeMigration MIGRATION_2_3 = new PeMigration(2, 3) {
        @Override
        public void migrate(@NonNull SQLiteDatabase database) {
            database.execSQL("DROP TABLE IF EXISTS `rewards`");
            database.execSQL("DROP TABLE IF EXISTS `user_profile`");
        }
    };

    public static MovaDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (MovaDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = new PeroomDatabase.Builder<>(context.getApplicationContext(), MovaDatabase.class, "mova_db")
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build();
                }
            }
        }
        return INSTANCE;
    }
}
