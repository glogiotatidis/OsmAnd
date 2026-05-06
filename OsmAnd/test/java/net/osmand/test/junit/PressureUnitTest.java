package net.osmand.test.junit;

import net.osmand.plus.plugins.tpms.PressureUnit;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PressureUnitTest {

	private static final int SAMPLE_PA = 255760;

	@Test
	public void psiConversion() {
		double psi = PressureUnit.PSI.fromPa(SAMPLE_PA);
		assertEquals(37.1, psi, 0.1);
	}

	@Test
	public void barConversion() {
		double bar = PressureUnit.BAR.fromPa(SAMPLE_PA);
		assertEquals(2.5576, bar, 0.0001);
	}

	@Test
	public void kpaConversion() {
		double kpa = PressureUnit.KPA.fromPa(SAMPLE_PA);
		assertEquals(255.76, kpa, 0.01);
	}

	@Test
	public void psiRoundtrip() {
		double psi = PressureUnit.PSI.fromPa(SAMPLE_PA);
		int backToPa = PressureUnit.PSI.toPa(psi);
		assertEquals(SAMPLE_PA, backToPa, 1);
	}

	@Test
	public void barRoundtrip() {
		double bar = PressureUnit.BAR.fromPa(SAMPLE_PA);
		int backToPa = PressureUnit.BAR.toPa(bar);
		assertEquals(SAMPLE_PA, backToPa, 1);
	}

	@Test
	public void kpaRoundtrip() {
		double kpa = PressureUnit.KPA.fromPa(SAMPLE_PA);
		int backToPa = PressureUnit.KPA.toPa(kpa);
		assertEquals(SAMPLE_PA, backToPa, 1);
	}

	@Test
	public void formatPsi() {
		String formatted = PressureUnit.PSI.format(SAMPLE_PA);
		assertTrue(formatted.contains("psi"));
		assertTrue(formatted.startsWith("37."));
	}

	@Test
	public void formatBar() {
		String formatted = PressureUnit.BAR.format(SAMPLE_PA);
		assertTrue(formatted.contains("bar"));
		assertTrue(formatted.startsWith("2."));
	}

	@Test
	public void formatKpa() {
		String formatted = PressureUnit.KPA.format(SAMPLE_PA);
		assertTrue(formatted.contains("kPa"));
		assertTrue(formatted.startsWith("255."));
	}

	@Test
	public void labels() {
		assertEquals("psi", PressureUnit.PSI.getLabel());
		assertEquals("bar", PressureUnit.BAR.getLabel());
		assertEquals("kPa", PressureUnit.KPA.getLabel());
	}
}
