package net.osmand.test.junit;

import net.osmand.plus.plugins.tpms.TirePosition;
import net.osmand.plus.plugins.tpms.TpmsSensorReading;
import net.osmand.plus.plugins.tpms.TpmsSensorRegistry;
import net.osmand.plus.plugins.tpms.TpmsSettings;
import net.osmand.plus.plugins.tpms.TpmsWarning;
import net.osmand.plus.plugins.tpms.TpmsWarningEvaluator;

import org.junit.Before;
import org.junit.Test;

import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TpmsWarningEvaluatorTest {

	private TpmsSensorRegistry registry;
	private TpmsSettings settings;

	@Before
	public void setUp() {
		registry = new TpmsSensorRegistry();
		settings = new TpmsSettings();
	}

	@Test
	public void noWarningWhenUnassigned() {
		Set<TpmsWarning> w = TpmsWarningEvaluator.evaluate(
				TirePosition.FRONT, registry, settings, 1000L);
		assertTrue(w.isEmpty());
	}

	@Test
	public void staleWarningWhenAssignedButNoReading() {
		registry.assign(TirePosition.FRONT, "81:EA:CA:23:6B:A7");

		Set<TpmsWarning> w = TpmsWarningEvaluator.evaluate(
				TirePosition.FRONT, registry, settings, 1000L);
		assertTrue(w.contains(TpmsWarning.STALE_DATA));
	}

	@Test
	public void noWarningWhenFresh() {
		TpmsSensorReading reading = new TpmsSensorReading(
				"81:EA:CA:23:6B:A7", 250000, 2000, 100, 0, 1000L);
		registry.onReading(reading);
		registry.assign(TirePosition.FRONT, "81:EA:CA:23:6B:A7");

		Set<TpmsWarning> w = TpmsWarningEvaluator.evaluate(
				TirePosition.FRONT, registry, settings, 1000L);
		assertTrue(w.isEmpty());
	}

	@Test
	public void staleWarningWhenOld() {
		TpmsSensorReading reading = new TpmsSensorReading(
				"81:EA:CA:23:6B:A7", 250000, 2000, 100, 0, 1000L);
		registry.onReading(reading);
		registry.assign(TirePosition.FRONT, "81:EA:CA:23:6B:A7");

		Set<TpmsWarning> w = TpmsWarningEvaluator.evaluate(
				TirePosition.FRONT, registry, settings, 32_000L);
		assertTrue(w.contains(TpmsWarning.STALE_DATA));
	}

	@Test
	public void lowPressureWarning() {
		TpmsSensorReading reading = new TpmsSensorReading(
				"81:EA:CA:23:6B:A7", 180000, 2000, 100, 0, 1000L);
		registry.onReading(reading);
		registry.assign(TirePosition.FRONT, "81:EA:CA:23:6B:A7");
		settings.setLowPressureThresholdPa(TirePosition.FRONT, 200000);

		Set<TpmsWarning> w = TpmsWarningEvaluator.evaluate(
				TirePosition.FRONT, registry, settings, 1000L);
		assertTrue(w.contains(TpmsWarning.LOW_PRESSURE));
	}

	@Test
	public void noLowPressureWarningWhenAboveThreshold() {
		TpmsSensorReading reading = new TpmsSensorReading(
				"81:EA:CA:23:6B:A7", 250000, 2000, 100, 0, 1000L);
		registry.onReading(reading);
		registry.assign(TirePosition.FRONT, "81:EA:CA:23:6B:A7");
		settings.setLowPressureThresholdPa(TirePosition.FRONT, 200000);

		Set<TpmsWarning> w = TpmsWarningEvaluator.evaluate(
				TirePosition.FRONT, registry, settings, 1000L);
		assertFalse(w.contains(TpmsWarning.LOW_PRESSURE));
	}

	@Test
	public void noLowPressureWarningWithoutThreshold() {
		TpmsSensorReading reading = new TpmsSensorReading(
				"81:EA:CA:23:6B:A7", 180000, 2000, 100, 0, 1000L);
		registry.onReading(reading);
		registry.assign(TirePosition.FRONT, "81:EA:CA:23:6B:A7");

		Set<TpmsWarning> w = TpmsWarningEvaluator.evaluate(
				TirePosition.FRONT, registry, settings, 1000L);
		assertFalse(w.contains(TpmsWarning.LOW_PRESSURE));
	}

	@Test
	public void sensorAlarmWarning() {
		TpmsSensorReading reading = new TpmsSensorReading(
				"81:EA:CA:23:6B:A7", 250000, 2000, 100, 1, 1000L);
		registry.onReading(reading);
		registry.assign(TirePosition.FRONT, "81:EA:CA:23:6B:A7");

		Set<TpmsWarning> w = TpmsWarningEvaluator.evaluate(
				TirePosition.FRONT, registry, settings, 1000L);
		assertTrue(w.contains(TpmsWarning.SENSOR_ALARM));
	}

	@Test
	public void multipleWarningsAtOnce() {
		TpmsSensorReading reading = new TpmsSensorReading(
				"81:EA:CA:23:6B:A7", 150000, 2000, 100, 1, 1000L);
		registry.onReading(reading);
		registry.assign(TirePosition.FRONT, "81:EA:CA:23:6B:A7");
		settings.setLowPressureThresholdPa(TirePosition.FRONT, 200000);

		Set<TpmsWarning> w = TpmsWarningEvaluator.evaluate(
				TirePosition.FRONT, registry, settings, 50_000L);
		assertTrue(w.contains(TpmsWarning.LOW_PRESSURE));
		assertTrue(w.contains(TpmsWarning.SENSOR_ALARM));
		assertTrue(w.contains(TpmsWarning.STALE_DATA));
		assertEquals(3, w.size());
	}

	@Test
	public void hasAnyWarningAcrossPositions() {
		TpmsSensorReading frontReading = new TpmsSensorReading(
				"81:EA:CA:23:6B:A7", 250000, 2000, 100, 0, 1000L);
		TpmsSensorReading rearReading = new TpmsSensorReading(
				"82:EA:CA:23:6B:A8", 150000, 1900, 95, 0, 1000L);
		registry.onReading(frontReading);
		registry.onReading(rearReading);
		registry.assign(TirePosition.FRONT, "81:EA:CA:23:6B:A7");
		registry.assign(TirePosition.REAR, "82:EA:CA:23:6B:A8");
		settings.setLowPressureThresholdPa(TirePosition.REAR, 200000);

		assertTrue(TpmsWarningEvaluator.hasAnyWarning(registry, settings, 1000L));
	}

	@Test
	public void noWarningAcrossPositions() {
		TpmsSensorReading frontReading = new TpmsSensorReading(
				"81:EA:CA:23:6B:A7", 250000, 2000, 100, 0, 1000L);
		TpmsSensorReading rearReading = new TpmsSensorReading(
				"82:EA:CA:23:6B:A8", 270000, 1900, 95, 0, 1000L);
		registry.onReading(frontReading);
		registry.onReading(rearReading);
		registry.assign(TirePosition.FRONT, "81:EA:CA:23:6B:A7");
		registry.assign(TirePosition.REAR, "82:EA:CA:23:6B:A8");

		assertFalse(TpmsWarningEvaluator.hasAnyWarning(registry, settings, 1000L));
	}
}
