---
navigation:
  title: Lager
  icon: actualgenerators:depot
  position: 80
translated_from: "93b00135"
---

# Lager

Die Mod hat Lager für Energie, Fluide und Items.

| Lager | Inhalt | Wofür |
|---|---|---|
| <ItemLink id="surge_bank" /> | FE | Ein kleiner, schneller Energiepuffer |
| <ItemLink id="flux_vault" /> | FE | Große Mengen Energie |
| <ItemLink id="lead_flux_crystal" /> und bessere Kristalle | FE | Energie für deine Werkzeuge und die Lichtbogenrüstung |
| <ItemLink id="stratum_tank" /> | Fluide | Große Mengen von bis zu <Number of="stratum_tank.fluids" /> verschiedenen Fluiden |
| <ItemLink id="crate" /> | Items | Große Mengen von einem Item |
| <ItemLink id="depot" /> | Items | Große Mengen von vielen Items |

Der <ItemLink id="flux_coupler" /> lädt die Items in deinem Inventar mit Energie aus Fluxkristallen.

## Lager als Multiblock

Der Fluxtresor, der Schichttank und das Depot sind Multiblöcke. Für alle drei gelten dieselben Regeln:

- Sie benötigen keinen Strom, und ihr Inhalt wird mit der Zeit nicht weniger.
- Größere Lager fassen viel mehr pro Block.
- [Speicherringe](storage-rings.md) in den Wänden vervielfachen das Fassungsvermögen.
- [Lager-Erweiterungen](add-ons.md) geben einem Schichttank oder einem Depot neue Funktionen.
- Luken können nur Blöcke in der obersten und der untersten Ebene ersetzen.
- Luken aller Stufen sind gleich schnell.
- Die Vorderseite des Controllers ist Eingang und Ausgang zugleich. Dort kannst du ein Rohr, ein
  [Logik-Pad](../logic-pads/index.md) oder einen ME-Speicherbus aus AE2 anschließen.
- Ein [Filter](../logic-pads/filters.md) in einer Item- oder Fluidluke begrenzt, was durch sie hindurchgeht.
- Eine Redstone-Luke gibt ein Signal aus, das zeigt, wie voll der Multiblock ist.

## Siehe auch

- [Speicherringe](storage-rings.md)
- [Lager-Erweiterungen](add-ons.md)
- [Multiblöcke bauen](../multiblocks/building.md)
- [Luken](../multiblocks/hatches.md)
- [Einen Raum voller Maschinen versorgen](../tutorials/powering-machines.md)
