package dev.stellarindustries.machine;

import dev.stellarindustries.air.Air;
import dev.stellarindustries.machine.MachineLogic.State;
import dev.stellarindustries.machine.MachineType.Role;
import dev.stellarindustries.flight.RocketEntity;
import dev.stellarindustries.registry.SIEntities;
import dev.stellarindustries.registry.SIFluids;
import dev.stellarindustries.registry.SIItems;
import dev.stellarindustries.registry.SITags;
import dev.stellarindustries.world.LaunchPadBlock;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** What the machines of the mod do. */
public final class Machines {
    /** Notes, see the texts {@code note.stellar_industries}. */
    public static final int N_FULL_POWER = 1, N_NO_SKY = 2, N_NIGHT = 3, N_NO_LEAVES = 4, N_LEAK = 5, N_TOO_LARGE = 6, N_NO_OXYGEN = 7, N_LOOKING = 8, N_NO_ROCKET = 9, N_ROCKET_FULL = 10, N_NO_FUEL = 11, N_NO_PAD = 12, N_PAD_TAKEN = 13, N_NO_BOTTLE = 14, N_BOTTLE_FULL = 15;

    private Machines() {
    }

    // ---- making things of things -----------------------------------------------------------------------------

    /** A piece of work: a recipe of ours or one for the furnace. */
    record Job(Object key, int ticks, int power, List<ItemStack> sure, @Nullable MachineRecipe recipe) {
    }

    /** Works through its recipes. */
    public static class Process implements MachineLogic {
        private final boolean smelts, byHand;

        /** @param smelts also does what a furnace does */
        public Process(boolean smelts, boolean byHand) {
            this.smelts = smelts;
            this.byHand = byHand;
        }

        @Override
        public State tick(MachineEntity m, ServerLevel level) {
            if (m.stale) {
                m.stale = false;
                Job found = find(m, level);
                Job was = m.memo instanceof Job j ? j : null;
                if (found == null) {
                    m.progress = 0;
                    m.total = 0;
                } else if (was != null && !was.key.equals(found.key)) {
                    m.progress = 0;
                }
                m.memo = found;
                m.total = found == null ? 0 : found.ticks;
            }
            if (!(m.memo instanceof Job job)) {
                return State.IDLE;
            }
            if (m.progress >= job.ticks) { // done, but it did not fit
                return finish(m, level, job) ? State.RUNNING : State.FULL;
            }
            State held = hold(m, level, job);
            if (held != null) {
                return held;
            }
            if (byHand) {
                if (m.a <= 0) {
                    return State.IDLE;
                }
                m.a--;
            } else {
                if (m.progress == 0 && !fits(m, job)) {
                    return State.FULL;
                }
                if (!m.power.use(job.power)) {
                    return State.NO_POWER;
                }
                m.rate = -job.power;
            }
            m.progress++;
            if (m.progress >= job.ticks && !finish(m, level, job)) {
                return State.FULL;
            }
            return State.RUNNING;
        }

        /** Something other than things and power that the work waits for, or null. */
        protected @Nullable State hold(MachineEntity m, ServerLevel level, Job job) {
            return null;
        }

        private @Nullable Job find(MachineEntity m, ServerLevel level) {
            MachineRecipe.Input input = m.input();
            if (m.type.recipes != null) {
                RecipeHolder<MachineRecipe> held = best(m.type.recipes, input, level);
                if (held != null) {
                    MachineRecipe r = held.value();
                    return new Job(held.id(), byHand ? 5 * HandPress.PULL : r.ticks(), r.energy() == 0 ? 0 : Math.max(1, r.energy() / r.ticks()), r.results().stream().map(o -> o.item().create()).toList(), r);
                }
            }
            if (smelts) {
                for (ItemStack s : input.items()) {
                    if (!s.isEmpty()) {
                        SingleRecipeInput one = new SingleRecipeInput(s);
                        RecipeHolder<SmeltingRecipe> held = level.recipeAccess().getRecipeFor(RecipeType.SMELTING, one, level).orElse(null);
                        if (held != null) {
                            return new Job(held.id(), Math.max(1, held.value().cookingTime() * 13 / 20), 16, List.of(held.value().assemble(one)), null);
                        }
                    }
                }
            }
            return null;
        }

