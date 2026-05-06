package net.osmand.plus.plugins.tpms;

/**
 * Display units for tire pressure.
 * Internal storage is always Pa; conversion happens at display/threshold-comparison time.
 */
public enum PressureUnit {

    PSI("psi", 0.000145037738),
    BAR("bar", 0.00001),
    KPA("kPa", 0.001);

    private final String label;
    private final double fromPaFactor;

    PressureUnit(String label, double fromPaFactor) {
        this.label = label;
        this.fromPaFactor = fromPaFactor;
    }

    public String getLabel() {
        return label;
    }

    /** Convert a Pa value to this display unit. */
    public double fromPa(int pressurePa) {
        return pressurePa * fromPaFactor;
    }

    /** Convert a value in this display unit back to Pa (integer, rounded). */
    public int toPa(double displayValue) {
        return (int) Math.round(displayValue / fromPaFactor);
    }

    /** Format a Pa value for display with one decimal place. */
    public String format(int pressurePa) {
        return String.format("%.1f %s", fromPa(pressurePa), label);
    }
}
