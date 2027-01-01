package dev.stellarindustries.client.map;

import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.ui.Kit;
import dev.stellarindustries.client.ui.Pixels;
import dev.stellarindustries.client.ui.RouteMap;
import dev.stellarindustries.client.ui.Tabs;
import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.flight.FlightPhase;
import dev.stellarindustries.core.flight.Stop;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.network.FlightPayloads;
import dev.stellarindustries.registry.SIFluids;
import dev.stellarindustries.registry.SIItems;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The star map: look around anywhere, choose where to go from the seat of a ship. */
public final class StarMapScreen extends Screen {
    private static final String GUI = "gui.stellar_industries.map.";
    private static final int SIDE = 104;
    private final StarMap map = new StarMap(this::judge);
    private final Map<String, Integer> places = new HashMap<>();
    private int left, top, wide, high;
    private double unit = 1, side, mouseX, mouseY;
    private String shown = "earth";

    public StarMapScreen() {
        super(Component.translatable(GUI + "title"));
    }

    @Override
    protected void init() {
        left = 8;
        top = 6 + Tabs.HEIGHT;
        wide = width - 16;
        high = height - top - 6;
        unit = (high - 14) / 250.0;
        Stop here = here();
        map.from = here == null ? "earth" : here.station() && here.body() == Body.EARTH ? "leo" : here.body().id();
    }

    // ---- what can be reached --------------------------------------------------------------------------------------

    private boolean aboard() {
        ClientFlight f = ClientFlight.get();
        return f != null && f.path() != null && f.phase() == FlightPhase.BOARDING && minecraft.player.getVehicle() instanceof RocketEntity;
    }

    private @Nullable Stop here() {
        return aboard() ? ClientFlight.get().path().from() : minecraft.player == null ? null : Places.stop(minecraft.player.level().dimension(), minecraft.player.getZ());
    }

    private static @Nullable Stop stop(String id, boolean orbit) {
        return switch (id) {
            case "earth" -> orbit ? Stop.EARTH_STATION : Stop.EARTH;
            case "leo" -> Stop.EARTH_STATION;
            case "moon" -> orbit ? Stop.MOON_STATION : Stop.MOON;
            default -> null;
        };
    }

    private StarMap.State judge(String id) {
        return judge(stop(id, id.equals(map.pick) && map.orbit), id);
    }

    private StarMap.State judge(@Nullable Stop to, String id) {
        Stop here = here();
        if (to != null && to == here || here == null && id.equals(map.from)) {
            return StarMap.State.HERE;
        }
        if (to == null || !Stop.OFFERED.contains(to) || here == null || !Stop.leads(here, to)) {
            return StarMap.State.NO;
        }
        return aboard() && to.body() != Body.EARTH && ClientFlight.get().fuel() < 0.895 ? StarMap.State.ONE_WAY : StarMap.State.YES;
    }

    private static boolean both(String id) {
        return id.equals("earth") && Stop.OFFERED.contains(Stop.EARTH_STATION) || id.equals("moon") && Stop.OFFERED.contains(Stop.MOON_STATION);
    }

    // ---- the picture -------------------------------------------------------------------------------------------------

    private int mapWidth() {
        return wide - 14 - (int) Math.round(side * (SIDE + 4));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        double dt = Math.min(0.1, g.deltaTracker().getRealtimeDeltaTicks() / 20.0);
        side += ((map.pick != null ? 1 : 0) - side) * (1 - Math.exp(-dt * 9));
        side = Math.abs((map.pick != null ? 1 : 0) - side) < 0.002 ? map.pick != null ? 1 : 0 : side;
        shown = map.pick != null ? map.pick : shown;
        Tabs.behind(g, left, top, Tabs.Page.MAP);
        Kit.panel(g, left, top, wide, high);
        Tabs.front(g, left, top, Tabs.Page.MAP);
        int mw = mapWidth(), mh = high - 14;
        Kit.sunk(g, left + 7, top + 7, mw, mh, 0x04060B);
        map.step(dt, (wide - 14) / unit, mh / unit, side * (SIDE + 4) / unit);
        g.enableScissor(left + 7, top + 7, left + 7 + mw, top + 7 + mh);
        g.pose().pushMatrix();
        g.pose().translate(left + 7, top + 7);
        g.pose().scale((float) unit, (float) unit);
        map.draw(new Canvas(g, (float) (unit * minecraft.getWindow().getGuiScale())));
        g.pose().popMatrix();
        g.nextStratum();
        names(g, mw, mh);
        groups(g);
        g.disableScissor();
        if (side > 0.05) {
            g.enableScissor(left + 9 + mw, top + 3, left + wide - 4, top + high - 4);
            about(g, left + 13 + mw);
            g.disableScissor();
        }
        Tabs.tooltip(g, left, top, (int) mouseX, (int) mouseY);
    }

