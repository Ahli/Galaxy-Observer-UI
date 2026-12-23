// This is an open source non-commercial project. Dear PVS-Studio, please check it.
// PVS-Studio Static Code Analyzer for C, C++ and C#: http://www.viva64.com

package com.ahli.galaxy.ui;

import org.eclipse.collections.impl.map.strategy.mutable.UnifiedMapWithHashingStrategy;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CaseInsensitiveStringHashingStrategyTest {
	
	private static final CaseInsensitiveStringHashingStrategy STRATEGY =
			CaseInsensitiveStringHashingStrategy.INSTANCE;
	
	@Test
	void hashCodeMatchesCaseInsensitively() {
		assertEquals(0, STRATEGY.computeHashCode(""));
		assertEquals(
				STRATEGY.computeHashCode("Color_PanelHeader_01"),
				STRATEGY.computeHashCode("color_panelheader_01"));
		assertEquals(
				STRATEGY.computeHashCode("COLOR_PANELHEADER_01"),
				STRATEGY.computeHashCode("cOlOr_pAnElHeAdEr_01"));
		assertEquals(
				STRATEGY.computeHashCode("ÄÖÜ_Test"),
				STRATEGY.computeHashCode("äöü_test"));
		assertEquals(
				STRATEGY.computeHashCode("\u212A"),
				STRATEGY.computeHashCode("k"));
		assertEquals(
				STRATEGY.computeHashCode("\u212A"),
				STRATEGY.computeHashCode("K"));
	}
	
	@Test
	void equalsMatchesIgnoreCase() {
		final String same = "GameUI";
		assertTrue(STRATEGY.equals(same, same));
		assertTrue(STRATEGY.equals("GameUI", "gameui"));
		assertTrue(STRATEGY.equals("ÄÖÜ", "äöü"));
		assertTrue(STRATEGY.equals("\u212A", "k"));
		assertTrue(STRATEGY.equals("", ""));
		assertFalse(STRATEGY.equals("GameUI", "GameUIs"));
		assertFalse(STRATEGY.equals("GameUI", "MenuUI"));
	}
	
	@Test
	void worksWithUnifiedMapWithHashingStrategy() {
		final Map<String, String> map = new UnifiedMapWithHashingStrategy<>(STRATEGY, 8);
		map.put("ColorMain", "red");
		assertEquals("red", map.get("colormain"));
		assertEquals("red", map.get("COLORMAIN"));
		assertNull(map.get("ColorOther"));
		
		map.put("COLORMAIN", "blue");
		assertEquals(1, map.size());
		assertEquals("blue", map.get("colorMain"));
		
		assertEquals("blue", map.remove("cOlOrMaIn"));
		assertTrue(map.isEmpty());
	}
}
