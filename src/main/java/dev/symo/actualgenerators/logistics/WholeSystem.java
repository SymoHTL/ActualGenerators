package dev.symo.actualgenerators.logistics;

/** A whole system dressed as a store the movers know: only a way in, for a pad takes nothing out of a system but what its Interface has in stock. */
interface WholeSystem {
    SystemStore system();
}
