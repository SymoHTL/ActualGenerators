---
paths:
  - "README.md"
  - "CHANGELOG.md"
  - "src/main/resources/assets/actualgenerators/guides/**"
  - "src/main/java/**/datagen/Mod*LanguageProvider.java"
  - "src/main/java/**/Numbers.java"
  - "src/main/java/**/Counted.java"
---

# Names, languages, README and guide

- **One word for one thing**: what a window calls a thing is what the guide, the README and the tooltips call it. A
  batch is a Batch (never "lot"), a thing is used "crouched", the filter's marks are In, Out, Push, Allow and Block. A word
  retired from now on gets its line in the list in `build.gradle` the same day. Gate: `checkProseUsesNoRetiredWord`.
  HAZARD: a stale FACT is not seen; read the README and the guide against a change that retires a behaviour.
  `knowledge/prose-drift.md`.
- **A name starts every word with a capital** but "of", "and", "the". Gate:
  `MachineFrameworkTests.everyNameOfOursStartsItsWordsWithACapital`.
- **Every shipped language says every line of the English** (English and German): the same keys, the same placeholders,
  blank and indented as it is, and it fits its box. Both providers change in the same commit. Gates:
  `MachineFrameworkTests.everyShippedLanguageSaysEveryLineOfTheEnglish` and the text walkers. HAZARD: that the German
  means the same is a judgment step. `knowledge/second-language.md`.
- **A line that counts has a form for one**: the key with `.one`, picked by `Counted.key` and nowhere else. Gates:
  `MachineFrameworkTests.everyLineThatCountsHasAFormForOne`, `checkCountsAreWrittenOneWay`.
- **A number a player reads is written by `Numbers`**, in the marks of the language the game is in ("1,234.5",
  "1.234,5"), never the computer's; a line the server sends brings `Numbers.sent`, which its reader's client marks, and a
  typed number is read in the same marks. A new language says its two marks. A line handed a bare `int` is the shape
  of the defect: the game writes it without a mark. Gates: `checkNumbersAreWrittenOneWay`,
  `NumberTests.noLineIsHandedABareNumber` (reads the compiled classes), the rest of `NumberTests`,
  `LogicPadTests.testPlayer` (throws on a message whose number is already written).
- **Every item is named on a guide page, and every page parses as GuideME reads it.** Gates:
  `checkTheGuideNamesEveryItem`, `checkTheGuidePagesParse`.
- The README and the newest CHANGELOG section name the NeoForge the mod is built on. Gate:
  `checkTheDocsNameTheNeoForgeItIsBuiltOn`.
