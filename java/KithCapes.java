package net.veloclient.velo.client.cosmetics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.veloclient.velo.client.kith.KithPlus;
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
import java.util.function.Consumer;

/** Kith: offline cosmetics, cape downloads and the Kontributer cape. */
public final class KithCapes {
	private static final String LIST = "https://raw.githubusercontent.com/ElliotPost/Kithlaunch/main/contributors.json";
	private static final String ID = "kith_kontributer", NAME = "Kontributer", KEY = "kontributer";
	/** sourceItemId of the still (first frame) copy of a cape, worn by players without Kith+. */
	private static final String STILL = "kith_still:";
	private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build();
	private static final Map<String, Path> HAVE = new ConcurrentHashMap<>();
	private static volatile Set<String> contributors = Set.of();
	private static CapeDefinition shared;
	private static JsonObject capes;
	private static final Set<String> pending = new HashSet<>();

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
		}).exceptionally(e -> null);
	}

	private static void say(String message) {
		MinecraftClient mc = MinecraftClient.getInstance();
		mc.execute(() -> {
			if (mc.player != null) mc.player.sendMessage(Text.literal("[Kith] " + message), false);
		});
	}

	private static synchronized JsonObject capes() {
		if (capes == null) {
			capes = JsonParser.parseString(text("/kith/capes.json")).getAsJsonObject();
		}
		return capes;
	}

	/** Every cape of /kithcape, Kontributer first. */
	public static List<String> ids() {
		List<String> ids = new ArrayList<>();
		ids.add(KEY);
		ids.addAll(capes().keySet());
		return ids;
	}

	public static boolean isKontributerCape(String id) {
		return KEY.equals(id);
	}

	public static boolean mayWearKontributer() {
		return isKontributer(MinecraftClient.getInstance().getSession().getUsername());
	}

	public static String name(String id) {
		return KEY.equals(id) ? NAME : capes().getAsJsonObject(id).get("name").getAsString();
	}

	/** The cape's still picture, packed in the jar. */
	public static Identifier picture(String id) {
		return Identifier.of("velo-client", "textures/kith/" + id + ".png");
	}

	/** Whether the worn cape (its sourceItemId) is this one, moving or still. */
	public static boolean isWorn(String id, String source) {
		return source != null && (KEY.equals(id) ? source.equals(ID) : source.equals(id) || source.equals(STILL + id));
	}

	private static final Set<String> making = new HashSet<>();

	/**
	 * What may really be worn: Kontributer only for contributors, anything animated only with Kith+ (a Kith cape falls
	 * back to its still copy). Null = wear nothing. The saved pick is left alone, so it comes back with the perk.
	 */
	static CapeDefinition allowed(CapeDefinition d) {
		if (d == null) return null;
		String source = d.sourceItemId();
		if (ID.equals(source)) return mayWearKontributer() ? d : null;
		if (!d.animated() || KithPlus.member()) return d;
		if (source == null || !capes().has(source)) return null;
		CapeDefinition still = saved(STILL + source);
		if (still == null && making.add(source)) {
			// not from in here: this is asked while the cape library is being read
			MinecraftClient.getInstance().send(() -> {
				still(source);
				making.remove(source);
			});
		}
		return still;
	}

	private static CapeDefinition saved(String sourceId) {
		for (CapeDefinition d : CapeManager.allBundles().values()) {
			if (sourceId.equals(d.sourceItemId())) return d;
		}
		return null;
	}

	private static CapeDefinition still(String id) {
		CapeDefinition d = saved(STILL + id);
		if (d != null) return d;
		try {
			return CapeManager.importCommunity(name(id), resource("/assets/velo-client/textures/kith/" + id + ".png"), false, STILL + id);
		} catch (Exception e) {
			return null;
		}
	}

	private static void wear(String id, String source, byte[] gif, Consumer<String> say, Runnable done) {
		try {
			CapeDefinition d = saved(source);
			if (d == null) {
				d = CapeManager.importAnimatedGif(name(id), new ByteArrayInputStream(gif), CapePhysicsPreset.defaults(), source);
			}
			CapeManager.equip(d.id());
			say.accept("Now wearing " + name(id));
		} catch (Exception e) {
			say.accept("Couldn't load " + name(id));
		}
		done.run();
	}

	/** Puts a cape on, downloading the animation first if needed. Call on the client thread. */
	public static void select(String id, Consumer<String> say, Runnable done) {
		CapeManager.loadLibrary();
		if (KEY.equalsIgnoreCase(id)) {
			if (mayWearKontributer()) wear(KEY, ID, resource("/kith/kontributer.gif"), say, done);
			else say.accept(NAME + " is locked");
			return;
		}
		if (!capes().has(id)) {
			say.accept("Unknown cape. Type /kithcape and a space to see the list");
			return;
		}
		if (!KithPlus.member()) {
			CapeDefinition d = still(id);
			if (d == null) {
				say.accept("Couldn't load " + name(id));
				return;
			}
			CapeManager.equip(d.id());
			say.accept("Wearing " + name(id) + " (still - animation is Kith+)");
			done.run();
			return;
		}
		if (saved(id) != null) {
			wear(id, id, null, say, done);
			return;
		}
		if (!pending.add(id)) return;
		say.accept("Downloading " + name(id) + "...");
		MinecraftClient mc = MinecraftClient.getInstance();
		get(capes().getAsJsonObject(id).get("url").getAsString(), HttpResponse.BodyHandlers.ofByteArray()).whenComplete((r, error) -> mc.execute(() -> {
			pending.remove(id);
			if (error == null && r.statusCode() == 200) wear(id, id, r.body(), say, done);
			else say.accept("Download failed");
		}));
	}

	public static void init() {
		refreshList();
		KithPlus.refresh();
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
				ClientCommandManager.literal("kithcape").then(ClientCommandManager.argument("cape", StringArgumentType.word())
						.suggests((context, builder) -> {
							String typed = builder.getRemaining().toLowerCase(Locale.ROOT);
							ids().stream().filter(i -> i.startsWith(typed) && (!KEY.equals(i) || mayWearKontributer()))
									.forEach(builder::suggest);
							return builder.buildFuture();
						})
						.executes(context -> {
							KithPlus.refresh();
							select(StringArgumentType.getString(context, "cape"), KithCapes::say, () -> {
							});
							return 1;
						}))));
	}
}
