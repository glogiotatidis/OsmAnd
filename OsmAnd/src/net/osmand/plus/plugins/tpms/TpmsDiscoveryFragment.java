package net.osmand.plus.plugins.tpms;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentManager;

import net.osmand.plus.R;
import net.osmand.plus.base.BaseOsmAndFragment;
import net.osmand.plus.plugins.PluginsHelper;
import net.osmand.plus.utils.AndroidUtils;

import java.util.Map;

/**
 * Discovery screen: shows all BLE TPMS sensors in range with decoded values,
 * raw payload, RSSI, and assignment controls.
 */
public class TpmsDiscoveryFragment extends BaseOsmAndFragment implements TpmsBleScanner.ScanListener {

	public static final String TAG = TpmsDiscoveryFragment.class.getSimpleName();

	private LinearLayout sensorListContainer;
	private TextView statusText;
	private final Handler uiHandler = new Handler(Looper.getMainLooper());
	private static final long REFRESH_INTERVAL_MS = 2000;

	public static void showInstance(@NonNull FragmentManager fm) {
		if (AndroidUtils.isFragmentCanBeAdded(fm, TAG)) {
			TpmsDiscoveryFragment fragment = new TpmsDiscoveryFragment();
			fm.beginTransaction()
					.replace(android.R.id.content, fragment, TAG)
					.addToBackStack(TAG)
					.commitAllowingStateLoss();
		}
	}

