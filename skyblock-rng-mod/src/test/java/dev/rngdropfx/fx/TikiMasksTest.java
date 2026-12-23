package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import dev.rngdropfx.fx.TikiMasks.Box;
import dev.rngdropfx.fx.TikiMasks.Group;
import org.junit.jupiter.api.Test;

class TikiMasksTest {
	@Test
	void everyMaskIsThereWithTwoEyesAndAMouth() {
		assertEquals(5, TikiMasks.masks().size());
		for (String name : List.of("angry", "laughing", "tongue", "bird", "chief")) {
			List<Box> boxes = TikiMasks.masks().get(name);
			long left = boxes.stream().filter(box -> box.group() == Group.EYE && box.x() + box.w() <= 0).count();
			long right = boxes.stream().filter(box -> box.group() == Group.EYE && box.x() >= 0).count();
			assertTrue(left > 0 && left == right, name + " has " + left + " and " + right + " eyes");
			assertTrue(boxes.stream().anyMatch(box -> box.group() == Group.JAW), name + " cannot open its mouth");
		}
	}

	@Test
	void theirWoodLiesOnTheSheet() {
		TikiMasks.masks().forEach((name, boxes) -> {
			for (Box box : boxes) {
				// As in the skins of the game: the sides in one row, top and bottom above it.
				assertTrue(box.u() >= 0 && box.u() + 2 * (box.w() + box.d()) <= TikiMasks.SHEET, name + " " + box);
				assertTrue(box.v() >= 0 && box.v() + box.h() + box.d() <= TikiMasks.SHEET, name + " " + box);
			}
		});
	}
}
