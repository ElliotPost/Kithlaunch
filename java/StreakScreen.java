package net.veloclient.velo.client.kith;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmLinkScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.veloclient.velo.client.gui.CapeEquipScreen;
import net.veloclient.velo.client.gui.title.MenuKit;
import net.veloclient.velo.client.gui.widget.VeloDraw;
import net.veloclient.velo.client.gui.window.VeloWindow;

/** Locker > Streak: days played, and the Kith+ application at a full year. */
public final class StreakScreen extends VeloWindow implements net.veloclient.velo.client.gui.window.MenuPage {
	private static final String APPLY = "https://discord.gg/7fsj3Ud2B";
	private static int tabIndex = -1;
	/** The apply button as last drawn (x, y, w, h); w = 0 while there is none. */
	private final int[] apply = new int[4];

	public StreakScreen(Screen parent) {
		super(Text.literal("Locker"), 940, 580);
		returnTo(parent);
	}

	public static void register() {
		tabIndex = CapeEquipScreen.registerTab(new CapeEquipScreen.ExtraTab("Streak", "STREAK", "bolt",
				() -> KithStreak.days() + " days", StreakScreen::new));
	}

	@Override
	protected boolean sceneLayout() {
		return true;
	}

	@Override
	public String railId() {
		return "skins";
	}

	@Override
	protected String[] headerTabs() {
		return new String[0];
	}

	@Override
	protected int headerTab() {
		return tabIndex;
	}

	@Override
	protected void selectHeaderTab(int index) {
		if (index != tabIndex) {
			this.client.setScreen(CapeEquipScreen.open(returnScreen(), index));
		}
	}

	@Override
	protected boolean hasStage() {
		return true;
	}

	@Override
	protected void layoutContent() {
		this.clearChildren();
	}

	@Override
	protected void renderContentLayer(DrawContext context, int mouseX, int mouseY, float delta) {
		CapeEquipScreen.drawSlots(context, this.textRenderer, contentX(), contentY(), tabIndex, mouseX, mouseY);
		CapeEquipScreen.drawLoadouts(context, this.textRenderer, contentX(), contentY(), contentBottom(), mouseX, mouseY);
		CapeEquipScreen.frame(contentX(), contentY(), contentWidth(), contentBottom());
		int x = CapeEquipScreen.rightX();
		int w = CapeEquipScreen.rightW();
		int y = CapeEquipScreen.rightTop();
		int days = KithStreak.days();

		MenuKit.text(context, this.textRenderer, MenuKit.display("Streak"), x, y + 1, MenuKit.TEXT);
		context.getMatrices().pushMatrix();
		context.getMatrices().translate(x, y + 24);
		context.getMatrices().scale(4f, 4f);
		context.drawTextWithShadow(this.textRenderer, Integer.toString(days), 0, 0, 0xFFF58220);
		context.getMatrices().popMatrix();
		context.drawTextWithShadow(this.textRenderer, days == 1 ? "day used" : "days used", x, y + 62, 0xFFE8E8F0);

		VeloDraw.fillRounded(context, x, y + 76, w, 6, 3, 0x30FFFFFF);
		int filled = Math.round(w * Math.min(1f, days / (float) KithStreak.GOAL));
		if (filled > 0) {
			VeloDraw.fillRounded(context, x, y + 76, Math.max(6, filled), 6, 3, 0xFFF58220);
		}
		context.drawTextWithShadow(this.textRenderer, "+1 for each day you play", x, y + 90, 0xFF9A9AA6);
		context.drawTextWithShadow(this.textRenderer, "-20 for each day you miss", x, y + 101, 0xFF9A9AA6);

		apply[2] = 0;
		if (KithPlus.member()) {
			context.drawTextWithShadow(this.textRenderer, "You have Kith+", x, y + 118, 0xFF3DDC97);
		} else if (days >= KithStreak.GOAL) {
			String label = "Apply for Kith+";
			apply[0] = x;
			apply[1] = y + 116;
			apply[2] = this.textRenderer.getWidth(label) + 20;
			apply[3] = 20;
			boolean hovered = MenuKit.inside(mouseX, mouseY, apply[0], apply[1], apply[2], apply[3]);
			VeloDraw.fillRounded(context, apply[0], apply[1], apply[2], apply[3], 6, hovered ? 0xFFB85C10 : 0xFFF58220);
			context.drawTextWithShadow(this.textRenderer, label, x + 10, y + 122, 0xFFFFFFFF);
		} else {
			context.drawTextWithShadow(this.textRenderer, "Apply for Kith+ at " + KithStreak.GOAL + " days", x, y + 118, 0xFF9A9AA6);
		}
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (CapeEquipScreen.loadoutClick(click.x(), click.y(), click.button(), contentX(), contentY(), contentBottom())) {
			return true;
		}
		int slot = CapeEquipScreen.slotAt((int) click.x(), (int) click.y(), contentX(), contentY());
		if (slot >= 0) {
			selectHeaderTab(slot);
			return true;
		}
		if (apply[2] > 0 && MenuKit.inside((int) click.x(), (int) click.y(), apply[0], apply[1], apply[2], apply[3])) {
			ConfirmLinkScreen.open(this, APPLY);
			return true;
		}
		return super.mouseClicked(click, doubled);
	}
}
