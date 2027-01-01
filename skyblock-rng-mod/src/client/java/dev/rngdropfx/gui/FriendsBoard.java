package dev.rngdropfx.gui;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.rngdropfx.chat.NameStyle;
import dev.rngdropfx.config.RngConfig;
import dev.rngdropfx.ui.Theme;
import dev.rngdropfx.ui.UiDraw;
import dev.rngdropfx.users.ModUsers;
import dev.rngdropfx.users.UserCard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Friends by code, which needs no list and no internet: your own code to give away, a friend's code from the clipboard, and
 * everybody whose code was taken in, in the look they gave their name.
 */
final class FriendsBoard extends Rows.Row {
	private static final int TOP = 26;
	private static final int LINE = 18;
	private static final long SAID = 5000L;
	private static final long ARMED = 3000L;

	private final int[][] buttons = new int[2][3];
	private final Map<String, Float> hovers = new HashMap<>();
	private String said = "";
	private boolean saidWell;
	private long saidAt;
	private String armed = "";
	private long armedAt;

	FriendsBoard(String title) {
		super(title, "");
	}

	private static String tr(String key, Object... args) {
		return Component.translatable("rngdropfx.users." + key, args).getString();
	}

	@Override
	String searchText() {
		StringBuilder text = new StringBuilder(super.searchText()).append(" freunde friends code tag");
		for (UserCard friend : ModUsers.friends()) {
			text.append(' ').append(friend.name().toLowerCase(Locale.ROOT));
		}
		return text.toString();
	}

	@Override
	boolean highlights() {
		return false;
	}

	private boolean saying() {
		return !said.isEmpty() && System.currentTimeMillis() - saidAt < SAID;
	}

	private void say(boolean well, String text) {
		said = text;
		saidWell = well;
		saidAt = System.currentTimeMillis();
	}

	private int listTop() {
		return TOP + (saying() ? 14 : 0);
	}

	@Override
	int height(RngMenuScreen ui, int width) {
		List<UserCard> friends = ModUsers.friends();
		return listTop() + (friends.isEmpty() ? Rows.wrap(ui.font(), tr("friends.none"), width - 2 * Rows.PAD_X, 4).size() * 10 + 8 : friends.size() * LINE + 4);
	}

	/** The name as the chat shows it with the mod: in its look, with the sign behind it. */
	static Component shown(UserCard card) {
		Component name = Component.literal(card.name()).withColor(0x55FFFF);
		return NameStyle.apply(name, card.name(), card.looks(), ModUsers.sign(false));
	}

	@Override
	void render(GuiGraphicsExtractor graphics, RngMenuScreen ui, int mouseX, int mouseY, boolean hovered) {
		Font font = ui.font();
		String[] labels = {tr("friends.copy"), tr("friends.take")};
		int buttonX = x + Rows.PAD_X;
		for (int i = 0; i < labels.length; i++) {
			int width = Rows.buttonWidth(font, labels[i]);
			buttons[i] = new int[] {buttonX, y + 5, width};
			boolean over = hovered && overButton(i, mouseX, mouseY);
			Rows.drawButton(graphics, font, ui.palette(), buttonX, y + 5, width, 16, labels[i], i == 0, hover("button" + i, over, ui));
			if (over) {
				ui.tooltip(Component.translatable(i == 0 ? "rngdropfx.users.friends.copy.tip" : "rngdropfx.users.friends.take.tip"), mouseX, mouseY);
			}
			buttonX += width + 4;
		}
		if (saying()) {
			UiDraw.text(graphics, font, UiDraw.ellipsize(font, said, w - 2 * Rows.PAD_X), x + Rows.PAD_X, y + TOP + 1, Theme.argb(1.0F, saidWell ? Theme.SUCCESS : Theme.WARNING));
		}
		int top = y + listTop();
		List<UserCard> friends = ModUsers.friends();
		if (friends.isEmpty()) {
			for (String line : Rows.wrap(font, tr("friends.none"), w - 2 * Rows.PAD_X, 4)) {
				UiDraw.text(graphics, font, line, x + Rows.PAD_X, top + 2, Theme.argb(1.0F, Theme.TEXT_MUTED));
				top += 10;
			}
			return;
		}
		Font game = Minecraft.getInstance().font;
		for (UserCard friend : friends) {
			if (top + LINE > 0 && top < ui.height) {
				boolean over = hovered && mouseY >= top && mouseY < top + LINE && mouseX >= x + 4 && mouseX < x + w - 4;
				UiDraw.roundRect(graphics, x + 4, top, x + w - 4, top + LINE - 2, 4, Theme.argb(over ? 1.0F : 0.6F, over ? Theme.HOVER : Theme.TILE));
				graphics.text(game, shown(friend), x + 12, top + 4, 0xFFFFFFFF, true);
				boolean overDelete = over && mouseX >= x + w - 22;
				boolean sure = armed(friend);
				UiDraw.text(graphics, font, "✕", x + w - 17, top + 4, Theme.argb(1.0F, sure ? Theme.DANGER : overDelete ? Theme.TEXT : Theme.TEXT_FAINT));
				if (overDelete) {
					ui.tooltip(Component.translatable(sure ? "rngdropfx.users.friends.delete_sure" : "rngdropfx.users.friends.delete"), mouseX, mouseY);
				}
			}
			top += LINE;
		}
	}

