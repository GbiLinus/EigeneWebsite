package dev.rngdropfx.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

class SolidItemTest {
	private static String key(float[] face, int corner) {
		StringBuilder key = new StringBuilder();
		for (int k = 0; k < 3; k++) {
			key.append(Math.round(face[corner * 3 + k] * 2000.0F)).append(' ');
		}
		return key.toString();
	}

	/** Without a hole every edge of a face is the edge of exactly one other face, which runs along it the other way. */
	@Test
	void cubeHasNoGaps() {
		SolidItem body = SolidItem.forTest(null);
		Map<String, Integer> edges = new HashMap<>();
		for (int face = 0; face < body.faces(); face++) {
			float[] corners = body.face(face);
			for (int c = 0; c < 4; c++) {
				edges.merge(key(corners, c) + "> " + key(corners, (c + 1) % 4), 1, Integer::sum);
			}
		}
		int open = 0;
		for (Map.Entry<String, Integer> edge : edges.entrySet()) {
			String[] ends = edge.getKey().split("> ");
			if (edge.getValue() != 1 || edges.getOrDefault(ends[1] + "> " + ends[0], 0) != 1) {
				if (open++ < 5) {
					System.out.println("open: " + edge.getKey() + " x" + edge.getValue());
				}
			}
		}
		assertEquals(0, open);
	}

	/** Every face shows its outside: seen from outside its corners run clockwise. */
	@Test
	void facesLookOutwards() {
		for (boolean[] hat : new boolean[][] {null, checked()}) {
			SolidItem body = SolidItem.forTest(hat);
			assertTrue(body.faces() > 300);
			for (int face = 0; face < body.faces(); face++) {
				float[] p = body.face(face);
				float[] n = body.normal(face, 0);
				float ex = p[6] - p[0];
				float ey = p[7] - p[1];
				float ez = p[8] - p[2];
				float fx = p[9] - p[3];
				float fy = p[10] - p[4];
				float fz = p[11] - p[5];
				float out = (ey * fz - ez * fy) * n[0] + (ez * fx - ex * fz) * n[1] + (ex * fy - ey * fx) * n[2];
				assertTrue(out < 0.0F, "face " + face + " " + java.util.Arrays.toString(p));
			}
		}
	}

	private static boolean[] checked() {
		boolean[] cells = new boolean[64];
		for (int i = 0; i < 64; i++) {
			cells[i] = (i + i / 8) % 2 == 0;
		}
		return cells;
	}
}
