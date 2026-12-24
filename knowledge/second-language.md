# The second language: German beside English (2026-12-21)

Symo's pick of 2026-12-20, after asking "what does mekansim ship?" (Mekanism in his pack ships
79 language files, AE2 18, JEI 32): "English + German". The option read: "I write de_de tonight
(about 700 lines), every window line fitted by the text tests. You would have to read it for
tone, and every later text change needs both."

## How it is built

- `datagen/ModGermanLanguageProvider` is a `LanguageProvider` for `de_de`, registered beside
  the English one in `ModDataGenerators`; `runData` writes
  `src/generated/resources/assets/actualgenerators/lang/de_de.json` (764 lines, the English's
  764 keys). The provider is the one source: a line is changed there, sorted by key, and
  `runData` is run. It was written once from tables keyed by the English file; those are gone.
- A text is changed in BOTH providers in the same commit. A key only the English has, or a
  German line that takes other placeholders than its English line, is red in
  `MachineFrameworkTests.everyShippedLanguageSaysEveryLineOfTheEnglish`.
- Nothing else had to change: `gametest/MachineWindowText.languages()` reads every `*.json` of
  the lang folder, so every text walker (`assertLinesFit`, the pad window, the picker, the
  filter window, the overview, the upgrade panel, the halt reasons, the dialogs) measures the
  German the moment the file exists.

## What the first run said

The first default run with German in was red in ten walkers and nowhere else, about forty
lines too wide for a box. German is a fifth to a third longer than English, and the boxes do
not grow (`.claude/rules/windows.md`, "shorten the string, never widen the box"). What bit, with the box:

- the status line of a machine window, 108 px: twelve reasons a machine stands still
  ("Keine Item-Eingangsluke" 122). They are short noun phrases now ("Keine Item-Eingabe",
  "Hitzetasche leer", "Kein stilles Wasser"). A short form keeps the FACT: "Kein Wasser
  darüber" had dropped "still" and "Nichts zu fressen" the light, both found by the
  acceptance judge of 2026-12-21; they are "Kein stilles Wasser" and "Kein Licht als Futter"
  now. A hatch's reason cannot carry the block's name ("Keine Item-Eingabeluke" is 116 px).
  And a line with a name put into it takes no article: "Kein %s mehr" read "Kein
  Item-Eingabeluke mehr", so it is "Fehlt: %s". One German word for one thing inside a
  window: the Hydrostatic Generator's reason said "stilles Wasser" and its gauge's tooltip
  "Stehendes Wasser" for the same water (the judge's second round); the tooltip is "Stilles
  Wasser über dem Generator" now, and it is where "above" is said, which the reason's 108 px
  have no room for.
- the first line of an upgrade row, 88 px with the count: "Übertaktung  4 / 4" was 95. The
  row says "Übertakt."; the item is still "Übertaktungs-Upgrade".
- a hatch window's title, 160 px: "Ultimative Energie-Ausgangsluke" was 161, so a hatch is an
  "Eingabeluke" or an "Ausgabeluke".
- the pad window's captions (Keep 24 px, Amount 27 px): "Soll" and "Mge.".
- a filter entry's mode, 28 px: "Erlauben" and "Sperren" were 45, so the marks are "Frei" and
  "Stopp" (short forms F and S).
- the picker's buttons, 36 px: "Neu" for Create, "Teilen" for Invite.
- the Photovore's readout, 117 px: "%s FE je Mahl".

## The words (the agent's, Symo's to read for tone and change)

Fluid / Fluide and Item / Items stay; Hatch is Luke; heat is Hitze and a heat pocket a
Hitzetasche; the Linking Tool is the Linkwerkzeug; a structure is a Struktur and stands
"aufgebaut"; a batch is a Charge; a rating a Nennwert; Keep is "Soll", Amount "Menge", Delay
"Takt", Priority "Priorität", Spread "Verteilung" (Nächstes zuerst, Reihum, Zufällig,
Gleichmäßig); the redstone modes are Ignoriert, Braucht Signal, Braucht kein Signal; In, Out
and Push and the filter's IN and OUT are not translated (they are the window's marks); Allow
is "Frei" and Block "Stopp"; Public is "Offen", Private "Privat"; Build is Bauen, Resize
Größe; a tier is a Stufe, speed Tempo, power Strom, yield Ertrag.

Known unevenness: the picker's Invite button is "Teilen" (36 px) while the lines that say who
was invited say "eingeladen". Two words for one thing, kept for the box; his to change.

Numbers: a German game writes "1.000 FE" and "8,4 MFE/t" (Symo, 2026-12-21: "German way:
1.000"; built 2026-12-23). The two marks are lines of the language file
(`number.actualgenerators.thousands` and `.decimal`), and `Numbers` is the one place that
reads them. What to know before touching it:

- The marks are read where the text is put together. On the client that is the reader's
  language. The server has English only, so a message over the hotbar or in the chat brings
  `Numbers.sent`, a component whose marks are translated by whoever reads it. The build gate
  finds `Numbers.grouped` written into the call that sends; a message built in another method
  is found by the tests' player (`GearPower.saysWhyNot` was, the day it was written).
- What a German game shows has to be typed back in: `AmountExpression` reads "1.500" as
  fifteen hundred there and as one and a half in English. A mark that cannot stand between
  thousands is a decimal in both ("1.5M", "1,5M").
- **A bare `int` in a line is written without any mark, in both languages.** The acceptance judge
  found the first four on 2026-12-24 (an injector's tooltip said "32000000 of 32000000 FE"); there
  were 154, because the first gate only looked for numbers somebody had formatted. All go through
  `Numbers` now, short ones too, and `NumberTests.noLineIsHandedABareNumber` reads every compiled
  class but the tests: an argument of a line, a literal, and in the window packages the text a
  method gives back, and a box for typing. It does not follow a variable. A coordinate is
  `Numbers.place`, a box of blocks `Numbers.sides`, the number in a name and what a box for
  typing opens with `Numbers.unmarked`, all without marks. **A box never opens with marks**: they
  stay where they are while a digit is typed, and "1,500" with a 0 behind it is "1,5000", one and
  a half, rounded to 2 (built so for an hour on 2026-12-24; the judge found it; the same scan is
  red on it). The bar Jade draws for FE is Jade's own text.
- A language whose thousands mark is neither "," nor "." (an apostrophe, a narrow space) has it
  taken out of what is typed before it is read.
- A test asks in a language with `NumberTests.readIn`; the gametest server itself runs in
  English, so a German figure is wrong unnoticed everywhere else.

## What is not gated

- That a German line MEANS what the English says: a judgment step.
- `checkProseUsesNoRetiredWord`, `everyLineThatCountsHasAFormForOne` (the German has every
  `.one` key because it has every key, but whether its form for one is right is not asked)
  and `everyNameOfOursStartsItsWordsWithACapital` read English only.
- The guide's pages, the README and the CHANGELOG are English only.
