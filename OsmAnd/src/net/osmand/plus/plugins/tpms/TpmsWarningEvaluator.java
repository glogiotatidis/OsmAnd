package net.osmand.plus.plugins.tpms;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Evaluates active warnings for a tire position based on current readings and settings.
 * Pure logic — no Android dependencies.
 */
public final class TpmsWarningEvaluator {

    private TpmsWarningEvaluator() {
    }

    /**
     * Compute the set of active warnings for a position.
     *
     * @param position  tire position to evaluate
     * @param registry  sensor registry with latest readings
     * @param settings  current settings (thresholds, stale timeout)
     * @param nowMs     current time in millis
     * @return set of active warnings (empty = all OK)
     */
    public static Set<TpmsWarning> evaluate(TirePosition position,
                                            TpmsSensorRegistry registry,
                                            TpmsSettings settings,
                                            long nowMs) {
        Set<TpmsWarning> warnings = EnumSet.noneOf(TpmsWarning.class);

        if (registry.getAssignedSensorId(position) == null) {
            return warnings;
        }

        if (registry.isStale(position, nowMs, settings.getStaleTimeoutMs())) {
            warnings.add(TpmsWarning.STALE_DATA);
        }

        TpmsSensorReading reading = registry.getLatestReading(position);
        if (reading == null) {
            return warnings;
        }

        if (reading.isAlarming()) {
            warnings.add(TpmsWarning.SENSOR_ALARM);
        }

        Integer thresholdPa = settings.getLowPressureThresholdPa(position);
        if (thresholdPa != null && reading.getPressurePa() < thresholdPa) {
            warnings.add(TpmsWarning.LOW_PRESSURE);
        }

        return warnings;
    }

    /**
     * Quick check: are there any warnings across all assigned positions?
     */
    public static boolean hasAnyWarning(TpmsSensorRegistry registry,
                                        TpmsSettings settings,
                                        long nowMs) {
        for (TirePosition pos : TirePosition.values()) {
            if (!evaluate(pos, registry, settings, nowMs).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
