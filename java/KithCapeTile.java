package net.veloclient.velo.client.kith;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import net.veloclient.velo.client.cosmetics.KithCapes;
import net.veloclient.velo.client.gui.widget.VeloDraw;
import net.veloclient.velo.client.gui.widget.VeloUi;

/** One /kithcape cape in the Locker: its still picture from the jar; the animation is downloaded when picked. */
public final class KithCapeTile extends ClickableWidget {
	private final String id;
	private final boolean worn;
	private final Runnable pick;

	public KithCapeTile(int width, int height, String id, boolean worn, Runnable pick) {
		super(0, 0, width, height, Text.literal(KithCapes.name(id)));
		this.id = id;
		this.worn = worn;
		this.pick = pick;
	}

	@Override
	public void onClick(Click click, boolean doubled) {
		pick.run();
	}

	@Override
	protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
		var font = MinecraftClient.getInstance().textRenderer;
		int x = getX(), y = getY(), w = getWidth(), h = getHeight();
		boolean kontributer = KithCapes.isKontributerCape(id);
		boolean locked = kontributer && !KithCapes.mayWearKontributer();
		VeloDraw.fillRounded(context, x, y, w, h, 7, isHovered() ? 0xFF22222A : 0xFF16161C);
		VeloDraw.strokeRounded(context, x, y, w, h, 7, worn ? 0xFF3DDC97 : isHovered() ? 0x60FFFFFF : 0x17FFFFFF);
		// the back panel of the cape layout: 10 x 16 at (1, 1) of 64 x 32 (the pictures are 256 x 128)
		int ph = Math.max(16, h - 32);
		int pw = ph * 10 / 16;
		context.drawTexture(RenderPipelines.GUI_TEXTURED, KithCapes.picture(id), x + (w - pw) / 2, y + 6, 4f, 4f, pw, ph, 40, 64, 256, 128);
		if (locked) {
			context.fill(x + 3, y + 3, x + w - 3, y + h - 22, 0x99000000);
		}
		String tag = kontributer ? locked ? "Locked" : null : KithPlus.member() ? null : "Kith+";
		if (tag != null) {
			int tw = font.getWidth(tag) + 6;
			VeloDraw.fillRounded(context, x + w - tw - 4, y + 4, tw, 11, 4, 0xE0101016);
			context.drawTextWithShadow(font, tag, x + w - tw - 1, y + 6, 0xFFF58220);
		}
		String label = VeloUi.trim(KithCapes.name(id), w - 8);
		context.drawTextWithShadow(font, label, x + (w - font.getWidth(label)) / 2, y + h - 15, 0xFFE8E8F0);
	}

	@Override
	protected void appendClickableNarrations(NarrationMessageBuilder builder) {
		appendDefaultNarrations(builder);
	}
}
