package net.veloclient.velo.dev.newyear;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.veloclient.velo.module.AbstractModule;
import net.veloclient.velo.module.ConfigField;
import net.veloclient.velo.module.Configurable;
import net.veloclient.velo.module.ModuleCategory;
import net.veloclient.velo.module.SafetyTag;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Random;

/**
 * New Year Mode: firework bursts in the night sky, a countdown to local midnight and a finale with "Happy New Year!".
 * All of it happens on your screen only.
 */
public final class NewYearModule extends AbstractModule implements Configurable {

	private static final int FINALE_TICKS = 20 * 20;
	private static final long PREVIEW_MILLIS = 13_000;
	private static final Random RANDOM = new Random();

	private static NewYearModule instance;

	private double burstsPerMinute = 20;
	private double amount = 50;
	private boolean sound = true;
	private boolean nightOnly = true;
	private boolean clockShown = true;

	private ClientWorld world;
	private LocalDate today;
	private long previewEnd;
	private int finale;
	private int wait = 20;
	private long secondsLeft = -1;

	public NewYearModule() {
		super("new-year-mode", "New Year Mode",
				"Fireworks in the night sky, a countdown to midnight and a Happy New Year finale - on your screen only.",
				ModuleCategory.RENDERING, SafetyTag.COSMETIC_ONLY, false);
		instance = this;
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (instance != null && instance.isEnabled()) {
				instance.tick(client);
			}
		});
		HudElementRegistry.addLast(Identifier.of("velo-client", "new_year"), (context, tickCounter) -> {
			if (instance != null && instance.isEnabled()) {
				instance.draw(context);
			}
		});
	}

	@Override
	public void onDisable() {
		today = null;
		world = null;
		previewEnd = 0;
		finale = 0;
		wait = 20;
		secondsLeft = -1;
		NewYearFireworks.reset();
	}

	private void tick(MinecraftClient client) {
		if (client.world == null || client.player == null) {
			secondsLeft = -1;
			return;
		}
		if (client.isPaused()) {
			return;
		}
		if (client.world != world) {
			// a new world starts with an empty particle engine
			world = client.world;
			NewYearFireworks.reset();
		}
		NewYearFireworks.tick();
		tickClock(client);

		if (--wait > 0) {
			if (finale > 0) {
				finale--;
			}
			return;
		}
		boolean sky = client.world.getDimension().hasSkyLight();
		if (finale > 0) {
			finale--;
			wait = 4;
			if (sky) {
				// a sound on every other burst is enough at this rate
				NewYearFireworks.burst(client, amount, sound && RANDOM.nextBoolean());
			}
			return;
		}
		wait = (int) (1200 / burstsPerMinute * (0.6 + RANDOM.nextDouble() * 0.8));
		long time = Math.floorMod(client.world.getTimeOfDay(), 24000L);
		if (sky && (!nightOnly || time >= 13000 && time < 23000)) {
			NewYearFireworks.burst(client, amount, sound);
		}
	}

	private void tickClock(MinecraftClient client) {
		ZonedDateTime now = ZonedDateTime.now();
		LocalDate date = now.toLocalDate();
		boolean midnight = today != null && date.equals(today.plusDays(1)) && now.getHour() == 0 && now.getMinute() == 0;
		today = date;

		long left = (Duration.between(now, date.plusDays(1).atStartOfDay(now.getZone())).toMillis() + 999) / 1000;
		if (previewEnd != 0) {
			long previewLeft = previewEnd - System.currentTimeMillis();
			if (previewLeft <= 0) {
				previewEnd = 0;
				midnight = true;
			} else {
				left = (previewLeft + 999) / 1000;
			}
		}

		if (midnight) {
			finale = FINALE_TICKS;
			wait = 0;
		} else if (left != secondsLeft && left <= 10 && sound) {
			client.world.playSoundClient(client.player.getX(), client.player.getEyeY(), client.player.getZ(),
					SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.AMBIENT, 0.6f, left <= 3 ? 1.4f : 1f, false);
		}
		secondsLeft = left;
	}

	private void draw(DrawContext context) {
		if (secondsLeft < 0) {
			return;
		}
		int centre = context.getScaledWindowWidth() / 2;
		int upper = context.getScaledWindowHeight() / 4;
		if (finale > 0) {
			int color = 0xFF000000 | MathHelper.hsvToRgb((System.currentTimeMillis() % 3000) / 3000f, 0.5f, 1f);
			big(context, "Happy New Year!", centre, upper, 3f, color);
		} else if (secondsLeft <= 10) {
			big(context, Long.toString(secondsLeft), centre, upper, 5f, 0xFFFFD24A);
		} else if (previewEnd != 0 || clockShown) {
			String label = previewEnd == 0 && today.getMonthValue() == 12 && today.getDayOfMonth() == 31 ? "New Year in " : "Midnight in ";
			String left = String.format("%02d:%02d:%02d", secondsLeft / 3600, secondsLeft / 60 % 60, secondsLeft % 60);
			big(context, label + left, centre, 4, 1f, 0xFFFFFFFF);
		}
	}

	private static void big(DrawContext context, String text, int x, int y, float scale, int color) {
		context.getMatrices().pushMatrix();
		context.getMatrices().translate(x, y);
		context.getMatrices().scale(scale, scale);
		context.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer, text, 0, 0, color);
		context.getMatrices().popMatrix();
	}

	@Override
	public List<ConfigField> configFields() {
		return List.of(
				new ConfigField.HeaderField("Fireworks"),
				new ConfigField.SliderField("Firework Frequency", 5, 60, () -> burstsPerMinute, v -> burstsPerMinute = Math.round(v),
						v -> (int) Math.round(v) + " per minute"),
				new ConfigField.SliderField("Particle Amount", 10, 100, () -> amount, v -> amount = Math.round(v),
						v -> (int) Math.round(v) + "%"),
				new ConfigField.ToggleField("Sound", () -> sound, v -> sound = v),
				new ConfigField.ToggleField("Only At Night", () -> nightOnly, v -> nightOnly = v),
				new ConfigField.HeaderField("Countdown"),
				new ConfigField.ToggleField("Show Countdown Clock", () -> clockShown, v -> clockShown = v),
				new ConfigField.ActionButtonField("Preview Countdown And Finale", () -> {
					if (isEnabled()) {
						previewEnd = System.currentTimeMillis() + PREVIEW_MILLIS;
						finale = 0;
					}
				}));
	}
}
