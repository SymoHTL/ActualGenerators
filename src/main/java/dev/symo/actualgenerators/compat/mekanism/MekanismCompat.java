package dev.symo.actualgenerators.compat.mekanism;

import dev.symo.actualgenerators.logistics.ChemicalStore;
import dev.symo.actualgenerators.logistics.Chemicals;
import dev.symo.actualgenerators.logistics.LogicPadBlockEntity;
import dev.symo.actualgenerators.logistics.PadFace;
import dev.symo.actualgenerators.registry.ModBlockEntities;
import mekanism.api.Action;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import mekanism.common.capabilities.Capabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Mekanism's chemicals for the pads: its tanks as
 * {@link ChemicalStore}s, and the pad's own face as a door its tubes and machines push into.
 * Loaded only behind {@code ModList.isLoaded("mekanism")}, and nothing outside this package
 * names a class of that mod (gate {@code checkJarShipsOnlyTheMod}).
 */
public final class MekanismCompat implements Chemicals.Source {
    private MekanismCompat() {
    }

    public static void init(IEventBus modEventBus) {
        MekanismCompat mekanism = new MekanismCompat();
        Chemicals.ask(mekanism);
        modEventBus.addListener((RegisterCapabilitiesEvent event) -> {
            if (Chemicals.works(mekanism, mekanism::everything)) {
                registerCapabilities(event);
            }
        });
    }

