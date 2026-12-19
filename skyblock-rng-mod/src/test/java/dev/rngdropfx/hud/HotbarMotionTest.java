package dev.rngdropfx.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HotbarMotionTest {
	@Test
	void startsOnTheSlot() {
		HotbarMotion motion = new HotbarMotion();
		assertEquals(4.0F, motion.update(4, 0.016F, true), 0.0001F);
		assertEquals(1.0F, motion.popScale(), 0.0001F);
	}

	@Test
	void slidesShootsPastAndSettles() {
		HotbarMotion motion = new HotbarMotion();
		motion.update(0, 0.016F, true);
		float max = 0.0F;
		float position = 0.0F;
		boolean between = false;
		for (int frame = 0; frame < 120; frame++) {
			position = motion.update(3, 1.0F / 60.0F, true);
			max = Math.max(max, position);
			between |= position > 0.5F && position < 2.5F;
		}
		assertTrue(between, "it slides through the slots between");
		assertTrue(max > 3.02F && max < 3.4F, "a little past the slot: " + max);
		assertEquals(3.0F, position, 0.0001F);
	}

	@Test
	void popsWhenTheSlotChanges() {
		HotbarMotion motion = new HotbarMotion();
		motion.update(0, 0.016F, true);
		motion.update(1, 0.0F, true);
		assertEquals(1.0F, motion.popScale(), 0.001F);
		motion.update(1, HotbarMotion.POP_SECONDS / 2.0F, true);
		assertTrue(motion.popScale() > 1.15F, "pop " + motion.popScale());
		// Frames are at most 0.1 s long; a few more and the pop is over.
		for (int frame = 0; frame < 3; frame++) {
			motion.update(1, 0.1F, true);
		}
		assertEquals(1.0F, motion.popScale(), 0.0001F);
	}

	@Test
	void withoutAnimationItJumps() {
		HotbarMotion motion = new HotbarMotion();
		motion.update(0, 0.016F, false);
		assertEquals(8.0F, motion.update(8, 0.016F, false), 0.0001F);
		assertEquals(1.0F, motion.popScale(), 0.0001F);
	}

	@Test
	void aLongFrameDoesNotExplode() {
		HotbarMotion motion = new HotbarMotion();
		motion.update(0, 0.016F, true);
		float position = motion.update(8, 5.0F, true);
		assertTrue(position > -1.0F && position < 9.5F, "position " + position);
	}

	@Test
	void popScaleCurve() {
		assertEquals(1.0F, HotbarMotion.popScale(0.0F), 0.0001F);
		assertEquals(1.0F, HotbarMotion.popScale(1.0F), 0.0001F);
		assertTrue(HotbarMotion.popScale(0.4F) > 1.15F);
	}
}
