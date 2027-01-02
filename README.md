# Create: Computer Works

![Create: Computer Works logo](src/main/resources/computerworks-logo.png)

[Русский](README.ru.md)

Create: Computer Works is a Minecraft mod for drawing integrated circuits, compiling them into DIP chips, and using those chips on a Create: Power Grid circuit board.

Version **0.2.0-alpha-dev12** is a public alpha. Features, recipes, and saved chip data may still change. This repository is the source tree. Download the packaged jar from [GitHub Releases](https://github.com/TORDered-rgb/create-computer-works/releases).

## Screenshots

![SR latch in the drafting table](docs/screenshots/drafting-table.png)

SR latch in the drafting table

![Working DIP-6 with goggle readout](docs/screenshots/chip-in-circuit.png)

Working DIP-6 with goggle readout

![DIP chip on a Power Grid board](docs/screenshots/chip-on-board.png)

DIP chip on a Power Grid board

![Creative tab items](docs/screenshots/items.png)

Creative tab items

## Requirements

- Minecraft **1.21.1**
- NeoForge **21.1.209 or newer in the 21.1 line**. **21.1.269** is recommended. This build is compiled against **21.1.269**.
- Java **21**, to build from source

Create and Create: Power Grid are optional for drafting:

- **Create 6.0.9 through 6.0.x** is required for the survival chip-production chain.
- **Create: Power Grid 0.6.x** is required to place a finished DIP chip on a circuit board.

The drafting table and the compiler still load when either of those mods is absent.

## Features

- IC Drafting Table with die sizes 8, 16, 32, 64, and 128, up to 8 metal layers, a personal template library, design-rule checks, a logic test mode, a truth table, and a DIP map for even package sizes from 2 to 28 pins.
- A **Compile** button in the drafting table. It compiles the blueprint in the table and shows any error on the status line. Shift+right-click still compiles a held blueprint. In creative mode, Shift+right-click also gives a finished DIP chip.
- An uncompiled blueprint that already holds a design shows a yellow exclamation mark on its icon and a "Not compiled" tooltip. A blank blueprint is unmarked. Editing a compiled blueprint clears the compiled state.
- A deployer exposes a wafer only when it holds a compiled blueprint.
- Survival production from nether quartz to a packaged DIP chip, using Create machines.
- Compiled chips use a 100 µm node: 15 V nominal, working range 9–18 V. Reverse polarity burns the chip permanently.
- With Power Grid, a finished DIP chip mounts on a circuit design table. Goggles show package, power, and pin state.
- A sustained output conflict heats the chip through Power Grid's thermal model: it smokes, then burns. A one-tick switching glitch does not.
- The DIP window has a Lid tab for text and images on the chip lid. Player PNGs go in `config/computerworks/images` and are stored in the compiled chip. Markings show on a chip placed in the world. Inventory icons stay the plain chip.
- Blueprints and chips from 0.1.0 still load.

## Getting started

1. Install Minecraft 1.21.1, NeoForge, and this mod. Install Create if you want the survival chain, and Power Grid if you want to mount chips on a board.
2. Craft an IC Drafting Table and a Chip Blueprint.
   - With Create: the table uses brass sheets, an electron tube, copper, redstone, and a crafting table. The blueprint uses paper, brass sheets, and an electron tube.
   - Without Create: the table uses copper, redstone, a crafting table, and paper. The blueprint uses paper, redstone, and a gold nugget.
3. Place the table, insert the blueprint, and draw a circuit. Every compiled chip needs a constant 1 pin mapped to VCC and a constant 0 pin mapped to GND.
4. Open **DIP**, check the package map, then click **Compile**. The status line reports success or the compile error.
5. Take the compiled blueprint out of the table. A deployer holding that blueprint can expose a polished wafer.

In creative mode you can also Shift+right-click a held blueprint to compile it and receive a finished DIP chip.

## Chip production

The survival chain needs Create.

1. Crushing wheels turn nether quartz into silicon dust.
2. A blast furnace, three times: silicon dust → technical silicon → semi-refined silicon → refined silicon ingot.
3. A mechanical saw cuts the refined ingot into a trimmed silicon ingot and silicon slag. Saw the trimmed ingot again to get 64 raw wafers.
4. Polish a raw wafer with sandpaper, or wash it in bulk, to get a polished wafer (500.00 mm²).
5. Compile the blueprint. A deployer facing down, holding that compiled blueprint, exposes one die site. The blueprint is not consumed. Die area is `(size × 0.1 mm)²`.
6. A mechanical saw cuts exactly one bare die from an exposed wafer and returns the wafer with the remaining area. The next die needs another exposure.
7. Press terracotta into a chip base and a copper sheet into a chip lid. Craft package pins from an iron ingot (4 pins). Power Grid iron wire also counts as a package pin.
8. With a deployer: place the bare die on the chip base, add one package pin at a time until the count matches the DIP size, then add the chip lid.

## Controls

These keys apply while the drafting table is open and no text field is focused.

- Left click draws. Right click peels the top visible layer.
- `R` rotates the MOSFET stamp or the paste preview.
- `Ctrl+Z` undoes. `Ctrl+Y` redoes.
- `Ctrl+C` copies a selection, `Ctrl+X` cuts, `Ctrl+V` pastes, `Delete` deletes the selection.
- Mouse wheel zooms the canvas. Middle-drag pans. `Home` or **Fit** shows the whole die.
- `Esc` leaves a text field or closes the open panel.
- **?** opens the in-game help. The mouse wheel scrolls that help.
- **Compile** sits to the right of **DIP**.

## Building

```bash
./gradlew test
./gradlew build
```

The mod jar is written to `build/libs/computerworks-0.2.0-alpha-dev12.jar`.

## Bug reports

Report bugs on [GitHub Issues](https://github.com/TORDered-rgb/create-computer-works/issues). Include the Minecraft, NeoForge, Create, and Power Grid versions, and the steps that reproduce the problem.

## Credits

Toko: idea, design, logo, testing, textures. Modovich (AI assistant): code.

## License

This project is licensed under the [MIT License](LICENSE). Copyright (c) 2026 Toko.

The NeoForge MDK template files remain under their own MIT notice in [TEMPLATE_LICENSE.txt](TEMPLATE_LICENSE.txt). Other third-party notices are listed in [NOTICE](NOTICE).
