package dev.rngdropfx.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

import dev.rngdropfx.DropPipeline;
import dev.rngdropfx.command.RngCommands;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.detect.DropCategory;
import dev.rngdropfx.detect.DropTier;
import dev.rngdropfx.fx.AnimationManager;
import dev.rngdropfx.items.IconTextures;
import dev.rngdropfx.items.ItemImages;
import dev.rngdropfx.items.SkyblockItemIndex;
import dev.rngdropfx.nucleus.NucleusDemo;
import dev.rngdropfx.stats.DropStats;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The settings menu, opened with {@code /rngmation}. Every effect can be switched on and off here;
 * changes are saved when the menu closes.
 */
public final class RngMenuScreen extends Screen {
	private enum Tab {
		GENERAL, EFFECTS, IMAGES, CUTSCENES, PLINKO, CATEGORIES;

		Component label() {
			return Component.translatable("rngdropfx.menu.tab." + name().toLowerCase(Locale.ROOT));
		}
	}

	private static final int ROW_HEIGHT = 24;
	private static final int CONTENT_TOP = 54;
	private static final String[] PREVIEW_ITEMS = {"Divan's Alloy", "Jade Dye", "Judgement Core", "Necron's Handle", "Flawless Jasper Gemstone",
			"Overflux Capacitor"};
	private static final Random RANDOM = new Random();
	private static Tab lastTab = Tab.GENERAL;

	private final Screen parent;
	private Tab tab;
	private boolean dirty;
	private int columns;
	private int columnWidth;
	private int contentLeft;
	private int slot;
	private int contentBottom;

	public RngMenuScreen(Screen parent) {
		super(Component.translatable("rngdropfx.menu.title"));
		this.parent = parent;
		this.tab = lastTab;
	}

	@Override
	protected void init() {
		Tab[] tabs = Tab.values();
		int tabWidth = Math.min(82, (width - 16) / tabs.length);
		int tabsLeft = (width - tabWidth * tabs.length) / 2;
		for (int i = 0; i < tabs.length; i++) {
			Tab target = tabs[i];
			Button button = Button.builder(target.label(), b -> switchTab(target))
					.bounds(tabsLeft + i * tabWidth + 1, 24, tabWidth - 2, 20)
					.build();
			button.active = target != tab;
			addRenderableWidget(button);
		}

		columns = tab == Tab.CATEGORIES || width >= 520 ? 3 : 2;
		columnWidth = Math.min(160, (width - 24 - (columns - 1) * 6) / columns);
		contentLeft = (width - (columns * columnWidth + (columns - 1) * 6)) / 2;
		slot = 0;
		contentBottom = CONTENT_TOP;

		switch (tab) {
			case GENERAL -> initGeneral();
			case EFFECTS -> initEffects();
			case IMAGES -> initImages();
			case CUTSCENES -> initCutscenes();
			case PLINKO -> initPlinko();
			case CATEGORIES -> initCategories();
		}

		int footerY = height - 26;
		int footerWidth = Math.min(120, (width - 24) / 3);
		int footerLeft = (width - footerWidth * 3 - 8) / 2;
		addRenderableWidget(Button.builder(Component.translatable("rngdropfx.menu.test_drop"), b -> testDrop())
				.bounds(footerLeft, footerY, footerWidth, 20)
				.tooltip(Tooltip.create(Component.translatable("rngdropfx.menu.test_drop.tip")))
				.build());
		addRenderableWidget(Button.builder(Component.translatable("rngdropfx.menu.demo"), b -> demo())
				.bounds(footerLeft + footerWidth + 4, footerY, footerWidth, 20)
				.tooltip(Tooltip.create(Component.translatable("rngdropfx.menu.demo.tip")))
				.build());
		addRenderableWidget(Button.builder(Component.translatable("rngdropfx.menu.done"), b -> onClose())
				.bounds(footerLeft + (footerWidth + 4) * 2, footerY, footerWidth, 20)
				.build());
	}

	/** Switches to a tab by name, e.g. "images". Used by the automated client test. */
	public void openTab(String name) {
		for (Tab candidate : Tab.values()) {
			if (candidate.name().equalsIgnoreCase(name)) {
				switchTab(candidate);
				return;
			}
		}
	}

	private void switchTab(Tab target) {
		tab = target;
		lastTab = target;
		rebuildWidgets();
	}

	// ----- Pages -----

