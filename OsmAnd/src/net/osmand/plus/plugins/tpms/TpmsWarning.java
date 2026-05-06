package net.osmand.plus.plugins.tpms;

/**
 * Warning types for a tire position.
 */
public enum TpmsWarning {
    /** Pressure below the configured per-position threshold. */
    LOW_PRESSURE,
    /** Sensor not seen within the stale-data timeout. */
    STALE_DATA,
    /** BLE payload alarm byte is non-zero. */
    SENSOR_ALARM
}
