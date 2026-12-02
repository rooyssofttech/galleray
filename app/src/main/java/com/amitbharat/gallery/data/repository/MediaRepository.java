package com.amitbharat.gallery.data.repository;

import android.content.Context;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.amitbharat.gallery.data.database.AppDatabase;
import com.amitbharat.gallery.data.database.FavoriteDao;
import com.amitbharat.gallery.data.database.FavoriteEntity;
import com.amitbharat.gallery.data.models.FilterOptions;
import com.amitbharat.gallery.data.models.FolderItem;
import com.amitbharat.gallery.data.models.MediaItem;
import com.amitbharat.gallery.utils.MediaUtils;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class MediaRepository {
    private final Context context;
    private final FavoriteDao favoriteDao;
    private final ExecutorService executor;
    private final AtomicInteger loadRequestId = new AtomicInteger(0);
    private volatile boolean isLoadingInProgress = false;
    private volatile FilterOptions.SortOrder activeSortOrder = null;

    private final MutableLiveData<List<MediaItem>> allMediaLive = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<FolderItem>> foldersLive = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Boolean> isLoadingLive = new MutableLiveData<>(false);

    private static volatile MediaRepository INSTANCE;

    public static MediaRepository getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (MediaRepository.class) {
                if (INSTANCE == null) {
                    INSTANCE = new MediaRepository(context.getApplicationContext());
                }
            }
        }
        return INSTANCE;
    }

    public MediaRepository(Context context) {
        this.context = context.getApplicationContext();
        this.favoriteDao = AppDatabase.getInstance(context).favoriteDao();
        this.executor = Executors.newFixedThreadPool(4);
    }

    public LiveData<List<MediaItem>> getAllMediaLive() { return allMediaLive; }
    public LiveData<List<FolderItem>> getFoldersLive() { return foldersLive; }
    public LiveData<Boolean> getIsLoadingLive() { return isLoadingLive; }

    public void loadMedia(final FilterOptions.SortOrder sortOrder) {
        loadMedia(sortOrder, true);
    }

    public void loadMediaIfNeeded(final FilterOptions.SortOrder sortOrder) {
        List<MediaItem> existing = allMediaLive.getValue();
        if (isLoadingInProgress && activeSortOrder == sortOrder) {
            return;
        }
        if (existing != null && !existing.isEmpty() && activeSortOrder == sortOrder) {
            return;
        }
        loadMedia(sortOrder, false);
    }

    public void loadMedia(final FilterOptions.SortOrder sortOrder, boolean forceRefresh) {
        if (!forceRefresh && isLoadingInProgress && activeSortOrder == sortOrder) {
            return;
        }
        isLoadingInProgress = true;
        activeSortOrder = sortOrder;
        isLoadingLive.postValue(true);
        final int reqId = loadRequestId.incrementAndGet();
        executor.execute(() -> {
            try {
                List<FavoriteEntity> favs = favoriteDao.getAllFavoritesSync();
                Set<String> favPaths = new HashSet<>(favs.size() * 2);
                for (FavoriteEntity f : favs) {
                    favPaths.add(f.getMediaPath());
                }

                List<MediaItem> accumulated = new ArrayList<>(256);
                MediaUtils.queryAllMediaProgressive(context, false, sortOrder, 80, (packet, isFirstPacket, isDone) -> {
                    if (reqId != loadRequestId.get()) {
                        return; // Discard superseded request
                    }

                    for (MediaItem item : packet) {
                        if (item.getPath() != null && favPaths.contains(item.getPath())) {
                            item.setFavorite(true);
                        }
                    }

                    accumulated.addAll(packet);

                    // Deliver first packet immediately only on cold/empty load; during refresh wait for full snapshot
                    // so existing lists and folder grids don't shrink and jump scroll position.
                    List<MediaItem> existingMedia = allMediaLive.getValue();
                    List<FolderItem> existingFolders = foldersLive.getValue();
                    boolean isInitialEmpty = (existingMedia == null || existingMedia.isEmpty());
                    boolean isFoldersEmpty = (existingFolders == null || existingFolders.isEmpty());

                    if ((isFirstPacket && isInitialEmpty) || isDone) {
                        allMediaLive.postValue(new ArrayList<>(accumulated));
                    }
                    if ((isFirstPacket && isFoldersEmpty) || isDone) {
                        List<FolderItem> folders = MediaUtils.groupMediaByFolders(accumulated);
                        foldersLive.postValue(folders);
                    }
                    if (isFirstPacket || isDone) {
                        if (isDone || isInitialEmpty) {
                            isLoadingLive.postValue(false);
                        }
                        if (isDone) {
                            isLoadingInProgress = false;
                        }
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
                if (reqId == loadRequestId.get()) {
                    isLoadingInProgress = false;
                    isLoadingLive.postValue(false);
                }
            }
        });
    }

    public void toggleFavorite(MediaItem item) {
        if (item.getPath() == null) return;
        executor.execute(() -> {
            boolean isFav = favoriteDao.isFavorite(item.getPath());
            if (isFav) {
                favoriteDao.deleteByPath(item.getPath());
                item.setFavorite(false);
            } else {
                favoriteDao.insertFavorite(new FavoriteEntity(item.getPath(), System.currentTimeMillis()));
                item.setFavorite(true);
            }
            List<MediaItem> current = allMediaLive.getValue();
            if (current != null) {
                allMediaLive.postValue(new ArrayList<>(current));
            }
        });
    }

    public static void sortMediaList(List<MediaItem> list, FilterOptions.SortOrder sortOrder) {
        if (list == null) return;
        Collections.sort(list, (o1, o2) -> {
            switch (sortOrder) {
                case DATE_ASC:
                    return Long.compare(o1.getDateAdded(), o2.getDateAdded());
                case NAME_ASC:
                    return o1.getDisplayName().compareToIgnoreCase(o2.getDisplayName());
                case NAME_DESC:
                    return o2.getDisplayName().compareToIgnoreCase(o1.getDisplayName());
                case SIZE_DESC:
                    return Long.compare(o2.getSize(), o1.getSize());
                case SIZE_ASC:
                    return Long.compare(o1.getSize(), o2.getSize());
                case DATE_DESC:
                default:
                    return Long.compare(o2.getDateAdded(), o1.getDateAdded());
            }
        });
    }
}
