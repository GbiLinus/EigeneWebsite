package dev.rngdropfx.stats;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropTier;

class AlbumTest {
	private static Trophies.Trophy trophy(String item, DropCategory category, DropTier tier, long time, long coins) {
		Trophies.Trophy trophy = new Trophies.Trophy();
		trophy.id = item + time;
		trophy.item = item;
		trophy.category = category.name();
		trophy.tier = tier.name();
		trophy.time = time;
		trophy.coins = coins;
		return trophy;
	}

	private static Album.Page page(List<Album.Page> pages, DropCategory category) {
		for (Album.Page page : pages) {
			if (page.category() == category) {
				return page;
			}
		}
		return null;
	}

	@Test
	void everyKnownDropHasANumberedPlace() {
		List<Album.Page> pages = Album.build(List.of());
		Album.Page revenant = page(pages, DropCategory.SLAYER_REVENANT);
		assertNotNull(revenant);
		assertTrue(revenant.total() >= 12, "places: " + revenant.total());
		assertEquals(1, revenant.stickers().get(0).number());
		assertEquals("Foul Flesh", revenant.stickers().get(0).name());
		// From the commonest to the rarest: the Warden Heart is near the end.
		Album.Sticker last = revenant.stickers().get(revenant.total() - 1);
		assertEquals(DropTier.RNGESUS_INCARNATE, last.tier());
		assertEquals(0, revenant.collected());
		assertFalse(revenant.complete());
		// The Spirit Sceptre is never a drop, so it has no place.
		for (Album.Page page : pages) {
			for (Album.Sticker sticker : page.stickers()) {
				assertFalse(sticker.name().toLowerCase().contains("spirit sceptre"));
			}
		}
	}

	@Test
	void repeatedFindsCountUpOnOneSticker() {
		List<Trophies.Trophy> trophies = new ArrayList<>();
		trophies.add(trophy("Foul Flesh", DropCategory.SLAYER_REVENANT, DropTier.RARE, 3000L, 10_000L));
		trophies.add(trophy("Foul Flesh", DropCategory.SLAYER_REVENANT, DropTier.RARE, 1000L, 12_000L));
		trophies.add(trophy("2x Foul Flesh", DropCategory.SLAYER_REVENANT, DropTier.RARE, 2000L, -1L));
		trophies.add(trophy("Warden Heart", DropCategory.SLAYER_REVENANT, DropTier.RNGESUS_INCARNATE, 4000L, 50_000_000L));
		List<Album.Page> pages = Album.build(trophies);
		Album.Page revenant = page(pages, DropCategory.SLAYER_REVENANT);
		Album.Found flesh = revenant.found().get("foulflesh");
		assertNotNull(flesh);
		assertEquals(3, flesh.count());
		assertEquals(1000L, flesh.first());
		assertEquals(3000L, flesh.last());
		assertEquals(12_000L, flesh.bestCoins());
		assertEquals(2, revenant.collected());
		assertEquals(4, revenant.drops());
		assertTrue(revenant.extras().isEmpty());
		assertEquals(2, Album.progress(pages)[0]);
	}

	@Test
	void aDropIsFiledUnderItsOwnEvent() {
		// Recorded as "general", but the drop list knows the Warden Heart from the Revenant Horror.
		List<Album.Page> pages = Album.build(List.of(trophy("Warden Heart", DropCategory.GENERAL, DropTier.RNGESUS_INCARNATE, 1L, -1L)));
		assertEquals(1, page(pages, DropCategory.SLAYER_REVENANT).collected());
		assertNull(page(pages, DropCategory.GENERAL), "an empty general page is left out");
	}

	@Test
	void unknownDropsAreExtrasOnTheirPage() {
		List<Trophies.Trophy> trophies = new ArrayList<>();
		trophies.add(trophy("Mystery Widget", DropCategory.MINING, DropTier.CRAZY_RARE, 1L, -1L));
		trophies.add(trophy("Mystery Widget", DropCategory.MINING, DropTier.PRAY_RNGESUS, 2L, -1L));
		Album.Page mining = page(Album.build(trophies), DropCategory.MINING);
		assertEquals(1, mining.extras().size());
		assertEquals(2, mining.extras().get(0).count());
		assertEquals(DropTier.PRAY_RNGESUS, mining.extras().get(0).bestTier());
		assertEquals(0, mining.collected());
	}

