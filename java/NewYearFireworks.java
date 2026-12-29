package net.veloclient.velo.dev.newyear;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.BillboardParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.Random;

/**
 * Firework bursts made only of vanilla spark particles added straight to this client's particle engine: no rocket
 * entities and nothing sent to the server. The number of sparks alive at once is capped.
 */
final class NewYearFireworks {

	private static final int BALL = 0, RING = 1, STAR = 2, HEART = 3, WILLOW = 4, TWO_TONE = 5, SHAPES = 6;
	private static final int MAX_LIFE = 60;
	private static final int HARD_CAP = 600;

	private static final Random RANDOM = new Random();
	/** expiring[t % length] = sparks that die on tick t. Counted by age, so a spark another feature drops can't jam the cap. */
	private static final int[] expiring = new int[MAX_LIFE + 1];
	private static int clock;
	private static int alive;

	private NewYearFireworks() {
	}

	static void tick() {
		clock++;
		int slot = clock % expiring.length;
		alive -= expiring[slot];
		expiring[slot] = 0;
	}

	static void reset() {
		java.util.Arrays.fill(expiring, 0);
		alive = 0;
	}

	/** One burst somewhere in the sky, mostly in front of the player. {@code amount} is 10..100 percent. */
	static void burst(MinecraftClient client, double amount, boolean sound) {
		int cap = (int) (HARD_CAP * amount / 100);
		int count = Math.min(20 + (int) (70 * amount / 100), cap - alive);
		if (count < 16) {
			return;
		}
		double angle = Math.toRadians(client.player.getYaw() + (RANDOM.nextDouble() - 0.5) * 200);
		double distance = 28 + RANDOM.nextDouble() * 24;
		Vec3d eye = client.player.getEyePos();
		double x = eye.x - Math.sin(angle) * distance;
		double y = eye.y + 18 + RANDOM.nextDouble() * 18;
		double z = eye.z + Math.cos(angle) * distance;
		// flat shapes face the player: "right" is across the line of sight, "up" is up
		double rx = Math.cos(angle), rz = Math.sin(angle);

		int shape = RANDOM.nextInt(SHAPES);
		float hue = RANDOM.nextFloat();
		int color = MathHelper.hsvToRgb(hue, 0.85f, 1f);
		int second = MathHelper.hsvToRgb((hue + 0.35f + RANDOM.nextFloat() * 0.3f) % 1f, 0.6f, 1f);
		double speed = 0.6 + RANDOM.nextDouble() * 0.3;

		for (int i = 0; i < count; i++) {
			double vx, vy, vz;
			double along = (double) i / count;
			int life = 40 + RANDOM.nextInt(12);
			int tint = color;
			if (shape == RING || shape == STAR || shape == HEART) {
				double right, up;
				double t = along * Math.PI * 2;
				if (shape == RING) {
					right = Math.cos(t);
					up = Math.sin(t);
				} else if (shape == STAR) {
					// walk the ten edges of a five-pointed star
					double edge = along * 10;
					int k = (int) edge;
					double f = edge - k;
					double a0 = Math.PI / 2 + k * Math.PI / 5, a1 = a0 + Math.PI / 5;
					double r0 = k % 2 == 0 ? 1.15 : 0.45, r1 = k % 2 == 0 ? 0.45 : 1.15;
					right = Math.cos(a0) * r0 * (1 - f) + Math.cos(a1) * r1 * f;
					up = Math.sin(a0) * r0 * (1 - f) + Math.sin(a1) * r1 * f;
				} else {
					right = Math.pow(Math.sin(t), 3);
					up = (13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t)) / 16;
				}
				vx = rx * right * speed;
				vy = up * speed;
				vz = rz * right * speed;
			} else {
				// evenly spread over a sphere
				double h = 1 - 2 * (i + 0.5) / count;
				double r = Math.sqrt(1 - h * h);
				double t = i * 2.399963229728653;
				double s = speed * (0.9 + RANDOM.nextDouble() * 0.2);
				if (shape == TWO_TONE && i % 2 == 0) {
					s *= 0.55;
					tint = second;
				}
				if (shape == WILLOW) {
					s *= 0.7;
					life = MAX_LIFE - RANDOM.nextInt(6);
					tint = 0xFFC850;
				}
				vx = Math.cos(t) * r * s;
				vy = h * s;
				vz = Math.sin(t) * r * s;
			}
			Particle spark = client.particleManager.addParticle(ParticleTypes.FIREWORK, x, y, z, vx, vy, vz);
			if (spark == null) {
				return;
			}
			if (spark instanceof BillboardParticle billboard) {
				billboard.setColor((tint >> 16 & 255) / 255f, (tint >> 8 & 255) / 255f, (tint & 255) / 255f);
			}
			spark.scale(2.5f);
			spark.setMaxAge(life);
			expiring[(clock + life) % expiring.length]++;
			alive++;
		}

		if (sound) {
			client.world.playSoundClient(x, y, z,
					shape == WILLOW ? SoundEvents.ENTITY_FIREWORK_ROCKET_TWINKLE : SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST,
					SoundCategory.AMBIENT, 4f, 0.85f + RANDOM.nextFloat() * 0.3f, false);
		}
	}
}
