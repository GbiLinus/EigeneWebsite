package dev.rngdropfx.clips;

import java.util.ArrayList;
import java.util.List;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.TargetDataLine;

import dev.rngdropfx.RngDropFxClient;

/**
 * Records the microphone into a {@link PcmRing} on its own thread, with Java's sound API. Nothing
 * leaves the computer: the sound only ends up in clips saved on this computer.
 */
final class MicRecorder {
	static final int SAMPLE_RATE = 48_000;
	private static final AudioFormat FORMAT = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);

	/** What the microphone is doing, for the menu. */
	enum State {
		OFF, STARTING, RECORDING, NO_DEVICE, FAILED
	}

	private final PcmRing ring;
	private volatile State state = State.OFF;
	private volatile boolean running;
	/** Each start gets a new number; an old thread that sees another number ends. */
	private volatile int generation;
	private Thread thread;
	private String device = "";

	MicRecorder(PcmRing ring) {
		this.ring = ring;
	}

	/** Microphones that can record, by name; the first entry of the menu is the default device. */
	static List<String> devices() {
		List<String> names = new ArrayList<>();
		try {
			DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
			for (Mixer.Info mixer : AudioSystem.getMixerInfo()) {
				try {
					if (AudioSystem.getMixer(mixer).isLineSupported(info)) {
						names.add(mixer.getName());
					}
				} catch (RuntimeException e) {
					// A broken driver: leave it out.
				}
			}
		} catch (RuntimeException | LinkageError e) {
			RngDropFxClient.LOGGER.debug("Clips: no sound devices: {}", e.toString());
		}
		return names;
	}

	State state() {
		return state;
	}

	String device() {
		return device;
	}

	/** Starts recording from this device ("" for the default one); does nothing if it already records from it. */
	synchronized void start(String deviceName) {
		String wanted = deviceName == null ? "" : deviceName;
		if (running && wanted.equals(device)) {
			return;
		}
		stop();
		device = wanted;
		running = true;
		state = State.STARTING;
		int mine = ++generation;
		thread = new Thread(() -> run(mine), "RNG Drop FX microphone");
		thread.setDaemon(true);
		thread.start();
	}

	synchronized void stop() {
		running = false;
		generation++;
		if (thread != null) {
			thread.interrupt();
			thread = null;
		}
		ring.clear();
		state = State.OFF;
	}

	private TargetDataLine open() throws LineUnavailableException {
		if (!device.isEmpty()) {
			for (Mixer.Info mixer : AudioSystem.getMixerInfo()) {
				if (mixer.getName().equals(device)) {
					return (TargetDataLine) AudioSystem.getMixer(mixer).getLine(new DataLine.Info(TargetDataLine.class, FORMAT));
				}
			}
		}
		return AudioSystem.getTargetDataLine(FORMAT);
	}

	private void run(int mine) {
		TargetDataLine line;
		try {
			line = open();
			line.open(FORMAT, SAMPLE_RATE / 5 * 2);
			line.start();
		} catch (LineUnavailableException | IllegalArgumentException | SecurityException e) {
			RngDropFxClient.LOGGER.warn("Clips: no microphone: {}", e.toString());
			if (generation == mine) {
				state = State.NO_DEVICE;
			}
			return;
		} catch (RuntimeException | LinkageError e) {
			RngDropFxClient.LOGGER.warn("Clips: the microphone cannot be opened", e);
			if (generation == mine) {
				state = State.FAILED;
			}
			return;
		}
		if (generation == mine) {
			state = State.RECORDING;
		}
		byte[] bytes = new byte[SAMPLE_RATE / 50 * 2];
		short[] samples = new short[bytes.length / 2];
		try {
			while (running && generation == mine) {
				int read = line.read(bytes, 0, bytes.length);
				if (read <= 0) {
					continue;
				}
				int count = read / 2;
				for (int i = 0; i < count; i++) {
					samples[i] = (short) ((bytes[i * 2] & 0xFF) | bytes[i * 2 + 1] << 8);
				}
				if (generation == mine) {
					ring.write(samples, count, System.nanoTime());
				}
			}
		} catch (RuntimeException e) {
			RngDropFxClient.LOGGER.warn("Clips: the microphone stopped", e);
			if (generation == mine) {
				state = State.FAILED;
			}
		} finally {
			line.stop();
			line.close();
		}
		if (generation == mine && state == State.RECORDING) {
			state = State.OFF;
		}
	}
}
