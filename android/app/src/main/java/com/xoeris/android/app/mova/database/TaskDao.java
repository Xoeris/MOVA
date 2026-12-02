package com.xoeris.android.app.mova.database;

import androidx.lifecycle.LiveData;
import xime.persistence.peroom.PeDao;
import xime.persistence.peroom.PeDelete;
import xime.persistence.peroom.PeInsert;
import xime.persistence.peroom.ConflictStrategy;
import xime.persistence.peroom.PeQuery;
import xime.persistence.peroom.PeUpdate;
import java.util.List;

@PeDao
public interface TaskDao {
    @PeQuery("SELECT * FROM tasks ORDER BY isCompleted ASC, id DESC")
    LiveData<List<TaskEntity>> getAllTasksLiveData();

    @PeQuery("SELECT * FROM tasks ORDER BY isCompleted ASC, id DESC")
    List<TaskEntity> getAllTasksSync();

    @PeQuery("SELECT * FROM tasks WHERE category = :category ORDER BY isCompleted ASC, id DESC")
    LiveData<List<TaskEntity>> getTasksByCategory(String category);

    @PeInsert(onConflict = ConflictStrategy.REPLACE)
    long insertTask(TaskEntity task);

    @PeUpdate
    void updateTask(TaskEntity task);

    @PeDelete
    void deleteTask(TaskEntity task);

    @PeQuery("DELETE FROM tasks WHERE isCompleted = 1")
    void clearCompletedTasks();
}
