---
navigation:
  title: Dein erster Stahl
  parent: start/index.md
  icon: actualgenerators:steel_ingot
  position: 10
translated_from: "039263fe"
---

# Dein erster Stahl

Deinen ersten <ItemLink id="steel_ingot" /> stellst du in einem Einfachen Hochofen her. Dieser Multiblock verbrennt Kohle
und benötigt keine Energie.

Du brauchst:

- 32 <ItemLink id="refractory_bricks" />, davon 6 für den Controller
- 1× <ItemLink id="crude_blast_furnace" />, das ist der Controller
- eine <ItemLink id="item_input_hatch" /> und eine <ItemLink id="item_output_hatch" />
- einen <ItemLink id="hammer" />, Kohle und Kalzit. Kalzit findest du in Amethystgeoden.

Stelle zuerst Kalzitstaub her. Du brauchst ihn für die Schamotteziegel.

<Multiblock id="crude_blast_furnace" />

## Den Hochofen bauen

1. Platziere den Controller und klicke mit rechts auf ihn.
2. Klicke am rechten Rand des Fensters auf den Reiter **Bauen**. Er platziert die Schamotteziegel aus deinem Inventar.
3. Nimm die Item-Eingabeluke in die Hand, schleiche und klicke mit rechts auf einen der Ziegel. Mach dasselbe mit der
   Item-Ausgabeluke bei einem anderen Ziegel. Die Luke ersetzt dabei den Ziegel.

## Stahl herstellen

1. Lege den Hammer und einen Eisenbarren in eine Werkbank, um Eisenstaub herzustellen. Kohlestaub und Kalzitstaub
   stellst du genauso aus Kohle und Kalzit her.
2. Stelle aus 1 Kohlestaub und 1 Kalzitstaub 8× <ItemLink id="calcite_blend" /> her.
3. Klicke mit rechts auf die Item-Eingabeluke. Lege für jeden Stahlbarren 2 Eisenstaub und 1 Kalzitmischung hinein.
4. Lege Kohle oder Holzkohle als Brennstoff dazu. Eine Kohle reicht für
   <Number of="floor(1600 / crude_blast_furnace.fuelTicksPerItem)" /> Stahlbarren.
5. Nimm den Stahl aus der Item-Ausgabeluke.

Stelle aus dem Stahl <ItemLink id="machine_casing" /> her. Fast jede Maschine benötigt eines.

<Row>
<RecipeFor id="refractory_bricks" />
<RecipeFor id="crude_blast_furnace" />
<RecipeFor id="machine_casing" />
</Row>

## Problemlösung

<Status ids="not_formed, no_fuel, no_input, no_room" />

## Siehe auch

- [Dein erster Strom](first-power.md)
- [Einfacher Hochofen](../multiblocks/crude-blast-furnace.md)
