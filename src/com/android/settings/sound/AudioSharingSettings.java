/*
 * Copyright (C) 2026 The Android Open Source Project
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.settings.sound;

import android.app.AlertDialog;
import android.app.settings.SettingsEnums;
import android.bluetooth.BluetoothDevice;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settings.bluetooth.Utils;
import com.android.settings.dashboard.DashboardFragment;
import com.android.settingslib.bluetooth.A2dpProfile;
import com.android.settingslib.bluetooth.CachedBluetoothDevice;
import com.android.settingslib.bluetooth.LocalBluetoothManager;

import java.util.ArrayList;
import java.util.List;

/** Controls Bluetooth receiver sharing and Bluetooth-plus-wired audio output. */
public class AudioSharingSettings extends DashboardFragment {
    private static final String TAG = "AudioSharingSettings";
    private static final String ACTION_AUDIO_SHARING_REQUEST =
            "com.android.bluetooth.action.REQUEST_AUDIO_SHARING";

    private LocalBluetoothManager mBluetoothManager;

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.SOUND;
    }

    @Override
    protected String getLogTag() {
        return TAG;
    }

    @Override
    protected int getPreferenceScreenResId() {
        return R.xml.audio_sharing_settings;
    }

    @Override
    public void onCreatePreferences(Bundle state, String rootKey) {
        super.onCreatePreferences(state, rootKey);
        mBluetoothManager = Utils.getLocalBtManager(requireContext());
        Preference picker = findPreference("audio_sharing_dual_a2dp");
        picker.setOnPreferenceClickListener(
                preference -> {
                    showDualA2dpSharingDialog();
                    return true;
                });
    }

    private void showDualA2dpSharingDialog() {
        A2dpProfile profile =
                mBluetoothManager == null
                        ? null
                        : mBluetoothManager.getProfileManager().getA2dpProfile();
        List<BluetoothDevice> devices = new ArrayList<>();
        if (profile != null) {
            for (CachedBluetoothDevice cachedDevice :
                    mBluetoothManager.getCachedDeviceManager().getCachedDevicesCopy()) {
                if (cachedDevice.getBondState() == BluetoothDevice.BOND_BONDED
                        && cachedDevice.getProfiles().contains(profile)) {
                    devices.add(cachedDevice.getDevice());
                }
            }
        }
        if (devices.size() < 2) {
            new AlertDialog.Builder(requireContext())
                    .setTitle(R.string.audio_output_dual_a2dp_title)
                    .setMessage(R.string.audio_output_dual_a2dp_need_two)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }

        String[] names = new String[devices.size()];
        boolean[] checked = new boolean[devices.size()];
        for (int i = 0; i < devices.size(); i++) {
            BluetoothDevice device = devices.get(i);
            CachedBluetoothDevice cached =
                    mBluetoothManager.getCachedDeviceManager().findDevice(device);
            String name = cached == null ? device.getName() : cached.getName();
            names[i] = name == null || name.isEmpty() ? device.getAddress() : name;
            checked[i] = devices.size() == 2;
        }

        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.audio_output_dual_a2dp_title)
                .setMultiChoiceItems(names, checked, (dialog, which, selected) ->
                        checked[which] = selected)
                .setPositiveButton(
                        R.string.audio_output_dual_a2dp_start,
                        (dialog, which) -> {
                            ArrayList<BluetoothDevice> selected = new ArrayList<>();
                            for (int i = 0; i < devices.size(); i++) {
                                if (checked[i]) selected.add(devices.get(i));
                            }
                            if (selected.size() != 2) {
                                Toast.makeText(
                                                requireContext(),
                                                R.string.audio_output_dual_a2dp_select_two,
                                                Toast.LENGTH_LONG)
                                        .show();
                                return;
                            }
                            sendDualA2dpSharingRequest(selected);
                        })
                .setNeutralButton(
                        R.string.audio_output_dual_a2dp_stop,
                        (dialog, which) -> sendDualA2dpSharingRequest(new ArrayList<>()))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void sendDualA2dpSharingRequest(List<BluetoothDevice> devices) {
        ArrayList<String> addresses = new ArrayList<>();
        for (BluetoothDevice device : devices) addresses.add(device.getAddress());
        Intent request =
                new Intent(ACTION_AUDIO_SHARING_REQUEST)
                        .setPackage("com.android.bluetooth")
                        .putStringArrayListExtra("devices", addresses);
        try {
            requireContext()
                    .sendBroadcast(request, android.Manifest.permission.BLUETOOTH_PRIVILEGED);
            Toast.makeText(
                            requireContext(),
                            R.string.audio_output_dual_a2dp_request_sent,
                            Toast.LENGTH_SHORT)
                    .show();
        } catch (SecurityException e) {
            Log.w(TAG, "Not allowed to request Bluetooth audio sharing", e);
        }
    }
}
