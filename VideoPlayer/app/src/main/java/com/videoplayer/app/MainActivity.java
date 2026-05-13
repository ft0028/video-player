package com.videoplayer.app;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.videoplayer.app.fragment.DownloadsFragment;
import com.videoplayer.app.fragment.HomeFragment;
import com.videoplayer.app.fragment.SettingsFragment;

/**
 * Shell activity that hosts Home, Downloads and Settings fragments
 * via a bottom navigation bar — no Activity-per-screen overhead.
 */
public class MainActivity extends AppCompatActivity {

    private static final String TAG_HOME      = "frag_home";
    private static final String TAG_DOWNLOADS = "frag_downloads";
    private static final String TAG_SETTINGS  = "frag_settings";

    private String currentTag = TAG_HOME;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        BottomNavigationView bottomNav = findViewById(R.id.bottom_nav);

        if (savedInstanceState == null) {
            showFragment(TAG_HOME);
        }

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_library)   return switchTo(TAG_HOME);
            if (id == R.id.nav_downloads) return switchTo(TAG_DOWNLOADS);
            if (id == R.id.nav_settings)  return switchTo(TAG_SETTINGS);
            return false;
        });
    }

    private boolean switchTo(String tag) {
        if (tag.equals(currentTag)) return true;
        currentTag = tag;
        showFragment(tag);
        return true;
    }

    private void showFragment(@NonNull String tag) {
        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction tx = fm.beginTransaction();

        // Hide all existing attached fragments
        for (Fragment f : fm.getFragments()) {
            tx.hide(f);
        }

        Fragment existing = fm.findFragmentByTag(tag);
        if (existing != null) {
            tx.show(existing);
        } else {
            tx.add(R.id.fragment_container, createFragment(tag), tag);
        }

        tx.setReorderingAllowed(true).commit();
    }

    @NonNull
    private Fragment createFragment(String tag) {
        switch (tag) {
            case TAG_DOWNLOADS: return new DownloadsFragment();
            case TAG_SETTINGS:  return new SettingsFragment();
            default:            return new HomeFragment();
        }
    }
}
