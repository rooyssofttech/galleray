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
import androidx.recyclerview.widget.LinearLayoutManager;
import com.amitbharat.gallery.data.models.MediaItem;
import com.amitbharat.gallery.databinding.FragmentAllMediaBinding;
import com.amitbharat.gallery.ui.activities.AudioPlayerActivity;
import com.amitbharat.gallery.ui.activities.ImageViewerActivity;
import com.amitbharat.gallery.ui.activities.MainActivity;
import com.amitbharat.gallery.ui.activities.VideoPlayerActivity;
import com.amitbharat.gallery.ui.adapters.MediaGridAdapter;
import com.amitbharat.gallery.utils.MediaUtils;
import com.amitbharat.gallery.utils.PreferencesManager;
import com.amitbharat.gallery.viewmodel.AllMediaViewModel;
import java.util.ArrayList;

import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class AllMediaFragment extends Fragment implements MediaGridAdapter.OnMediaClickListener {

    private static final int INITIAL_PAGE_SIZE = 80;
    private static final int LOAD_MORE_PAGE_SIZE = 60;

    private FragmentAllMediaBinding binding;
    private AllMediaViewModel viewModel;
    private MediaGridAdapter adapter;
    private final List<MediaItem> allMediaItems = new ArrayList<>();
    private int currentLoadedCount = 0;
    private boolean isLoadingMore = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentAllMediaBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(requireActivity()).get(AllMediaViewModel.class);
        adapter = new MediaGridAdapter(requireContext());
        adapter.setListener(this);

        setupLayoutManager();
        binding.recyclerViewMedia.setHasFixedSize(true);
        binding.recyclerViewMedia.setItemViewCacheSize(24);
        binding.recyclerViewMedia.getRecycledViewPool().setMaxRecycledViews(0, 40);
        binding.recyclerViewMedia.getRecycledViewPool().setMaxRecycledViews(2, 12);
        binding.recyclerViewMedia.setAdapter(adapter);

        setupScrollPagination();

        binding.swipeRefresh.setOnRefreshListener(() -> {
            currentLoadedCount = 0;
            viewModel.loadMedia();
        });

        viewModel.getMediaList().observe(getViewLifecycleOwner(), items -> {
            int prevDisplayedCount = currentLoadedCount;
            MediaItem prevFirst = allMediaItems.isEmpty() ? null : allMediaItems.get(0);
            MediaItem prevLastDisplayed = (prevDisplayedCount > 0 && prevDisplayedCount <= allMediaItems.size())
                    ? allMediaItems.get(prevDisplayedCount - 1) : null;

            allMediaItems.clear();
            if (items != null) {
                for (MediaItem item : items) {
                    if (!item.isAudio() && !item.isHeader()) {
                        allMediaItems.add(item);
                    }
                }
            }
            int targetCount = Math.max(currentLoadedCount, INITIAL_PAGE_SIZE);
            int displayCount = Math.min(targetCount, allMediaItems.size());
            currentLoadedCount = displayCount;

            boolean prefixUnchanged = prevDisplayedCount > 0
                    && prevDisplayedCount == displayCount
                    && displayCount <= allMediaItems.size()
                    && prevFirst != null && prevFirst.equals(allMediaItems.get(0))
                    && prevLastDisplayed != null && prevLastDisplayed.equals(allMediaItems.get(displayCount - 1))
                    && adapter.getItemCount() > 0;

            if (!prefixUnchanged) {
                List<MediaItem> sub = new ArrayList<>(allMediaItems.subList(0, displayCount));
                List<MediaItem> withHeaders = MediaUtils.insertDateHeaders(sub);
                adapter.submitList(withHeaders);
            }
            binding.emptyState.setVisibility(allMediaItems.isEmpty() ? View.VISIBLE : View.GONE);
        });

        viewModel.getIsLoading().observe(getViewLifecycleOwner(), isLoading -> {
            binding.swipeRefresh.setRefreshing(isLoading);
        });

        viewModel.getIsSelectionMode().observe(getViewLifecycleOwner(), isSelection -> {
            if (Boolean.FALSE.equals(isSelection) && adapter != null) {
                adapter.clearAllSelections();
            }
        });

        viewModel.getSelectedItems().observe(getViewLifecycleOwner(), selected -> {
            if ((selected == null || selected.isEmpty()) && adapter != null) {
                adapter.clearAllSelections();
            }
        });

        viewModel.loadMediaIfNeeded();
    }

    private void setupScrollPagination() {
        binding.recyclerViewMedia.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                if (dy <= 0) return;

                RecyclerView.LayoutManager lm = recyclerView.getLayoutManager();
                if (lm instanceof LinearLayoutManager) {
                    int totalCount = lm.getItemCount();
                    int lastVisible = ((LinearLayoutManager) lm).findLastVisibleItemPosition();
                    if (!isLoadingMore && currentLoadedCount < allMediaItems.size() && totalCount <= lastVisible + 20) {
                        isLoadingMore = true;
                        recyclerView.post(() -> {
                            if (binding != null) {
                                loadNextChunk();
                            }
                            isLoadingMore = false;
                        });
                    }
                }
            }
        });
    }

    private void loadNextChunk() {
        if (currentLoadedCount >= allMediaItems.size()) return;
        int nextCount = Math.min(currentLoadedCount + LOAD_MORE_PAGE_SIZE, allMediaItems.size());
        List<MediaItem> moreSlice = allMediaItems.subList(currentLoadedCount, nextCount);
        String lastHeader = adapter.getLastHeaderTitle();
        List<MediaItem> moreWithHeaders = MediaUtils.insertDateHeaders(moreSlice, lastHeader);
        currentLoadedCount = nextCount;
        adapter.appendItems(moreWithHeaders);
    }

    public void loadDataIfNeeded() {
        if (viewModel != null) {
            viewModel.loadMediaIfNeeded();
        }
    }

    public void updateViewMode() {
        setupLayoutManager();
    }

    private void setupLayoutManager() {
        if (binding == null || getContext() == null) return;
        boolean isGrid = PreferencesManager.getInstance(requireContext()).isGridView();
        int cols = PreferencesManager.getInstance(requireContext()).getGridColumns();
        androidx.recyclerview.widget.RecyclerView.LayoutManager currentLm = binding.recyclerViewMedia.getLayoutManager();

        boolean needsNewLayout = false;
        if (currentLm == null) {
            needsNewLayout = true;
        } else if (isGrid) {
            if (!(currentLm instanceof GridLayoutManager) || ((GridLayoutManager) currentLm).getSpanCount() != cols) {
                needsNewLayout = true;
            }
        } else {
            if (!(currentLm instanceof LinearLayoutManager) || (currentLm instanceof GridLayoutManager)) {
                needsNewLayout = true;
            }
        }

        if (needsNewLayout) {
            int firstVisiblePos = 0;
            if (currentLm instanceof LinearLayoutManager) {
                firstVisiblePos = ((LinearLayoutManager) currentLm).findFirstVisibleItemPosition();
            }
            if (isGrid) {
                GridLayoutManager gridLm = new GridLayoutManager(requireContext(), cols);
                gridLm.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
                    @Override
                    public int getSpanSize(int position) {
                        return adapter != null && adapter.isHeader(position) ? cols : 1;
                    }
                });
                binding.recyclerViewMedia.setLayoutManager(gridLm);
            } else {
                binding.recyclerViewMedia.setLayoutManager(new LinearLayoutManager(requireContext()));
            }
            if (firstVisiblePos > 0) {
                binding.recyclerViewMedia.scrollToPosition(firstVisiblePos);
            }
        }

        if (adapter != null) {
            adapter.setGridView(isGrid);
        }
    }

    @Override
    public void onMediaClick(MediaItem item, int position) {
        if (item == null || item.isHeader()) return;
        if (Boolean.TRUE.equals(viewModel.getIsSelectionMode().getValue())) {
            viewModel.toggleSelection(item);
            android.os.Bundle b = new android.os.Bundle();
            b.putBoolean(MediaGridAdapter.PAYLOAD_SELECTION, item.isSelected());
            adapter.notifyItemChanged(position, b);
            int headerPos = adapter.findHeaderPositionBefore(position);
            if (headerPos != -1) {
                adapter.notifyItemChanged(headerPos);
            }
        } else {
            if (item.isVideo()) {
                Intent intent = new Intent(requireContext(), VideoPlayerActivity.class);
                intent.putExtra("media_item", item);
                startActivity(intent);
            } else if (item.isAudio()) {
                List<MediaItem> fullList = allMediaItems.isEmpty() ? adapter.getMediaList() : allMediaItems;
                com.amitbharat.gallery.utils.MediaHolder.setCurrentMediaList(fullList);
                int actualPos = fullList.indexOf(item);
                Intent intent = new Intent(requireContext(), AudioPlayerActivity.class);
                intent.putExtra("current_position", actualPos >= 0 ? actualPos : position);
                startActivity(intent);
            } else {
                List<MediaItem> fullList = allMediaItems.isEmpty() ? adapter.getMediaList() : allMediaItems;
                com.amitbharat.gallery.utils.MediaHolder.setCurrentMediaList(fullList);
                int actualPos = fullList.indexOf(item);
                Intent intent = new Intent(requireContext(), ImageViewerActivity.class);
                intent.putExtra("current_position", actualPos >= 0 ? actualPos : 0);
                startActivity(intent);
            }
        }
    }

    @Override
    public void onMediaLongClick(MediaItem item, int position) {
        if (item == null || item.isHeader()) return;
        viewModel.toggleSelection(item);
        android.os.Bundle b = new android.os.Bundle();
        b.putBoolean(MediaGridAdapter.PAYLOAD_SELECTION, item.isSelected());
        adapter.notifyItemChanged(position, b);
        int headerPos = adapter.findHeaderPositionBefore(position);
        if (headerPos != -1) {
            adapter.notifyItemChanged(headerPos);
        }
    }

    @Override
    public void onHeaderSelectToggle(int headerPosition, String dateTitle, List<MediaItem> groupItems) {
        if (groupItems == null || groupItems.isEmpty()) return;
        boolean allSelected = adapter.isHeaderAllSelected(headerPosition);
        boolean newSelectState = !allSelected;
        viewModel.toggleGroupSelection(groupItems, newSelectState);
        adapter.notifyItemRangeChanged(headerPosition, groupItems.size() + 1);
    }

    @Override
    public void onResume() {
        super.onResume();
        updateViewMode();
        if (viewModel != null) {
            viewModel.loadMediaIfNeeded();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
