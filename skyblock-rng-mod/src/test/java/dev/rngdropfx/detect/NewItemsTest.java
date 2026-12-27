package dev.rngdropfx.detect;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class NewItemsTest {
	@Test
	void onlyWhatWasNeverThereIsNew() {
		NewItems items = new NewItems();
		items.start(Map.of("armor", 1, "claw", 2));
		assertEquals(List.of(), items.look(Map.of("armor", 1, "claw", 2)));
		assertEquals(List.of("claw", "horn"), items.look(Map.of("armor", 1, "claw", 3, "horn", 1)));
		assertEquals(List.of(), items.look(Map.of("claw", 3, "horn", 1)));
		// Dropped and picked up again.
		assertEquals(List.of(), items.look(Map.of("claw", 1)));
		assertEquals(List.of(), items.look(Map.of("armor", 1, "claw", 3, "horn", 1)));
	}

	@Test
	void whatComesOutOfAMenuIsNotNew() {
		NewItems items = new NewItems();
		items.start(Map.of());
		items.accept(Map.of("bought", 1));
		assertEquals(List.of("found"), items.look(Map.of("bought", 1, "found", 1)));
	}
}
