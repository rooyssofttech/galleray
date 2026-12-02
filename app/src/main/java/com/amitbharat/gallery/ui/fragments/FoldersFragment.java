package com.amitbharat.gallery.ui.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import com.amitbharat.gallery.R;
import com.amitbharat.gallery.data.models.FolderItem;
import com.amitbharat.gallery.data.models.MediaItem;
import com.amitbharat.gallery.databinding.FragmentFoldersBinding;
import com.amitbharat.gallery.ui.activities.FolderDetailActivity;
import com.amitbharat.gallery.ui.adapters.FolderGridAdapter;
import com.amitbharat.gallery.utils.MediaUtils;
import com.amitbharat.gallery.viewmodel.FoldersViewModel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class FoldersFragment extends Fragment implements FolderGridAdapter.OnFolderClickListener {

    private FragmentFoldersBinding binding;
    private FoldersViewModel viewModel;
    private FolderGridAdapter adapter;
    private List<FolderItem> allFolders = new ArrayList<>();
    private boolean hasLoaded = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentFoldersBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(requireActivity()).get(FoldersViewModel.class);
        adapter = new FolderGridAdapter(requireContext());
        adapter.setListener(this);

        binding.recyclerViewFolders.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        binding.recyclerViewFolders.setHasFixedSize(true);
        binding.recyclerViewFolders.setItemViewCacheSize(16);
        binding.recyclerViewFolders.setAdapter(adapter);

        binding.swipeRefresh.setOnRefreshListener(() -> {
            hasLoaded = true;
            viewModel.refreshFolders();
        });

        viewModel.getFoldersList().observe(getViewLifecycleOwner(), folders -> {
            allFolders = folders != null ? new ArrayList<>(folders) : new ArrayList<>();
            android.os.Parcelable lmState = binding.recyclerViewFolders.getLayoutManager() != null
                    ? binding.recyclerViewFolders.getLayoutManager().onSaveInstanceState()
                    : null;
            adapter.submitList(new ArrayList<>(allFolders));
            if (lmState != null && binding.recyclerViewFolders.getLayoutManager() != null) {
                binding.recyclerViewFolders.getLayoutManager().onRestoreInstanceState(lmState);
            }
            binding.emptyState.setVisibility(allFolders.isEmpty() ? View.VISIBLE : View.GONE);
        });

        viewModel.getIsLoading().observe(getViewLifecycleOwner(), isLoading -> {
            binding.swipeRefresh.setRefreshing(isLoading);
        });
    }

    public void loadDataIfNeeded() {
        if (!hasLoaded && viewModel != null) {
            hasLoaded = true;
            if (viewModel.getFoldersList().getValue() == null || viewModel.getFoldersList().getValue().isEmpty()) {
                viewModel.loadFolders();
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (hasLoaded && viewModel != null && (viewModel.getFoldersList().getValue() == null || viewModel.getFoldersList().getValue().isEmpty())) {
            viewModel.loadFolders();
        }
    }

    @Override
    public void onFolderClick(FolderItem folder) {
        Intent intent = new Intent(requireContext(), FolderDetailActivity.class);
        intent.putExtra("folder_item", folder);
        startActivity(intent);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
