package dev.rngdropfx.fx;

/** Things of the film alone, to look at them from all sides: Reel with -Dlook=spider and an angle in degrees as the moment. */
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
		String look = System.getProperty("look");
		if (look.equals("hero")) {
			double[][] poses = {TarantulaHero.STAND, TarantulaHero.LOOK_UP, TarantulaHero.READY, TarantulaHero.LEAP, TarantulaHero.SLASH, TarantulaHero.LAND, TarantulaHero.WATCH};
			double[] pose = poses[Integer.getInteger("pose", 0)];
			to.push().stand(0.1, -0.6, Double.parseDouble(System.getProperty("z", "1")) - 1.0, new double[] {1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, -1.0, 0.0});
			new TarantulaHero(to, false).build(pose, TarantulaHero.reach(pose), 0.4);
			to.pop();
			return to;
		}
		if (look.equals("cocoon")) {
			TarantulaCocoon.State s = new TarantulaCocoon.State();
			s.time = t;
			s.light = 1.0;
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
		TarantulaSpider spider = new TarantulaSpider(to);
		TarantulaSpider.Pose p = new TarantulaSpider.Pose();
		p.time = t * 0.01;
		p.threat = Double.parseDouble(System.getProperty("threat", "0"));
		p.curl = Double.parseDouble(System.getProperty("curl", "0"));
		p.limp = Double.parseDouble(System.getProperty("limp", "0"));
		p.mouth = Double.parseDouble(System.getProperty("mouth", "0"));
		if (Boolean.getBoolean("level")) {
			to.push().move(0.1, -0.6, 2.8);
		} else {
			to.push().stand(0.1, -0.6, 2.8, new double[] {-1.0, 0.0, 0.0, 0.0, -0.74, -0.67, 0.0, -0.67, 0.74});
		}
		spider.build(p, 0);
		to.pop();
		to.of(BoxList.SILK).paint(TarantulaCave.SILK).bar(spider.thread[0], spider.thread[1], spider.thread[2], spider.thread[0], spider.thread[1], 14.0, 0.02, 0.02);
		return to;
	}
}
