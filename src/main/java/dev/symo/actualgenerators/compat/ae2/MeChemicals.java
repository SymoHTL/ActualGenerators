package dev.symo.actualgenerators.compat.ae2;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.AEKeyTypes;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * What an ME system calls a chemical. AE2 has no chemicals; the add-on Applied Mekanistics registers a kind of
 * key for them, and that kind is all of it that is named here: the keys are made through AE2 the way a save's are,
 * from the chemical's id. Without the add-on there is no such kind, and no system keeps a chemical.
 */
final class MeChemicals {
    private static final ResourceLocation KIND = ResourceLocation.fromNamespaceAndPath("appmek", "chemical");
    private static final String KEY_ID = "id";
    /** What each chemical is called, by its id: both registries are closed once the game has started. The server's thread alone. */
    private static final Map<ResourceLocation, Optional<AEKey>> KEYS = new HashMap<>();
    private static @Nullable Optional<AEKeyType> kind;

    private MeChemicals() {
    }

    /** The add-on's kind of key, or null without the add-on. */
    static @Nullable AEKeyType kind() {
        if (kind == null) {
            kind = AEKeyTypes.getAll().stream().filter(type -> type.getId().equals(KIND)).findFirst();
        }
        return kind.orElse(null);
    }

    /** Whether a key is a chemical's; its id is the chemical's own then. */
    static boolean isOne(AEKey key) {
        return key.getType() == kind();
    }

    /** The key of a chemical, or null for one the add-on does not know. */
    static @Nullable AEKey of(ResourceLocation chemical, HolderLookup.Provider registries) {
        AEKeyType type = kind();
        return type == null ? null : KEYS.computeIfAbsent(chemical, id -> {
            CompoundTag saved = new CompoundTag();
            saved.putString(KEY_ID, id.toString());
            return Optional.ofNullable(type.loadKeyFromTag(registries, saved));
        }).orElse(null);
    }
}