        /** Of all that could be made of what is there, the one that uses the most kinds of it: plates with a torch are not just plates. */
        private static @Nullable RecipeHolder<MachineRecipe> best(MachineRecipe.Kind kind, MachineRecipe.Input input, ServerLevel level) {
            RecipeHolder<MachineRecipe> best = null;
            for (RecipeHolder<?> held : level.recipeAccess().getRecipes()) {
                if (held.value() instanceof MachineRecipe r && r.getType() == kind.type && r.matches(input, level) && (best == null || kinds(r) > kinds(best.value()))) {
                    @SuppressWarnings("unchecked") RecipeHolder<MachineRecipe> h = (RecipeHolder<MachineRecipe>) held;
                    best = h;
                }
            }
            return best;
        }

        private static int kinds(MachineRecipe r) {
            return r.items().size() + r.liquids().size();
        }

        protected boolean fits(MachineEntity m, Job job) {
            if (!m.output(job.sure, true)) {
                return false;
            }
            if (job.recipe != null) {
                for (MachineRecipe.Liquid l : job.recipe.liquidResults()) {
                    if (tankFor(m, l) == null && !mayGo(l)) {
                        return false;
                    }
                }
            }
            return true;
        }

        /** Hydrogen that nobody collects goes into the air. */
        private static boolean mayGo(MachineRecipe.Liquid l) {
            return l.fluid() == SIFluids.HYDROGEN;
        }

        private static @Nullable Tank tankFor(MachineEntity m, MachineRecipe.Liquid l) {
            Tank empty = null;
            for (Tank t : m.tanks) {
                if (t.spec().way() == Tank.Way.OUT && t.fits(l.fluid(), l.mb())) {
                    if (t.amount > 0) {
                        return t;
                    }
                    empty = empty == null ? t : empty;
                }
            }
            return empty;
        }

        /** @return false when there is no room for it, and then nothing has changed */
        protected boolean finish(MachineEntity m, ServerLevel level, Job job) {
            if (!fits(m, job)) {
                return false;
            }
            List<ItemStack> made = new ArrayList<>();
            if (job.recipe != null) {
                job.recipe.consume(m.in(Role.INPUT), m.tanks);
                for (MachineRecipe.Out out : job.recipe.results()) {
                    job.recipe.roll(out, level.getRandom().nextFloat()).ifPresent(made::add);
                }
                for (MachineRecipe.Liquid l : job.recipe.liquidResults()) {
                    Tank t = tankFor(m, l);
                    if (t != null) {
                        t.put(l.fluid(), l.mb());
                    }
                }
            } else {
                for (ItemStack s : m.in(Role.INPUT)) {
                    if (!s.isEmpty() && level.recipeAccess().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(s), level).isPresent()) {
                        s.shrink(1);
                        break;
                    }
                }
                made.addAll(job.sure.stream().map(ItemStack::copy).toList());
            }
            m.output(made, false);
            m.progress = 0;
            m.setChanged();
            m.show();
            return true;
        }

