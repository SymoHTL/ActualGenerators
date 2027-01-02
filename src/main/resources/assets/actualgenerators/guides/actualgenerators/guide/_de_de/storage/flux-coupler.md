---
navigation:
  title: Fluxkoppler
  parent: storage/index.md
  icon: actualgenerators:flux_coupler
  position: 70
item_ids:
  - actualgenerators:flux_coupler
translated_from: "670d6fab"
---

# Fluxkoppler

Der Fluxkoppler lädt Items mit Energiespeicher auf, während du sie trägst oder im Inventar hast. Die Energie nimmt er
aus [Fluxkristallen](flux-crystals.md).

<ItemImage id="flux_coupler" scale="4" />

## Den Fluxkoppler benutzen

1. Öffne den Fluxkoppler mit einem Rechtsklick.
2. Lege geladene Fluxkristalle in den Eingabeslot.
3. Der Fluxkoppler ist standardmäßig eingeschaltet. Mit dem Ein/Aus-Knopf schaltest du ihn aus und wieder ein.

![Das Fenster des Fluxkopplers](../pictures/flux-coupler.png)

Er lädt Items aus allen Mods, auch die Werkzeuge und die Lichtbogenrüstung aus dieser Mod. Gestapelte Items lädt er
nicht.

Bessere Kristalle laden deine Items schneller. Auch Energie-Upgrades erhöhen die Geschwindigkeit.

Leere Kristalle kommen in den Ausgabeslot. **Der Fluxkoppler stoppt, wenn im Ausgabeslot eine andere Art von Kristall
liegt.** Nimm die alten Kristalle heraus, bevor du eine neue Art verwendest.

## Kabelloses Laden

Setze ein <ItemLink id="uplink_module" /> in den Fluxkoppler ein. Dann lädt er den eingelegten Kristall mit Energie aus
den [Energieinjektoren](../logic-pads/energy-injector.md) deiner Netzwerke. Dafür musst du in
[Reichweite](../logic-pads/networks.md) des Netzwerks sein.

Du kannst auch mit einem leeren Kristall anfangen.

<OptionalSection modId="curios">

## Curios

Du kannst den Fluxkoppler in seinem eigenen Curios-Slot tragen. Klicke ihn im Slot mit rechts an, um ihn zu öffnen. Er
lädt auch die Items in deinen anderen Curios-Slots.

</OptionalSection>

## Herstellung

<RecipeFor id="flux_coupler" />

## Siehe auch

- [Werkzeuge kabellos laden](../tutorials/wireless-charging.md)
- [Werkzeuge und Lichtbogenrüstung](../tools/index.md)
