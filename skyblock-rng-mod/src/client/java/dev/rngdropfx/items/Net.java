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
final class Net {
	/** One thread is enough and keeps the load on the public APIs low. */
	static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "RNG Drop FX downloader");
		thread.setDaemon(true);
		thread.setPriority(Thread.NORM_PRIORITY - 1);
		return thread;
	});

	/** No personal data is sent: only this generic name identifies the client. */
	private static final String USER_AGENT = "RNG-Drop-FX-Minecraft-Mod/6.7";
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
