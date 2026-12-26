package dev.rngdropfx.fx;

/**
 * The camera move of a MovieMode film: the camera starts in front of the player, a little to
 * the side, pushes in towards the face until the item lands, then slowly circles around the
 * player while it rises like a crane and drifts back.
 * <p>
 * {@code dev.rngdropfx.mixin.CameraMixin} reads this every frame while a film runs. Only the
 * camera moves; the player keeps full control of movement and looking.
 */
public final class MovieCamera {
	/** Degrees per second the camera circles around the player. */
	static final float ORBIT_SPEED = 15.0F;
	/** The camera starts this many degrees to the side of the player's face. */
	static final float START_OFFSET = -35.0F;
	static final float START_DISTANCE = 5.6F;
	static final float CLOSE_DISTANCE = 3.3F;
	static final float MAX_DISTANCE = 6.5F;
	/** Seconds the push-in towards the player takes. */
	static final float PUSH_IN = 2.2F;
	static final float DRIFT_OUT = 0.22F;
	static final float START_PITCH = 6.0F;
	static final float END_PITCH = 22.0F;
	/** Seconds the crane move from {@link #START_PITCH} to {@link #END_PITCH} takes. */
	static final float CRANE = 12.0F;
	/**
	 * After the camera is placed, it looks this many degrees past the player, so the player
	 * stands beside the item in the middle of the screen instead of behind it. Turning (unlike
	 * moving sideways) can never put the camera into a wall.
	 */
	static final float FRAME_YAW = 17.0F;
	/** Looks a little higher than the player's eyes, so the player stands lower in the picture. */
	static final float FRAME_PITCH = -6.0F;

	private static boolean active;
	private static long startNanos;
	private static float startYaw;

	private MovieCamera() {
	}

	/** Starts circling around the player, beginning in front of their face. */
	static void start(float playerYaw) {
		active = true;
		startNanos = SceneTime.nanos();
		startYaw = playerYaw;
	}

	static void stop() {
		active = false;
	}

	public static boolean isActive() {
		return active;
	}

	private static float seconds() {
		return (SceneTime.nanos() - startNanos) / 1.0E9F;
	}

	/** Camera yaw in degrees for this frame. */
	public static float yaw() {
		return yawAt(startYaw, seconds());
	}

	/** Camera pitch in degrees for this frame (positive looks down). */
	public static float pitch() {
		return pitchAt(seconds());
	}

	/** Yaw the camera looks along once it is placed: {@link #yaw()} turned past the player. */
	public static float lookYaw() {
		return wrapDegrees(yaw() + FRAME_YAW);
	}

	/** Pitch the camera looks along once it is placed. */
	public static float lookPitch() {
		return pitch() + FRAME_PITCH;
	}

	/** Wanted distance from the player's eyes for this frame, before walls shorten it. */
	public static float distance() {
		return distanceAt(seconds());
	}

	/** Yaw that looks at the player's face (+180°), a little to the side, then circling. */
	static float yawAt(float playerYaw, float seconds) {
		float yaw = playerYaw + 180.0F + START_OFFSET + ORBIT_SPEED * Math.max(0.0F, seconds);
		return wrapDegrees(yaw);
	}

	static float pitchAt(float seconds) {
		float k = smooth(seconds / CRANE);
		return START_PITCH + (END_PITCH - START_PITCH) * k;
	}

	static float distanceAt(float seconds) {
		float s = Math.max(0.0F, seconds);
		if (s <= PUSH_IN) {
			return START_DISTANCE + (CLOSE_DISTANCE - START_DISTANCE) * smooth(s / PUSH_IN);
		}
		return Math.min(MAX_DISTANCE, CLOSE_DISTANCE + DRIFT_OUT * (s - PUSH_IN));
	}

	/** Smoothstep: starts and ends slowly. */
	private static float smooth(float x) {
		float k = x < 0.0F ? 0.0F : Math.min(x, 1.0F);
		return k * k * (3.0F - 2.0F * k);
	}

	/** Brings an angle into -180..180 degrees. */
	static float wrapDegrees(float degrees) {
		float wrapped = degrees % 360.0F;
		if (wrapped >= 180.0F) {
			wrapped -= 360.0F;
		}
		if (wrapped < -180.0F) {
			wrapped += 360.0F;
		}
		return wrapped;
	}
}
