package dev.rngdropfx.items;

import java.io.IOException;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Downloads in the background. Nothing here ever runs on the render thread. */
public final class Net {
	/** One thread is enough and keeps the load on the public APIs low. */
	public static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "RNG Drop FX downloader");
		thread.setDaemon(true);
		thread.setPriority(Thread.NORM_PRIORITY - 1);
		return thread;
	});

	/** No personal data is sent: only this generic name identifies the client. */
	private static final String USER_AGENT = "RNG-Drop-FX-Minecraft-Mod";
	private static final long MAX_BYTES = 16L * 1024L * 1024L;

	private static HttpClient client;

	private Net() {
	}

	private static synchronized HttpClient client() {
		if (client == null) {
			HttpClient.Builder builder = HttpClient.newBuilder()
					.connectTimeout(Duration.ofSeconds(10))
					.followRedirects(HttpClient.Redirect.NORMAL);
			ProxySelector proxy = ProxySelector.getDefault();
			if (proxy != null) {
				// Respect the proxy configured for Java, like the game itself does.
				builder.proxy(proxy);
			}
			client = builder.build();
		}
		return client;
	}

	/**
	 * What a server answered.
	 *
	 * @param tag the mark of this version of the body, to ask later whether it has changed; empty if there is none
	 */
	public record Answer(int status, byte[] body, String tag) {
	}

	/** Asks for a page that may not have changed since the version marked {@code tag} (then the answer is 304 without a body). */
	public static Answer getIfChanged(String url, String tag) throws IOException {
		HttpRequest.Builder request = request(url).GET();
		if (!tag.isEmpty()) {
			request.header("If-None-Match", tag);
		}
		return send(request.build());
	}

	/** Sends JSON. */
	public static Answer post(String url, String json) throws IOException {
		return send(request(url).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(json)).build());
	}

	private static HttpRequest.Builder request(String url) throws IOException {
		try {
			return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30)).header("User-Agent", USER_AGENT);
		} catch (IllegalArgumentException e) {
			throw new IOException("Bad URL " + url, e);
		}
	}

	private static Answer send(HttpRequest request) throws IOException {
		try {
			HttpResponse<byte[]> response = client().send(request, HttpResponse.BodyHandlers.ofByteArray());
			byte[] body = response.body() == null ? new byte[0] : response.body();
			if (body.length > MAX_BYTES) {
				throw new IOException("Unexpected response size for " + request.uri());
			}
			return new Answer(response.statusCode(), body, response.headers().firstValue("ETag").orElse(""));
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("Interrupted", e);
		}
	}

	/** Fetches a URL and returns the body. Throws for anything but HTTP 200. */
	static byte[] get(String url) throws IOException {
		HttpRequest request = HttpRequest.newBuilder(URI.create(url))
				.timeout(Duration.ofSeconds(30))
				.header("User-Agent", USER_AGENT)
				.GET()
				.build();
		try {
			HttpResponse<byte[]> response = client().send(request, HttpResponse.BodyHandlers.ofByteArray());
			if (response.statusCode() != 200) {
				throw new IOException("HTTP " + response.statusCode() + " for " + url);
			}
			byte[] body = response.body();
			if (body == null || body.length == 0 || body.length > MAX_BYTES) {
				throw new IOException("Unexpected response size for " + url);
			}
			return body;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("Interrupted", e);
		} catch (IllegalArgumentException e) {
			throw new IOException("Bad URL " + url, e);
		}
	}
}
