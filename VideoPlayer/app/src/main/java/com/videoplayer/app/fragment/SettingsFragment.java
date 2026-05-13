package com.videoplayer.app.fragment;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.SwitchPreferenceCompat;

import com.videoplayer.app.R;
import com.videoplayer.app.util.PreferenceUtil;
import com.videoplayer.app.util.StorageUtil;
import com.videoplayer.app.util.TimeUtil;

/**
 * Settings tab — hosts PreferenceFragmentCompat in a NovaPlex-styled container.
 */
public class SettingsFragment extends Fragment {

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (savedInstanceState == null) {
            getChildFragmentManager()
                    .beginTransaction()
                    .replace(R.id.pref_container, new PrefsFragment())
                    .commit();
        }
    }

    /** Inner preference fragment for the actual settings UI. */
    public static class PrefsFragment extends PreferenceFragmentCompat {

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
            SwitchPreferenceCompat bgSwitch = findPreference("background_playback");
            if (bgSwitch != null) {
                bgSwitch.setChecked(PreferenceUtil.isBackgroundPlaybackEnabled(requireContext()));
                bgSwitch.setOnPreferenceChangeListener((p, v) -> {
                    PreferenceUtil.setBackgroundPlayback(requireContext(), (Boolean) v);
                    return true;
                });
            }
            ListPreference decoderPref = findPreference("decoder");
            if (decoderPref != null) {
                decoderPref.setValue(PreferenceUtil.getDecoder(requireContext()));
                decoderPref.setOnPreferenceChangeListener((p, v) -> {
                    PreferenceUtil.setDecoder(requireContext(), (String) v);
                    return true;
                });
            }
            Preference dlLoc = findPreference("download_location");
            if (dlLoc != null) {
                String cur = PreferenceUtil.getDownloadPath(requireContext());
                dlLoc.setSummary(cur.isEmpty()
                        ? StorageUtil.getDefaultDownloadDir(requireContext()).getAbsolutePath()
                        : cur);
                dlLoc.setOnPreferenceClickListener(p -> { dirPickerLauncher.launch(null); return true; });
            }
            Preference storePref = findPreference("storage_usage");
            if (storePref != null) {
                long bytes = StorageUtil.getDownloadFolderSize(requireContext());
                storePref.setSummary(TimeUtil.formatSize(bytes));
            }
        }
    }
}
