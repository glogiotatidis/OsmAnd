package net.osmand.plus.plugins.tpms;

import static net.osmand.aidlapi.OsmAndCustomizationConstants.PLUGIN_TPMS;

import android.app.Activity;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import net.osmand.PlatformUtil;
import net.osmand.plus.OsmandApplication;
import net.osmand.plus.R;
import net.osmand.plus.activities.MapActivity;
import net.osmand.plus.plugins.OsmandPlugin;
import net.osmand.plus.settings.backend.ApplicationMode;
import net.osmand.plus.settings.backend.preferences.CommonPreference;
import net.osmand.plus.settings.enums.ScreenLayoutMode;
import net.osmand.plus.settings.fragments.SettingsScreenType;
import net.osmand.plus.views.mapwidgets.MapWidgetInfo;
import net.osmand.plus.views.mapwidgets.WidgetInfoCreator;
import net.osmand.plus.views.mapwidgets.WidgetType;
import net.osmand.plus.views.mapwidgets.WidgetsPanel;
import net.osmand.plus.views.mapwidgets.widgets.MapWidget;

import org.apache.commons.logging.Log;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class TpmsPlugin extends OsmandPlugin {

	private static final Log LOG = PlatformUtil.getLog(TpmsPlugin.class);

	public static final String TPMS_PREFIX = "tpms_";
	private static final long VOICE_COOLDOWN_MS = 60_000;

	private final TpmsSensorRegistry registry;
	private TpmsBleScanner scanner;

	private TextToSpeech tts;
	private boolean ttsReady;
	private final Handler handler = new Handler(Looper.getMainLooper());
	private final Map<TirePosition, Set<TpmsWarning>> lastAnnouncedWarnings = new EnumMap<>(TirePosition.class);
	private final Map<TirePosition, Long> lastAnnouncedTime = new EnumMap<>(TirePosition.class);

	public final CommonPreference<String> TPMS_PRESSURE_UNIT;
	public final CommonPreference<Integer> TPMS_FRONT_THRESHOLD_PA;
	public final CommonPreference<Integer> TPMS_REAR_THRESHOLD_PA;
	public final CommonPreference<Long> TPMS_STALE_TIMEOUT_MS;
	public final CommonPreference<String> TPMS_FRONT_SENSOR_ID;
	public final CommonPreference<String> TPMS_REAR_SENSOR_ID;
	public final CommonPreference<Boolean> TPMS_RED_TEXT_ENABLED;
	public final CommonPreference<Boolean> TPMS_VOICE_ALERT_ENABLED;
	public final CommonPreference<Boolean> TPMS_SHOW_TEMPERATURE;
	public final CommonPreference<Boolean> TPMS_LOW_BATTERY_YELLOW;

	public TpmsPlugin(@NonNull OsmandApplication app) {
		super(app);
		registry = new TpmsSensorRegistry();

		TPMS_PRESSURE_UNIT = registerStringPreference(TPMS_PREFIX + "pressure_unit", PressureUnit.PSI.name())
				.makeGlobal().makeShared();
		TPMS_FRONT_THRESHOLD_PA = registerIntPreference(TPMS_PREFIX + "front_threshold_pa", 0)
				.makeGlobal().makeShared();
		TPMS_REAR_THRESHOLD_PA = registerIntPreference(TPMS_PREFIX + "rear_threshold_pa", 0)
				.makeGlobal().makeShared();
		TPMS_STALE_TIMEOUT_MS = registerLongPreference(TPMS_PREFIX + "stale_timeout_ms", TpmsSettings.DEFAULT_STALE_TIMEOUT_MS)
				.makeGlobal().makeShared();
		TPMS_FRONT_SENSOR_ID = registerStringPreference(TPMS_PREFIX + "front_sensor_id", "")
				.makeGlobal().makeShared();
		TPMS_REAR_SENSOR_ID = registerStringPreference(TPMS_PREFIX + "rear_sensor_id", "")
				.makeGlobal().makeShared();
		TPMS_RED_TEXT_ENABLED = registerBooleanPreference(TPMS_PREFIX + "red_text_enabled", true)
				.makeGlobal().makeShared();
		TPMS_VOICE_ALERT_ENABLED = registerBooleanPreference(TPMS_PREFIX + "voice_alert_enabled", true)
				.makeGlobal().makeShared();
		TPMS_SHOW_TEMPERATURE = registerBooleanPreference(TPMS_PREFIX + "show_temperature", true)
				.makeGlobal().makeShared();
		TPMS_LOW_BATTERY_YELLOW = registerBooleanPreference(TPMS_PREFIX + "low_battery_yellow", true)
				.makeGlobal().makeShared();
	}

	@Override
	public String getId() {
		return PLUGIN_TPMS;
	}

	@Override
	public String getName() {
		return app.getString(R.string.tpms_plugin_name);
	}

	@Override
	public CharSequence getDescription(boolean linksEnabled) {
		return app.getString(R.string.tpms_plugin_description);
	}

	@Override
	public int getLogoResourceId() {
		return R.drawable.ic_action_external_sensor;
	}

	@Override
	public Drawable getAssetResourceImage() {
		return app.getUIUtilities().getIcon(R.drawable.tpms_plugin_image);
	}

	@Override
	public boolean init(@NonNull OsmandApplication app, @Nullable Activity activity) {
		return true;
	}

	@Override
	public void disable(@NonNull OsmandApplication app) {
		super.disable(app);
		stopScanning();
		shutdownTts();
	}

	@Override
	public void mapActivityCreate(@NonNull MapActivity activity) {
		restoreAssignments();
		startScanning(activity);
		initTts();
	}

	@Override
	public void mapActivityResume(@NonNull MapActivity activity) {
		startScanning(activity);
	}

	@Override
	public void mapActivityPause(@NonNull MapActivity activity) {
		stopScanning();
	}

	@Override
	public void mapActivityDestroy(@NonNull MapActivity activity) {
		stopScanning();
		shutdownTts();
	}

	@Override
	public void createWidgets(@NonNull MapActivity mapActivity, @NonNull List<MapWidgetInfo> widgetsInfos,
	                          @NonNull ApplicationMode appMode, @Nullable ScreenLayoutMode layoutMode) {
		WidgetInfoCreator creator = new WidgetInfoCreator(app, appMode, layoutMode);

		MapWidget frontWidget = new TpmsTextWidget(mapActivity, TirePosition.FRONT, this);
		widgetsInfos.add(creator.createWidgetInfo(frontWidget));

		MapWidget rearWidget = new TpmsTextWidget(mapActivity, TirePosition.REAR, this);
		widgetsInfos.add(creator.createWidgetInfo(rearWidget));

		MapWidget warningWidget = new TpmsWarningWidget(mapActivity, this);
		widgetsInfos.add(creator.createWidgetInfo(warningWidget));
	}

	@Override
	protected MapWidget createMapWidgetForParams(@NonNull MapActivity mapActivity, @NonNull WidgetType widgetType,
	                                             @Nullable String customId, @Nullable WidgetsPanel widgetsPanel) {
		switch (widgetType) {
			case TPMS_FRONT:
				return new TpmsTextWidget(mapActivity, TirePosition.FRONT, this, customId, widgetsPanel);
			case TPMS_REAR:
				return new TpmsTextWidget(mapActivity, TirePosition.REAR, this, customId, widgetsPanel);
			case TPMS_WARNING:
				return new TpmsWarningWidget(mapActivity, this, customId, widgetsPanel);
		}
		return null;
	}

	@Override
	public SettingsScreenType getSettingsScreenType() {
		return SettingsScreenType.TPMS_SETTINGS;
	}

	@NonNull
	public TpmsSensorRegistry getRegistry() {
		return registry;
	}

	@NonNull
	public PressureUnit getPressureUnit() {
		try {
			return PressureUnit.valueOf(TPMS_PRESSURE_UNIT.get());
		} catch (IllegalArgumentException e) {
			return PressureUnit.PSI;
		}
	}

	public void setPressureUnit(@NonNull PressureUnit unit) {
		TPMS_PRESSURE_UNIT.set(unit.name());
	}

	public long getStaleTimeoutMs() {
		return TPMS_STALE_TIMEOUT_MS.get();
	}

	@Nullable
	public Integer getFrontThresholdPa() {
		int val = TPMS_FRONT_THRESHOLD_PA.get();
		return val > 0 ? val : null;
	}

	@Nullable
	public Integer getRearThresholdPa() {
		int val = TPMS_REAR_THRESHOLD_PA.get();
		return val > 0 ? val : null;
	}

	public TpmsSettings buildSettings() {
		TpmsSettings s = new TpmsSettings();
		s.setEnabled(isEnabled());
		s.setPressureUnit(getPressureUnit());
		s.setStaleTimeoutMs(getStaleTimeoutMs());
		Integer frontPa = getFrontThresholdPa();
		if (frontPa != null) {
			s.setLowPressureThresholdPa(TirePosition.FRONT, frontPa);
		}
		Integer rearPa = getRearThresholdPa();
		if (rearPa != null) {
			s.setLowPressureThresholdPa(TirePosition.REAR, rearPa);
		}
		return s;
	}

	public void assignSensor(@NonNull TirePosition position, @NonNull String sensorId) {
		registry.assign(position, sensorId);
		if (position == TirePosition.FRONT) {
			TPMS_FRONT_SENSOR_ID.set(sensorId);
			LOG.info("TPMS saved front sensor=" + sensorId + " readback=" + TPMS_FRONT_SENSOR_ID.get());
		} else {
			TPMS_REAR_SENSOR_ID.set(sensorId);
			LOG.info("TPMS saved rear sensor=" + sensorId + " readback=" + TPMS_REAR_SENSOR_ID.get());
		}
	}

	public void unassignSensor(@NonNull TirePosition position) {
		registry.unassignPosition(position);
		if (position == TirePosition.FRONT) {
			TPMS_FRONT_SENSOR_ID.set("");
		} else {
			TPMS_REAR_SENSOR_ID.set("");
		}
	}

	private void restoreAssignments() {
		String frontId = TPMS_FRONT_SENSOR_ID.get();
		LOG.info("TPMS restoreAssignments front=" + frontId);
		if (frontId != null && !frontId.isEmpty()) {
			registry.assign(TirePosition.FRONT, frontId);
		}
		String rearId = TPMS_REAR_SENSOR_ID.get();
		LOG.info("TPMS restoreAssignments rear=" + rearId);
		if (rearId != null && !rearId.isEmpty()) {
			registry.assign(TirePosition.REAR, rearId);
		}
	}

	private void startScanning(@NonNull Activity activity) {
		if (scanner == null) {
			scanner = new TpmsBleScanner(app, registry);
		}
		scanner.startScan(activity);
	}

	private void stopScanning() {
		if (scanner != null) {
			scanner.stopScan();
		}
	}

	@Nullable
	public TpmsBleScanner getScanner() {
		return scanner;
	}

	public boolean isRedTextEnabled() {
		return TPMS_RED_TEXT_ENABLED.get();
	}

	public boolean isVoiceAlertEnabled() {
		return TPMS_VOICE_ALERT_ENABLED.get();
	}

	public boolean isShowTemperature() {
		return TPMS_SHOW_TEMPERATURE.get();
	}

	public boolean isLowBatteryYellowEnabled() {
		return TPMS_LOW_BATTERY_YELLOW.get();
	}

	/**
	 * Evaluate warnings for a position and trigger voice alert if newly triggered.
	 * Called from widget update cycle.
	 */
	public boolean hasActiveWarnings(@NonNull TirePosition position) {
		TpmsSettings settings = buildSettings();
		long now = System.currentTimeMillis();
		Set<TpmsWarning> warnings = TpmsWarningEvaluator.evaluate(position, registry, settings, now);
		if (!warnings.isEmpty()) {
			maybeAnnounce(position, warnings, now);
		} else {
			lastAnnouncedWarnings.remove(position);
		}
		return !warnings.isEmpty();
	}

	private void maybeAnnounce(@NonNull TirePosition position,
	                           @NonNull Set<TpmsWarning> warnings, long now) {
		if (!isVoiceAlertEnabled() || !ttsReady || tts == null) return;

		Set<TpmsWarning> prev = lastAnnouncedWarnings.get(position);
		Long lastTime = lastAnnouncedTime.get(position);

		boolean isNew = prev == null || !prev.equals(warnings);
		boolean cooldownExpired = lastTime == null || (now - lastTime) > VOICE_COOLDOWN_MS;

		if (isNew || cooldownExpired) {
			lastAnnouncedWarnings.put(position, EnumSet.copyOf(warnings));
			lastAnnouncedTime.put(position, now);
			String message = buildVoiceMessage(position, warnings);
			LOG.info("TPMS voice alert: " + message);
			tts.speak(message, TextToSpeech.QUEUE_ADD, null, "tpms_" + now);
		}
	}

	@NonNull
	private String buildVoiceMessage(@NonNull TirePosition position,
	                                 @NonNull Set<TpmsWarning> warnings) {
		String posLabel = position == TirePosition.FRONT
				? app.getString(R.string.tpms_front_tire)
				: app.getString(R.string.tpms_rear_tire);
		StringBuilder sb = new StringBuilder("Warning. ");
		for (TpmsWarning w : warnings) {
			switch (w) {
				case LOW_PRESSURE:
					sb.append(posLabel).append(" tire, low pressure. ");
					break;
				case STALE_DATA:
					sb.append(posLabel).append(" tire, sensor data stale. ");
					break;
				case SENSOR_ALARM:
					sb.append(posLabel).append(" tire, sensor alarm. ");
					break;
			}
		}
		return sb.toString().trim();
	}

	private void initTts() {
		if (tts != null) return;
		tts = new TextToSpeech(app, status -> {
			if (status == TextToSpeech.SUCCESS) {
				tts.setLanguage(Locale.US);
				ttsReady = true;
				LOG.info("TPMS TTS initialized");
			} else {
				LOG.error("TPMS TTS init failed: " + status);
				ttsReady = false;
			}
		});
	}

	private void shutdownTts() {
		if (tts != null) {
			tts.stop();
			tts.shutdown();
			tts = null;
			ttsReady = false;
		}
	}
}
