package net.veloclient.velo.client.cosmetics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import com.mojang.brigadier.arguments.StringArgumentType;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/** Kith: offline cosmetics, cape downloads and the Kontributer cape. */
public final class KithCapes {
	private static final String LIST = "https://raw.githubusercontent.com/ElliotPost/Kithlaunch/main/contributors.json";
	private static final String ID = "kith_kontributer", NAME = "Kontributer";
	private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build();
	private static final Map<String, Path> HAVE = new ConcurrentHashMap<>();
	private static volatile Set<String> contributors = Set.of();
	private static volatile boolean fetched;
	private static CapeDefinition shared;

	private KithCapes() {
	}

	private static byte[] resource(String path) {
		try (InputStream in = KithCapes.class.getResourceAsStream(path)) {
			return in == null ? null : in.readAllBytes();
		} catch (Exception e) {
			return null;
		}
	}

	public static String text(String path) {
		return new String(resource(path), StandardCharsets.UTF_8);
	}

	/** A catalog file packed in the jar, copied into the cache the first time it is asked for. */
	public static Path bundled(String sha, Path cache) {
		if (sha == null || !sha.matches("[0-9a-f]{64}")) return null;
		Path have = HAVE.get(sha);
		if (have != null) return have;
		byte[] bytes = resource("/kith/files/" + sha);
		if (bytes == null) return null;
		try {
			Path target = cache.resolve("files").resolve(sha);
			Files.createDirectories(target.getParent());
			Files.write(target, bytes);
			HAVE.put(sha, target);
			return target;
		} catch (Exception e) {
			return null;
		}
	}

	public static boolean isKontributer(String name) {
		return name != null && contributors.contains(name.toLowerCase(Locale.ROOT));
	}

	public static synchronized Optional<CapeDefinition> kontributer() {
		try {
			if (shared == null) {
				shared = CapeManager.previewDefinitionFor(ID, NAME,
						new ByteArrayInputStream(resource("/kith/kontributer.gif")), CapePhysicsPreset.defaults());
			}
			return Optional.of(shared);
		} catch (Exception e) {
			return Optional.empty();
		}
	}

	private static <T> CompletableFuture<HttpResponse<T>> get(String url, HttpResponse.BodyHandler<T> body) {
		return HTTP.sendAsync(HttpRequest.newBuilder(URI.create(url)).build(), body);
	}

	private static void refreshList() {
		get(LIST, HttpResponse.BodyHandlers.ofString()).thenAccept(r -> {
			if (r.statusCode() != 200) return;
			Set<String> names = new HashSet<>();
			JsonParser.parseString(r.body()).getAsJsonArray().forEach(e -> names.add(e.getAsString().toLowerCase(Locale.ROOT)));
			contributors = names;
			fetched = true;
		});
	}

	private static void say(String message) {
		MinecraftClient mc = MinecraftClient.getInstance();
		mc.execute(() -> {
			if (mc.player != null) mc.player.sendMessage(Text.literal("[Kith] " + message), false);
		});
	}

	private static CapeDefinition saved(String sourceId) {
		for (CapeDefinition d : CapeManager.allBundles().values()) {
			if (sourceId.equals(d.sourceItemId())) return d;
		}
		return null;
	}

	private static void wear(String id, String name, byte[] gif) {
		try {
			CapeDefinition d = saved(id);
			if (d == null) {
				d = CapeManager.importAnimatedGif(name, new ByteArrayInputStream(gif), CapePhysicsPreset.defaults(), id);
			}
			CapeManager.equip(d.id());
			say("Now wearing " + name);
		} catch (Exception e) {
			say("Couldn't load " + name);
		}
	}

	private static void pick(String id) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (id.equalsIgnoreCase(NAME)) {
			if (isKontributer(mc.getSession().getUsername())) mc.execute(() -> wear(ID, NAME, resource("/kith/kontributer.gif")));
			else say(NAME + " is locked");
			return;
		}
		JsonObject capes = JsonParser.parseString(text("/kith/capes.json")).getAsJsonObject();
		if (!capes.has(id)) {
			say("Unknown cape. Type /kithcape and a space to see the list");
			return;
		}
		JsonObject cape = capes.getAsJsonObject(id);
		String name = cape.get("name").getAsString();
		if (saved(id) != null) {
			mc.execute(() -> wear(id, name, null));
			return;
		}
		say("Downloading " + name + "...");
		get(cape.get("url").getAsString(), HttpResponse.BodyHandlers.ofByteArray()).thenAccept(r -> {
			if (r.statusCode() == 200) mc.execute(() -> wear(id, name, r.body()));
			else say("Download failed");
		}).exceptionally(e -> {
			say("Download failed");
			return null;
		});
	}

	public static void init() {
		refreshList();
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
				ClientCommandManager.literal("kithcape").then(ClientCommandManager.argument("cape", StringArgumentType.word())
						.suggests((context, builder) -> {
							String typed = builder.getRemaining().toLowerCase(Locale.ROOT);
							List<String> ids = new ArrayList<>(JsonParser.parseString(text("/kith/capes.json")).getAsJsonObject().keySet());
							if (isKontributer(MinecraftClient.getInstance().getSession().getUsername())) ids.add("kontributer");
							ids.stream().filter(i -> i.startsWith(typed)).forEach(builder::suggest);
							return builder.buildFuture();
						})
						.executes(context -> {
							String id = StringArgumentType.getString(context, "cape");
							// once the list is known, a removed contributor loses the saved cape
							CapeDefinition old = saved(ID);
							if (old != null && fetched && !isKontributer(MinecraftClient.getInstance().getSession().getUsername())) {
								CapeManager.delete(old.id());
							}
							pick(id);
							return 1;
						}))));
	}
}