	private float hover(String key, boolean over, RngMenuScreen ui) {
		float value = UiDraw.approach(hovers.getOrDefault(key, 0.0F), over ? 1.0F : 0.0F, ui.dt(), 16.0F);
		hovers.put(key, value);
		return value;
	}

	private boolean armed(UserCard friend) {
		return friend.id().equals(armed) && System.currentTimeMillis() - armedAt < ARMED;
	}

	private boolean overButton(int index, double mouseX, double mouseY) {
		int[] box = buttons[index];
		return mouseX >= box[0] && mouseX < box[0] + box[2] && mouseY >= box[1] && mouseY < box[1] + 16;
	}

	private UserCard friendAt(double mouseY) {
		int index = (int) Math.floor((mouseY - y - listTop()) / LINE);
		List<UserCard> friends = ModUsers.friends();
		return index >= 0 && index < friends.size() ? friends.get(index) : null;
	}

	@Override
	boolean clickableAt(double mouseX, double mouseY) {
		return overButton(0, mouseX, mouseY) || overButton(1, mouseX, mouseY) || mouseX >= x + w - 22 && mouseX < x + w - 4 && friendAt(mouseY) != null;
	}

	@Override
	boolean click(RngMenuScreen ui, double mouseX, double mouseY, int button) {
		if (overButton(0, mouseX, mouseY)) {
			ui.clickSound(1.2F);
			String code = ownCode();
			Minecraft.getInstance().keyboardHandler.setClipboard(code);
			say(true, tr("friends.copied"));
			return true;
		}
		if (overButton(1, mouseX, mouseY)) {
			ui.clickSound(1.1F);
			UserCard card = UserCard.ofCode(Minecraft.getInstance().keyboardHandler.getClipboard());
			say(add(card), result(card));
			return true;
		}
		UserCard friend = mouseX >= x + w - 22 && mouseX < x + w - 4 ? friendAt(mouseY) : null;
		if (friend == null) {
			return false;
		}
		if (armed(friend)) {
			ModUsers.removeFriend(friend);
			armed = "";
			ui.clickSound(0.8F);
		} else {
			armed = friend.id();
			armedAt = System.currentTimeMillis();
			ui.clickSound(1.0F);
		}
		return true;
	}

	/** Your own card as a code, as your name looks now. */
	static String ownCode() {
		User user = Minecraft.getInstance().getUser();
		return UserCard.own(user.getProfileId(), user.getName(), RngConfig.get(), System.currentTimeMillis()).code();
	}

	private static boolean own(UserCard card) {
		return card.name().equals(NameStyle.ownName());
	}

	private static boolean add(UserCard card) {
		return card != null && !own(card) && ModUsers.addFriend(card);
	}

	private static String result(UserCard card) {
		return card == null ? tr("friends.bad") : own(card) ? tr("friends.self") : ModUsers.friends().contains(card) ? tr("friends.added", card.name()) : tr("friends.full");
	}

	/** Takes in a code from the chat command. */
	static Component take(String code) {
		UserCard card = UserCard.ofCode(code);
		add(card);
		return Component.literal(result(card));
	}
}
