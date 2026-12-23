---
paths:
  - "pack/**"
---

# FTB Continuum 2, the pack he plays

`pack/continuum-2/` is what goes into that pack beside the jar: four KubeJS server scripts, a config file for the pack's
unifier, a data pack and `RUN_GUIDE.md`. His picks and the reasons: `design/continuum-2-balance.md`.

- **That pack gets fixes only.** Its jar is built from the branch `continuum/fixes`; a fix is made on the main line first
  and brought over. A new item of ours gets its line in `not-in-this-pack.txt` in the same commit, instead of an era, a
  unifier line or a gate; the three checks below read that file. HAZARD: that the branch holds fixes only.
- **Every item of ours is in exactly one era list** of `actualgenerators_eras.js` or in `not-in-this-pack.txt`, and a
  recipe a script takes out is one datagen writes. Gate: `checkThePackScriptGivesEveryItemOneEra`.
- **The pack unifies materials**: an item of ours in a tag it unifies needs its line in
  `pack/continuum-2/config/ftbmaterials/unifier/actualgenerators.json` and in the table of `actualgenerators_unify.js`, or our machines
  make something nothing takes. The pack's silicon is Modern Industrialization's Silicon Ingot. Gate:
  `checkThePacksUnifierHasEveryMaterialOfOurs`. HAZARD: a NEW material tag is not seen (`unified-tags.json` is read off
  the pack by hand).
- **Nothing of ours is a way round the pack's ladder**: an era tag gates carrying and storing, only what a recipe TAKES
  gates making. `actualgenerators_gates.js` takes recipes of ours out and writes others again with a part of the pack's
  ladder; the data pack `actualgenerators_no_ores` switches our ores off, and a new ore gets its file there. Gate:
  `checkThePackGatesFitTheMod`. HAZARD: a new machine whose recipe takes no casing of ours is not seen; read its recipe
  against the pack's route.
- The Resonance Crusher's bonus is 0 there by one line he edits in the SERVER's config (`tunedBonusPermille`). HAZARD: no
  file here sets it. When a machine of ours is compared with the pack's, read the config keys that multiply a recipe too.
- HAZARD: that the scripts WORK in the pack has no gate; they are proved only by a run among the whole server's mods with
  them in, and the unifier needs the pack's `config/ftbmaterials/` copied into `run/gametest-compat/config/` first
  (`knowledge/pack-compat-run.md`).
- An installed instance of the pack is read only: what goes into his game or server is his step.
