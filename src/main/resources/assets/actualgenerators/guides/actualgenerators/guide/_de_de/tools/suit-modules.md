---
navigation:
  title: Rüstungsmodule
  parent: tools/index.md
  icon: actualgenerators:flight_module
  position: 80
item_ids:
  - actualgenerators:sight_module
  - actualgenerators:breather_module
  - actualgenerators:feeder_module
  - actualgenerators:purifier_module
  - actualgenerators:flight_module
  - actualgenerators:shield_module
  - actualgenerators:long_reach_module
  - actualgenerators:servo_module
  - actualgenerators:fins_module
  - actualgenerators:heat_guard_module
  - actualgenerators:damper_module
  - actualgenerators:spring_module
  - actualgenerators:soft_soles_module
item_sections:
  modules: [sight_module, breather_module, feeder_module, purifier_module, flight_module, shield_module,
    long_reach_module, servo_module, fins_module, heat_guard_module, damper_module, spring_module, soft_soles_module]
translated_from: "22b0ca3b"
---

# Rüstungsmodule

Rüstungsmodule geben der [Lichtbogenrüstung](arc-suit.md) neue Fähigkeiten. Jedes Modul passt in ein bestimmtes Teil.

Um ein Modul einzusetzen, nimm es im Inventar mit der Maus auf und klicke mit rechts auf das Teil. In den Einstellungen
(<KeyBind id="key.actualgenerators.gear" />) kannst du jedes Modul ein- oder ausschalten.

## <a name="modules" />Module

Die Prozentwerte beziehen sich auf einen vollen Kristall. Eine Zeit gibt an, wie lange ein voller Kristall hält.

| Modul | Teil | Wirkung | Energie |
|---|---|---|---|
| <ItemLink id="sight_module" /> | Helm | Nachtsicht | <Number of="floor(1000000 / gear.moduleShare / 1200)" unit="Minuten" /> |
| <ItemLink id="breather_module" /> | Helm | Unterwasseratmung | <Number of="floor(1000000 / gear.moduleShare / 1200)" unit="Minuten" /> |
| <ItemLink id="feeder_module" /> | Helm | Isst Nahrung aus deinem Inventar | 1% pro <Number of="10000 / gear.feedShare" unit="Lebensmittel" /> |
| <ItemLink id="purifier_module" /> | Helm | Schützt dich vor Vergiftung, Verdorrung, Blindheit, Übelkeit und Hunger | 1% pro <Number of="10000 / gear.cureShare" unit="Effekte" /> |
| <ItemLink id="flight_module" /> | Harnisch | Kreativflug | <Number of="floor(1000000 / gear.flightShare / 1200 + 0.5)" unit="Minuten" /> |
| <ItemLink id="shield_module" /> | Harnisch | Rettet dich vor dem Tod, höchstens einmal alle <Number of="gear.undyingRestTicks / 20" unit="Sekunden" /> | <Number of="gear.undyingShare / 10000" />% pro Benutzung |
| <ItemLink id="long_reach_module" /> | Harnisch | +<Number of="gear.longReachBlocks" unit="Blöcke" /> Reichweite | 1% pro <Number of="10000 / gear.reachShare" unit="Benutzungen" /> |
| <ItemLink id="servo_module" /> | Beinschutz | Du gehst und sprintest schneller und hast eine größere Schritthöhe | <Number of="floor(1000000 / gear.moduleShare / 1200)" unit="Minuten" /> |
| <ItemLink id="fins_module" /> | Beinschutz | Du schwimmst schneller. Wasser, Seelensand, Honig und Spinnennetze bremsen dich nicht | <Number of="floor(1000000 / gear.moduleShare / 1200)" unit="Minuten" /> |
| <ItemLink id="heat_guard_module" /> | Beinschutz | Kein Schaden durch Feuer und Lava | 1% pro <Number of="10000 / gear.heatShare" unit="halbe Herzen" /> |
| <ItemLink id="damper_module" /> | Stiefel | Kein Fallschaden | 1% pro <Number of="10000 / gear.fallShare" unit="Blöcke" /> |
| <ItemLink id="spring_module" /> | Stiefel | Du springst bis zu <Number of="gear.springBlocks" unit="Blöcke" /> hoch | 1% pro <Number of="10000 / gear.leapShare" unit="weitere Blöcke" /> |
| <ItemLink id="soft_soles_module" /> | Stiefel | Sculk-Sensoren und Wärter hören deine Schritte nicht | 1% pro <Number of="10000 / gear.hushShare" unit="Schritte" /> |

## Gut zu wissen

- **Wenn der Kristall leer ist, endet der Flug, und du kannst beim Sturz sterben.** Prüfe die Energie, bevor du fliegst.
- Das Unsterblichkeitsmodul funktioniert nur, solange der Kristall genug Energie für eine Benutzung hat. In der Leere hilft es nicht.
- Das Sättigungsmodul isst nie Goldene Äpfel oder schädliche Nahrung.
- Das Schnelligkeitsmodul und das Sprungkraftmodul haben Regler in den Einstellungen. Schleiche, um normal hoch zu springen.

## Herstellung

<Row>
<RecipeFor id="sight_module" />
<RecipeFor id="breather_module" />
</Row>
<Row>
<RecipeFor id="feeder_module" />
<RecipeFor id="purifier_module" />
</Row>
<Row>
<RecipeFor id="flight_module" />
<RecipeFor id="shield_module" />
</Row>
<Row>
<RecipeFor id="long_reach_module" />
<RecipeFor id="servo_module" />
</Row>
<Row>
<RecipeFor id="fins_module" />
<RecipeFor id="heat_guard_module" />
</Row>
<Row>
<RecipeFor id="damper_module" />
<RecipeFor id="spring_module" />
</Row>
<RecipeFor id="soft_soles_module" />

## Siehe auch

- [Lichtbogenrüstung](arc-suit.md)
- [Werkzeugmodule](tool-modules.md)
