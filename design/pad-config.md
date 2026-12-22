# Logic Port labels, config card and clipboard (2026-09-05)

Symo's spec for Logic Port (pad) labels, config card copy/paste and clipboard export/import — built September 2026, with the answers he gave to the open design questions. Symo's asks and picks as built, verbatim where it matters; where it lives in code is in `.claude/rules/pads.md`.

Built (5 September 2026, gametests green, NOT yet driven in a running client). Symo's spec, verbatim: "1. we should have an export and import feature of a Ports configs, also Port should also have the feature to be assigned a label like in Super factory manager, every port with the same label on the same network then has the exact same settings which get replicated when you change them on one port with the label, the import/export should just copy to clipboard, the copy card should copy ALL the settings of a Port, and when then applied to another one the player should somehow have the option to apply it to the one he is targeting and all neighbours recursively but we dont traverse diagonally, only direct neighbours, the labels of a Port should also be shown when the linking tool is held".

His answers to the two open questions: filters and upgrades replicate out of the player's inventory ("when the player has filter items in his inventory replicate the filter completely, otherwise show a banner in the title bar that X Ports dont have filters since the player didnt have any, this should also apply to all upgrades"), and the card's flood applies to the same face direction only ("yes only the same face direction is good"). He also asked for the label control to be "like an html autocomplete input" replacing the window title, with a take-its-settings / push-mine choice when picking an existing label, and for export/import to be Mekanism-style tabs in a bay off the window's right side, not inside the main GUI.

**Why:** The design details are his calls, not derivable from the code, and he wanted the feature "flawless": anything rebuilt here should keep these answers rather than re-asking.

**How to apply:** Where it lives is in `.claude/rules/pads.md` (PadSnapshot, labels, bay). Nothing is ever minted for a pad: filters and upgrades come from the player's inventory or are counted for the banner. Keep the flood 6-adjacent, same face only. Until Symo has used labels, the card on a pad and export/import in a running client, describe them as untested in game. See `.claude/rules/pads.md` ("Run the client and do the thing before calling it done").

## 2026-12-20: the pads a label could not give its filter to

His pick, "Remember + count (Recommended)", the option as it read: "The network remembers which
pads still lack the filter. The existing banner ('3 pads: no filter') counts them until each has
one; a blank Filter put into such a pad by hand becomes the label's filter. The pad keeps moving
everything meanwhile, as today, and never wipes the label's filter." The other options were to
stop such a pad until it has its filter, and to leave it as it was. Built 2026-12-21
(`knowledge/logic-pads.md`, "A pad that lacks the label's filter is remembered"); the banner
counts pads now, where it counted filter slots.

2026-12-21, later the same day: the acceptance judge found that a Config Card and the
clipboard's Import did not write the pad down, so the pick's "never wipes the label's filter"
did not hold behind those two doors. Fixed (`knowledge/logic-pads.md`, "A paste is a door
too"). Left as they were, his to change: a Config Card does not send its settings to the other
pads of the label it brings (an import does); a pad set up by a card while on no network, with
no blank Filter for it, forgets the filter the card named.
