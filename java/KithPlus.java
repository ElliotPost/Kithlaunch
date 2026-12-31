package net.veloclient.velo.client.kith;

import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Kith+: the usernames in plus.json on Kithlaunch's main branch. Until that list has loaded nobody is a member, so
 * offline every Kith+ perk stays locked. No payments: the list is edited by hand.
 */
public final class KithPlus {
	private static final String LIST = "https://raw.githubusercontent.com/ElliotPost/Kithlaunch/main/plus.json";
	private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
			.connectTimeout(Duration.ofSeconds(10)).build();
	private static volatile Set<String> members = Set.of();
	private static long askedAt;

	// member() is asked every frame: the answer is kept until the list or the account changes
	private static Set<String> answeredFor;
	private static String answeredName;
	private static boolean answer;

	private KithPlus() {
	}

	/** Loads the list in the background, at most once in five minutes. */
	public static synchronized void refresh() {
		long now = System.currentTimeMillis();
		if (now - askedAt < 300_000) {
			return;
		}
		askedAt = now;
		fetch(LIST, body -> {
			Set<String> names = new HashSet<>();
			JsonParser.parseString(body).getAsJsonArray().forEach(e -> names.add(e.getAsString().toLowerCase(Locale.ROOT)));
			members = names;
		});
	}

	/** GETs {@code url} off the game thread; any failure (offline, 404, broken JSON) is silent. */
	static void fetch(String url, Consumer<String> then) {
		try {
			HTTP.sendAsync(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15)).build(), HttpResponse.BodyHandlers.ofString())
					.thenAccept(r -> {
						if (r.statusCode() == 200) {
							then.accept(r.body());
						}
					})
					.exceptionally(e -> null);
		} catch (RuntimeException ignored) {
			// nothing to do: the perk stays locked
		}
	}

	/** Whether the account the game runs as is in the list. */
	public static synchronized boolean member() {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client == null || client.getSession() == null) {
			return false;
		}
		String name = client.getSession().getUsername();
		Set<String> list = members;
		if (list != answeredFor || !name.equals(answeredName)) {
			answeredFor = list;
			answeredName = name;
			answer = isMember(name);
		}
		return answer;
	}

	public static boolean isMember(String name) {
		return name != null && members.contains(name.toLowerCase(Locale.ROOT));
	}

	/** Whether a member's name stands in {@code text} as a whole word (a chat line, a tab list row). */
	public static boolean namedIn(String text) {
		if (members.isEmpty() || text == null) {
			return false;
		}
		int start = -1;
		for (int i = 0; i <= text.length(); i++) {
			char c = i < text.length() ? text.charAt(i) : ' ';
			boolean part = c == '_' || c < 128 && Character.isLetterOrDigit(c);
			if (part && start < 0) {
				start = i;
			} else if (!part && start >= 0) {
				if (i - start >= 3 && i - start <= 16 && isMember(text.substring(start, i))) {
					return true;
				}
				start = -1;
			}
		}
		return false;
	}

	/** Android and iOS launchers: the desktop FFmpeg that Clips Pro downloads can't run there. */
	public static boolean phone() {
		return PHONE;
	}

	private static final boolean PHONE = System.getenv("POJAV_NATIVEDIR") != null || System.getenv("POJAV_HOME") != null
			|| Files.exists(Path.of("/system/build.prop"));
}