	@Test
	void clipsSavedByHandAreNotStickers() {
		Trophies.Trophy manual = trophy("Clip", DropCategory.GENERAL, DropTier.RARE, 1L, -1L);
		manual.manual = true;
		assertNull(page(Album.build(List.of(manual)), DropCategory.GENERAL));
	}

	@Test
	void aFullPageIsComplete() {
		List<Album.Page> empty = Album.build(List.of());
		Album.Page rift = page(empty, DropCategory.SLAYER_RIFTSTALKER);
		List<Trophies.Trophy> trophies = new ArrayList<>();
		long time = 1L;
		for (Album.Sticker sticker : rift.stickers()) {
			trophies.add(trophy(sticker.name(), DropCategory.SLAYER_RIFTSTALKER, sticker.tier(), time++, -1L));
		}
		assertTrue(page(Album.build(trophies), DropCategory.SLAYER_RIFTSTALKER).complete());
	}

	@Test
	void anAlbumLongerThanTheListLosesNoFind() {
		List<Trophies.Trophy> all = new ArrayList<>();
		// The oldest find of all is the only one of its item; then 700 of two others, some with a clip.
		all.add(trophy("Warden Heart", DropCategory.SLAYER_REVENANT, DropTier.RNGESUS_INCARNATE, 1, 90_000_000));
		for (int i = 2; i <= 701; i++) {
			Trophies.Trophy find = trophy(i % 2 == 0 ? "Foul Flesh" : "Beheaded Horror", DropCategory.SLAYER_REVENANT,
					i == 2 ? DropTier.CRAZY_RARE : DropTier.RARE, i, i == 3 ? 5_000 : 100);
			if (i % 100 == 0) {
				find.clip = i + ".avi";
			}
			all.add(0, find);
		}
		// Looked at first: shortening changes the finds themselves.
		Album.Page before = page(Album.build(all), DropCategory.SLAYER_REVENANT);
		// As in the game: one more every time, shortened every time.
		List<Trophies.Trophy> kept = new ArrayList<>();
		for (int i = all.size() - 1; i >= 0; i--) {
			kept.add(0, all.get(i));
			Trophies.shorten(kept, 50);
		}
		assertEquals(50, kept.size());
		assertEquals(7, kept.stream().filter(Trophies.Trophy::hasClip).count());
		Album.Page after = page(Album.build(kept), DropCategory.SLAYER_REVENANT);
		assertEquals(before.collected(), after.collected());
		assertEquals(701, after.drops());
		for (String key : List.of("wardenheart", "foulflesh", "beheadedhorror")) {
			Album.Found was = before.found().get(key);
			Album.Found is = after.found().get(key);
			assertEquals(was.count(), is.count(), key);
			assertEquals(was.first(), is.first(), key);
			assertEquals(was.last(), is.last(), key);
			assertEquals(was.bestCoins(), is.bestCoins(), key);
			assertEquals(was.bestTier(), is.bestTier(), key);
		}
		long worth = 0L;
		for (Trophies.Trophy trophy : kept) {
			worth += trophy.coins + trophy.moreCoins;
		}
		assertEquals(90_000_000L + 5_000L + 699 * 100L, worth);
	}

	@Test
	void moreItemsThanThePlacesOfTheListAllStay() {
		List<Trophies.Trophy> kept = new ArrayList<>();
		for (int i = 0; i < 60; i++) {
			kept.add(0, trophy("Thing " + (char) ('a' + i % 26) + (char) ('a' + i / 26), DropCategory.GENERAL, DropTier.RARE, i + 1, -1));
			Trophies.shorten(kept, 50);
		}
		assertEquals(60, kept.size());
	}
}
