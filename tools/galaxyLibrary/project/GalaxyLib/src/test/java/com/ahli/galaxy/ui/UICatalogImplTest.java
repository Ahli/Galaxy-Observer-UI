// This is an open source non-commercial project. Dear PVS-Studio, please check it.
// PVS-Studio Static Code Analyzer for C, C++ and C#: http://www.viva64.com

package com.ahli.galaxy.ui;

import com.ahli.galaxy.ui.exceptions.UIException;
import nl.jqno.equalsverifier.EqualsVerifier;
import nl.jqno.equalsverifier.Warning;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UICatalogImplTest {
	
	@Test
	@SuppressWarnings("JUnitTestMethodWithNoAssertions")
	void equalsContract() {
		EqualsVerifier.forClass(UICatalogImpl.class).suppress(Warning.NONFINAL_FIELDS).verify();
	}
	
	@Test
	void constantLookupAndOverrides() {
		final UICatalogImpl catalog = new UICatalogImpl();
		catalog.addConstant(new UIConstantImmutable("ColorMain", "255,0,0"), false);
		catalog.addConstant(new UIConstantImmutable("PanelWidth_Terr", "500"), false);
		catalog.addConstant(new UIConstantImmutable("SkinColor_Default", "0,255,0"), false);
		catalog.addConstant(new UIConstantImmutable("DevOnly", "42"), true);
		
		assertEquals("literal", catalog.getConstantValue("literal", "Terr", false, "Default"));
		assertEquals("255,0,0", catalog.getConstantValue("#colormain", "Terr", false, "Default"));
		assertEquals("500", catalog.getConstantValue("##panelwidth", "Terr", false, "Default"));
		assertEquals("0,255,0", catalog.getConstantValue("###skincolor", "Terr", false, "Default"));
		assertEquals("DevOnly", catalog.getConstantValue("#DevOnly", "Terr", false, "Default"));
		assertEquals("42", catalog.getConstantValue("#devonly", "Terr", true, "Default"));
		
		// Override general constant (case-insensitive)
		catalog.addConstant(new UIConstantImmutable("colormain", "0,0,255"), false);
		assertEquals("0,0,255", catalog.getConstantValue("#ColorMain", "Terr", false, "Default"));
		assertEquals(3, catalog.getConstants().size());
		
		// Override blizz-only constant with general constant
		catalog.addConstant(new UIConstantImmutable("devonly", "99"), false);
		assertEquals("99", catalog.getConstantValue("#DevOnly", "Terr", false, "Default"));
		assertTrue(catalog.getBlizzOnlyConstants().isEmpty());
		assertEquals(4, catalog.getConstants().size());
		
		// Override general constant with blizz-only constant
		catalog.addConstant(new UIConstantImmutable("COLORMAIN", "1,2,3"), true);
		assertEquals("1,2,3", catalog.getConstantValue("#ColorMain", "Terr", true, "Default"));
		assertEquals("ColorMain", catalog.getConstantValue("#ColorMain", "Terr", false, "Default"));
		assertEquals(1, catalog.getBlizzOnlyConstants().size());
		assertEquals(3, catalog.getConstants().size());
	}
	
	@Test
	void templateIndexAndDeepCopy() throws UIException {
		final UICatalogImpl catalog = new UICatalogImpl();
		final UITemplate t1 = catalog.addTemplate("GameUI", new UIFrameMutable("FrameA", "Frame"), false);
		final UITemplate t2 = catalog.addTemplate("gameui", new UIFrameMutable("FrameB", "Frame"), false);
		final UITemplate dev = catalog.addTemplate("DevLayout", new UIFrameMutable("DevFrame", "Frame"), true);
		catalog.addConstant(new UIConstantImmutable("ExistingConst", "abc"), false);
		
		assertEquals(List.of(t1, t2), catalog.getTemplatesByFileName("GAMEUI"));
		assertEquals(2, catalog.getTemplatesOfPath("gameui").length);
		assertEquals(List.of(dev), catalog.getBlizzOnlyTemplatesByFileName("devlayout"));
		assertTrue(catalog.getTemplatesByFileName("missing").isEmpty());
		
		final UICatalogImpl copy = (UICatalogImpl) catalog.deepCopy();
		assertEquals("abc", copy.getConstantValue("#existingconst", "Terr", false, "Default"));
		assertEquals(1, copy.getBlizzOnlyTemplatesByFileName("DevLayout").size());
		
		copy.addTemplate("GameUI", new UIFrameMutable("FrameC", "Frame"), false);
		copy.addConstant(new UIConstantImmutable("CopiedConst", "123"), false);
		
		assertEquals(2, catalog.getTemplatesByFileName("GameUI").size());
		assertEquals(3, copy.getTemplatesByFileName("GameUI").size());
		assertEquals("CopiedConst", catalog.getConstantValue("#CopiedConst", "Terr", false, "Default"));
		assertEquals("123", copy.getConstantValue("#CopiedConst", "Terr", false, "Default"));
	}
}
