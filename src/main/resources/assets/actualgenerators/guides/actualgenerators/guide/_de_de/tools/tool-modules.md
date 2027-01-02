---
navigation:
  title: Werkzeugmodule
  parent: tools/index.md
  icon: actualgenerators:booster_module
  position: 90
item_ids:
  - actualgenerators:booster_module
  - actualgenerators:magnet_module
  - actualgenerators:wide_field_module
  - actualgenerators:induction_module
  - actualgenerators:seeder_module
  - actualgenerators:live_edge_module
  - actualgenerators:focus_module
  - actualgenerators:stun_module
  - actualgenerators:uplink_module
item_sections:
  modules: [booster_module, magnet_module, wide_field_module, induction_module, seeder_module, live_edge_module,
    focus_module, stun_module]
  uplink: [uplink_module]
translated_from: "876972f1"
---

# Werkzeugmodule

Werkzeugmodule verbessern den [Stimmbohrer](tuning-drill.md), den [Lichtbogenschneider](arc-cutter.md) und den
[Lichtbogenwerfer](arc-caster.md).

Um ein Modul einzusetzen, nimm es im Inventar mit der Maus auf und klicke mit rechts auf das Werkzeug. In den Einstellungen
(<KeyBind id="key.actualgenerators.gear" />) kannst du jedes Modul ein- oder ausschalten.

Mit einem besseren Fluxkristall hat ein Werkzeug mehr Modul-Slots. Jedes Modul passt nur einmal in ein Werkzeug.

## <a name="modules" />Module

Die Prozentwerte beziehen sich auf einen vollen Kristall. Steht ein Plus davor, verbraucht jede Aktion entsprechend
mehr Energie.

| Modul | Werkzeuge | Wirkung | Energie |
|---|---|---|---|
| <ItemLink id="booster_module" /> | Alle | Baut <Number of="(gear.boosterSpeed - 1000) / 10" />% schneller ab. Der Lichtbogenwerfer schießt alle <Number of="gear.boosterCasterTicks" unit="Ticks" /> | +<Number of="gear.boosterCosts" />% |
| <ItemLink id="magnet_module" /> | Alle | Abgebaute Blöcke, Beute und Erfahrung kommen direkt in dein Inventar | 1% pro <Number of="10000 / gear.pullShare" unit="Benutzungen" /> |
| <ItemLink id="wide_field_module" /> | Bohrer | Baut <Number of="gear.wideFieldBlocks" />×<Number of="gear.wideFieldBlocks" /> Blöcke ab oder Adern mit bis zu <Number of="gear.wideFieldVein" unit="Blöcken" /> | Keine |
| <ItemLink id="wide_field_module" /> | Werfer | <Number of="gear.wideFieldJumps" /> weitere Ziele und Sprünge über bis zu <Number of="gear.wideFieldJumpBlocks" unit="Blöcke" /> | +<Number of="gear.wideFieldCosts" />% |
| <ItemLink id="induction_module" /> | Bohrer | Schmilzt, was du abbaust. Funktioniert nicht mit Behutsamkeit | 1% pro <Number of="10000 / gear.smeltShare" unit="Items" /> |
| <ItemLink id="seeder_module" /> | Schneider | Pflanzt die Setzlinge nach | 1% pro <Number of="10000 / gear.saplingShare" unit="Setzlinge" /> |
| <ItemLink id="live_edge_module" /> | Werfer | <Number of="gear.liveEdgeTargets" /> weitere Ziele und <Number of="(gear.liveEdgeDamage - 1000) / 10" />% mehr Schaden | +<Number of="gear.liveEdgeCosts" />% |
| <ItemLink id="focus_module" /> | Werfer | <Number of="gear.focusDamage / 1000" />× Schaden, aber nur ein Ziel | +<Number of="gear.focusCosts" />% |
| <ItemLink id="stun_module" /> | Werfer | Betäubt Ziele für <Number of="gear.stunTicks" unit="Ticks" /> | 1% pro <Number of="10000 / gear.stunShare" unit="Ziele" /> |
| <ItemLink id="uplink_module" /> | Alle | Lädt das Werkzeug in deiner Hand kabellos | Keine |

Das Fokusmodul kannst du nicht zusammen mit dem Flächenmodul oder dem Stromklingenmodul verwenden.

## <a name="uplink" />Uplink-Modul

Das Uplink-Modul bezieht Energie aus den [Energieinjektoren](../logic-pads/energy-injector.md) deiner Netzwerke. Du musst in
Reichweite des Netzwerks und in derselben Dimension wie ein Energieinjektor sein. Es funktioniert auch im
[Fluxkoppler](../storage/flux-coupler.md).

## Herstellung

<Row>
<RecipeFor id="booster_module" />
<RecipeFor id="magnet_module" />
</Row>
<Row>
<RecipeFor id="wide_field_module" />
<RecipeFor id="induction_module" />
</Row>
<Row>
<RecipeFor id="seeder_module" />
<RecipeFor id="live_edge_module" />
</Row>
<Row>
<RecipeFor id="focus_module" />
<RecipeFor id="stun_module" />
</Row>
<RecipeFor id="uplink_module" />

## Siehe auch

- [Werkzeuge kabellos laden](../tutorials/wireless-charging.md)
- [Rüstungsmodule](suit-modules.md)
