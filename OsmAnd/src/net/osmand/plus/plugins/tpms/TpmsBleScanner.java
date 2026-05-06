package net.osmand.plus.plugins.tpms;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanRecord;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.ParcelUuid;
import android.util.SparseArray;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;

import net.osmand.PlatformUtil;
import net.osmand.plus.OsmandApplication;

import org.apache.commons.logging.Log;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * BLE advertisement scanner for TPMS sensors.
 * Advertisement-only — no GATT connect. Sensors broadcast readings in manufacturer data.
 */
public class TpmsBleScanner {

	private static final Log LOG = PlatformUtil.getLog(TpmsBleScanner.class);

	public static final UUID TPMS_SERVICE_UUID = UUID.fromString("0000fbb0-0000-1000-8000-00805f9b34fb");
	public static final int BLE_PERMISSION_REQUEST_CODE = 5501;

	private final OsmandApplication app;
	private final TpmsSensorRegistry registry;
	private BluetoothLeScanner bleScanner;
	private boolean scanning;

	@Nullable
	private ScanListener listener;

	public interface ScanListener {
		void onSensorDiscovered(@NonNull TpmsSensorReading reading, int rssi, @NonNull byte[] rawData);
	}

	public TpmsBleScanner(@NonNull OsmandApplication app, @NonNull TpmsSensorRegistry registry) {
		this.app = app;
		this.registry = registry;
	}

	public void setScanListener(@Nullable ScanListener listener) {
		this.listener = listener;
	}

	public boolean isScanning() {
		return scanning;
	}

	public void startScan(@NonNull Activity activity) {
		if (scanning) return;

		if (!hasPermissions(activity)) {
			requestPermissions(activity);
			return;
		}

		BluetoothManager btManager = (BluetoothManager) app.getSystemService(Context.BLUETOOTH_SERVICE);
		if (btManager == null) return;
		BluetoothAdapter adapter = btManager.getAdapter();
		if (adapter == null || !adapter.isEnabled()) return;

		try {
			bleScanner = adapter.getBluetoothLeScanner();
		} catch (SecurityException e) {
			LOG.error("BLE scanner security exception", e);
			return;
		}
		if (bleScanner == null) return;

		ScanSettings scanSettings = new ScanSettings.Builder()
				.setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
				.setReportDelay(0)
				.build();

		// Scan without hardware filters — TPMS sensors may not always advertise
		// the service UUID in the advertisement packet. We filter in the callback
		// by checking manufacturer data length and optional name prefix.
		try {
			bleScanner.startScan(null, scanSettings, scanCallback);
			scanning = true;
			LOG.info("TPMS BLE scan started (unfiltered)");
		} catch (SecurityException e) {
			LOG.error("BLE scan start failed", e);
		}
	}

	public void stopScan() {
		if (!scanning || bleScanner == null) return;
		try {
			bleScanner.stopScan(scanCallback);
		} catch (SecurityException | IllegalStateException e) {
			LOG.error("BLE scan stop failed", e);
		}
		scanning = false;
		LOG.info("TPMS BLE scan stopped");
	}

	private int scanResultCount = 0;

	private final ScanCallback scanCallback = new ScanCallback() {
		@Override
		public void onScanResult(int callbackType, ScanResult result) {
			scanResultCount++;
			if (scanResultCount <= 5 || scanResultCount % 50 == 0) {
				ScanRecord rec = result.getScanRecord();
				String name = rec != null ? rec.getDeviceName() : "?";
				LOG.info("TPMS scan result #" + scanResultCount + ": " + name
						+ " " + result.getDevice().getAddress() + " rssi=" + result.getRssi());
			}
			processScanResult(result);
		}

		@Override
		public void onBatchScanResults(List<ScanResult> results) {
			for (ScanResult result : results) {
				processScanResult(result);
			}
		}

		@Override
		public void onScanFailed(int errorCode) {
			LOG.error("TPMS BLE scan failed with error code: " + errorCode);
			scanning = false;
		}
	};

	private void processScanResult(@NonNull ScanResult result) {
		ScanRecord record = result.getScanRecord();
		if (record == null) return;

		String deviceName = record.getDeviceName();
		boolean isTpmsCandidate = deviceName != null && deviceName.startsWith("TPMS");

		byte[] mfgData = extractManufacturerData(record);
		if (mfgData == null) {
			if (isTpmsCandidate) {
				LOG.info("TPMS candidate " + deviceName + " " + result.getDevice().getAddress()
						+ " rssi=" + result.getRssi() + " no mfg data");
			}
			return;
		}
		if (mfgData.length != TpmsAdvertisementDecoder.FRAME_LENGTH) {
			if (isTpmsCandidate) {
				LOG.info("TPMS candidate " + deviceName + " " + result.getDevice().getAddress()
						+ " mfg data length " + mfgData.length + " (expected " + TpmsAdvertisementDecoder.FRAME_LENGTH + ")"
						+ " raw=" + bytesToHex(mfgData));
			}
			return;
		}

		try {
			long now = System.currentTimeMillis();
			TpmsSensorReading reading = TpmsAdvertisementDecoder.decode(mfgData, now);
			registry.onReading(reading);
			LOG.info("TPMS reading: " + reading);

			ScanListener l = listener;
			if (l != null) {
				l.onSensorDiscovered(reading, result.getRssi(), mfgData);
			}
		} catch (IllegalArgumentException e) {
			LOG.debug("TPMS decode failed: " + e.getMessage());
		}
	}

	/**
	 * Extract manufacturer-specific data from the scan record.
	 * The manufacturer ID is part of the 18-byte frame, so we prepend it.
	 */
	@Nullable
	private byte[] extractManufacturerData(@NonNull ScanRecord record) {
		SparseArray<byte[]> mfgMap = record.getManufacturerSpecificData();
		if (mfgMap == null || mfgMap.size() == 0) return null;

		int key = mfgMap.keyAt(0);
		byte[] value = mfgMap.valueAt(0);
		if (value == null) return null;

		// Android strips the 2-byte manufacturer ID from the value;
		// reconstruct the full 18-byte frame by prepending it (LE).
		byte[] full = new byte[2 + value.length];
		full[0] = (byte) (key & 0xFF);
		full[1] = (byte) ((key >> 8) & 0xFF);
		System.arraycopy(value, 0, full, 2, value.length);
		return full;
	}

	@NonNull
	private static String bytesToHex(@NonNull byte[] bytes) {
		StringBuilder sb = new StringBuilder(bytes.length * 2);
		for (byte b : bytes) {
			sb.append(String.format("%02X", b & 0xFF));
		}
		return sb.toString();
	}

	private boolean hasPermissions(@NonNull Activity activity) {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
			return ActivityCompat.checkSelfPermission(activity, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
					&& ActivityCompat.checkSelfPermission(activity, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
		} else {
			return ActivityCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
		}
	}

	private void requestPermissions(@NonNull Activity activity) {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
			ActivityCompat.requestPermissions(activity,
					new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT},
					BLE_PERMISSION_REQUEST_CODE);
		} else {
			ActivityCompat.requestPermissions(activity,
					new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
					BLE_PERMISSION_REQUEST_CODE);
		}
	}
}
