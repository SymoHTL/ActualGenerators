package dev.symo.actualgenerators.stats;

import dev.symo.actualgenerators.machine.TransferKind;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** A block that is a source of its own: a store, or the Energy Injector. */
public interface CountedBlock {
    /** The one kind of thing it counts. */
    TransferKind counts();

    /** What it writes its moves into. */
    Counting<Ledger> counting();

    /** What is in it now: FE, millibuckets of every fluid together, or items. */
    long held();

    /** What is counted of it, from now on for as long as somebody asks every tick. */
    default Ledger watch(ServerLevel level) {
        Ledger ledger = counting().watch(level, (BlockEntity) this);
        // Asked and not only written with a move: a Crate that is broken moves nothing, and what the store holds goes down.
        ledger.holds(held());
        return ledger;
    }
}
