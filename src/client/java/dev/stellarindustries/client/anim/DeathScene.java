package dev.stellarindustries.client.anim;

import dev.stellarindustries.core.anim.Clip;
import dev.stellarindustries.core.anim.Playhead;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What one sees of one's own death: the camera steps out of the body and watches it, and only then the buttons appear. Nothing but the
 * picture is changed. The server has dropped the items at the same moment as ever, and any key ends the scene.
 */
public final class DeathScene {
    private static final Identifier FROST = Identifier.withDefaultNamespace("textures/misc/powder_snow_outline.png");
    private static final Identifier VIGNETTE = Identifier.withDefaultNamespace("textures/misc/vignette.png");
    private static @Nullable DeathScene current;

    private final Player who;
    private final Playhead head;
    private final CameraType before;
    private final float yaw;
    private int age;

    private DeathScene(Player who, Playhead head, CameraType before) {
        this.who = who;
        this.head = head;
        this.before = before;
        this.yaw = who.yBodyRot;
    }

    static boolean wanted() {
        return Minecraft.getInstance().player.shouldShowDeathScreen();
    }

    static void start(Player who, Playhead head) {
        Minecraft game = Minecraft.getInstance();
        current = new DeathScene(who, head, game.options.getCameraType());
        game.options.setCameraType(CameraType.THIRD_PERSON_BACK);
    }

    public static void tick(Minecraft game) {
        if (current != null) {
            current.age++;
            if (game.player != current.who || !current.who.isDeadOrDying()) {
                game.options.setCameraType(current.before);
                current = null;
            }
        }
    }

    public static boolean playing() {
        if (current == null) { // it begins with the next tick
            Player p = Minecraft.getInstance().player;
            return p != null && p.isDeadOrDying() && p.deathTime < 3 && wanted();
        }
        return !current.head.done();
    }

    /** A key was pressed. The one that is still held from before does not count. */
    public static boolean skip() {
        if (!playing()) {
            return false;
        }
        if (current != null && current.age > 8) {
            current.head.skip(cue -> { });
        }
        return true;
    }

    private float value(String name, float partial, float otherwise) {
        Clip clip = head.clip();
        return clip.value(name, head.time(partial), otherwise);
    }

    /** Where to look from: a point to turn around, the direction and the distance. */
    public record View(Vec3 middle, float yaw, float pitch, float distance) {
    }

    public static @Nullable View view(float partial) {
        if (current == null) {
            return null;
        }
        Player p = current.who;
        Vec3 at = p.getPosition(partial).add(0, current.value("camera_height", partial, 0.9f), 0);
        return new View(at, current.yaw + current.value("camera_yaw", partial, 140), current.value("camera_pitch", partial, 24), current.value("camera_distance", partial, 3.4f));
    }

    public static void draw(GuiGraphicsExtractor g) {
        if (current == null) {
            return;
        }
        Minecraft game = Minecraft.getInstance();
        float partial = g.deltaTracker().getGameTimeDeltaPartialTick(false);
        int w = g.guiWidth(), h = g.guiHeight();
        float frost = current.value("frost", partial, 0), dark = current.value("vignette", partial, 0), black = current.value("black", partial, 0);
        float flash = current.value("flash", partial, 0) * (game.options.hideLightningFlash().get() ? 0 : 1);
        if (frost > 0.01) {
            g.blit(GuiPipeline.TEXTURED, FROST, 0, 0, 0, 0, w, h, w, h, (int) (Math.min(1, frost) * 255) << 24 | 0xFFFFFF);
        }
        if (dark > 0.01) {
            int c = (int) (Math.min(1, dark) * 255);
            g.blit(GuiPipeline.VIGNETTE, VIGNETTE, 0, 0, 0, 0, w, h, w, h, 0xFF000000 | c << 16 | c << 8 | c);
        }
        if (black > 0.01) {
            g.fill(0, 0, w, h, (int) (Math.min(1, black) * 255) << 24);
        }
        if (flash > 0.01) {
            g.fill(0, 0, w, h, (int) (Math.min(1, flash) * 230) << 24 | 0xFFF4E0);
        }
        int bar = Math.round(h * 0.09f * current.value("bars", partial, 0));
        if (bar > 0) {
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
        }
        if (playing() && current.age > 24) {
            Component text = Component.translatable("scene.stellar_industries.skip");
            int a = (int) (110 * Math.clamp((current.age - 24 + partial) / 10, 0, 1));
            g.text(game.font, text, w - 8 - game.font.width(text), h - 14, a << 24 | 0xFFFFFF, false);
        }
    }
}
