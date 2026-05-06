package net.osmand.plus.plugins.tpms;

/**
 * Pure decoder for the 18-byte BLE TPMS manufacturer data frame.
 * No Android dependencies — portable to any JVM and trivially translatable to Swift.
 *
 * Wire format (little-endian where noted):
 *
 *   Offset  Length  Field
 *   0       2       Manufacturer ID (ignored for filtering; generic/spoofed)
 *   2       1       Sensor number (high byte of MAC)
 *   3       5       Sensor address suffix (remaining 5 MAC bytes)
 *   8       4       Pressure in Pa, unsigned 32-bit LE
 *   12      4       Temperature in centi-Celsius, unsigned 32-bit LE
 *   16      1       Battery percent (0–100)
 *   17      1       Alarm flag (0 = OK)
 */
public final class TpmsAdvertisementDecoder {

    public static final int FRAME_LENGTH = 18;

    private TpmsAdvertisementDecoder() {
    }

    /**
     * Decode a raw manufacturer data byte array into a {@link TpmsSensorReading}.
     *
     * @param data         raw manufacturer-specific data, exactly 18 bytes
     * @param timestampMs  reception time (System.currentTimeMillis)
     * @return decoded reading
     * @throws IllegalArgumentException if data is null or not 18 bytes
     */
    public static TpmsSensorReading decode(byte[] data, long timestampMs) {
        if (data == null || data.length != FRAME_LENGTH) {
            throw new IllegalArgumentException(
                    "Expected " + FRAME_LENGTH + " bytes, got " + (data == null ? "null" : data.length));
        }

        String sensorId = extractSensorId(data);
        int pressurePa = readUint32LE(data, 8);
        int temperatureCentiC = readUint32LE(data, 12);
        int batteryPercent = data[16] & 0xFF;
        int alarmFlag = data[17] & 0xFF;

        return new TpmsSensorReading(sensorId, pressurePa, temperatureCentiC,
                batteryPercent, alarmFlag, timestampMs);
    }

    /**
     * Reconstruct the 6-byte MAC from bytes [2..7] of the frame.
     * Byte 2 = high byte of MAC ("sensor number"), bytes 3–7 = remaining 5 bytes.
     */
    static String extractSensorId(byte[] data) {
        StringBuilder sb = new StringBuilder(17);
        for (int i = 2; i <= 7; i++) {
            if (sb.length() > 0) {
                sb.append(':');
            }
            sb.append(String.format("%02X", data[i] & 0xFF));
        }
        return sb.toString();
    }

    /**
     * Parse a hex string (no separators) into a byte array.
     * Useful for test fixtures and discovery UI display.
     */
    public static byte[] hexToBytes(String hex) {
        if (hex == null || hex.length() % 2 != 0) {
            throw new IllegalArgumentException("Invalid hex string");
        }
        byte[] out = new byte[hex.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    /** Read an unsigned 32-bit little-endian integer from data at offset. */
    private static int readUint32LE(byte[] data, int offset) {
        return (data[offset] & 0xFF)
                | ((data[offset + 1] & 0xFF) << 8)
                | ((data[offset + 2] & 0xFF) << 16)
                | ((data[offset + 3] & 0xFF) << 24);
    }
}
