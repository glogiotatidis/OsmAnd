package net.osmand.plus.plugins.tpms;

import java.util.EnumMap;
import java.util.Map;

/**
 * TPMS plugin settings model. Platform-agnostic; persistence is handled
 * by the OsmAnd plugin layer on Android.
 */
public class TpmsSettings {

    public static final long DEFAULT_STALE_TIMEOUT_MS = 30_000;

    private boolean enabled = true;
    private PressureUnit pressureUnit = PressureUnit.PSI;
    private long staleTimeoutMs = DEFAULT_STALE_TIMEOUT_MS;

    /** Per-position low-pressure thresholds, stored as Pa. Absent = no warning. */
    private final Map<TirePosition, Integer> lowPressureThresholdsPa = new EnumMap<>(TirePosition.class);

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public PressureUnit getPressureUnit() {
        return pressureUnit;
    }

    public void setPressureUnit(PressureUnit pressureUnit) {
        this.pressureUnit = pressureUnit;
    }

    public long getStaleTimeoutMs() {
        return staleTimeoutMs;
    }

    public void setStaleTimeoutMs(long staleTimeoutMs) {
        this.staleTimeoutMs = staleTimeoutMs;
    }

    /**
     * Get the low-pressure threshold in Pa for a position, or null if not configured.
     */
    public Integer getLowPressureThresholdPa(TirePosition position) {
        return lowPressureThresholdsPa.get(position);
    }

    /**
     * Set the low-pressure threshold for a position.
     * @param displayValue threshold in the current display unit
     */
    public void setLowPressureThreshold(TirePosition position, double displayValue) {
        lowPressureThresholdsPa.put(position, pressureUnit.toPa(displayValue));
    }

    /**
     * Set the low-pressure threshold directly in Pa.
     */
    public void setLowPressureThresholdPa(TirePosition position, int pa) {
        lowPressureThresholdsPa.put(position, pa);
    }

    /**
     * Remove the low-pressure threshold for a position (disables warning).
     */
    public void clearLowPressureThreshold(TirePosition position) {
        lowPressureThresholdsPa.remove(position);
    }
}