    /** Every call into Mekanism the pads end up at, once: its chemicals changed their shape within 1.21.1 (10.7.11). */
    private void everything() {
        ResourceLocation any = all().getFirst();
        ChemicalStack stack = stackOf(any, 1);
        idOf(stack.copyWithAmount(2));
        name(any);
        picture(any);
        tags(any);
        isIn(any, any);
        members(any);
        inside(ItemStack.EMPTY);
        ofIngredient(stack);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.CHEMICAL.block(), ModBlockEntities.LOGIC_PAD.get(), MekanismCompat::door);
    }

    private static @Nullable IChemicalHandler door(LogicPadBlockEntity pads, @Nullable Direction side) {
        PadFace face = pads.door(side);
        return face == null ? null : new Door(face);
    }

    // ------------------------------------------------------------------ a block's tanks

    @Override
    public Supplier<@Nullable ChemicalStore> behind(ServerLevel level, BlockPos pos, Direction side) {
        BlockCapabilityCache<IChemicalHandler, @Nullable Direction> cache =
                BlockCapabilityCache.create(Capabilities.CHEMICAL.block(), level, pos, side);
        return new Supplier<>() {
            private @Nullable Tanks last;

            @Override
            public @Nullable ChemicalStore get() {
                IChemicalHandler now = cache.getCapability();
                if (now == null) {
                    last = null;
                } else if (last == null || last.handler != now) {
                    last = new Tanks(now);
                }
                return last;
            }
        };
    }

    @Override
    public @Nullable ChemicalStore at(Level level, BlockPos pos, @Nullable Direction side) {
        IChemicalHandler handler = level.getCapability(Capabilities.CHEMICAL.block(), pos, side);
        return handler == null ? null : new Tanks(handler);
    }

    /** What Mekanism hands out behind a face, in the pads' words. */
    private record Tanks(@Override IChemicalHandler handler) implements ChemicalStore {
        @Override
        public int tanks() {
            return handler.getChemicalTanks();
        }

        @Override
        public @Nullable ResourceLocation chemicalIn(int tank) {
            return idOf(handler.getChemicalInTank(tank));
        }

        @Override
        public long amountIn(int tank) {
            return handler.getChemicalInTank(tank).getAmount();
        }

        @Override
        public boolean isFor(int tank, ResourceLocation chemical) {
            ChemicalStack stack = stackOf(chemical, 1);
            return !stack.isEmpty() && handler.isValid(tank, stack);
        }

        @Override
        public boolean takes(int tank, ResourceLocation chemical) {
            return takes(tank, chemical, 1);
        }

        @Override
        public boolean takes(int tank, ResourceLocation chemical, long amount) {
            ChemicalStack stack = stackOf(chemical, amount);
            return !stack.isEmpty() && handler.insertChemical(tank, stack, Action.SIMULATE).isEmpty();
        }

        @Override
        public long insert(ResourceLocation chemical, long amount, boolean simulate) {
            ChemicalStack stack = stackOf(chemical, amount);
            return stack.isEmpty() ? 0 : amount - handler.insertChemical(stack, Action.get(!simulate)).getAmount();
        }

        @Override
        public long extract(ResourceLocation chemical, long amount, boolean simulate) {
            ChemicalStack stack = stackOf(chemical, amount);
            return stack.isEmpty() ? 0 : handler.extractChemical(stack, Action.get(!simulate)).getAmount();
        }
    }

    // ------------------------------------------------------------------ the pad's door

    /**
     * What a tube or a machine pushing into a pad's face talks to: the pad's door for items,
     * fluids and energy ({@code PadPassthrough}) once more, in Mekanism's shape. It holds nothing
     * and gives nothing back out.
     */
    private record Door(PadFace pad) implements IChemicalHandler {
        @Override
        public int getChemicalTanks() {
            return 1;
        }

        @Override
        public ChemicalStack getChemicalInTank(int tank) {
            return ChemicalStack.EMPTY;
        }

        @Override
        public void setChemicalInTank(int tank, ChemicalStack stack) {
            // Nothing is ever in it.
        }

        @Override
        public long getChemicalTankCapacity(int tank) {
            return 0;
        }

        @Override
        public boolean isValid(int tank, ChemicalStack stack) {
            return true;
        }

        @Override
        public ChemicalStack insertChemical(int tank, ChemicalStack stack, Action action) {
            ResourceLocation chemical = idOf(stack);
            if (chemical == null) {
                return stack;
            }
            long sent = pad.pushChemical(chemical, stack.getAmount(), action.simulate());
            return sent <= 0 ? stack : stack.copyWithAmount(stack.getAmount() - sent);
        }

        @Override
        public ChemicalStack extractChemical(int tank, long amount, Action action) {
            return ChemicalStack.EMPTY;
        }
    }

    // ------------------------------------------------------------------ what a chemical is

    private static @Nullable ResourceLocation idOf(ChemicalStack stack) {
        return stack.isEmpty() ? null : stack.getChemicalHolder().unwrapKey().map(ResourceKey::location).orElse(null);
    }

    private static Optional<Holder.Reference<Chemical>> byId(ResourceLocation chemical) {
        return MekanismAPI.CHEMICAL_REGISTRY.getHolder(chemical).filter(found -> !found.is(MekanismAPI.EMPTY_CHEMICAL_KEY));
    }

    private static ChemicalStack stackOf(ResourceLocation chemical, long amount) {
        return amount <= 0 ? ChemicalStack.EMPTY
                : byId(chemical).map(found -> new ChemicalStack(found, amount)).orElse(ChemicalStack.EMPTY);
    }

    private static TagKey<Chemical> tagOf(ResourceLocation tag) {
        return TagKey.create(MekanismAPI.CHEMICAL_REGISTRY_NAME, tag);
    }

    @Override
    public List<ResourceLocation> all() {
        return MekanismAPI.CHEMICAL_REGISTRY.keySet().stream().filter(this::knows).toList();
    }

    @Override
    public boolean knows(ResourceLocation chemical) {
        return byId(chemical).isPresent();
    }

    @Override
    public Component name(ResourceLocation chemical) {
        return byId(chemical).map(found -> found.value().getTextComponent())
                .orElseGet(() -> Component.literal(chemical.toString()));
    }

    @Override
    public Chemicals.Picture picture(ResourceLocation chemical) {
        Chemical found = byId(chemical).map(Holder::value).orElseGet(MekanismAPI.EMPTY_CHEMICAL_HOLDER::value);
        return new Chemicals.Picture(found.getIcon(), found.getTint());
    }

    @Override
    public List<ResourceLocation> tags(ResourceLocation chemical) {
        return byId(chemical).map(found -> found.tags().map(TagKey::location).toList()).orElse(List.of());
    }

    @Override
    public boolean isIn(ResourceLocation chemical, ResourceLocation tag) {
        return byId(chemical).map(found -> found.is(tagOf(tag))).orElse(false);
    }

    @Override
    public List<ResourceLocation> members(ResourceLocation tag) {
        return MekanismAPI.CHEMICAL_REGISTRY.getTag(tagOf(tag))
                .map(named -> named.stream().flatMap(holder -> holder.unwrapKey().stream()).map(ResourceKey::location).toList())
                .orElse(List.of());
    }

    @Override
    public @Nullable ResourceLocation inside(ItemStack stack) {
        IChemicalHandler handler = stack.copyWithCount(1).getCapability(Capabilities.CHEMICAL.item());
        for (int tank = 0; handler != null && tank < handler.getChemicalTanks(); tank++) {
            ResourceLocation chemical = idOf(handler.getChemicalInTank(tank));
            if (chemical != null) {
                return chemical;
            }
        }
        return null;
    }

    @Override
    public @Nullable ResourceLocation ofIngredient(Object ingredient) {
        return ingredient instanceof ChemicalStack stack ? idOf(stack) : null;
    }
}
