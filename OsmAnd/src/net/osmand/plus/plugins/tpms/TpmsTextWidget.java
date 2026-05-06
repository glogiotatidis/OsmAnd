package net.osmand.plus.plugins.tpms;

import android.graphics.Color;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import net.osmand.plus.R;
import net.osmand.plus.activities.MapActivity;
import net.osmand.plus.views.layers.MapInfoLayer.TextState;
import net.osmand.plus.views.layers.base.OsmandMapLayer.DrawSettings;
import net.osmand.plus.views.mapwidgets.WidgetType;
import net.osmand.plus.views.mapwidgets.WidgetsPanel;
import net.osmand.plus.views.mapwidgets.widgets.SimpleWidget;

public class TpmsTextWidget extends SimpleWidget {

	private static final int WARNING_COLOR = 0xFFD32F2F;
	private static final int LOW_BATTERY_COLOR = 0xFFF9A825;
	private static final int LOW_BATTERY_THRESHOLD = 20;

	private final TirePosition position;
	private final TpmsPlugin plugin;
	private int normalTextColor;
	private boolean colorCaptured;

	public TpmsTextWidget(@NonNull MapActivity mapActivity, @NonNull TirePosition position,
	                       @NonNull TpmsPlugin plugin) {
		this(mapActivity, position, plugin, null, null);
	}

	public TpmsTextWidget(@NonNull MapActivity mapActivity, @NonNull TirePosition position,
	                       @NonNull TpmsPlugin plugin, @Nullable String customId,
	                       @Nullable WidgetsPanel widgetsPanel) {
		super(mapActivity, position == TirePosition.FRONT ? WidgetType.TPMS_FRONT : WidgetType.TPMS_REAR,
				customId, widgetsPanel);
		this.position = position;
		this.plugin = plugin;
		setIcons(position == TirePosition.FRONT ? WidgetType.TPMS_FRONT : WidgetType.TPMS_REAR);
	}

	@Override
	protected void updateSimpleWidgetInfo(@Nullable DrawSettings drawSettings) {
		if (!colorCaptured && textView != null) {
			normalTextColor = textView.getTextColor();
			colorCaptured = true;
		}

		TpmsSensorReading reading = plugin.getRegistry().getLatestReading(position);
		if (reading == null) {
			setText(app.getString(R.string.tpms_no_data), null);
			applyTextColor(false, false);
			return;
		}

		PressureUnit unit = plugin.getPressureUnit();
		String pressureStr = unit.format(reading.getPressurePa());
		String tempStr = plugin.isShowTemperature()
				? String.format("%.0f\u00B0C", reading.getTemperatureCelsius())
				: null;
		setText(pressureStr, tempStr);

		boolean hasWarning = plugin.hasActiveWarnings(position);
		boolean lowBattery = plugin.isLowBatteryYellowEnabled()
				&& reading.getBatteryPercent() < LOW_BATTERY_THRESHOLD;
		applyTextColor(hasWarning, lowBattery);
	}

	private void applyTextColor(boolean warning, boolean lowBattery) {
		if (textView != null) {
			if (warning && plugin.isRedTextEnabled()) {
				textView.setTextColor(WARNING_COLOR);
			} else if (lowBattery) {
				textView.setTextColor(LOW_BATTERY_COLOR);
			} else {
				textView.setTextColor(normalTextColor);
			}
		}
	}

	@Override
	public void updateColors(@NonNull TextState textState) {
		super.updateColors(textState);
		normalTextColor = textState.textColor;
		colorCaptured = true;
	}
}
