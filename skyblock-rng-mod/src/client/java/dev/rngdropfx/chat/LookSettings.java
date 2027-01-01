package dev.rngdropfx.chat;

/** A {@link TextLook} as the settings file keeps it. */
public final class LookSettings {
	public boolean on;
	/** One to five colours ("#2B5BD7 #FFFFFF") or RAINBOW. */
	public String colors = "#FFFFFF";
	/** A {@link TextFx.Effect}. */
	public String effect = "NONE";
	/** A {@link TextFx.Motion}. */
	public String motion = "NONE";
	/** How fast effect and motion run; 0 stands still. */
	public float speed = 1.0F;
	public boolean bold;
	public boolean italic;
	public boolean underline;

	private transient TextLook look;
	private transient String lookColors;

	public LookSettings() {
	}

	public LookSettings(boolean on, String colors, TextFx.Effect effect) {
		this.on = on;
		this.colors = colors;
		this.effect = effect.name();
	}

	/** The look; the same object as long as nothing was changed. */
	public TextLook look() {
		TextFx.Effect chosen = TextFx.Effect.parse(effect);
		TextFx.Motion moved = TextFx.Motion.parse(motion);
		TextLook known = look;
		if (known == null || known.effect() != chosen || known.motion() != moved || known.speed() != speed || known.bold() != bold
				|| known.italic() != italic || known.underline() != underline || !colors.equals(lookColors)) {
			known = new TextLook(TextLook.parse(colors), chosen, moved, speed, bold, italic, underline);
			look = known;
			lookColors = colors;
		}
		return known;
	}

	/** Values a hand-edited file may hold are put right. */
	public void repair() {
		colors = TextLook.write(TextLook.parse(colors));
		effect = TextFx.Effect.parse(effect).name();
		motion = TextFx.Motion.parse(motion).name();
		speed = Float.isFinite(speed) ? Math.max(0.0F, Math.min(3.0F, speed)) : 1.0F;
	}
}