	@Nullable
	@Override
	public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
	                         @Nullable Bundle savedInstanceState) {
		updateNightMode();
		ScrollView scrollView = new ScrollView(requireContext());
		scrollView.setLayoutParams(new ViewGroup.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

		LinearLayout root = new LinearLayout(requireContext());
		root.setOrientation(LinearLayout.VERTICAL);
		int pad = dpToPx(16);
		root.setPadding(pad, pad, pad, pad);

		statusText = new TextView(requireContext());
		statusText.setTextSize(16);
		statusText.setText(R.string.tpms_scanning);
		root.addView(statusText);

		sensorListContainer = new LinearLayout(requireContext());
		sensorListContainer.setOrientation(LinearLayout.VERTICAL);
		root.addView(sensorListContainer);

		scrollView.addView(root);
		return scrollView;
	}

	@Override
	public void onResume() {
		super.onResume();
		TpmsPlugin plugin = getPlugin();
		if (plugin != null) {
			TpmsBleScanner scanner = plugin.getScanner();
			if (scanner != null) {
				scanner.setScanListener(this);
			}
		}
		uiHandler.post(refreshRunnable);
	}

	@Override
	public void onPause() {
		super.onPause();
		uiHandler.removeCallbacks(refreshRunnable);
		TpmsPlugin plugin = getPlugin();
		if (plugin != null) {
			TpmsBleScanner scanner = plugin.getScanner();
			if (scanner != null) {
				scanner.setScanListener(null);
			}
		}
	}

	private final Runnable refreshRunnable = new Runnable() {
		@Override
		public void run() {
			refreshSensorList();
			uiHandler.postDelayed(this, REFRESH_INTERVAL_MS);
		}
	};

	private void refreshSensorList() {
		TpmsPlugin plugin = getPlugin();
		if (plugin == null || sensorListContainer == null) return;

		TpmsSensorRegistry registry = plugin.getRegistry();
		Map<String, TpmsSensorReading> discovered = registry.getDiscovered();

		sensorListContainer.removeAllViews();

		if (discovered.isEmpty()) {
			statusText.setText(R.string.tpms_no_sensors_found);
			return;
		}

		statusText.setText(R.string.tpms_scanning);
		PressureUnit unit = plugin.getPressureUnit();

		for (Map.Entry<String, TpmsSensorReading> entry : discovered.entrySet()) {
			String sensorId = entry.getKey();
			TpmsSensorReading reading = entry.getValue();
			sensorListContainer.addView(buildSensorCard(sensorId, reading, unit, plugin, registry));
		}
	}

	@NonNull
	private View buildSensorCard(@NonNull String sensorId, @NonNull TpmsSensorReading reading,
	                             @NonNull PressureUnit unit, @NonNull TpmsPlugin plugin,
	                             @NonNull TpmsSensorRegistry registry) {
		LinearLayout card = new LinearLayout(requireContext());
		card.setOrientation(LinearLayout.VERTICAL);
		int pad = dpToPx(12);
		card.setPadding(pad, pad, pad, pad);

		LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		cardParams.setMargins(0, dpToPx(8), 0, 0);
		card.setLayoutParams(cardParams);
		card.setBackgroundColor(0x10808080);

		TextView idText = new TextView(requireContext());
		idText.setTextSize(14);
		idText.setText("ID: " + sensorId);
		card.addView(idText);

		TextView valuesText = new TextView(requireContext());
		valuesText.setTextSize(13);
		String pressureStr = unit.format(reading.getPressurePa());
		String tempStr = String.format("%.1f\u00B0C", reading.getTemperatureCelsius());
		long ageSec = (System.currentTimeMillis() - reading.getTimestampMs()) / 1000;
		valuesText.setText(String.format("%s  |  %s  |  Bat: %d%%  |  Age: %ds",
				pressureStr, tempStr, reading.getBatteryPercent(), ageSec));
		card.addView(valuesText);

		String frontAssigned = registry.getAssignedSensorId(TirePosition.FRONT);
		String rearAssigned = registry.getAssignedSensorId(TirePosition.REAR);

		LinearLayout buttonRow = new LinearLayout(requireContext());
		buttonRow.setOrientation(LinearLayout.HORIZONTAL);

		if (sensorId.equals(frontAssigned)) {
			TextView assigned = new TextView(requireContext());
			assigned.setText(R.string.tpms_assigned_front);
			assigned.setTextSize(13);
			buttonRow.addView(assigned);

			Button unassign = new Button(requireContext());
			unassign.setText(R.string.tpms_unassign);
			unassign.setOnClickListener(v -> {
				plugin.unassignSensor(TirePosition.FRONT);
				refreshSensorList();
			});
			buttonRow.addView(unassign);
		} else if (sensorId.equals(rearAssigned)) {
			TextView assigned = new TextView(requireContext());
			assigned.setText(R.string.tpms_assigned_rear);
			assigned.setTextSize(13);
			buttonRow.addView(assigned);

			Button unassign = new Button(requireContext());
			unassign.setText(R.string.tpms_unassign);
			unassign.setOnClickListener(v -> {
				plugin.unassignSensor(TirePosition.REAR);
				refreshSensorList();
			});
			buttonRow.addView(unassign);
		} else {
			Button assignFront = new Button(requireContext());
			assignFront.setText(R.string.tpms_assign_front);
			assignFront.setOnClickListener(v -> {
				plugin.assignSensor(TirePosition.FRONT, sensorId);
				refreshSensorList();
			});
			buttonRow.addView(assignFront);

			Button assignRear = new Button(requireContext());
			assignRear.setText(R.string.tpms_assign_rear);
			assignRear.setOnClickListener(v -> {
				plugin.assignSensor(TirePosition.REAR, sensorId);
				refreshSensorList();
			});
			buttonRow.addView(assignRear);
		}

		card.addView(buttonRow);
		return card;
	}

	@Override
	public void onSensorDiscovered(@NonNull TpmsSensorReading reading, int rssi, @NonNull byte[] rawData) {
		// UI refresh happens on timer
	}

	@Nullable
	private TpmsPlugin getPlugin() {
		return PluginsHelper.getActivePlugin(TpmsPlugin.class);
	}

	private int dpToPx(int dp) {
		return (int) (dp * requireContext().getResources().getDisplayMetrics().density);
	}
}
