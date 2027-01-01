package dev.stellarindustries.client.fall;

import dev.stellarindustries.client.anim.DeathScene;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.flight.ShipCamera;
import dev.stellarindustries.client.render.Clouds;
import dev.stellarindustries.client.ui.Kit;
import dev.stellarindustries.client.ui.Pixels;
import dev.stellarindustries.core.flight.Plunge;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.fall.Falls;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** One word and one number while one falls, and a warning before one does. */
public final class FallHud implements HudElement {
    private static final String KEY = "fall.stellar_industries.";
    private double shown, warned;
    private int asked;
    private boolean pulled;

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        Minecraft game = Minecraft.getInstance();
        LocalPlayer p = game.player;
        if (p == null) {
            return;
        }
        DeltaTracker delta = g.deltaTracker();
        double step = delta.getRealtimeDeltaTicks() / 8.0;
        float partial = delta.getGameTimeDeltaPartialTick(false);
        Falling f = Falling.own();
        boolean on = f != null && !p.isDeadOrDying() && !DeathScene.playing();
        shown = Math.clamp(shown + (on ? step : -step), 0, 1);
        if (f == null) {
            warn(g, game, p, step);
            return;
        }
        warned = 0;
        ClientFlight.Now now = f.now(partial);
        if (f.placed() || f.fall().stage() != Plunge.Stage.SPACE) {
            double white = Clouds.veil(now, ShipCamera.shot() != null ? ShipCamera.shot().at() : p.getEyePosition(partial));
            if (white > 0.005) {
                double[] edge = now.light().skyEdge;
                double day = now.light().day;
                g.fill(0, 0, g.guiWidth(), g.guiHeight(), Pixels.alpha((int) (255 * (0.45 * edge[0] + 0.55 * day)) << 16 | (int) (255 * (0.45 * edge[1] + 0.55 * day)) << 8 | (int) (255 * (0.45 * edge[2] + 0.55 * day)), white));
            }
        }
        if (shown < 0.02) {
            return;
        }
        double t = f.ticks(partial), height = now.moment().height;
        String word = switch (f.fall().stage()) {
            case SPACE -> t < 262 ? "falling" : f.fall().body().atmosphere() > 0 ? "entry" : "falling";
            case DROP -> "falling";
            case OPEN -> "chute";
            case BRAKE -> "jets";
        };
        int cx = g.guiWidth() / 2, y = 10;
        boolean hot = word.equals("entry");
        Kit.middle(g, game.font, Component.translatable(KEY + word), cx, y, hot ? Kit.AMBER : Kit.WHITE, shown, true);
        boolean far = height >= 10_000;
        Component unit = Component.translatable("flight.stellar_industries." + (far ? "km" : "m"), "");
        double number = far ? height / 1000 : height;
        int digits = Pixels.rollingWidth(number), all = digits + 2 + game.font.width(unit), x = cx - all / 2;
        Pixels.rolling(g, game.font, number, x, y + 12, 0xC8D6E0, shown, true);
        g.text(game.font, unit, x + all - game.font.width(unit), y + 12, Pixels.alpha(0xC8D6E0, shown), true);
        boolean steers = f.fall().stage() == Plunge.Stage.OPEN && t > 90 && t < 260 || f.fall().stage() == Plunge.Stage.BRAKE && t > 40 && t < 160;
        if (steers) {
            double a = f.fall().stage() == Plunge.Stage.OPEN ? Ease.ramp(90, 110, t) * (1 - Ease.ramp(240, 260, t)) : Ease.ramp(40, 55, t) * (1 - Ease.ramp(140, 160, t));
            Kit.middle(g, game.font, Component.translatable(KEY + "steer", game.options.keyUp.getTranslatedKeyMessage(), game.options.keyLeft.getTranslatedKeyMessage(), game.options.keyDown.getTranslatedKeyMessage(),
                    game.options.keyRight.getTranslatedKeyMessage()), cx, g.guiHeight() - 40, 0xB8C4CE, a * shown, true);
        }
    }

    /** Too low beside a station: the way back is up. */
    private void warn(GuiGraphicsExtractor g, Minecraft game, LocalPlayer p, double step) {
        boolean low = p.level().dimension().equals(Places.SPACE) && p.getY() < Plunge.PULL + 3 && p.isAlive() && ClientFlight.get() == null;
        if (low && ++asked % 5 == 0) {
            pulled = p.getY() < Plunge.PULL ? Falls.pull(p) > 0 : pulled;
        }
        pulled &= low;
        warned = Math.clamp(warned + (pulled ? step : -step), 0, 1);
        if (warned > 0.02) {
            double blink = 0.72 + 0.28 * Math.sin(p.tickCount * 0.5);
            Kit.middle(g, game.font, Component.translatable(KEY + "up", game.options.keyJump.getTranslatedKeyMessage()), g.guiWidth() / 2, g.guiHeight() / 2 + 26, Kit.RED, warned * blink, true);
        }
    }
}