    /** As many names as find room, the important ones first. */
    private void names(GuiGraphicsExtractor g, int mw, int mh) {
        if (map.open < 0.55 || map.warp > 0) {
            return;
        }
        List<double[]> taken = new ArrayList<>();
        map.at.forEach((id, p) -> {
            if (p.a() > 0.5) {
                taken.add(new double[]{(p.x() - p.r() * 0.8) * unit, (p.y() - p.r() * 0.8) * unit, p.r() * 1.6 * unit, p.r() * 1.6 * unit});
            }
        });
        taken.add(new double[]{0, 0, 2 + groupsWide(), 18});
        List<String> order = new ArrayList<>(map.at.keySet());
        order.removeIf(id -> map.at.get(id).a() <= 0.5);
        order.sort(Comparator.comparing((String id) -> !id.equals(map.pick)).thenComparing(id -> !id.equals(map.hover)).thenComparing(id -> !id.equals(map.from)).thenComparing(id -> BodyLook.get(id).tier()));
        for (String id : order) {
            StarMap.Spot p = map.at.get(id);
            Component name = name(id);
            int w = font.width(name);
            double x = p.x() * unit, y = p.y() * unit, d = p.r() * unit + 4;
            double[][] spots = {{x + d, y - 4}, {x - d - w, y - 4}, {x - w / 2.0, y + d + 5}, {x - w / 2.0, y - d - 9}, {x + d * 0.8, y + d * 0.6}, {x - d * 0.8 - w, y - d * 0.6 - 8}};
            boolean hot = id.equals(map.hover) || id.equals(map.pick);
            int old = places.getOrDefault(id, 0), at = -1;
            for (int k = 0; k < 6 && at < 0; k++) {
                int q = (old + k) % 6;
                double[] s = spots[q];
                boolean free = s[0] > 2 && s[1] > 2 && s[0] + w < mw - 2 && s[1] + 9 < mh - 2;
                for (double[] t : taken) {
                    free &= !(s[0] < t[0] + t[2] && t[0] < s[0] + w && s[1] < t[1] + t[3] && t[1] < s[1] + 9);
                }
                at = free ? q : -1;
            }
            if (at < 0 && !hot) {
                continue;
            }
            at = Math.max(at, 0);
            places.put(id, at);
            taken.add(new double[]{spots[at][0], spots[at][1], w, 9});
            StarMap.State s = map.state(id);
            g.text(font, name, left + 7 + (int) Math.round(spots[at][0]), top + 7 + (int) Math.round(spots[at][1]), Pixels.alpha(hot ? Kit.WHITE : s == StarMap.State.NO ? 0x8A97A3 : s.rgb, p.a()), true);
        }
    }

    public static Component name(String id) {
        return Component.translatable("body.stellar_industries." + id);
    }

    private static Component groupName(String id) {
        return Component.translatable(GUI + "group." + id);
    }

    private int groupsWide() {
        int w = 0;
        for (String id : BodyLook.groups().keySet()) {
            w += font.width(groupName(id)) + 12;
        }
        return w;
    }

    private void groups(GuiGraphicsExtractor g) {
        int x = left + 10, y = top + 10;
        for (String id : BodyLook.groups().keySet()) {
            Component name = groupName(id);
            int w = font.width(name) + 8;
            boolean on = id.equals(map.group), over = inside(x, y, w, 13);
            Kit.box(g, x, y, w, 13, on ? 0x4FC3E8 : 0xFFFFFF, on ? 0.28 : over ? 0.16 : 0.07);
            g.text(font, name, x + 4, y + 3, Pixels.alpha(on ? Kit.SKY : Kit.PALE, 1), true);
            x += w + 3;
        }
    }