	private void initGeneral() {
		RngConfig c = RngConfig.get();
		toggle("enabled", c.enabled, v -> c.enabled = v);
		toggle("only_hypixel", c.onlyOnHypixel, v -> c.onlyOnHypixel = v);
		tierCycle("min_tier", c.minTierValue(), v -> c.minTier = v.name());
		tierCycle("totem_tier", c.totemMinTierValue(), v -> c.totemMinTier = v.name());
		slider("hud_scale", 0.5, 2.0, 0.05, c.hudScaleValue(), v -> c.hudScale = (float) v, v -> String.format(Locale.ROOT, "%.2f×", v));
		slider("hud_offset", -100, 100, 1, c.hudYOffset, v -> c.hudYOffset = (int) Math.round(v), v -> String.valueOf((int) Math.round(v)));
		slider("duration", 0.3, 3.0, 0.05, c.durationMultiplierValue(), v -> c.durationMultiplier = (float) v,
				v -> String.format(Locale.ROOT, "%.2f×", v));
		slider("volume", 0.0, 2.0, 0.05, c.soundVolumeValue(), v -> c.soundVolume = (float) v,
				v -> Math.round(v * 100) + "%");
	}

	private void initEffects() {
		RngConfig c = RngConfig.get();
		toggle("banner", c.banner, v -> c.banner = v);
		toggle("sounds", c.sounds, v -> c.sounds = v);
		toggle("world_particles", c.worldParticles, v -> c.worldParticles = v);
		toggle("confetti", c.confetti, v -> c.confetti = v);
		toggle("screen_flash", c.screenFlash, v -> c.screenFlash = v);
		toggle("light_rays", c.lightRays, v -> c.lightRays = v);
		toggle("edge_glow", c.edgeGlow, v -> c.edgeGlow = v);
		toggle("screen_shake", c.screenShake, v -> c.screenShake = v);
		toggle("totem", c.totemAnimation, v -> c.totemAnimation = v);
		toggle("spawn_events", c.spawnEvents, v -> c.spawnEvents = v);
		toggle("good_catch", c.showGoodCatch, v -> c.showGoodCatch = v);
		String[] ranks = {"BRONZE", "SILVER", "GOLD", "DIAMOND"};
		String currentRank = ranks[Math.max(0, Math.min(3, c.trophyFishMinRankValue()))];
		add(CycleButton.builder((String rank) -> Component.translatable("rngdropfx.menu.rank." + rank.toLowerCase(Locale.ROOT)), currentRank)
				.withValues(ranks)
				.withTooltip(v -> Tooltip.create(tip("trophy_rank")))
				.create(0, 0, columnWidth, 20, label("trophy_rank"), (button, value) -> {
					c.trophyFishMinRank = value;
					changed();
				}));
	}

	private void initImages() {
		RngConfig c = RngConfig.get();
		ItemImages.Source current = ItemImages.Source.parse(c.itemImageSource);
		add(CycleButton.builder((ItemImages.Source source) -> Component.translatable(source.translationKey()), current)
				.withValues(ItemImages.Source.values())
				.withTooltip(v -> Tooltip.create(Component.translatable(v.translationKey() + ".tip")))
				.create(0, 0, columnWidth, 20, label("image_source"), (button, value) -> {
					c.itemImageSource = value.name();
					ItemImages.invalidate();
					changed();
				}));
		toggle("internet", c.internetAccess, v -> {
			c.internetAccess = v;
			ItemImages.invalidate();
			if (v && SkyblockItemIndex.state() != SkyblockItemIndex.State.READY) {
				SkyblockItemIndex.start();
			}
		});
		add(Button.builder(Component.translatable("rngdropfx.menu.reload_images"), b -> {
			IconTextures.clear();
			ItemImages.invalidate();
			if (RngConfig.get().internetAccess) {
				SkyblockItemIndex.refresh();
			}
		}).bounds(0, 0, columnWidth, 20).tooltip(Tooltip.create(tip("reload_images"))).build());
	}

	private void initCutscenes() {
		RngConfig c = RngConfig.get();
		toggle("cutscenes", c.cutscenes, v -> c.cutscenes = v);
		tierCycle("cutscene_tier", c.cutsceneMinTierValue(), v -> c.cutsceneMinTier = v.name());
		toggle("letterbox", c.cutsceneLetterbox, v -> c.cutsceneLetterbox = v);
		toggle("camera", c.cutsceneCamera, v -> c.cutsceneCamera = v);
		add(Button.builder(Component.translatable("rngdropfx.menu.test_cutscene"), b -> {
			closeAndRun(() -> AnimationManager.INSTANCE.triggerCutscene(
					RngCommands.sample(DropTier.PRAY_RNGESUS, DropCategory.SLAYER_VOIDGLOOM), DropStats.sessionTotal() + 1));
		}).bounds(0, 0, columnWidth, 20).build());
		add(Button.builder(Component.translatable("rngdropfx.menu.test_cutscene_max"), b -> {
			closeAndRun(() -> AnimationManager.INSTANCE.triggerCutscene(
					RngCommands.sample(DropTier.RNGESUS_INCARNATE, DropCategory.DUNGEONS), DropStats.sessionTotal() + 1));
		}).bounds(0, 0, columnWidth, 20).build());
	}

