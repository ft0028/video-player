package com.videoplayer.app;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.SwitchPreferenceCompat;

import com.videoplayer.app.util.PreferenceUtil;
import com.videoplayer.app.util.StorageUtil;
import com.videoplayer.app.util.TimeUtil;

/**
 * Settings screen using AndroidX Preference library for a native settings feel.
 */
public class SettingsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.settings);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.settings_container, new SettingsFragment())
                    .commit();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }

    /** Inner fragment that renders all preference items. */
    public static class SettingsFragment extends PreferenceFragmentCompat {

        private ActivityResultLauncher<Uri> dirPickerLauncher;

        @Override
        public void onCreate(@Nullable Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            dirPickerLauncher = registerForActivityResult(
                    new ActivityResultContracts.OpenDocumentTree(),
                    uri -> {
                        if (uri != null && getContext() != null) {
                            getContext().getContentResolver().takePersistableUriPermission(
                                    uri,
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION |
                                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                            PreferenceUtil.setDownloadPath(getContext(), uri.toString());
                            Toast.makeText(getContext(), uri.getPath(), Toast.LENGTH_SHORT).show();
                        }
                    });
        }

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            setPreferencesFromResource(R.xml.preferences, rootKey);
            bindPreferences();
        }

        private void bindPreferences() {
            // Background playback toggle
            SwitchPreferenceCompat bgSwitch = findPreference("background_playback");
            if (bgSwitch != null) {
                bgSwitch.setChecked(PreferenceUtil.isBackgroundPlaybackEnabled(requireContext()));
                bgSwitch.setOnPreferenceChangeListener((pref, val) -> {
                    PreferenceUtil.setBackgroundPlayback(requireContext(), (Boolean) val);
                    return true;
                });
            }

            // Decoder preference
            ListPreference decoderPref = findPreference("decoder");
            if (decoderPref != null) {
                decoderPref.setValue(PreferenceUtil.getDecoder(requireContext()));
                decoderPref.setOnPreferenceChangeListener((pref, val) -> {
                    PreferenceUtil.setDecoder(requireContext(), (String) val);
                    return true;
                });
            }

            // Download location picker
            Preference downloadLocPref = findPreference("download_location");
            if (downloadLocPref != null) {
                String currentPath = PreferenceUtil.getDownloadPath(requireContext());
                downloadLocPref.setSummary(currentPath.isEmpty()
                        ? StorageUtil.getDefaultDownloadDir(requireContext()).getAbsolutePath()
                        : currentPath);
                downloadLocPref.setOnPreferenceClickListener(pref -> {
                    dirPickerLauncher.launch(null);
                    return true;
                });
            }

            // Storage usage display
            Preference storagePref = findPreference("storage_usage");
            if (storagePref != null) {
                long bytes = StorageUtil.getDownloadFolderSize(requireContext());
                storagePref.setSummary(TimeUtil.formatSize(bytes));
            }
        }
    }
}