        @Override
        public boolean wants(MachineEntity m, ItemStack stack) {
            if (!(m.getLevel() instanceof ServerLevel level)) {
                return true;
            }
            if (m.type.recipes != null) {
                for (RecipeHolder<?> held : level.recipeAccess().getRecipes()) {
                    if (held.value() instanceof MachineRecipe r && r.getType() == m.type.recipes.type && r.wants(stack)) {
                        return true;
                    }
                }
            }
            return smelts && level.recipeAccess().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(stack), level).isPresent();
        }
    }

    // ---- power -----------------------------------------------------------------------------------------------

    public static final int COAL_POWER = 40, SOLAR_POWER = 14;

    public static State coal(MachineEntity m, ServerLevel level) { // a: ticks left of this piece, b: ticks it had
        boolean room = m.power.stored() + COAL_POWER <= m.power.capacity();
        if (m.a <= 0 && room) {
            List<ItemStack> fuel = m.in(Role.FUEL);
            int burns = fuel.getFirst().isEmpty() ? 0 : m.burnTime(level, fuel.getFirst());
            if (burns > 0) {
                var left = fuel.getFirst().getItem().getCraftingRemainder();
                fuel.getFirst().shrink(1);
                if (fuel.getFirst().isEmpty() && left != null) {
                    m.setItem(m.slot(Role.FUEL), left.create());
                }
                m.a = m.b = Math.min(burns, 32000);
                m.setChanged();
            }
        }
        m.note = m.a > 0 && !room ? N_FULL_POWER : 0;
        if (m.a <= 0 || !room) { // the fire waits until power is wanted again
            return State.IDLE;
        }
        m.a--;
        m.power.make(COAL_POWER);
        m.rate = COAL_POWER;
        return State.RUNNING;
    }

    /** How strong the Sun shines on a panel here, 1 at noon on Earth. */
    public static double sunlight(ServerLevel level, BlockPos pos) {
        boolean airless = Places.airless(level.dimension());
        if (!level.canSeeSky(pos.above())) {
            return 0;
        }
        double angle = Math.toRadians(level.environmentAttributes().getDimensionValue(EnvironmentAttributes.SUN_ANGLE));
        double up = Math.cos(angle);
        return up <= 0.02 ? 0 : airless ? 1.4 : Math.min(1, 1.25 * Math.sqrt(up)) * (level.isRaining() ? 0.35 : 1);
    }

    public static State solar(MachineEntity m, ServerLevel level) { // a: strength in thousandths
        if (m.age() % 20 == 1) {
            int was = m.a;
            m.a = (int) Math.round(1000 * sunlight(level, m.getBlockPos()));
            m.b = level.canSeeSky(m.getBlockPos().above()) ? 1 : 0;
            if (was / 50 != m.a / 50) {
                m.show();
            }
        }
        int makes = (int) Math.round(SOLAR_POWER * m.a / 1000.0);
        m.note = m.b == 0 ? N_NO_SKY : makes == 0 ? N_NIGHT : 0;
        if (makes == 0) {
            return State.IDLE;
        }
        m.power.make(makes);
        m.rate = makes;
        return State.RUNNING;
    }

    public static State store(MachineEntity m, ServerLevel level) { // a: how full in sixteenths, for those who look at it
        int full = (int) (m.power.stored() * 16 / Math.max(1, m.power.capacity()));
        if (m.type.capacity > 0 && full != m.a && m.age() % 10 == 0) {
            m.a = full;
            m.show();
        }
        return State.IDLE;
    }

    // ---- oxygen ----------------------------------------------------------------------------------------------

    private static final int COLLECTOR_REACH = 4, COLLECTOR_POWER = 8;
    public static final int MOST_LEAVES = 60;

    public static State collector(MachineEntity m, ServerLevel level) { // a: leaves in reach, b: part of a millibucket
        if (m.age() % 80 == 1) {
            int leaves = 0;
            BlockPos p = m.getBlockPos();
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-COLLECTOR_REACH, -1, -COLLECTOR_REACH), p.offset(COLLECTOR_REACH, COLLECTOR_REACH + 2, COLLECTOR_REACH))) {
                leaves += level.getBlockState(q).is(BlockTags.LEAVES) ? 1 : 0;
            }
            m.a = Math.min(leaves, MOST_LEAVES);
        }
        m.note = m.a == 0 ? N_NO_LEAVES : 0;
        Tank out = m.tanks.getFirst();
        if (m.a == 0) {
            return State.IDLE;
        }
        if (!out.fits(SIFluids.LIQUID_OXYGEN, 4)) {
            return State.FULL;
        }
        if (!m.power.use(COLLECTOR_POWER)) {
            return State.NO_POWER;
        }
        m.rate = -COLLECTOR_POWER;
        m.b += m.a; // a full crown of leaves gives two thousandths of a bucket in a tick
        if (m.b >= 4 * MOST_LEAVES / 2) {
            m.b -= 4 * MOST_LEAVES / 2;
            out.put(SIFluids.LIQUID_OXYGEN, 4);
        }
        return State.RUNNING;
    }

    private static final int COMPRESSOR_POWER = 12, COMPRESSOR_SPEED = 5;

    static State compressor(MachineEntity m, ServerLevel level) { // a: in the bottle, b: what it holds
        Storage<FluidVariant> bottle = m.held(m.slot(Role.INPUT));
        m.a = m.b = 0;
        if (bottle == null) {
            m.note = N_NO_BOTTLE;
            return State.IDLE;
        }
        for (var view : bottle) {
            m.a = (int) (view.getAmount() / Tank.MB);
            m.b = (int) (view.getCapacity() / Tank.MB);
        }
        if (m.a >= m.b) {
            m.note = N_BOTTLE_FULL;
            return State.IDLE;
        }
        Tank tank = m.tanks.getFirst();
        if (tank.amount == 0) {
            m.note = N_NO_OXYGEN;
            return State.IDLE;
        }
        m.note = 0;
        if (!m.power.use(COMPRESSOR_POWER)) {
            return State.NO_POWER;
        }
        m.rate = -COMPRESSOR_POWER;
        long moved = StorageUtil.move(tank, bottle, v -> true, COMPRESSOR_SPEED * Tank.MB, null);
        return moved > 0 ? State.RUNNING : State.IDLE;
    }

    /** Bottles go in, bottles come out. Only full ones may leave through a hopper, which the window takes care of. */
    public static final class Compressor implements MachineLogic {
        @Override
        public State tick(MachineEntity m, ServerLevel level) {
            State s = compressor(m, level);
            if (m.note == N_BOTTLE_FULL) { // full ones step aside when there is room
                int in = m.slot(Role.INPUT);
                ItemStack full = m.getItem(in);
                if (m.output(List.of(full.copy()), false)) {
                    m.setItem(in, ItemStack.EMPTY);
                    m.show();
                }
            }
            return s;
        }

        @Override
        public boolean wants(MachineEntity m, ItemStack stack) {
            return stack.is(SITags.OXYGEN_BOTTLES);
        }
    }

    public static final class Sealer implements MachineLogic {
        @Override
        public State tick(MachineEntity m, ServerLevel level) {
            return Air.of(level).sealer(m);
        }

        @Override
        public void gone(MachineEntity m, ServerLevel level) {
            Air.of(level).forget(m.getBlockPos());
        }
    }

    public static final class Bubbler implements MachineLogic {
        @Override
        public State tick(MachineEntity m, ServerLevel level) {
            return Air.of(level).bubbler(m);
        }

        @Override
        public void gone(MachineEntity m, ServerLevel level) {
            Air.of(level).forget(m.getBlockPos());
        }
    }

    // ---- rockets ---------------------------------------------------------------------------------------------

    private static final int PUMP_POWER = 10, PUMP_SPEED = 20;

    public static State fuelPump(MachineEntity m, ServerLevel level) { // a: in the rocket, b: what it holds, c: what a trip there and back needs
        if (m.age() % 10 == 1 || !(m.memo instanceof RocketEntity r && !r.isRemoved() && !r.flying())) {
            m.memo = nearestRocket(level, m.getBlockPos());
        }
        if (!(m.memo instanceof RocketEntity rocket)) {
            m.a = m.b = m.c = 0;
            m.note = N_NO_ROCKET;
            return State.IDLE;
        }
        m.a = rocket.fuelLevel();
        m.b = RocketEntity.TANK;
        m.c = rocket.fuelForReturn();
        Tank tank = m.tanks.getFirst();
        if (m.a >= m.b) {
            m.note = N_ROCKET_FULL;
            return State.IDLE;
        }
        if (tank.level() == 0) {
            m.note = N_NO_FUEL;
            return State.IDLE;
        }
        m.note = 0;
        if (!m.power.use(PUMP_POWER)) {
            return State.NO_POWER;
        }
        m.rate = -PUMP_POWER;
        tank.take(rocket.refuel(Math.min(PUMP_SPEED, tank.level())));
        return State.RUNNING;
    }

    /** The rocket a pump or its hose belongs to. */
    public static @Nullable RocketEntity nearestRocket(Level level, BlockPos pos) {
        RocketEntity best = null;
        for (RocketEntity r : level.getEntitiesOfClass(RocketEntity.class, new AABB(pos).inflate(4, 2, 4))) {
            if (!r.flying() && r.built() >= 1 && (best == null || r.distanceToSqr(Vec3.atCenterOf(pos)) < best.distanceToSqr(Vec3.atCenterOf(pos)))) {
                best = r;
            }
        }
        return best;
    }

    /** Makes parts, and puts a rocket together on the pad beside it, piece by piece. */
    public static final class Gantry extends Process {
        public Gantry() {
            super(false, false);
        }

        private static boolean isRocket(Job job) {
            return job.sure.size() == 1 && job.sure.getFirst().is(SIItems.ROCKET_T1);
        }

        private static @Nullable BlockPos pad(MachineEntity m, ServerLevel level) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos plate = m.getBlockPos().relative(d), middle = LaunchPadBlock.centre(level, plate);
                if (middle != null) {
                    return middle;
                }
            }
            return null;
        }

        @Override
        protected @Nullable State hold(MachineEntity m, ServerLevel level, Job job) {
            m.note = 0;
            if (!isRocket(job)) {
                return null;
            }
            BlockPos pad = pad(m, level);
            if (pad == null) {
                m.note = N_NO_PAD;
                return State.TROUBLE;
            }
            RocketEntity rocket = null;
            for (RocketEntity r : level.getEntitiesOfClass(RocketEntity.class, new AABB(pad).inflate(0.8, 2, 0.8))) {
                if (r.built() >= 1) {
                    m.note = N_PAD_TAKEN;
                    return State.TROUBLE;
                }
                rocket = r;
            }
            if (rocket == null) {
                rocket = SIEntities.ROCKET.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
                if (rocket == null) {
                    return State.TROUBLE;
                }
                rocket.standOn(pad.getX() + 0.5, pad.getY() + LaunchPadBlock.THICKNESS, pad.getZ() + 0.5);
                rocket.build(0);
                level.addFreshEntity(rocket);
            }
            rocket.build(Math.min(0.999f, m.progress / (float) job.ticks));
            m.memo = job;
            return null;
        }

        @Override
        protected boolean fits(MachineEntity m, Job job) {
            return isRocket(job) || super.fits(m, job);
        }

        @Override
        protected boolean finish(MachineEntity m, ServerLevel level, Job job) {
            if (!isRocket(job)) {
                return super.finish(m, level, job);
            }
            BlockPos pad = pad(m, level);
            if (pad == null || job.recipe == null) {
                return false;
            }
            for (RocketEntity r : level.getEntitiesOfClass(RocketEntity.class, new AABB(pad).inflate(0.8, 2, 0.8))) {
                if (r.built() < 1) {
                    job.recipe.consume(m.in(Role.INPUT), m.tanks);
                    r.build(1);
                    m.progress = 0;
                    m.setChanged();
                    m.show();
                    return true;
                }
            }
            return false;
        }
    }
}
