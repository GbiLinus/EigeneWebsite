package dev.rngdropfx.fx;

/** The cocoon alone, to look at it from all sides: Reel with -Dlook=cocoon and an angle in degrees as the moment. */
final class Look {
	private Look() {
	}

	static PhoenixStory.Camera camera(double t) {
		double a = Math.toRadians(t);
		double far = Double.parseDouble(System.getProperty("far", "4.6"));
		double up = Math.toRadians(Double.parseDouble(System.getProperty("up", "10")));
		double z = Double.parseDouble(System.getProperty("z", "2.8"));
		return new PhoenixStory.Camera(new double[] {0.1 + Math.sin(a) * far * Math.cos(up), -0.6 - Math.cos(a) * far * Math.cos(up), z + far * Math.sin(up)}, new double[] {0.1, -0.6, z},
				Double.parseDouble(System.getProperty("fov", "48")), 0.0);
	}

	static BoxList boxes(double t) {
		BoxList to = new BoxList(3000);
		TarantulaCocoon.State s = new TarantulaCocoon.State();
		s.time = t;
		s.light = 1.0;
		s.core = TarantulaStory.Glow.gold(1.0).core();
		s.middle = TarantulaStory.Glow.gold(1.0).middle();
		java.util.Arrays.fill(s.torn, -1.0);
		int torn = Integer.getInteger("torn", 0);
		for (int i = 0; i < torn; i++) {
			s.torn[i] = 0.15 + 0.25 * (torn - 1 - i);
		}
		s.burst = Double.parseDouble(System.getProperty("burst", "-1"));
		to.push().move(0.1, -0.6, 2.8);
		new TarantulaCocoon(to).build(s);
		to.pop();
		return to;
	}
}
