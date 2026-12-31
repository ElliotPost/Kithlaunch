package net.veloclient.velo.client.kith;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.veloclient.velo.config.VeloPaths;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

/**
 * Days played, kept in config/kith-streak.json: +1 for each day you are in a world, -20 for each day missed in
 * between, never below 0.
 */
public final class KithStreak {
	public static final int GOAL = 365;
	private static final int PENALTY = 20;
	private static final long NEVER = Long.MIN_VALUE;

	private static boolean loaded;
	private static long lastDay = NEVER;
	private static int days;
	private static int ticks;

	private KithStreak() {
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			// every five seconds is plenty, also for playing over midnight
			if (++ticks % 100 == 0 && client.world != null) {
				played(LocalDate.now().toEpochDay());
			}
		});
	}

	/** What the streak is worth today, with the days missed since you last played already taken off. */
	public static int days() {
		load();
		return afterMisses(LocalDate.now().toEpochDay());
	}

	private static int afterMisses(long today) {
		if (lastDay == NEVER) {
			return 0;
		}
		long missed = Math.max(0, today - lastDay - 1);
		return (int) Math.max(0, days - PENALTY * Math.min(missed, 100_000));
	}

	private static void played(long today) {
		load();
		// a clock set backwards changes nothing
		if (lastDay != NEVER && today <= lastDay) {
			return;
		}
		days = afterMisses(today) + 1;
		lastDay = today;
		save();
	}

	private static Path file() {
		return VeloPaths.config().resolve("kith-streak.json");
	}

	private static void load() {
		if (loaded) {
			return;
		}
		loaded = true;
		try {
			if (Files.isRegularFile(file())) {
				JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
				lastDay = o.get("lastDay").getAsLong();
				days = Math.max(0, o.get("days").getAsInt());
			}
		} catch (Exception e) {
			lastDay = NEVER;
			days = 0;
		}
	}

	private static void save() {
		try {
			JsonObject o = new JsonObject();
			o.addProperty("lastDay", lastDay);
			o.addProperty("days", days);
			Files.createDirectories(file().getParent());
			Files.writeString(file(), o.toString());
		} catch (Exception ignored) {
			// tried again tomorrow
		}
	}
}
