package net.osmand.plus.plugins.tpms;

import android.app.AlertDialog;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentManager;

import net.osmand.plus.R;
import net.osmand.plus.base.BaseOsmAndFragment;
import net.osmand.plus.plugins.PluginsHelper;
import net.osmand.plus.utils.AndroidUtils;

import java.util.Map;

public class TpmsSettingsFragment extends BaseOsmAndFragment implements TpmsBleScanner.ScanListener {

	public static final String TAG = TpmsSettingsFragment.class.getSimpleName();

	private LinearLayout sensorListContainer;
	private TextView sensorStatusText;
	private TextView frontThresholdValue;
	private TextView rearThresholdValue;
	private TextView staleTimeoutValue;
	private TextView pressureUnitValue;
	private TextView frontAssignmentText;
	private TextView rearAssignmentText;

	private final Handler uiHandler = new Handler(Looper.getMainLooper());
	private static final long REFRESH_INTERVAL_MS = 2000;

	public static void showInstance(@NonNull FragmentManager fm) {
		if (AndroidUtils.isFragmentCanBeAdded(fm, TAG)) {
			TpmsSettingsFragment fragment = new TpmsSettingsFragment();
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
		scrollView.setBackgroundColor(nightMode ? 0xFF1A1A2E : 0xFFF5F5F5);

		LinearLayout root = new LinearLayout(requireContext());
		root.setOrientation(LinearLayout.VERTICAL);
		int pad = dpToPx(16);
		root.setPadding(pad, pad, pad, pad);

		buildToolbar(root);
		buildAssignmentSection(root);
		buildDisplaySection(root);
		buildWarningSection(root);
		buildAlertSection(root);
		buildDiscoverySection(root);

		scrollView.addView(root);
		return scrollView;
	}

	private void buildToolbar(@NonNull LinearLayout root) {
		TextView title = new TextView(requireContext());
		title.setText(R.string.tpms_settings);
		title.setTextSize(20);
		title.setTypeface(null, Typeface.BOLD);
		title.setTextColor(nightMode ? 0xFFE0E0E0 : 0xFF333333);
		LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		titleParams.setMargins(0, 0, 0, dpToPx(16));
		title.setLayoutParams(titleParams);
		root.addView(title);
	}

	private void buildAssignmentSection(@NonNull LinearLayout root) {
		root.addView(createSectionHeader(getString(R.string.tpms_section_sensors)));

		TpmsPlugin plugin = getPlugin();

		LinearLayout frontRow = createSettingRow(getString(R.string.tpms_front_tire), "");
		frontAssignmentText = (TextView) frontRow.getChildAt(1);
		updateAssignmentText(frontAssignmentText, TirePosition.FRONT, plugin);
		root.addView(frontRow);

		LinearLayout rearRow = createSettingRow(getString(R.string.tpms_rear_tire), "");
		rearAssignmentText = (TextView) rearRow.getChildAt(1);
		updateAssignmentText(rearAssignmentText, TirePosition.REAR, plugin);
		root.addView(rearRow);
	}

	private void updateAssignmentText(@NonNull TextView tv, @NonNull TirePosition pos,
	                                  @Nullable TpmsPlugin plugin) {
		if (plugin == null) {
			tv.setText(R.string.tpms_not_assigned);
			return;
		}
		String sensorId = plugin.getRegistry().getAssignedSensorId(pos);
		if (sensorId == null || sensorId.isEmpty()) {
			tv.setText(R.string.tpms_not_assigned);
		} else {
			TpmsSensorReading reading = plugin.getRegistry().getLatestReading(pos);
			if (reading != null) {
				PressureUnit unit = plugin.getPressureUnit();
				tv.setText(String.format("%s  \u2014  %s, %.0f\u00B0C",
						sensorId, unit.format(reading.getPressurePa()), reading.getTemperatureCelsius()));
			} else {
				tv.setText(sensorId);
			}
		}
	}

	private void buildDisplaySection(@NonNull LinearLayout root) {
		root.addView(createSectionHeader(getString(R.string.tpms_section_display)));

		TpmsPlugin plugin = getPlugin();
		PressureUnit currentUnit = plugin != null ? plugin.getPressureUnit() : PressureUnit.PSI;

		LinearLayout unitRow = createSettingRow(getString(R.string.tpms_pressure_unit), currentUnit.getLabel());
		pressureUnitValue = (TextView) unitRow.getChildAt(1);
		unitRow.setOnClickListener(v -> showPressureUnitDialog());
		root.addView(unitRow);

		boolean showTemp = plugin != null && plugin.isShowTemperature();
		root.addView(createToggleRow(
				getString(R.string.tpms_show_temperature),
				getString(R.string.tpms_show_temperature_desc),
				showTemp,
				(buttonView, isChecked) -> {
					TpmsPlugin p = getPlugin();
					if (p != null) p.TPMS_SHOW_TEMPERATURE.set(isChecked);
				}));
	}

	private void buildWarningSection(@NonNull LinearLayout root) {
		root.addView(createSectionHeader(getString(R.string.tpms_section_warnings)));

		TpmsPlugin plugin = getPlugin();
		PressureUnit unit = plugin != null ? plugin.getPressureUnit() : PressureUnit.PSI;

		String frontThreshStr = formatThreshold(
				plugin != null ? plugin.getFrontThresholdPa() : null, unit);
		LinearLayout frontRow = createSettingRow(getString(R.string.tpms_front_threshold), frontThreshStr);
		frontThresholdValue = (TextView) frontRow.getChildAt(1);
		frontRow.setOnClickListener(v -> showThresholdDialog(TirePosition.FRONT));
		root.addView(frontRow);

		String rearThreshStr = formatThreshold(
				plugin != null ? plugin.getRearThresholdPa() : null, unit);
		LinearLayout rearRow = createSettingRow(getString(R.string.tpms_rear_threshold), rearThreshStr);
		rearThresholdValue = (TextView) rearRow.getChildAt(1);
		rearRow.setOnClickListener(v -> showThresholdDialog(TirePosition.REAR));
		root.addView(rearRow);

		long staleMs = plugin != null ? plugin.getStaleTimeoutMs() : TpmsSettings.DEFAULT_STALE_TIMEOUT_MS;
		String staleStr = String.format(getString(R.string.tpms_seconds_suffix), staleMs / 1000);
		LinearLayout staleRow = createSettingRow(getString(R.string.tpms_stale_timeout), staleStr);
		staleTimeoutValue = (TextView) staleRow.getChildAt(1);
		staleRow.setOnClickListener(v -> showStaleTimeoutDialog());
		root.addView(staleRow);
	}

	private void buildAlertSection(@NonNull LinearLayout root) {
		root.addView(createSectionHeader(getString(R.string.tpms_section_alerts)));

		TpmsPlugin plugin = getPlugin();
		boolean redText = plugin != null && plugin.isRedTextEnabled();
		boolean voiceAlert = plugin != null && plugin.isVoiceAlertEnabled();

		root.addView(createToggleRow(
				getString(R.string.tpms_red_text),
				getString(R.string.tpms_red_text_desc),
				redText,
				(buttonView, isChecked) -> {
					TpmsPlugin p = getPlugin();
					if (p != null) p.TPMS_RED_TEXT_ENABLED.set(isChecked);
				}));

		root.addView(createToggleRow(
				getString(R.string.tpms_voice_alert),
				getString(R.string.tpms_voice_alert_desc),
				voiceAlert,
				(buttonView, isChecked) -> {
					TpmsPlugin p = getPlugin();
					if (p != null) p.TPMS_VOICE_ALERT_ENABLED.set(isChecked);
				}));

		boolean lowBatYellow = plugin != null && plugin.isLowBatteryYellowEnabled();
		root.addView(createToggleRow(
				getString(R.string.tpms_low_battery_yellow),
				getString(R.string.tpms_low_battery_yellow_desc),
				lowBatYellow,
				(buttonView, isChecked) -> {
					TpmsPlugin p = getPlugin();
					if (p != null) p.TPMS_LOW_BATTERY_YELLOW.set(isChecked);
				}));
	}

	private void buildDiscoverySection(@NonNull LinearLayout root) {
		root.addView(createSectionHeader(getString(R.string.tpms_discovery)));

		sensorStatusText = new TextView(requireContext());
		sensorStatusText.setTextSize(13);
		sensorStatusText.setTextColor(nightMode ? 0xFFAAAAAA : 0xFF666666);
		sensorStatusText.setText(R.string.tpms_scanning);
		LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		statusParams.setMargins(0, dpToPx(4), 0, dpToPx(8));
		sensorStatusText.setLayoutParams(statusParams);
		root.addView(sensorStatusText);

		sensorListContainer = new LinearLayout(requireContext());
		sensorListContainer.setOrientation(LinearLayout.VERTICAL);
		root.addView(sensorListContainer);
	}

	@NonNull
	private TextView createSectionHeader(@NonNull String text) {
		TextView header = new TextView(requireContext());
		header.setText(text);
		header.setTextSize(14);
		header.setTypeface(null, Typeface.BOLD);
		header.setTextColor(nightMode ? 0xFF6C9BFF : 0xFF1976D2);
		LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		params.setMargins(0, dpToPx(20), 0, dpToPx(8));
		header.setLayoutParams(params);
		return header;
	}

	@NonNull
	private LinearLayout createSettingRow(@NonNull String label, @NonNull String value) {
		LinearLayout row = new LinearLayout(requireContext());
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		int pad = dpToPx(12);
		row.setPadding(pad, pad, pad, pad);
		row.setBackgroundColor(nightMode ? 0xFF2A2A3E : 0xFFFFFFFF);

		LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		rowParams.setMargins(0, dpToPx(2), 0, 0);
		row.setLayoutParams(rowParams);

		TextView labelTv = new TextView(requireContext());
		labelTv.setText(label);
		labelTv.setTextSize(15);
		labelTv.setTextColor(nightMode ? 0xFFE0E0E0 : 0xFF333333);
		labelTv.setLayoutParams(new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

		TextView valueTv = new TextView(requireContext());
		valueTv.setText(value);
		valueTv.setTextSize(15);
		valueTv.setTextColor(nightMode ? 0xFF9E9E9E : 0xFF666666);
		valueTv.setGravity(Gravity.END);

		row.addView(labelTv);
		row.addView(valueTv);
		return row;
	}

	@NonNull
	private LinearLayout createToggleRow(@NonNull String label, @NonNull String description,
	                                     boolean checked,
	                                     @NonNull CompoundButton.OnCheckedChangeListener listener) {
		LinearLayout row = new LinearLayout(requireContext());
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		int pad = dpToPx(12);
		row.setPadding(pad, pad, pad, pad);
		row.setBackgroundColor(nightMode ? 0xFF2A2A3E : 0xFFFFFFFF);

		LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		rowParams.setMargins(0, dpToPx(2), 0, 0);
		row.setLayoutParams(rowParams);

		LinearLayout textColumn = new LinearLayout(requireContext());
		textColumn.setOrientation(LinearLayout.VERTICAL);
		textColumn.setLayoutParams(new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

		TextView labelTv = new TextView(requireContext());
		labelTv.setText(label);
		labelTv.setTextSize(15);
		labelTv.setTextColor(nightMode ? 0xFFE0E0E0 : 0xFF333333);
		textColumn.addView(labelTv);

		TextView descTv = new TextView(requireContext());
		descTv.setText(description);
		descTv.setTextSize(12);
		descTv.setTextColor(nightMode ? 0xFF9E9E9E : 0xFF888888);
		textColumn.addView(descTv);

		row.addView(textColumn);

		Switch toggle = new Switch(requireContext());
		toggle.setChecked(checked);
		toggle.setOnCheckedChangeListener(listener);
		row.addView(toggle);

		return row;
	}

	private void showPressureUnitDialog() {
		TpmsPlugin plugin = getPlugin();
		if (plugin == null) return;

		PressureUnit current = plugin.getPressureUnit();
		PressureUnit[] units = PressureUnit.values();
		String[] labels = new String[units.length];
		int checkedIndex = 0;
		for (int i = 0; i < units.length; i++) {
			labels[i] = units[i].getLabel();
			if (units[i] == current) checkedIndex = i;
		}

		new AlertDialog.Builder(requireContext())
				.setTitle(R.string.tpms_pressure_unit)
				.setSingleChoiceItems(labels, checkedIndex, (dialog, which) -> {
					plugin.setPressureUnit(units[which]);
					pressureUnitValue.setText(units[which].getLabel());
					refreshThresholdDisplays(plugin);
					dialog.dismiss();
				})
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	private void showThresholdDialog(@NonNull TirePosition position) {
		TpmsPlugin plugin = getPlugin();
		if (plugin == null) return;

		PressureUnit unit = plugin.getPressureUnit();
		Integer currentPa = position == TirePosition.FRONT
				? plugin.getFrontThresholdPa() : plugin.getRearThresholdPa();

		EditText input = new EditText(requireContext());
		input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
		if (currentPa != null && currentPa > 0) {
			input.setText(String.format("%.1f", unit.fromPa(currentPa)));
		}
		input.setHint("0");

		String title = (position == TirePosition.FRONT
				? getString(R.string.tpms_front_threshold)
				: getString(R.string.tpms_rear_threshold))
				+ " (" + unit.getLabel() + ")";

		new AlertDialog.Builder(requireContext())
				.setTitle(title)
				.setMessage(R.string.tpms_threshold_desc)
				.setView(input)
				.setPositiveButton(android.R.string.ok, (dialog, which) -> {
					String text = input.getText().toString().trim();
					double val = 0;
					try { val = Double.parseDouble(text); } catch (NumberFormatException ignored) {}
					int pa = val > 0 ? unit.toPa(val) : 0;
					if (position == TirePosition.FRONT) {
						plugin.TPMS_FRONT_THRESHOLD_PA.set(pa);
					} else {
						plugin.TPMS_REAR_THRESHOLD_PA.set(pa);
					}
					refreshThresholdDisplays(plugin);
				})
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	private void showStaleTimeoutDialog() {
		TpmsPlugin plugin = getPlugin();
		if (plugin == null) return;

		EditText input = new EditText(requireContext());
		input.setInputType(InputType.TYPE_CLASS_NUMBER);
		input.setText(String.valueOf(plugin.getStaleTimeoutMs() / 1000));

		new AlertDialog.Builder(requireContext())
				.setTitle(R.string.tpms_stale_timeout)
				.setMessage(R.string.tpms_stale_timeout_desc)
				.setView(input)
				.setPositiveButton(android.R.string.ok, (dialog, which) -> {
					String text = input.getText().toString().trim();
					long seconds = TpmsSettings.DEFAULT_STALE_TIMEOUT_MS / 1000;
					try { seconds = Long.parseLong(text); } catch (NumberFormatException ignored) {}
					if (seconds < 5) seconds = 5;
					plugin.TPMS_STALE_TIMEOUT_MS.set(seconds * 1000);
					staleTimeoutValue.setText(String.format(
							getString(R.string.tpms_seconds_suffix), seconds));
				})
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	private void refreshThresholdDisplays(@NonNull TpmsPlugin plugin) {
		PressureUnit unit = plugin.getPressureUnit();
		frontThresholdValue.setText(formatThreshold(plugin.getFrontThresholdPa(), unit));
		rearThresholdValue.setText(formatThreshold(plugin.getRearThresholdPa(), unit));
	}

	@NonNull
	private String formatThreshold(@Nullable Integer pa, @NonNull PressureUnit unit) {
		if (pa == null || pa <= 0) return getString(R.string.tpms_no_data);
		return unit.format(pa);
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

		if (frontAssignmentText != null) {
			updateAssignmentText(frontAssignmentText, TirePosition.FRONT, plugin);
		}
		if (rearAssignmentText != null) {
			updateAssignmentText(rearAssignmentText, TirePosition.REAR, plugin);
		}

		TpmsSensorRegistry registry = plugin.getRegistry();
		Map<String, TpmsSensorReading> discovered = registry.getDiscovered();

		sensorListContainer.removeAllViews();

		if (discovered.isEmpty()) {
			sensorStatusText.setText(R.string.tpms_no_sensors_found);
			return;
		}

		sensorStatusText.setText(getString(R.string.tpms_scanning));
		PressureUnit unit = plugin.getPressureUnit();

		for (Map.Entry<String, TpmsSensorReading> entry : discovered.entrySet()) {
			sensorListContainer.addView(
					buildSensorCard(entry.getKey(), entry.getValue(), unit, plugin, registry));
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
		card.setBackgroundColor(nightMode ? 0xFF2A2A3E : 0xFFFFFFFF);

		LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		cardParams.setMargins(0, dpToPx(4), 0, 0);
		card.setLayoutParams(cardParams);

		TextView idText = new TextView(requireContext());
		idText.setTextSize(14);
		idText.setTypeface(null, Typeface.BOLD);
		idText.setTextColor(nightMode ? 0xFFE0E0E0 : 0xFF333333);
		idText.setText(sensorId);
		card.addView(idText);

		TextView valuesText = new TextView(requireContext());
		valuesText.setTextSize(13);
		valuesText.setTextColor(nightMode ? 0xFFAAAAAA : 0xFF666666);
		String pressureStr = unit.format(reading.getPressurePa());
		String tempStr = String.format("%.1f\u00B0C", reading.getTemperatureCelsius());
		long ageSec = (System.currentTimeMillis() - reading.getTimestampMs()) / 1000;
		valuesText.setText(String.format("%s  |  %s  |  Bat: %d%%  |  %ds ago",
				pressureStr, tempStr, reading.getBatteryPercent(), ageSec));
		card.addView(valuesText);

		String frontAssigned = registry.getAssignedSensorId(TirePosition.FRONT);
		String rearAssigned = registry.getAssignedSensorId(TirePosition.REAR);

		LinearLayout buttonRow = new LinearLayout(requireContext());
		buttonRow.setOrientation(LinearLayout.HORIZONTAL);
		LinearLayout.LayoutParams btnRowParams = new LinearLayout.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		btnRowParams.setMargins(0, dpToPx(6), 0, 0);
		buttonRow.setLayoutParams(btnRowParams);

		if (sensorId.equals(frontAssigned)) {
			addAssignmentLabel(buttonRow, getString(R.string.tpms_assigned_front));
			addActionButton(buttonRow, getString(R.string.tpms_unassign), v -> {
				plugin.unassignSensor(TirePosition.FRONT);
				refreshSensorList();
			});
		} else if (sensorId.equals(rearAssigned)) {
			addAssignmentLabel(buttonRow, getString(R.string.tpms_assigned_rear));
			addActionButton(buttonRow, getString(R.string.tpms_unassign), v -> {
				plugin.unassignSensor(TirePosition.REAR);
				refreshSensorList();
			});
		} else {
			addActionButton(buttonRow, getString(R.string.tpms_assign_front), v -> {
				plugin.assignSensor(TirePosition.FRONT, sensorId);
				refreshSensorList();
			});
			addActionButton(buttonRow, getString(R.string.tpms_assign_rear), v -> {
				plugin.assignSensor(TirePosition.REAR, sensorId);
				refreshSensorList();
			});
		}

		card.addView(buttonRow);
		return card;
	}

	private void addAssignmentLabel(@NonNull LinearLayout row, @NonNull String text) {
		TextView tv = new TextView(requireContext());
		tv.setText(text);
		tv.setTextSize(13);
		tv.setTextColor(nightMode ? 0xFF81C784 : 0xFF388E3C);
		tv.setTypeface(null, Typeface.BOLD);
		tv.setGravity(Gravity.CENTER_VERTICAL);
		LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
				0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
		tv.setLayoutParams(params);
		row.addView(tv);
	}

	private void addActionButton(@NonNull LinearLayout row, @NonNull String text,
	                             @NonNull View.OnClickListener listener) {
		Button btn = new Button(requireContext());
		btn.setText(text);
		btn.setTextSize(12);
		btn.setAllCaps(false);
		btn.setOnClickListener(listener);
		LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
				ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		params.setMargins(dpToPx(4), 0, 0, 0);
		btn.setLayoutParams(params);
		row.addView(btn);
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