	private void initPlinko() {
		RngConfig c = RngConfig.get();
		toggle("plinko", c.plinko, v -> c.plinko = v);
		toggle("plinko_jackpot", c.plinkoJackpotDrop, v -> c.plinkoJackpotDrop = v);
		toggle("plinko_sounds", c.plinkoSounds, v -> c.plinkoSounds = v);
		add(Button.builder(Component.translatable("rngdropfx.menu.test_plinko"), b ->
				closeAndRun(() -> DropPipeline.playPlinko(NucleusDemo.rewards(null))))
				.bounds(0, 0, columnWidth, 20).build());
		add(Button.builder(Component.translatable("rngdropfx.menu.test_plinko_alloy"), b ->
				closeAndRun(() -> DropPipeline.playPlinko(NucleusDemo.rewards("Divan's Alloy"))))
				.bounds(0, 0, columnWidth, 20).build());
		add(Button.builder(Component.translatable("rngdropfx.menu.test_plinko_dye"), b ->
				closeAndRun(() -> DropPipeline.playPlinko(NucleusDemo.rewards("Jade Dye"))))
				.bounds(0, 0, columnWidth, 20).build());
	}

	private void initCategories() {
		RngConfig c = RngConfig.get();
		for (DropCategory category : DropCategory.values()) {
			Component name = Component.translatable(category.translationKey()).withColor(category.color());
			add(CycleButton.onOffBuilder(c.isCategoryEnabled(category))
					.withTooltip(v -> Tooltip.create(name))
					.create(0, 0, columnWidth, 20, name, (button, value) -> {
						c.categories.put(category.id(), value);
						changed();
					}));
		}
	}

	// ----- Widget helpers -----

	private static Component label(String key) {
		return Component.translatable("rngdropfx.menu.option." + key);
	}

	private static Component tip(String key) {
		return Component.translatable("rngdropfx.menu.option." + key + ".tip");
	}

	/** Places a widget in the next free cell of the grid. */
	private <T extends AbstractWidget> T add(T widget) {
		int column = slot % columns;
		int row = slot / columns;
		widget.setX(contentLeft + column * (columnWidth + 6));
		widget.setY(CONTENT_TOP + row * ROW_HEIGHT);
		widget.setWidth(columnWidth);
		slot++;
		contentBottom = Math.max(contentBottom, CONTENT_TOP + row * ROW_HEIGHT + 20);
		return addRenderableWidget(widget);
	}

	private void toggle(String key, boolean value, Consumer<Boolean> setter) {
		add(CycleButton.onOffBuilder(value)
				.withTooltip(v -> Tooltip.create(tip(key)))
				.create(0, 0, columnWidth, 20, label(key), (button, newValue) -> {
					setter.accept(newValue);
					changed();
				}));
	}

	private void tierCycle(String key, DropTier value, Consumer<DropTier> setter) {
		add(CycleButton.builder((DropTier tier) -> Component.translatable(tier.translationKey()).withColor(tier.color()), value)
				.withValues(DropTier.values())
				.withTooltip(v -> Tooltip.create(tip(key)))
				.create(0, 0, columnWidth, 20, label(key), (button, newValue) -> {
					setter.accept(newValue);
					changed();
				}));
	}

	private void slider(String key, double min, double max, double step, double value, DoubleConsumer setter, DoubleFunction<String> format) {
		Slider slider = new Slider(columnWidth, label(key), min, max, step, value, v -> {
			setter.accept(v);
			changed();
		}, format);
		slider.setTooltip(Tooltip.create(tip(key)));
		add(slider);
	}

	private void changed() {
		dirty = true;
	}

	/** A slider for a number between {@code min} and {@code max}, rounded to {@code step}. */
	private static final class Slider extends AbstractSliderButton {
		private final Component label;
		private final double min;
		private final double max;
		private final double step;
		private final DoubleConsumer setter;
		private final DoubleFunction<String> format;

		Slider(int width, Component label, double min, double max, double step, double current, DoubleConsumer setter,
				DoubleFunction<String> format) {
			super(0, 0, width, 20, Component.empty(), (Math.max(min, Math.min(max, current)) - min) / (max - min));
			this.label = label;
			this.min = min;
			this.max = max;
			this.step = step;
			this.setter = setter;
			this.format = format;
			updateMessage();
		}

		private double real() {
			double raw = min + value * (max - min);
			double rounded = Math.round(raw / step) * step;
			return Math.max(min, Math.min(max, rounded));
		}

		@Override
		protected void updateMessage() {
			if (label == null) {
				return;
			}
			setMessage(Component.empty().append(label).append(": ").append(format.apply(real())));
		}

