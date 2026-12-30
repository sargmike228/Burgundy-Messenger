package com.burgundy.messenger.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.burgundy.messenger.model.ProfilePhotoItem;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Full-screen, TDLib-backed history viewer. File downloads and mutations remain owned by the host. */
final class ProfilePhotoGalleryDialog extends Dialog {
    interface Listener {
        void onDownloadFile(int fileId);
        void onLoadMore();
        void onAddPhoto();
        void onDeletePhoto(ProfilePhotoItem photo);
        void onRestorePhoto(ProfilePhotoItem photo);
        void onDismiss(long userId, int position);
    }

    private static final int WHITE = Color.rgb(249, 245, 246);
    private static final int MUTED = Color.rgb(169, 158, 163);
    private static final int SURFACE = Color.rgb(36, 31, 34);
    private static final int ACCENT = Color.rgb(135, 48, 77);

    private final Activity activity;
    private final long userId;
    private final boolean ownProfile;
    private final Listener listener;
    private final ExecutorService decoder = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "burgundy-profile-photo-decode");
        thread.setDaemon(true);
        return thread;
    });
    private final Map<Integer, String> downloadedPaths = new HashMap<>();
    private final java.util.Set<Integer> requestedFiles = new java.util.HashSet<>();
    private final List<ProfilePhotoItem> photos = new ArrayList<>();

    private TextView counter;
    private TextView emptyMessage;
    private ProgressBar progress;
    private MainActivity.ZoomableImageView image;
    private LinearLayout thumbnails;
    private HorizontalScrollView thumbnailScroller;
    private TextView addButton;
    private TextView deleteButton;
    private TextView restoreButton;
    private int currentIndex;
    private int totalCount;
    private boolean hasMore;
    private boolean closed;
    private int renderGeneration;

    ProfilePhotoGalleryDialog(Activity activity, long userId, boolean ownProfile,
                              int initialPosition, Listener listener) {
        super(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        this.activity = activity;
        this.userId = userId;
        this.ownProfile = ownProfile;
        this.currentIndex = Math.max(0, initialPosition);
        this.listener = listener;
        setCancelable(true);
        setCanceledOnTouchOutside(false);
        setContentView(buildContent());
        setOnDismissListener(dialog -> {
            closed = true;
            decoder.shutdownNow();
            if (this.listener != null) this.listener.onDismiss(this.userId, this.currentIndex);
        });
    }

    @Override public void show() {
        super.show();
        Window window = getWindow();
        if (window != null) {
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
        }
        renderCurrentPhoto();
    }

    void setPage(List<ProfilePhotoItem> page, int totalCount, boolean appended, boolean hasMore) {
        long selectedId = currentPhoto() == null ? 0L : currentPhoto().photoId;
        if (!appended) photos.clear();
        if (page != null) {
            for (ProfilePhotoItem item : page) {
                if (item == null || item.ownerUserId != userId || item.photoId <= 0) continue;
                boolean duplicate = false;
                for (ProfilePhotoItem existing : photos) {
                    if (existing.photoId == item.photoId) { duplicate = true; break; }
                }
                if (!duplicate) photos.add(item);
            }
        }
        this.totalCount = Math.max(0, totalCount);
        this.hasMore = hasMore;
        if (selectedId > 0) {
            for (int i = 0; i < photos.size(); i++) {
                if (photos.get(i).photoId == selectedId) { currentIndex = i; break; }
            }
        }
        if (currentIndex >= photos.size()) currentIndex = Math.max(0, photos.size() - 1);
        rebuildThumbnails();
        renderCurrentPhoto();
    }

    void setDownloadedFile(int fileId, String path) {
        if (fileId <= 0 || path == null || path.isEmpty() || !new File(path).isFile()) return;
        downloadedPaths.put(fileId, path);
        requestedFiles.remove(fileId);
        rebuildThumbnails();
        ProfilePhotoItem photo = currentPhoto();
        ProfilePhotoItem.Size large = photo == null ? null : chooseSize(photo, false);
        if (large != null && large.fileId == fileId) renderCurrentPhoto();
    }

    void setDownloadFailed(int fileId) {
        requestedFiles.remove(fileId);
        ProfilePhotoItem photo = currentPhoto();
        ProfilePhotoItem.Size large = photo == null ? null : chooseSize(photo, false);
        if (large != null && ProfilePhotoRetryPolicy.canRetry(large.fileId, fileId)
                && progress != null) {
            progress.setVisibility(View.GONE);
            if (emptyMessage != null) {
                emptyMessage.setText("Не удалось загрузить фотографию. Нажмите, чтобы повторить.");
                emptyMessage.setVisibility(View.VISIBLE);
                emptyMessage.setClickable(true);
                emptyMessage.setFocusable(true);
                emptyMessage.setContentDescription("Не удалось загрузить фотографию. Нажмите, чтобы повторить.");
                emptyMessage.setOnClickListener(v -> retryPhotoDownload(fileId));
            }
        }
    }

    void showError(String message) {
        if (progress != null) progress.setVisibility(View.GONE);
        if (emptyMessage != null && photos.isEmpty()) {
            emptyMessage.setText(message == null || message.isEmpty()
                    ? "Не удалось загрузить историю фотографий" : message);
            emptyMessage.setVisibility(View.VISIBLE);
        }
    }

    private View buildContent() {
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(10, 9, 10));
        root.setPadding(dp(14), dp(12), dp(14), dp(16));

        LinearLayout header = new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView close = text("×", 32, WHITE, false);
        close.setGravity(Gravity.CENTER);
        close.setContentDescription("Закрыть просмотр фотографий");
        close.setOnClickListener(v -> dismiss());
        header.addView(close, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout heading = new LinearLayout(activity);
        heading.setOrientation(LinearLayout.VERTICAL);
        heading.setGravity(Gravity.CENTER);
        TextView title = text("Фотографии профиля", 15, WHITE, true);
        counter = text("Загрузка…", 12, MUTED, false);
        heading.addView(title);
        heading.addView(counter);
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView spacer = text("", 24, WHITE, false);
        header.addView(spacer, new LinearLayout.LayoutParams(dp(48), dp(48)));
        root.addView(header, new LinearLayout.LayoutParams(-1, dp(52)));

        FrameLayout imageFrame = new FrameLayout(activity);
        LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(-1, 0, 1f);
        imageParams.topMargin = dp(8);
        root.addView(imageFrame, imageParams);
        image = new MainActivity.ZoomableImageView(activity);
        image.setBackgroundColor(Color.TRANSPARENT);
        image.setContentDescription("Фотография профиля");
        image.setOnViewerGestureListener((dx, dy) -> {
            if (Math.abs(dy) > dp(90) && Math.abs(dy) > Math.abs(dx) * 1.1f) {
                dismiss();
            } else if (Math.abs(dx) > dp(48)) {
                showPhoto(currentIndex + (dx < 0 ? 1 : -1));
            }
        });
        imageFrame.addView(image, new FrameLayout.LayoutParams(-1, -1));
        emptyMessage = text("", 14, MUTED, false);
        emptyMessage.setGravity(Gravity.CENTER);
        emptyMessage.setVisibility(View.GONE);
        imageFrame.addView(emptyMessage, new FrameLayout.LayoutParams(-1, -1));
        progress = new ProgressBar(activity);
        FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER);
        imageFrame.addView(progress, progressParams);
        progress.setVisibility(View.GONE);

        thumbnailScroller = new HorizontalScrollView(activity);
        thumbnailScroller.setHorizontalScrollBarEnabled(false);
        thumbnailScroller.setOverScrollMode(View.OVER_SCROLL_NEVER);
        thumbnails = new LinearLayout(activity);
        thumbnails.setGravity(Gravity.CENTER_VERTICAL);
        thumbnailScroller.addView(thumbnails, new HorizontalScrollView.LayoutParams(-2, -1));
        LinearLayout.LayoutParams stripParams = new LinearLayout.LayoutParams(-1, dp(76));
        stripParams.topMargin = dp(10);
        root.addView(thumbnailScroller, stripParams);

        LinearLayout actions = new LinearLayout(activity);
        actions.setGravity(Gravity.CENTER);
        if (ownProfile) {
            addButton = action("Добавить фото", true);
            addButton.setOnClickListener(v -> { if (listener != null) listener.onAddPhoto(); });
            deleteButton = action("Удалить", false);
            deleteButton.setContentDescription("Удалить выбранную фотографию профиля");
            deleteButton.setOnClickListener(v -> {
                ProfilePhotoItem selected = currentPhoto();
                if (selected != null && listener != null) listener.onDeletePhoto(selected);
            });
            restoreButton = action("Восстановить", false);
            restoreButton.setContentDescription("Восстановить выбранную фотографию профиля");
            restoreButton.setOnClickListener(v -> {
                ProfilePhotoItem selected = currentPhoto();
                if (selected != null && selected.position > 0 && listener != null) {
                    listener.onRestorePhoto(selected);
                }
            });
            LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(0, dp(48), 1f);
            actionParams.setMargins(dp(3), dp(8), dp(3), 0);
            actions.addView(addButton, actionParams);
            actions.addView(deleteButton, actionParams);
            actions.addView(restoreButton, actionParams);
            root.addView(actions, new LinearLayout.LayoutParams(-1, dp(56)));
        }
        return root;
    }

    private TextView action(String label, boolean primary) {
        TextView button = text(label, 13, WHITE, true);
        button.setGravity(Gravity.CENTER);
        GradientDrawable background = new GradientDrawable();
        background.setColor(primary ? ACCENT : SURFACE);
        background.setCornerRadius(dp(14));
        button.setBackground(background);
        button.setClickable(true);
        return button;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(view.getTypeface(), android.graphics.Typeface.BOLD);
        return view;
    }

    private void rebuildThumbnails() {
        if (thumbnails == null) return;
        thumbnails.removeAllViews();
        for (int i = 0; i < photos.size(); i++) {
            final int index = i;
            ProfilePhotoItem photo = photos.get(i);
            FrameLayout tile = new FrameLayout(activity);
            GradientDrawable tileBackground = new GradientDrawable();
            tileBackground.setColor(i == currentIndex ? ACCENT : SURFACE);
            tileBackground.setCornerRadius(dp(10));
            tile.setBackground(tileBackground);
            tile.setPadding(dp(2), dp(2), dp(2), dp(2));
            LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(dp(60), dp(60));
            tileParams.setMargins(dp(4), dp(4), dp(4), dp(4));
            thumbnails.addView(tile, tileParams);
            ImageView thumbnail = new ImageView(activity);
            thumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumbnail.setBackground(roundBackground());
            thumbnail.setClipToOutline(true);
            tile.addView(thumbnail, new FrameLayout.LayoutParams(-1, -1));
            Bitmap mini = decodeMiniThumbnail(photo.minithumbnailBase64);
            if (mini != null) thumbnail.setImageBitmap(mini);
            ProfilePhotoItem.Size small = chooseSize(photo, true);
            String path = resolvePath(small);
            if (path != null) decodeInto(path, dp(56), bitmap -> {
                if (!closed && index < thumbnails.getChildCount()
                        && photos.get(index).photoId == photo.photoId) thumbnail.setImageBitmap(bitmap);
            });
            else requestFile(small);
            tile.setContentDescription("Фотография " + (i + 1));
            tile.setOnClickListener(v -> showPhoto(index));
        }
        if (currentIndex < thumbnails.getChildCount()) {
            thumbnailScroller.post(() -> {
                if (currentIndex < thumbnails.getChildCount()) {
                    View selected = thumbnails.getChildAt(currentIndex);
                    thumbnailScroller.smoothScrollTo(Math.max(0, selected.getLeft()
                            - thumbnailScroller.getWidth() / 2), 0);
                }
            });
        }
    }

    private void showPhoto(int index) {
        if (photos.isEmpty()) return;
        if (index < 0) return;
        if (index >= photos.size()) {
            if (hasMore && listener != null) listener.onLoadMore();
            return;
        }
        currentIndex = index;
        rebuildThumbnails();
        renderCurrentPhoto();
    }

    private void renderCurrentPhoto() {
        if (closed || image == null) return;
        clearPhotoDownloadRetry();
        renderGeneration++;
        int generation = renderGeneration;
        ProfilePhotoItem photo = currentPhoto();
        if (photo == null) {
            image.setImageDrawable(null);
            progress.setVisibility(View.GONE);
            emptyMessage.setVisibility(View.VISIBLE);
            emptyMessage.setText(totalCount > 0 || hasMore ? "Загружаем фотографии…"
                    : "История фотографий недоступна");
            counter.setText(hasMore ? "Загрузка…" : (totalCount == 0 ? "Нет фотографий" : "0 / " + totalCount));
            if (hasMore && listener != null) listener.onLoadMore();
            if (deleteButton != null) deleteButton.setVisibility(View.GONE);
            if (restoreButton != null) restoreButton.setVisibility(View.GONE);
            return;
        }
        counter.setText((currentIndex + 1) + " / " + (totalCount > 0 ? totalCount : "…"));
        emptyMessage.setVisibility(View.GONE);
        Bitmap mini = decodeMiniThumbnail(photo.minithumbnailBase64);
        if (mini != null) image.setImageBitmap(mini);
        ProfilePhotoItem.Size large = chooseSize(photo, false);
        String path = resolvePath(large);
        if (path == null) {
            progress.setVisibility(large == null ? View.GONE : View.VISIBLE);
            if (large == null && mini == null) {
                emptyMessage.setText("Фотография недоступна");
                emptyMessage.setVisibility(View.VISIBLE);
            }
            requestFile(large);
        } else {
            progress.setVisibility(View.VISIBLE);
            decodeInto(path, Math.max(activity.getResources().getDisplayMetrics().widthPixels,
                    activity.getResources().getDisplayMetrics().heightPixels), bitmap -> {
                if (closed || generation != renderGeneration || bitmap == null) return;
                image.setImageBitmap(bitmap);
                progress.setVisibility(View.GONE);
                emptyMessage.setVisibility(View.GONE);
            });
        }
        if (deleteButton != null) deleteButton.setVisibility(ownProfile ? View.VISIBLE : View.GONE);
        if (restoreButton != null) {
            restoreButton.setVisibility(ownProfile ? View.VISIBLE : View.GONE);
            boolean canRestore = ownProfile && photo.position > 0;
            restoreButton.setEnabled(canRestore);
            restoreButton.setAlpha(canRestore ? 1f : 0.45f);
        }
        if (hasMore && currentIndex >= photos.size() - 2 && listener != null) listener.onLoadMore();
    }

    private ProfilePhotoItem currentPhoto() {
        return currentIndex >= 0 && currentIndex < photos.size() ? photos.get(currentIndex) : null;
    }

    private void retryPhotoDownload(int failedFileId) {
        if (closed || emptyMessage == null || progress == null) return;
        ProfilePhotoItem photo = currentPhoto();
        ProfilePhotoItem.Size large = photo == null ? null : chooseSize(photo, false);
        if (large == null || !ProfilePhotoRetryPolicy.canRetry(large.fileId, failedFileId)) return;
        clearPhotoDownloadRetry();
        emptyMessage.setVisibility(View.GONE);
        progress.setVisibility(View.VISIBLE);
        requestFile(large);
    }

    private void clearPhotoDownloadRetry() {
        if (emptyMessage == null) return;
        emptyMessage.setOnClickListener(null);
        emptyMessage.setClickable(false);
        emptyMessage.setFocusable(false);
        emptyMessage.setContentDescription(null);
    }

    private void requestFile(ProfilePhotoItem.Size size) {
        if (size == null || size.fileId <= 0 || resolvePath(size) != null
                || requestedFiles.contains(size.fileId)) return;
        requestedFiles.add(size.fileId);
        if (listener != null) listener.onDownloadFile(size.fileId);
    }

    private String resolvePath(ProfilePhotoItem.Size size) {
        if (size == null) return null;
        String cached = downloadedPaths.get(size.fileId);
        if (cached != null && new File(cached).isFile()) return cached;
        if (size.downloaded && size.localPath != null && !size.localPath.isEmpty()
                && new File(size.localPath).isFile()) return size.localPath;
        return null;
    }

    private ProfilePhotoItem.Size chooseSize(ProfilePhotoItem photo, boolean smallest) {
        if (photo == null || photo.sizes.isEmpty()) return null;
        ProfilePhotoItem.Size chosen = null;
        long chosenArea = smallest ? Long.MAX_VALUE : -1L;
        for (ProfilePhotoItem.Size size : photo.sizes) {
            if (size.fileId <= 0) continue;
            long area = (long) Math.max(1, size.width) * Math.max(1, size.height);
            if ((smallest && area < chosenArea) || (!smallest && area > chosenArea)) {
                chosen = size;
                chosenArea = area;
            }
        }
        return chosen;
    }

    private Bitmap decodeMiniThumbnail(String encoded) {
        if (encoded == null || encoded.isEmpty()) return null;
        try {
            byte[] data = Base64.decode(encoded, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(data, 0, data.length);
        } catch (IllegalArgumentException ignored) { return null; }
    }

    private void decodeInto(String path, int targetSize, BitmapResult result) {
        if (path == null || path.isEmpty()) return;
        decoder.execute(() -> {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return;
            int sample = 1;
            while (bounds.outWidth / (sample * 2) > targetSize
                    || bounds.outHeight / (sample * 2) > targetSize) sample *= 2;
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            Bitmap bitmap = BitmapFactory.decodeFile(path, options);
            if (bitmap != null && !closed) activity.runOnUiThread(() -> {
                if (!closed) result.onBitmap(bitmap);
            });
        });
    }

    private GradientDrawable roundBackground() {
        GradientDrawable background = new GradientDrawable();
        background.setColor(SURFACE);
        background.setCornerRadius(dp(8));
        return background;
    }

    private int dp(float value) {
        return (int) (value * activity.getResources().getDisplayMetrics().density + .5f);
    }

    private interface BitmapResult { void onBitmap(Bitmap bitmap); }
}
