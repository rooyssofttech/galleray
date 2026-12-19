package com.amitbharat.gallery.ui.activities;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.animation.AlphaAnimation;
import androidx.appcompat.app.AppCompatActivity;
import com.amitbharat.gallery.data.models.FilterOptions;
import com.amitbharat.gallery.data.repository.MediaRepository;
import com.amitbharat.gallery.databinding.ActivitySplashBinding;
import com.amitbharat.gallery.utils.PermissionHelper;

@SuppressLint("CustomSplashScreen")
public class SplashActivity extends AppCompatActivity {

    private ActivitySplashBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySplashBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Pre-warm media cache in background if permissions are already granted
        if (PermissionHelper.hasStoragePermission(this)) {
            MediaRepository.getInstance(this).loadMediaIfNeeded(FilterOptions.SortOrder.DATE_DESC);
        }

        // Launch MainActivity immediately without artificial splash delay
        Intent intent = new Intent(SplashActivity.this, MainActivity.class);
        if (getIntent() != null && getIntent().getData() != null) {
            intent.setDataAndType(getIntent().getData(), getIntent().getType());
            intent.setAction(getIntent().getAction());
        }
        startActivity(intent);
        finish();
        overridePendingTransition(0, 0);
    }
}