		@Override
		protected void applyValue() {
			setter.accept(real());
		}
	}

	// ----- Actions -----

	private void testDrop() {
		DropCategory[] categories = DropCategory.values();
		DropCategory category = categories[RANDOM.nextInt(categories.length)];
		closeAndRun(() -> DropPipeline.play(RngCommands.sample(DropTier.CRAZY_RARE, category)));
	}

	private void demo() {
		closeAndRun(() -> {
			DropCategory[] categories = {DropCategory.GARDEN, DropCategory.FISHING, DropCategory.DUNGEONS,
					DropCategory.SLAYER_VOIDGLOOM, DropCategory.SLAYER_REVENANT};
			DropTier[] tiers = DropTier.values();
			for (int i = 0; i < tiers.length; i++) {
				DropPipeline.play(RngCommands.sample(tiers[i], categories[i]));
			}
		});
	}

	/** Closes the menu (so the animation is visible) and then runs the action. */
	private void closeAndRun(Runnable action) {
		onClose();
		action.run();
	}

	@Override
	public void removed() {
		if (dirty) {
			dirty = false;
			RngConfig.save();
		}
		super.removed();
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	// ----- Drawing -----

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		graphics.centeredText(font, title, width / 2, 9, 0xFFFFAA00);
		if (tab == Tab.IMAGES) {
			drawImageInfo(graphics);
		} else if (tab == Tab.PLINKO) {
			drawInfo(graphics, List.of(Component.translatable("rngdropfx.menu.info.plinko").withStyle(ChatFormatting.GRAY)));
		} else if (tab == Tab.CUTSCENES) {
			drawInfo(graphics, List.of(Component.translatable("rngdropfx.menu.info.cutscenes").withStyle(ChatFormatting.GRAY)));
		}
	}

	private void drawInfo(GuiGraphicsExtractor graphics, List<Component> lines) {
		int y = contentBottom + 8;
		int maxWidth = Math.min(width - 24, columns * columnWidth + (columns - 1) * 6);
		int left = (width - maxWidth) / 2;
		for (Component line : lines) {
			graphics.textWithWordWrap(font, line, left, y, maxWidth, 0xFFAAAAAA);
			y += font.split(line, maxWidth).size() * font.lineHeight + 2;
		}
	}

	private void drawImageInfo(GuiGraphicsExtractor graphics) {
		List<Component> lines = new ArrayList<>();
		MutableComponent list = switch (SkyblockItemIndex.state()) {
			case READY -> Component.translatable("rngdropfx.menu.info.items_ready", SkyblockItemIndex.size()).withStyle(ChatFormatting.GREEN);
			case LOADING -> Component.translatable("rngdropfx.menu.info.items_loading").withStyle(ChatFormatting.YELLOW);
			case FAILED -> Component.translatable("rngdropfx.menu.info.items_failed").withStyle(ChatFormatting.RED);
			case NOT_LOADED -> Component.translatable("rngdropfx.menu.info.items_off").withStyle(ChatFormatting.GRAY);
		};
		lines.add(list);
		boolean pack = false;
		for (String item : PREVIEW_ITEMS) {
			pack |= ItemImages.hasPackModel(item);
		}
		lines.add(Component.translatable(pack ? "rngdropfx.menu.info.pack_found" : "rngdropfx.menu.info.pack_missing")
				.withStyle(pack ? ChatFormatting.GREEN : ChatFormatting.GRAY));
		lines.add(Component.translatable(ItemImages.isCatharsisLoaded() ? "rngdropfx.menu.info.catharsis_found" : "rngdropfx.menu.info.catharsis_missing")
				.withStyle(ItemImages.isCatharsisLoaded() ? ChatFormatting.GREEN : ChatFormatting.GRAY));
		lines.add(Component.translatable("rngdropfx.menu.info.icons", IconTextures.loadedCount(), IconTextures.cachedCount())
				.withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("rngdropfx.menu.info.furfsky").withStyle(ChatFormatting.DARK_GRAY));
		drawInfo(graphics, lines);

		// Preview of a few items with the current setting.
		int size = 24;
		int gap = 10;
		int total = PREVIEW_ITEMS.length * size + (PREVIEW_ITEMS.length - 1) * gap;
		int left = (width - total) / 2;
		int y = height - 26 - size - 10;
		if (y < contentBottom + 60) {
			return;
		}
		for (int i = 0; i < PREVIEW_ITEMS.length; i++) {
			int x = left + i * (size + gap);
			graphics.fill(x - 2, y - 2, x + size + 2, y + size + 2, 0x66000000);
			ItemImages.draw(graphics, PREVIEW_ITEMS[i], new ItemStack(Items.BARRIER), x + size / 2.0F, y + size / 2.0F, size);
		}
	}
}
