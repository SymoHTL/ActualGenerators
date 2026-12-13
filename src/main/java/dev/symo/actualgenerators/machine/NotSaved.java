package dev.symo.actualgenerators.machine;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A field of a block entity of ours (or of something a block entity of ours holds) that is left
 * out of the save on purpose, with the reason. Every other field that can change comes back from
 * a save, or {@code SavedFieldTests.everyFieldOfABlockEntityComesBackFromASaveOrSaysWhyNot} is
 * red; a field marked here that does come back is red too, so the mark never outlives its reason.
 *
 * <p>The defect this answers (2026-12-12): the Impact Dynamo's warm window was a field the save
 * never wrote, so a reload ended the window early, and the save tests compare only what a save
 * WRITES.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface NotSaved {
    /** Why a load may start without it: worked out again from what is saved, a cache, a clock. */
    String value();
}
