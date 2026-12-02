package com.xoeris.android.app.mova.database;

import androidx.lifecycle.LiveData;
import xime.persistence.peroom.PeDao;
import xime.persistence.peroom.PeInsert;
import xime.persistence.peroom.ConflictStrategy;
import xime.persistence.peroom.PeQuery;
import java.util.List;

@PeDao
public interface MoodDao {
    @PeInsert(onConflict = ConflictStrategy.REPLACE)
    long insert(MoodEntity mood);

    @PeQuery("SELECT * FROM moods ORDER BY timestamp DESC LIMIT 1")
    LiveData<MoodEntity> getLatestMood();

    @PeQuery("SELECT * FROM moods ORDER BY timestamp DESC LIMIT 1")
    MoodEntity getLatestMoodSync();

    @PeQuery("SELECT * FROM moods WHERE timestamp >= :sinceTimestamp ORDER BY timestamp ASC")
    LiveData<List<MoodEntity>> getHistory(long sinceTimestamp);

    @PeQuery("SELECT * FROM moods WHERE timestamp >= :sinceTimestamp ORDER BY timestamp ASC")
    List<MoodEntity> getHistorySync(long sinceTimestamp);
}
