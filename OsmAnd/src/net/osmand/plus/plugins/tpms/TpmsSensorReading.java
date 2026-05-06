package net.osmand.plus.plugins.tpms;

/**
 * Immutable reading from a single TPMS BLE advertisement frame.
 * Pressure stored as integer Pa (wire format), no float drift.
 */
public final class TpmsSensorReading {

    private final String sensorId;
    private final int pressurePa;
    private final int temperatureCentiC;
    private final int batteryPercent;
    private final int alarmFlag;
    private final long timestampMs;

    public TpmsSensorReading(String sensorId, int pressurePa, int temperatureCentiC,
                             int batteryPercent, int alarmFlag, long timestampMs) {
        this.sensorId = sensorId;
        this.pressurePa = pressurePa;
        this.temperatureCentiC = temperatureCentiC;
        this.batteryPercent = batteryPercent;
        this.alarmFlag = alarmFlag;
        this.timestampMs = timestampMs;
    }

    /** Full 6-byte MAC as "XX:XX:XX:XX:XX:XX", reconstructed from payload. */
    public String getSensorId() {
        return sensorId;
    }

    /** Pressure in Pa (integer, wire format). */
    public int getPressurePa() {
        return pressurePa;
    }

    /** Pressure in kPa. */
    public double getPressureKpa() {
        return pressurePa / 1000.0;
    }

    /** Pressure in psi. 1 Pa = 0.000145037738 psi */
    public double getPressurePsi() {
        return pressurePa * 0.000145037738;
    }

    /** Pressure in bar. 1 Pa = 0.00001 bar */
    public double getPressureBar() {
        return pressurePa * 0.00001;
    }

    /** Temperature in centi-Celsius (wire format). */
    public int getTemperatureCentiC() {
        return temperatureCentiC;
    }

    /** Temperature in Celsius. */
    public double getTemperatureCelsius() {
        return temperatureCentiC / 100.0;
    }

    /** Battery percentage 0–100. */
    public int getBatteryPercent() {
        return batteryPercent;
    }

    /** Raw alarm flag byte. 0 = no alarm. */
    public int getAlarmFlag() {
        return alarmFlag;
    }

    public boolean isAlarming() {
        return alarmFlag != 0;
    }

    /** System.currentTimeMillis() when the reading was received. */
    public long getTimestampMs() {
        return timestampMs;
    }

    @Override
    public String toString() {
        return String.format("TpmsSensorReading{id=%s, %d Pa (%.1f psi), %.2f C, bat=%d%%, alarm=%d}",
                sensorId, pressurePa, getPressurePsi(), getTemperatureCelsius(),
                batteryPercent, alarmFlag);
    }
}
