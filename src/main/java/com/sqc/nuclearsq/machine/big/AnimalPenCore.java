package com.sqc.nuclearsq.machine.big;

import com.sqc.nuclearsq.machine.MachineEnergy;
import com.sqc.nuclearsq.machine.big.AnimalPen.Kind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class AnimalPenCore {
    public static final int FEED_SLOTS = 6, OUT_SLOTS = 18;
    private static final int SCAN = 10, SETTLE = 100, MEAL_MAX = 400, MEAL_PAUSE = 60;

    private final BigMachineBlockEntity be;
    private final BigMachine machine;
    private final MachineEnergy energy;
    private final ItemStackHandler feed, out;
    private final Set<UUID> stock = new LinkedHashSet<>();
    private final Animal[] guests = new Animal[2];
    private final int[] chewed = new int[2];
    private List<Animal> inside = List.of();
    private int[] eaters = {};
    @Nullable private Kind kind;
    private int age, adults, babies, others, level, pause, mealTicks;
    private long slaughtered;
    private boolean dirty, stuck;
    private String state = "no_animals";

    public AnimalPenCore(BigMachineBlockEntity be, MachineEnergy energy) {
        this.be = be;
        this.machine = be.machine();
        this.energy = energy;
        this.feed = new ItemStackHandler(FEED_SLOTS) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return AnimalPen.isFeed(kind, stack);
            }

            @Override
            protected void onContentsChanged(int slot) {
                be.setChanged();
            }
        };
        this.out = new ItemStackHandler(OUT_SLOTS) {
            @Override
            protected void onContentsChanged(int slot) {
                be.setChanged();
            }
        };
    }

    public ItemStackHandler feed() { return feed; }

    public ItemStackHandler output() { return out; }

    public String state() { return state; }

    @Nullable
    public Kind kind() { return kind; }

    public int adults() { return adults; }

    public int babies() { return babies; }

    public int others() { return others; }

    public int feedLevel() { return level; }

    public long slaughtered() { return slaughtered; }

    public int maxAdults() { return Math.max(2, machine.extra("max_adults")); }

    public boolean takeDirty() {
        boolean d = dirty;
        dirty = false;
        return d;
    }

    private void setState(String s) {
        if (s.equals(state)) return;
        state = s;
        dirty = true;
    }

    private AABB area() {
        BlockPos a = machine.structure.world(be.getBlockPos(), be.formedRot(), 1, 0, 0);
        BlockPos b = machine.structure.world(be.getBlockPos(), be.formedRot(), machine.w - 1, machine.h - 1, machine.d - 1);
        return AABB.encapsulatingFullBlocks(a, b);
    }

    public int tick(Level world, boolean formed, boolean enabled) {
        if (!(world instanceof ServerLevel sl) || !formed || be.formedRot() < 0) return 0;
        age = Math.min(SETTLE, age + 1);
        if (sl.getGameTime() % SCAN == 0) scan(sl);
        if (be.doorOpen()) keepIn();
        if (!enabled) {
            endMeal();
            return 0;
        }
        if (kind == null) {
            endMeal();
            setState("no_animals");
            return 0;
        }
        int use = machine.energy.use();
        if (energy.getEnergyStored() < use) {
            endMeal();
            setState("no_power");
            return 0;
        }
        energy.drain(use);
        if (sl.getGameTime() % SCAN == 0) {
            collect(sl);
            stuck = age >= SETTLE && !slaughter(sl);
        }
        boolean full = stuck || full();
        if (full) endMeal();
        else meal(sl);
        setState(full ? "output_full" : feedCount() < 2 && guests[0] == null ? "no_feed" : "running");
        return "running".equals(state) ? 1 : 0;
    }

    private boolean full() {
        for (int i = 0; i < out.getSlots(); i++) if (out.getStackInSlot(i).isEmpty()) return false;
        return true;
    }

    private int feedCount() {
        int n = 0;
        for (int i = 0; i < feed.getSlots(); i++) if (AnimalPen.isFeed(kind, feed.getStackInSlot(i))) n += feed.getStackInSlot(i).getCount();
        return n;
    }

    private ItemStack nextFeed() {
        for (int i = 0; i < feed.getSlots(); i++) if (AnimalPen.isFeed(kind, feed.getStackInSlot(i))) return feed.getStackInSlot(i);
        return ItemStack.EMPTY;
    }

    private void scan(ServerLevel sl) {
        AABB box = area();
        List<Animal> found = new ArrayList<>();
        for (Animal a : sl.getEntitiesOfClass(Animal.class, box, a -> a.isAlive() && Kind.of(a.getType()) != null))
            if (box.contains(a.position())) found.add(a);
        Kind was = kind;
        if (kind == null || age >= SETTLE && found.stream().noneMatch(a -> a.getType() == kind.type))
            kind = found.isEmpty() ? null : Kind.of(found.get(0).getType());
        int all = found.size(), wasAdults = adults, wasBabies = babies, wasLevel = level;
        if (kind != null) found.removeIf(a -> a.getType() != kind.type);
        inside = found;
        others = all - found.size();
        babies = (int) found.stream().filter(Animal::isBaby).count();
        adults = found.size() - babies;
        if (age >= SETTLE) stock.removeIf(id -> found.stream().noneMatch(a -> a.getUUID().equals(id)));
        for (Animal a : found) if (!a.isBaby()) stock.add(a.getUUID());
        level = Math.min(16, (feedCount() + 7) / 8);
        if (kind != was) {
            endMeal();
            be.refreshPen();
            be.setChanged();
        }
        if (kind != was || adults != wasAdults || babies != wasBabies || level != wasLevel) dirty = true;
    }

    private void keepIn() {
        AABB box = area();
        for (Animal a : inside) {
            if (a.isLeashed() || a.isPassenger() || !a.isAlive() || !box.contains(a.position())) continue;
            Path path = a.getNavigation().getPath();
            if (path != null && !path.isDone() && path.getEndNode() != null && !box.contains(path.getEndNode().asVec3().add(0.5, 0.5, 0.5))) a.getNavigation().stop();
        }
    }

    private static boolean spared(Animal a) {
        return a.hasCustomName() || a.isLeashed() || a.isPassenger() || a.isVehicle() || a instanceof Saddleable s && s.isSaddled();
    }

    private boolean slaughter(ServerLevel sl) {
        if (adults <= maxAdults()) return true;
        List<UUID> order = new ArrayList<>(stock);
        for (int i = order.size() - 1; i >= 0; i--) {
            UUID id = order.get(i);
            Animal a = inside.stream().filter(x -> x.getUUID().equals(id)).findFirst().orElse(null);
            if (a == null || !a.isAlive() || a.isBaby() || spared(a)) continue;
            LootParams params = new LootParams.Builder(sl).withParameter(LootContextParams.THIS_ENTITY, a)
                    .withParameter(LootContextParams.ORIGIN, a.position()).withParameter(LootContextParams.DAMAGE_SOURCE, sl.damageSources().generic())
                    .create(LootContextParamSets.ENTITY);
            List<ItemStack> drops = sl.getServer().reloadableRegistries().getLootTable(a.getLootTable()).getRandomItems(params);
            if (!fits(drops)) return false;
            for (ItemStack st : drops) ItemHandlerHelper.insertItemStacked(out, st, false);
            sl.sendParticles(ParticleTypes.POOF, a.getX(), a.getY() + a.getBbHeight() / 2, a.getZ(), 16, a.getBbWidth() / 3, a.getBbHeight() / 4, a.getBbWidth() / 3, 0.02);
            sl.playSound(null, a.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 0.7f);
            stock.remove(id);
            a.discard();
            adults--;
            slaughtered++;
            dirty = true;
            be.setChanged();
            return true;
        }
        return true;
    }

    private boolean fits(List<ItemStack> drops) {
        ItemStackHandler test = new ItemStackHandler(OUT_SLOTS);
        for (int i = 0; i < OUT_SLOTS; i++) test.setStackInSlot(i, out.getStackInSlot(i).copy());
        for (ItemStack st : drops) if (!ItemHandlerHelper.insertItemStacked(test, st.copy(), false).isEmpty()) return false;
        return true;
    }

    private void collect(ServerLevel sl) {
        if (kind != Kind.CHICKEN) return;
        for (ItemEntity e : sl.getEntitiesOfClass(ItemEntity.class, area(), e -> e.isAlive() && e.getItem().is(Tags.Items.EGGS))) {
            ItemStack left = ItemHandlerHelper.insertItemStacked(out, e.getItem().copy(), false);
            if (left.isEmpty()) e.discard();
            else e.setItem(left);
        }
    }

    private void meal(ServerLevel sl) {
        if (guests[0] == null) {
            if (pause > 0) pause--;
            else if (sl.getGameTime() % SCAN == 0) invite();
            return;
        }
        if (++mealTicks > MEAL_MAX) {
            endMeal();
            return;
        }
        for (Animal a : guests) {
            if (a.isAlive() && a.getAge() == 0 && !a.isInLove() && !a.isLeashed() && area().contains(a.position())) continue;
            endMeal();
            return;
        }
        for (int i = 0; i < 2 && guests[0] != null; i++) {
            if (chewed[i] <= AnimalPen.EAT_TICKS) serve(sl, i);
            else guests[i].getNavigation().stop();
        }
        if (guests[0] != null && chewed[0] > AnimalPen.EAT_TICKS && chewed[1] > AnimalPen.EAT_TICKS) {
            if (feedCount() >= 2) {
                for (Animal a : guests) {
                    nextFeed().shrink(1);
                    a.setInLove(null);
                }
                be.setChanged();
            }
            endMeal();
        }
    }

    private void invite() {
        if (feedCount() < 2) return;
        Vec3 food = AnimalPen.food(kind, 0), at = AnimalPen.point(be, food.x, food.y, food.z);
        List<Animal> ready = new ArrayList<>(inside.stream().filter(a -> a.isAlive() && a.getAge() == 0 && a.canFallInLove() && !a.isInLove() && !a.isLeashed() && !a.isPassenger()).toList());
        if (ready.size() < 2) return;
        ready.sort(Comparator.comparingDouble(a -> a.distanceToSqr(at)));
        int first = way(ready.get(0), 0) + way(ready.get(1), 1) <= way(ready.get(1), 0) + way(ready.get(0), 1) ? 0 : 1;
        guests[0] = ready.get(first);
        guests[1] = ready.get(1 - first);
        chewed[0] = chewed[1] = mealTicks = 0;
    }

    private double way(Animal a, int i) {
        Vec3 s = AnimalPen.spot(kind, i);
        return AnimalPen.point(be, s.x, s.y, s.z).distanceTo(a.position());
    }

    private void serve(ServerLevel sl, int i) {
        Animal a = guests[i];
        Vec3 s = AnimalPen.spot(kind, i), f = AnimalPen.food(kind, i);
        Vec3 spot = AnimalPen.point(be, s.x, s.y, s.z), food = AnimalPen.point(be, f.x, f.y, f.z);
        double far = Math.hypot(a.getX() - spot.x, a.getZ() - spot.z);
        if (chewed[i] == 0 && far > 0.2) {
            if (far > 1.7) {
                if (mealTicks % SCAN == 1) a.getNavigation().moveTo(a.getNavigation().createPath(spot.x, spot.y, spot.z, 0), 1.0);
            } else {
                a.getNavigation().stop();
                a.getMoveControl().setWantedPosition(spot.x, spot.y, spot.z, 0.7);
            }
            return;
        }
        a.getNavigation().stop();
        float yaw = (float) Math.toDegrees(Math.atan2(food.z - a.getZ(), food.x - a.getX())) - 90f;
        a.setYRot(yaw);
        a.setYBodyRot(yaw);
        a.getLookControl().setLookAt(food.x, food.y, food.z);
        ItemStack st = nextFeed();
        if (st.isEmpty()) {
            endMeal();
            return;
        }
        if (chewed[i]++ == 0) showEaters();
        if (chewed[i] % 8 == 4) {
            sl.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, st.copyWithCount(1)), food.x, food.y + 0.25, food.z, 4, 0.12, 0.05, 0.12, 0.03);
            sl.playSound(null, a.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.35f, 0.9f + sl.random.nextFloat() * 0.3f);
        }
        if (chewed[i] == AnimalPen.EAT_TICKS) {
            chewed[i]++;
            showEaters();
        }
    }

    private void showEaters() {
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < 2; i++) if (guests[i] != null && chewed[i] > 0 && chewed[i] <= AnimalPen.EAT_TICKS) ids.add(guests[i].getId());
        eaters = ids.stream().mapToInt(Integer::intValue).toArray();
        dirty = true;
    }

    private void endMeal() {
        if (guests[0] == null) return;
        guests[0] = guests[1] = null;
        pause = MEAL_PAUSE;
        showEaters();
    }

    public List<ItemStack> contents() {
        List<ItemStack> list = new ArrayList<>();
        for (ItemStackHandler h : new ItemStackHandler[] {feed, out}) {
            for (int i = 0; i < h.getSlots(); i++) {
                if (!h.getStackInSlot(i).isEmpty()) list.add(h.getStackInSlot(i));
                h.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
        return list;
    }

    public ItemStack shownFeed() { return shown; }

    private ItemStack shown = ItemStack.EMPTY;

    public CompoundTag syncTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("kind", kind == null ? -1 : kind.ordinal());
        tag.putInt("adults", adults);
        tag.putInt("babies", babies);
        tag.putInt("level", level);
        tag.putIntArray("eat", eaters);
        ItemStack st = nextFeed();
        if (!st.isEmpty()) tag.put("feed", st.copyWithCount(1).save(registries));
        return tag;
    }

    public void readSync(CompoundTag tag, HolderLookup.Provider registries) {
        kind = Kind.at(tag.getInt("kind"));
        adults = tag.getInt("adults");
        babies = tag.getInt("babies");
        level = tag.getInt("level");
        shown = tag.contains("feed") ? ItemStack.parseOptional(registries, tag.getCompound("feed")) : ItemStack.EMPTY;
        if (be.getLevel() != null) AnimalPen.eating(be.getLevel(), tag.getIntArray("eat"));
    }

    public void save(CompoundTag root, HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put("feed", feed.serializeNBT(registries));
        tag.put("out", out.serializeNBT(registries));
        tag.putInt("kind", kind == null ? -1 : kind.ordinal());
        tag.putLong("slaughtered", slaughtered);
        ListTag list = new ListTag();
        for (UUID id : stock) list.add(NbtUtils.createUUID(id));
        tag.put("stock", list);
        root.put("animal_pen", tag);
    }

    public void load(CompoundTag root, HolderLookup.Provider registries) {
        if (!root.contains("animal_pen")) return;
        CompoundTag tag = root.getCompound("animal_pen");
        kind = Kind.at(tag.getInt("kind"));
        feed.deserializeNBT(registries, tag.getCompound("feed"));
        out.deserializeNBT(registries, tag.getCompound("out"));
        slaughtered = tag.getLong("slaughtered");
        stock.clear();
        for (Tag t : tag.getList("stock", Tag.TAG_INT_ARRAY)) stock.add(NbtUtils.loadUUID(t));
    }
}
