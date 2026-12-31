package dev.stellarindustries.machine;

import net.minecraft.world.level.material.Fluid;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * What a machine consists of. Blocks, menus, windows and pipes all follow from this, so a new machine is one of these, its recipes
 * and its pictures. Addons make theirs with {@link #of}.
 */
public final class MachineType {
    /** What a slot is for. {@code DRAIN} empties buckets and bottles into the machine, {@code FILL} fills them from it. */
    public enum Role {
        INPUT, FUEL, DRAIN, FILL, OUTPUT
    }

    /** A slot and its place in the window. */
    public record SlotSpec(Role role, int x, int y) {
    }

    /** Where something stands in the window. */
    public record Box(int x, int y, int w, int h) {
    }

    public static final int WINDOW_WIDTH = 204, WINDOW_HEIGHT = 188, TOP = 20, BOTTOM = 82;
    private static final Map<String, MachineType> ALL = new LinkedHashMap<>();

    public final String id;
    public final List<SlotSpec> slots;
    public final List<Tank.Spec> tanks;
    public final List<Box> gauges;
    public final Box scene;
    public final long capacity, powerIn, powerOut;
    public final MachineLogic logic;
    public final MachineRecipe.@Nullable Kind recipes;
    /** Opens a window when used. */
    public final boolean window;

    private MachineType(Builder b) {
        id = b.id;
        tanks = List.copyOf(b.tanks);
        capacity = b.capacity;
        powerIn = b.in;
        powerOut = b.out;
        logic = b.logic;
        recipes = b.recipes;
        window = b.window;
        List<SlotSpec> placed = new ArrayList<>();
        List<Box> boxes = new ArrayList<>();
        int left = capacity > 0 ? 24 : 10, right = WINDOW_WIDTH - 10;
        for (Tank.Spec t : tanks) {
            if (t.way() == Tank.Way.OUT) {
                right -= 14;
                boxes.add(new Box(right, TOP, 14, BOTTOM - TOP));
                right -= 5;
            } else {
                boxes.add(new Box(left, TOP, 14, BOTTOM - TOP));
                left += 19;
            }
        }
        List<Role> before = b.roles.stream().filter(r -> r != Role.OUTPUT && r != Role.FILL).toList(), after = b.roles.stream().filter(r -> r == Role.OUTPUT || r == Role.FILL).toList();
        int columns = (before.size() + 2) / 3;
        for (int i = 0; i < before.size(); i++) {
            int inColumn = Math.min(3, before.size() - i / 3 * 3);
            placed.add(new SlotSpec(before.get(i), left + 1 + i / 3 * 19, (TOP + BOTTOM) / 2 - inColumn * 10 + 2 + i % 3 * 20));
        }
        left += columns * 19 + (columns > 0 ? 3 : 0);
        columns = (after.size() + 2) / 3;
        right -= columns * 19;
        for (int i = 0; i < after.size(); i++) {
            int inColumn = Math.min(3, after.size() - i / 3 * 3);
            placed.add(new SlotSpec(after.get(i), right + 1 + i / 3 * 19, (TOP + BOTTOM) / 2 - inColumn * 10 + 2 + i % 3 * 20));
        }
        right -= columns > 0 ? 3 : 0;
        slots = List.copyOf(placed);
        gauges = List.copyOf(boxes);
        scene = new Box(left, TOP, right - left, BOTTOM - TOP);
    }

    public static MachineType byId(String id) {
        return ALL.get(id);
    }

    public static Iterable<MachineType> all() {
        return ALL.values();
    }

    public static Builder of(String id, MachineLogic logic) {
        return new Builder(id, logic);
    }

    public static final class Builder {
        private final String id;
        private final MachineLogic logic;
        private final List<Role> roles = new ArrayList<>();
        private final List<Tank.Spec> tanks = new ArrayList<>();
        private long capacity, in, out;
        private MachineRecipe.Kind recipes;
        private boolean window = true;

        private Builder(String id, MachineLogic logic) {
            this.id = id;
            this.logic = logic;
        }

        public Builder slots(Role role, int count) {
            for (int i = 0; i < count; i++) {
                roles.add(role);
            }
            return this;
        }

        public Builder tankIn(int buckets, Predicate<Fluid> takes) {
            tanks.add(Tank.Spec.in(buckets, takes));
            return this;
        }

        public Builder tankOut(int buckets) {
            tanks.add(Tank.Spec.out(buckets));
            return this;
        }

        public Builder tankBoth(int buckets) {
            tanks.add(new Tank.Spec(Tank.Way.BOTH, buckets, f -> true));
            return this;
        }

        public Builder power(long capacity, long in, long out) {
            this.capacity = capacity;
            this.in = in;
            this.out = out;
            return this;
        }

        public Builder recipes(MachineRecipe.Kind kind) {
            recipes = kind;
            return this;
        }

        public Builder noWindow() {
            window = false;
            return this;
        }

        public MachineType build() {
            MachineType type = new MachineType(this);
            if (ALL.putIfAbsent(id, type) != null) {
                throw new IllegalStateException("There is a machine called " + id + " already");
            }
            return type;
        }
    }
}
