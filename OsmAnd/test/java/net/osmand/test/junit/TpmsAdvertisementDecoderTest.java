package net.osmand.test.junit;

import net.osmand.plus.plugins.tpms.TpmsAdvertisementDecoder;
import net.osmand.plus.plugins.tpms.TpmsSensorReading;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TpmsAdvertisementDecoderTest {

	private static final String CAPTURED_HEX = "000181EACA236BA710E70300B00600006400";
	private static final long TS = 1000L;

	@Test
	public void decodeCapturedPayload() {
		byte[] data = TpmsAdvertisementDecoder.hexToBytes(CAPTURED_HEX);
		assertEquals(18, data.length);

		TpmsSensorReading r = TpmsAdvertisementDecoder.decode(data, TS);

		assertEquals("81:EA:CA:23:6B:A7", r.getSensorId());
		assertEquals(255760, r.getPressurePa());
		assertEquals(1712, r.getTemperatureCentiC());
		assertEquals(100, r.getBatteryPercent());
		assertEquals(0, r.getAlarmFlag());
		assertFalse(r.isAlarming());
		assertEquals(TS, r.getTimestampMs());
	}

	@Test
	public void pressureConversions() {
		byte[] data = TpmsAdvertisementDecoder.hexToBytes(CAPTURED_HEX);
		TpmsSensorReading r = TpmsAdvertisementDecoder.decode(data, TS);

		assertEquals(255.76, r.getPressureKpa(), 0.01);
		assertEquals(37.1, r.getPressurePsi(), 0.1);
		assertEquals(2.5576, r.getPressureBar(), 0.0001);
	}

	@Test
	public void temperatureConversion() {
		byte[] data = TpmsAdvertisementDecoder.hexToBytes(CAPTURED_HEX);
		TpmsSensorReading r = TpmsAdvertisementDecoder.decode(data, TS);

		assertEquals(17.12, r.getTemperatureCelsius(), 0.001);
	}

	@Test
	public void sensorIdExtraction() {
		byte[] data = TpmsAdvertisementDecoder.hexToBytes(CAPTURED_HEX);
		String id = TpmsAdvertisementDecoder.extractSensorId(data);
		assertEquals("81:EA:CA:23:6B:A7", id);
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectNull() {
		TpmsAdvertisementDecoder.decode(null, TS);
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectShortFrame() {
		TpmsAdvertisementDecoder.decode(new byte[10], TS);
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectLongFrame() {
		TpmsAdvertisementDecoder.decode(new byte[20], TS);
	}

	@Test
	public void decodeWithAlarmFlag() {
		byte[] data = TpmsAdvertisementDecoder.hexToBytes(CAPTURED_HEX);
		data[17] = (byte) 0x01;
		TpmsSensorReading r = TpmsAdvertisementDecoder.decode(data, TS);

		assertEquals(1, r.getAlarmFlag());
		assertTrue(r.isAlarming());
	}

	@Test
	public void hexToBytesRoundtrip() {
		byte[] data = TpmsAdvertisementDecoder.hexToBytes(CAPTURED_HEX);
		assertEquals(18, data.length);
		assertEquals((byte) 0x00, data[0]);
		assertEquals((byte) 0x01, data[1]);
		assertEquals((byte) 0x81, data[2]);
		assertEquals((byte) 0x64, data[16]);
		assertEquals((byte) 0x00, data[17]);
	}

	@Test(expected = IllegalArgumentException.class)
	public void hexToBytesRejectsOddLength() {
		TpmsAdvertisementDecoder.hexToBytes("ABC");
	}

	@Test(expected = IllegalArgumentException.class)
	public void hexToBytesRejectsNull() {
		TpmsAdvertisementDecoder.hexToBytes(null);
	}
}
