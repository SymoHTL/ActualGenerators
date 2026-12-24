package dev.symo.actualgenerators.compat.ftbteams;

import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.event.TeamEvent;
import dev.symo.actualgenerators.logistics.LinkNetworkManager;
import dev.symo.actualgenerators.logistics.Teams;

import java.util.UUID;

/**
 * FTB Teams says who may use a network that is set to Team, by request (Symo, 2026-12-24: "6 we
 * can add that"). Its allies are not asked: an ally may be let into a claim, a network is a
 * player's storage. Only its published api is touched.
 */
public final class FtbTeamsCompat implements Teams.Book {
    private FtbTeamsCompat() {
    }

    public static void init() {
        Teams.open(new FtbTeamsCompat());
        // Somebody joined, left or was put out of a team, or the team is gone: their pads are looked
        // at again. The networks do it on their next tick, when that mod is done with its own.
        TeamEvent.PLAYER_CHANGED.register(event -> LinkNetworkManager.teamsChanged());
        TeamEvent.DELETED.register(event -> LinkNetworkManager.teamsChanged());
    }

    @Override
    public boolean canTell() {
        return FTBTeamsAPI.api().isManagerLoaded();
    }

    @Override
    public boolean together(UUID one, UUID other) {
        return FTBTeamsAPI.api().getManager().arePlayersInSameTeam(one, other);
    }
}
