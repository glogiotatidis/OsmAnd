package net.osmand.test.junit;

import net.osmand.plus.plugins.tpms.TirePosition;
import net.osmand.plus.plugins.tpms.TpmsSensorReading;
import net.osmand.plus.plugins.tpms.TpmsSensorRegistry;

import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class TpmsSensorRegistryTest {

	private TpmsSensorRegistry registry;
	private TpmsSensorReading frontReading;
	private TpmsSensorReading rearReading;

	@Before
	public void setUp() {
		registry = new TpmsSensorRegistry();
		frontReading = new TpmsSensorReading("81:EA:CA:23:6B:A7", 220000, 2000, 100, 0, 1000L);
		rearReading = new TpmsSensorReading("82:EA:CA:23:6B:A8", 270000, 1900, 95, 0, 1000L);
	}

	@Test
	public void discoverySeesSensors() {
		registry.onReading(frontReading);
		registry.onReading(rearReading);

		assertEquals(2, registry.getDiscovered().size());
		assertNotNull(registry.getDiscovered().get("81:EA:CA:23:6B:A7"));
		assertNotNull(registry.getDiscovered().get("82:EA:CA:23:6B:A8"));
	}

	@Test
	public void assignAndRead() {
		registry.onReading(frontReading);
		registry.assign(TirePosition.FRONT, "81:EA:CA:23:6B:A7");

		assertEquals("81:EA:CA:23:6B:A7", registry.getAssignedSensorId(TirePosition.FRONT));
		assertNotNull(registry.getLatestReading(TirePosition.FRONT));
		assertEquals(220000, registry.getLatestReading(TirePosition.FRONT).getPressurePa());
	}

	@Test
	public void assignUpdatesOnNewReading() {
		registry.onReading(frontReading);
		registry.assign(TirePosition.FRONT, "81:EA:CA:23:6B:A7");

		TpmsSensorReading updated = new TpmsSensorReading("81:EA:CA:23:6B:A7", 215000, 2100, 99, 0, 2000L);
		registry.onReading(updated);

		assertEquals(215000, registry.getLatestReading(TirePosition.FRONT).getPressurePa());
		assertEquals(2000L, registry.getLatestReading(TirePosition.FRONT).getTimestampMs());
	}

	@Test
	public void unassignByPosition() {
		registry.onReading(frontReading);
		registry.assign(TirePosition.FRONT, "81:EA:CA:23:6B:A7");
		registry.unassignPosition(TirePosition.FRONT);

		assertNull(registry.getAssignedSensorId(TirePosition.FRONT));
		assertNull(registry.getLatestReading(TirePosition.FRONT));
	}

	@Test
	public void reassignSensorClearsPreviousPosition() {
		registry.onReading(frontReading);
		registry.assign(TirePosition.FRONT, "81:EA:CA:23:6B:A7");
		registry.assign(TirePosition.REAR, "81:EA:CA:23:6B:A7");

		assertNull(registry.getAssignedSensorId(TirePosition.FRONT));
		assertEquals("81:EA:CA:23:6B:A7", registry.getAssignedSensorId(TirePosition.REAR));
	}

	@Test
	public void staleDetection() {
		registry.onReading(frontReading);
		registry.assign(TirePosition.FRONT, "81:EA:CA:23:6B:A7");

		assertFalse(registry.isStale(TirePosition.FRONT, 1000L, 30_000));
		assertFalse(registry.isStale(TirePosition.FRONT, 31_000L, 30_000));
		assertTrue(registry.isStale(TirePosition.FRONT, 31_001L, 30_000));
	}

	@Test
	public void unassignedPositionNotStale() {
		assertFalse(registry.isStale(TirePosition.FRONT, 1000L, 30_000));
	}

	@Test
	public void assignedButNoReadingIsStale() {
		registry.assign(TirePosition.FRONT, "81:EA:CA:23:6B:A7");
		assertTrue(registry.isStale(TirePosition.FRONT, 1000L, 30_000));
	}
}
