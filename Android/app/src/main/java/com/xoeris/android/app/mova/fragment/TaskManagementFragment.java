package com.xoeris.android.app.mova.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.xoeris.android.app.mova.activity.BaseActivity;
import com.xoeris.android.app.mova.view.DashboardView;

/** Dedicated fragment for the existing calendar and task timeline UI. */
public class TaskManagementFragment extends Fragment {

    private FrameLayout content;

    public TaskManagementFragment() {
        super();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        content = new FrameLayout(requireContext());
        content.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return content;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (!(requireActivity() instanceof BaseActivity)) {
            throw new IllegalStateException("TaskManagementFragment requires BaseActivity");
        }
        BaseActivity activity = (BaseActivity) requireActivity();
        DashboardView taskManagement = new DashboardView(activity, true, getViewLifecycleOwner());
        taskManagement.setOnScrollListener(activity::updateHeaderScroll);
        content.addView(taskManagement, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }
}
