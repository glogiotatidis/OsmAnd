package net.osmand.plus.plugins.tpms;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import net.osmand.plus.R;
import net.osmand.plus.activities.MapActivity;
import net.osmand.plus.views.layers.MapInfoLayer.TextState;
import net.osmand.plus.views.layers.base.OsmandMapLayer.DrawSettings;
import net.osmand.plus.views.mapwidgets.WidgetType;
import net.osmand.plus.views.mapwidgets.WidgetsPanel;
import net.osmand.plus.views.mapwidgets.widgets.SimpleWidget;

import java.util.Set;

public class TpmsWarningWidget extends SimpleWidget {

	private static final int WARNING_COLOR = 0xFFD32F2F;

	private final TpmsPlugin plugin;
	private int normalTextColor;
	private boolean colorCaptured;

	public TpmsWarningWidget(@NonNull MapActivity mapActivity, @NonNull TpmsPlugin plugin) {
		this(mapActivity, plugin, null, null);
	}

	public TpmsWarningWidget(@NonNull MapActivity mapActivity, @NonNull TpmsPlugin plugin,
	                          @Nullable String customId, @Nullable WidgetsPanel widgetsPanel) {
		super(mapActivity, WidgetType.TPMS_WARNING, customId, widgetsPanel);
		this.plugin = plugin;
		setIcons(WidgetType.TPMS_WARNING);
	}

	@Override
	protected void updateSimpleWidgetInfo(@Nullable DrawSettings drawSettings) {
		if (!colorCaptured && textView != null) {
			normalTextColor = textView.getTextColor();
			colorCaptured = true;
		}

		TpmsSensorRegistry registry = plugin.getRegistry();
		TpmsSettings settings = plugin.buildSettings();
		long now = System.currentTimeMillis();

		StringBuilder sb = new StringBuilder();
		boolean anyWarning = false;

		for (TirePosition pos : TirePosition.values()) {
			if (registry.getAssignedSensorId(pos) == null) continue;

			Set<TpmsWarning> warnings = TpmsWarningEvaluator.evaluate(pos, registry, settings, now);
			if (!warnings.isEmpty()) anyWarning = true;
			String posLabel = pos == TirePosition.FRONT
					? app.getString(R.string.tpms_front_tire)
					: app.getString(R.string.tpms_rear_tire);

			for (TpmsWarning w : warnings) {
				if (sb.length() > 0) sb.append('\n');
				switch (w) {
					case LOW_PRESSURE:
						sb.append(String.format(app.getString(R.string.tpms_status_low_pressure), posLabel));
						break;
					case STALE_DATA:
						sb.append(String.format(app.getString(R.string.tpms_status_stale), posLabel));
						break;
					case SENSOR_ALARM:
						sb.append(String.format(app.getString(R.string.tpms_status_alarm), posLabel));
						break;
				}
			}
		}

		if (sb.length() == 0) {
			setText(app.getString(R.string.tpms_status_ok), null);
		} else {
			setText(sb.toString(), null);
		}

		applyTextColor(anyWarning && plugin.isRedTextEnabled());
	}

	private void applyTextColor(boolean warning) {
		if (textView != null) {
			textView.setTextColor(warning ? WARNING_COLOR : normalTextColor);
		}
	}

	@Override
	public void updateColors(@NonNull TextState textState) {
		super.updateColors(textState);
		normalTextColor = textState.textColor;
		colorCaptured = true;
	}
}