    private void about(GuiGraphicsExtractor g, int x) {
        BodyLook b = BodyLook.get(shown);
        boolean orbit = map.orbit;
        StarMap.State s = judge(stop(shown, orbit), shown);
        int y = top + 10, w = SIDE - 10;
        g.text(font, name(shown), x, y, Pixels.alpha(Kit.INK, 1), false);
        boolean known = stop(shown, orbit) != null && Stop.OFFERED.contains(stop(shown, orbit)) || s == StarMap.State.HERE;
        g.text(font, Component.translatable(GUI + (s == StarMap.State.HERE ? "here" : !known ? "closed" : s == StarMap.State.NO ? "no_way" : s == StarMap.State.ONE_WAY ? "one_way" : "open")), x, y + 12,
                Pixels.alpha(s == StarMap.State.HERE ? Kit.WATER : s == StarMap.State.YES ? Kit.FINE : s == StarMap.State.ONE_WAY ? Kit.HEED : Kit.FAINT, 1), false);
        y += 28;
        if (both(shown)) {
            for (int k = 0; k < 2; k++) {
                int bx = x + 1 + k * (w / 2 + 1);
                boolean on = orbit == (k == 1);
                Kit.button(g, bx, y, w / 2 - 2, 13, true, on ? 1 : 0);
                Kit.middle(g, font, Component.translatable(GUI + (k == 0 ? "ground" : "orbit")), bx + w / 4 - 1, y + 3, Kit.WHITE, 1, true);
            }
            y += 20;
        }
        y = row(g, x, y, new ItemStack(Items.FEATHER), Component.literal((orbit || b.number() < 0 ? "0" : b.gravity()) + " g"));
        if (b.tier() > 0) { // which rocket it takes, in small lamps
            Kit.slot(g, x + 1, y + 1);
            g.item(new ItemStack(SIItems.ROCKET_T1), x + 1, y + 1);
            for (int i = 0; i < 6; i++) {
                Kit.box(g, x + 24 + i * 11, y + 4, 9, 9, 0x373737);
                Kit.box(g, x + 25 + i * 11, y + 5, 7, 7, i >= b.tier() ? 0xA8A8A8 : i < 1 ? 0x3FBF3F : 0xD97A1E);
            }
            y += 21;
            Kit.slot(g, x + 1, y + 1);
            g.item(SIFluids.bucket("rocket_fuel"), x + 1, y + 1);
            Kit.bar(g, x + 25, y + 7, w - 27, 5, Math.min(1, b.cost() / 100.0), b.cost() > 100 ? Kit.LOW : Kit.FUEL, 4, map.ping * 20);
            y += 21;
        }
        int by = top + high - 29;
        boolean may = aboard() && (s == StarMap.State.YES || s == StarMap.State.ONE_WAY), can = known && s != StarMap.State.NO && s != StarMap.State.HERE;
        if (can) {
            boolean over = inside(x, by, w, 20);
            Kit.button(g, x + 1, by, w - 2, 20, may, may ? over ? 1 : Ease.clamp01(map.ping * 1.5) * 0.999 : 0);
            Kit.middle(g, font, Component.translatable(GUI + (may ? "go" : "board")), x + w / 2, by + 6, may ? over ? 0xFFFFA0 : Kit.WHITE : 0xA0A0A0, 1, true);
        }
    }

    private int row(GuiGraphicsExtractor g, int x, int y, ItemStack icon, Component text) {
        Kit.slot(g, x + 1, y + 1);
        g.item(icon, x + 1, y + 1);
        g.text(font, text, x + 24, y + 5, Pixels.alpha(Kit.INK, 1), false);
        return y + 21;
    }

    // ---- hands -------------------------------------------------------------------------------------------------------

    private boolean inside(int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private void click(float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch, 0.25f));
    }

    private boolean overMap() {
        return inside(left + 7, top + 7, mapWidth(), high - 14);
    }

    @Override
    public void mouseMoved(double x, double y) {
        mouseX = x;
        mouseY = y;
        String was = map.hover;
        map.hover = overMap() ? map.pickAt((x - left - 7) / unit, (y - top - 7) / unit) : null;
        if (map.hover != null && !map.hover.equals(was)) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT, 1.8f, 0.12f));
        }
    }

    /** Also for tests. */
    public void choose(String id) {
        map.select(id);
        click(1.3f);
    }

    /** For tests: to another star. */
    public void travel(String group) {
        map.go(group);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        mouseMoved(event.x(), event.y());
        if (Tabs.click(left, top, event.x(), event.y(), Tabs.Page.MAP)) {
            return true;
        }
        int x = left + 10;
        for (String id : BodyLook.groups().keySet()) {
            int w = font.width(groupName(id)) + 8;
            if (inside(x, top + 10, w, 13)) {
                map.go(id);
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME, 0.7f, 0.5f));
                return true;
            }
            x += w + 3;
        }
        if (overMap()) {
            if (map.hover != null) {
                choose(map.hover);
            } else if (map.back(false)) {
                click(0.8f);
            }
            return true;
        }
        if (map.pick != null) {
            x = left + 13 + mapWidth();
            int w = SIDE - 10;
            if (both(shown) && inside(x, top + 38, w, 13)) {
                map.orbit = mouseX >= x + w / 2.0;
                map.ping = 0;
                map.plot();
                click(1.1f);
                return true;
            }
            StarMap.State s = judge(stop(shown, map.orbit), shown);
            if (aboard() && (s == StarMap.State.YES || s == StarMap.State.ONE_WAY) && inside(x, top + high - 29, w, 20)) {
                if (ClientPlayNetworking.canSend(FlightPayloads.Act.TYPE)) {
                    ClientPlayNetworking.send(new FlightPayloads.Act(FlightPayloads.Act.CHOOSE + stop(shown, map.orbit).number()));
                }
                click(1);
                onClose();
                return true;
            }
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape() && map.back(false)) {
            click(0.8f);
            return true;
        }
        if (RouteMap.KEY.matches(event) || minecraft.options.keyInventory.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
