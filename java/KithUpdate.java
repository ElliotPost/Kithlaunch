package net.veloclient.velo.client.kith;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmLinkScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** A title screen notice when version.json on Kithlaunch's main branch names a newer version than this build. */
public final class KithUpdate {
	private static final String LATEST = "https://raw.githubusercontent.com/ElliotPost/Kithlaunch/main/version.json";
	private static volatile String version;
	private static volatile String link;

	private KithUpdate() {
	}

	public static void init() {
		String mine = built();
		if (mine == null) {
			return;
		}
		KithPlus.fetch(LATEST, body -> {
			JsonObject o = JsonParser.parseString(body).getAsJsonObject();
			String latest = o.get("version").getAsString();
			String url = o.get("url").getAsString();
			if (newer(latest, mine) && url.startsWith("https://")) {
				link = url;
				version = latest;
			}
		});
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof TitleScreen) {
				ScreenEvents.afterRender(screen).register((s, context, mouseX, mouseY, delta) -> draw(s, context, mouseX, mouseY));
				ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> {
					if (version == null || !inside(s, click.x(), click.y())) {
						return true;
					}
					ConfirmLinkScreen.open(s, link);
					return false;
				});
			}
		});
	}

	private static String built() {
		try (InputStream in = KithUpdate.class.getResourceAsStream("/kith/version.txt")) {
			return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
		} catch (Exception e) {
			return null;
		}
	}

	/** Compares dotted numbers: 6.10 is newer than 6.9. Anything unreadable counts as not newer. */
	static boolean newer(String latest, String mine) {
		try {
			String[] a = latest.trim().split("\\."), b = mine.trim().split("\\.");
			for (int i = 0; i < Math.max(a.length, b.length); i++) {
				int x = i < a.length ? Integer.parseInt(a[i]) : 0;
				int y = i < b.length ? Integer.parseInt(b[i]) : 0;
				if (x != y) {
					return x > y;
				}
			}
		} catch (NumberFormatException ignored) {
			return false;
		}
		return false;
	}

	private static String words() {
		return "Kith Launcher " + version + " is out - tap to download";
	}

	private static boolean inside(Screen screen, double x, double y) {
		int w = MinecraftClient.getInstance().textRenderer.getWidth(words()) + 12;
		int left = (screen.width - w) / 2;
		return x >= left && x < left + w && y >= 2 && y < 18;
	}

	private static void draw(Screen screen, DrawContext context, int mouseX, int mouseY) {
		if (version == null) {
			return;
		}
		var font = MinecraftClient.getInstance().textRenderer;
		int w = font.getWidth(words()) + 12;
		int left = (screen.width - w) / 2;
		context.fill(left, 2, left + w, 18, inside(screen, mouseX, mouseY) ? 0xF0B85C10 : 0xE0F58220);
		context.drawCenteredTextWithShadow(font, words(), screen.width / 2, 6, 0xFFFFFFFF);
	}
}
