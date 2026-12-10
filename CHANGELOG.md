# Changelog

## 0.99.8

Changes since 0.99.7.1

Minecraft 1.21.1 · NeoForge 21.1.234

### Important for existing worlds
- Pumps, steam generators and the other loop machines now connect to the reactor through pipes instead of by range. Check your existing plants that every machine is piped to the reactor, otherwise no water arrives there.
- If a part is removed or gets a new recipe, a chest with the new part or its ingredients is placed where it used to be.
- Small Battery now stores only 500,000 FE. Batteries holding more are capped at 500,000 FE.

### Reactor and pipes
- Pumps, pressurizers, emergency cooling, feed injection, ion exchangers and steam generators now only find the reactor through connected pipes, the range is gone. Reason: all reactors behaved the same and there was no variety.
- Stronger rods and moderators need more pumps, steam generators, feedwater and extraction pumps.
- The limit on the drive port is gone, only the pipe tier limits the flow.
- Every connection shows "not connected" or the flow in mB/t.
- Pipe leak at the steam generator with a steam jet and hissing.
- New pipe filter for item pipes.
- Right-clicking the fuel rod drive or its terminal port opens its window again.
- The bars at the ports now show the flow, also at the extraction and feedwater pumps.
- Looking at a pipe with the wrench shows its content, direction and amount. The direction is shown as a yellow compass arrow, pointing up or down for vertical flow.
- Cables and pipes only snap to the middle when they run in the same line, no longer when crossing.
- The line outline now only appears with Ctrl + Wrench.
- The line outline no longer freezes the game on very long lines.

### Quarry
- Ports on the left and right.
- When refilling, the quarry rebuilds the terrain layer by layer from the bottom, exactly as before: dirt as dirt, the rest as cobblestone, caves stay open. You deliver the material yourself through its own filler input.
- Speed modules also work while the drill head travels.
- Refilling is an optional button after a finished run and is twice as fast as mining.
- New compendium images.

### Monitors and FPS
- Monitors faster and sharper, visible with Bliss, text also works with ImmediatelyFast.
- Camera range up to 128 blocks.
- Camera images are spread across all cameras and only show machines inside the camera area, which gives more FPS.
- FPS grid and chunk baking also with shaders, without flickering or gaps.
- Small machines are baked the same way as large ones.
- Machines outside your field of view no longer cost render time.
- Fixed black machines without shaders.
- Containment shell and fuel rod drive cast shadows with Sodium and shaders, the sun no longer shines through the wall.
- Cooling towers are no longer baked with shaders, so there is no more hole in the wall.
- Glass of machines and greenhouses is recorded once instead of being recalculated every frame, which gives more FPS.
- Containment shells and the clamps of the fuel rod slots are recorded as well, which gives more FPS.
- Fixed flickering on batteries, pumps and steam generators.

### Compendium
- Texts updated for the pipe coupling: loop machines connect to the reactor through pipes, no longer to the nearest fuel rod drive.
- Fixed wrong sizes, among them oil derrick, tall column, blast furnace and water treatment.
- Quarry pages match the ports in the game.
- Masts and connections added, wrench display, Ctrl outline and cable crossing described.

### Storage terminal
- Entries keep their position while Shift is held, so the list no longer jumps around while you take items.
- Left-click takes one item, right-click takes half a stack.

### Power masts
- The large mast is slimmer, the vertical rod on the arm is gone.
- Breaking a mast drops the mast as an item, its wires drop next to it.

### Greenhouse
- Window without overlapping text, harvest button with full text.
- No power use without plants.

### Recipes
- Small Battery can be made in the Small Parts Assembler: 2 copper coils, 2 steel sheets, 1 data cable, 2 redstone blocks.
- Small Battery now stores only 500,000 FE, the charge and discharge rate stays the same.
- Shielding: shielding insert from 1 lead ingot + 1 steel sheet gives 8, decorative shielding blocks from 1 base block give 4.
- Osmium heat plate is cheaper: 12 osmium + 5 steel sheets (was 30 + 8).
- Lead block in the blast furnace now needs 9 lead ingots (was 34).

### Items
- Yellowcake is edible. It barely fills you up and gives you a heavy dose of radiation (+2.0 Sv and full body contamination). The tooltip warns you.
- The toolbench drops only one item when broken (it dropped two before).

### Languages
- New translations: Spanish, French and Polish, including the full compendium.
- SQ-Nuclear is now available in 9 languages: English, German, Russian, Ukrainian, Simplified Chinese, Hungarian, Spanish, French and Polish.

## 0.99.7.1

Changes since 0.99.7

Minecraft 1.21.1 · NeoForge 21.1.234

### Fixes
- Greenhouse: glass no longer frayed or patchy, with and without shaders.
- Pickaxes: the yellow and black warning sign on the collar is centered and no longer cut off.
- Cables: they only sit in the middle when they run in the rack between other cables or pipes, a terminal box sits at the transition, pipe corners no longer get a double foot.
- The outline when looking at a cable or pipe shows the whole connected line, in yellow.

## 0.99.7

Changes since 0.99.6.2

Minecraft 1.21.1 · NeoForge 21.1.234

### Added
- Overhead crane with crane rail, trolley, hook, cable festoon, docker gripper head, control desk, remote and crane monitor (CRT style, clickable map and fields, large text, shows the spent fuel racks).
- Crane automation: grabbing picks up the fuel rod, releasing sets it down correctly.
- Security camera and camera monitor (up to 12x8 blocks, real models in the image, control fields, camera list with Shift+right click).
- Portal with dial device, 5 symbol addresses and address book, fixed addresses to the Tunnel world and the Meteor world (shaders off there, black sky).
- Pickaxes in three tiers with modules (Ore Chain, Yield, Tunneling, Collector, 3x3 Area Mining while ^ is held), tool bench to install and remove modules.
- Quarry (based on PR #10 by Zakharfsk) with gantry, carriage and drill head.
- Storage tanks small, large and huge (up to 6,144,000 mB) with round hitbox and fill level display, replacing the fluid buffer.
- Greenhouse in three sizes: walkable, growth x4 and x8, automatic harvest, plants and fells trees, rain once a day, removes snow.
- Greenhouse with Venlo sawtooth roof, lamps in the gables, outdoor lamp above the door, switch box, water line below the ridge and ports in two rows.
- Greenhouse coupling: up to 5 identical houses side by side, the inner walls disappear.
- Composter with agitator and sight glass turns plant waste into compost for the greenhouse.
- Well (2 blocks tall, ports in the base): supplies water to pipes, tanks and machines without power, right click with an empty bucket fills it.
- High voltage pylons 10, 25 and 100 blocks tall, with thick conductor cables, a wide cross arm and a warning sign on the large pylon.
- Large spent fuel rack 6x6 with 36 slots.
- Control room screen as wall panel, walls from 1x1.
- Shielding insert makes blocks radiation proof, plus 7 radiation shielding decoration blocks.
- Feet for pipes, item pipes and large pipe, large pipe with bends, pipes and cables stackable on a shared rack.
- ComputerCraft peripherals for machines, reactor, data network, displays and instruments, control room screen, logbook, power monitor, storage, controls, image monitor, bank, Power Grid and Create (full list below).

### Config
- Server config [compendium] noBookOnJoin: false (default) gives the SQ-Nuclear book on the first join as before, true gives no book and the welcome message names the recipe.
- Client config [menu] loadingPictures: false turns off the SQ-Nuclear loading pictures and menu background and shows the vanilla panorama, the logo stays.

### Changed
- Fuel rod drive is now a closed pressure vessel with open shafts, piston clamping jaws and a round top up to the containment, primary nozzles on level 5, terminal through the console. In old worlds, reconnect the primary pipes; fuel rods from old drives are placed in a chest next to them.
- Reactor explosion reworked: tumbling debris, parts of the fuel rod drive, a large debris pile with an elephant's foot at the crater bottom, stronger steam explosion with lingering steam, fallout and ash no longer pass through walls.
- Reactor steam as soft plumes instead of cloud dots and a smoke column.
- Main coolant pump in a new 3x5x3 shape. Old pumps are removed on load, their kit is placed in a chest next to them.
- Fuel rod docker: all tiers use the shape of the hardened docker with a bail handle for the crane.
- The breathing filter now goes into the protective helmet, the filter mask is removed.
- Nanobot menu simplified: quick wheel with start in the middle, window in steps, tidier tabs.
- Compendium reorganized: sections, chapters, titles and start texts. New machine page with summary box and 3D view, short texts in 6 languages, item search in All Items, new logo, adjustable size. The pages about the book and the materials are clearer, the Guided Start has collapsible steps.
- Compendium: industrial plant tier 1 and 2 on one page, controllers show as real items in recipes like in JEI.
- Compendium power tree: RTG below the gas generator, substation before the pylons, pictures for solar panel, collector and RTG.
- Recipe grid in the machine tooltip, reverse recipes hidden under "Made in".
- Resource calculator in the compendium: grid cards, resource checklist, collapsible recipes, only our own materials, no reverse recipes. The calculator item has been removed again.
- Unified item icons, new icons for module casing and reinforced reactor casing, new textures for CPU and RAM modules, nuggets in vanilla shape with ingot colors.
- Pipe and item pipe in industrial look, round splitters, cable splitter as a sleeve, data cable with junction box.
- Control room look for data, storage, crafting and bank terminals, crafting panel and wall panels, controller monitors easier to read.
- Storage tank fill level stays correct after filling from outside, the huge tank has a glowing display, the display is visible up to 224 blocks.
- Warning stripe concrete: stripes continue across matching neighbor blocks.
- Machine textures without the dirt edge at the bottom of plates.
- Blast furnace: melt in the ladle as a flat surface, lava flows the other way.
- Sounds: new machine sounds (also greenhouse, quarry, rain sound without thunder), Geiger counter clicks randomly, reactor core only during fission, wind turbine only while the rotor turns, quieter with distance and behind walls.
- Turbine balance: the largest reactor supplies 3 turbines.
- Costs: copper, iron and steel lowered, doors, gates and tool bench without steel, data cable from any wool, Conduit Frame 1 iron and 4 sticks, mini greenhouse cheap, larger ones more expensive, buckets instead of pumps in the greenhouse price.
- Heavy Assembler spreads ingredients evenly, Component Assembler with 5x5 template, JEI with Clean Room category and plus button for pattern and filling.
- Build preview stutters less, step bar wraps.
- No radiation in creative and spectator mode.

### Fixes and performance
- Containment and rod drive cast shadows with shaders, also outside the view, no more sky or sunlight through the roof, no gaps at the sloped wall plates.
- More FPS: containment and drive recorded once, cooling tower steam with half the faces, shader machines sent to Iris as one block.
- Greenhouse glass visible with shaders and without flickering, no z-fighting at the glass and gable corner, door wing no longer clips, walls no longer hide things when culling.
- No more z-fighting at the crane railing and turbine casing rings.
- Cranes no longer vanish after reloading (relink remotes once).
- Camera image complete with shaders.
- Storage tank shell without spots, large storage tank loads without errors.
- Greenhouse: glass with vanilla glass texture, ports further from the glass, pumpkins and melons only grow inside.
- Pylons: vanilla texture density on large pylons too, insulators no longer jump with Sodium.
- No more z-fighting at the containment, clamping jaws, docker and spent fuel rack, no shadow below the fuel rod drive.
- Solar collector: the turning panel is now visible as far as large machines (before it disappeared from 64 blocks).

### ComputerCraft peripherals
- `sqc_machine`: all large machines (controller and ports), turbine and turbine ports, solar panel, solar collector, radioisotope generator, large castor cask, decontamination shower, spot and area radiation sensor, contamination monitor, robot arm, Wi-Fi adapter, item port, network pipe adapter and storage crate. Read status, values, tanks, jobs and crafting, change settings, switch on and off, dump tanks (getInfo, getMachineType, getName, getStatus, getValues, getValue, getTanks, getJobs, getCraft, getSettable, set, setEnabled, isEnabled, dumpTank). Event `sqc_state` when the state changes.
- `sqc_reactor`: fuel rod drive controller and its signal and terminal ports. Formed, status, rod depth, power, fuel, heat, cooling and primary flow, set depth and SCRAM (isFormed, getStatus, getDepth, setDepth, scram, getPower, getMaxPower, hasRod, getFuel, getHeat, isOverheated, getCooling, getPrimaryFlow, getHotPrimaryStored). Event `sqc_overheat`.
- `sqc_network`: Data Terminal, Command Console, Control Desk (controller and terminal port), Multi Display, Needle Gauge, Bar Display, Digital Display, Control Room Screen and Storage Monitor, also as wall panels. Reads and controls every machine on the data network (list, count, getInfo, getStatus, getTanks, getValue, set, setEnabled, setThrottle, setDepth, scram, setRodTarget, setRodMode, setChannel, lockRod, setManual, dumpTank). Event `sqc_state` for every machine on the network.
- `sqc_logbook`: Logbook Monitor, read entries (count, get, getLast). Event `sqc_log` for new entries.
- `sqc_power`: Power Monitor, totals, history, producers, consumers and storages (status, history, producers, consumers, storages).
- `sqc_storage`: Storage Terminal and Crafting Terminal, also as wall panels. Racks, items, search, craftable items and crafting orders (getInfo, getRacks, getItemCount, list, find, getItem, getCraftables, order).
- `sqc_control`: Data Button, Data Lever and Data Slider (getKind, getValue, isBound). Event `sqc_control` when used.
- `sqc_image_monitor`: Image Monitor, pixel graphics, images and text in several sizes (getSize, getResolution, setResolution, clear, setPixel, getPixel, fill, drawPixels, drawImage, drawText, measureText, batch). Events `sqc_touch`, `sqc_resize` and keyboard and mouse input from the screen window.
- `sqc_bank`: Bank Terminal and Bank Modem. Account and balance, chat, deposit and withdraw, transfers, money requests, loans, market offers and the exchange (status, balance, transfer, requestMoney, offerLoan, listItem, search, buy, claim, exchangePlace and more).
- `sqc_grid_terminal` (with Power Grid): Grid Terminal, energy and capacity (getEnergy, getCapacity, getInfo).
- `sqc_shaft` (with Create): Create Shaft Output, speed and stress (getRpm, getStress, getInfo).

### Commands
Everyone:
- `/nsqtitle` lists your titles and your current streak, `/nsqtitle <id>` selects a title, `/nsqtitle none` removes it.
- `/nsqaccess list` shows owner and rights of the machine you are looking at.
- `/nsqaccess add player|team <name> use|admin` and `/nsqaccess remove player|team <name>` give or take rights on the machine you are looking at (needs the grant rights right).
- `/nsqteam create <team>`, `/nsqteam delete <team>`, `/nsqteam add <team> <player>`, `/nsqteam remove <team> <player>`, `/nsqteam list` manage groups for machine rights.
- `/nsqteam achievements [shared|individual]` (also `/nsqteam erfolge [geteilt|einzeln]`) shows or sets whether achievements are shared in your FTB team, only the team owner can change it.

Client only (no OP needed, only affects your own game):
- `/nsqperf chunk` toggles chunk baking until the game is restarted (helps with dark, flickering or overlapping textures).
- `/nsqperf baked` toggles baking of large machines.

Operators (permission level 2):
- `/nuclearsq debug radiation [on|off]` outlines radiating blocks within 32 blocks.
- `/nuclearsq account reset <player>` deletes a player's account for the app monitors.
- `/nuclearsq testbuild primary|extended|full|clustermachine` builds an example plant in front of you.

## 0.99.6.2

Minecraft 1.21.1 · NeoForge 21.1.234

### Added
- Compendium tab **Calculator**: raw material calculator for a whole list, including vanilla items.
- Crafting terminal as wall panel.
- Ores spawn in normal veins with 2 to 4 poor ore per vein. New poor ore blocks and nuggets, also for iron, copper and gold (new chunks only).
- New large turbine 19x9x42 with data port, spinning shaft and more detail.

### Changed
- Blast furnace smelts everything that becomes ingots (ores, raw blocks, zinc, modded ores).
- Doors render from a greater distance.
- Solar: movement reworked.
- Create shaft output and SU translator: 8 SU per FE/t.
- Old turbines are dismantled on load and refunded as a crate with their materials.

### Fixed
- Lost drill rigs and distillers: dismantled machines return the crate with the correct kit.
- Storage crate: item pipes pull all item types, not just the first.
- Item pipes: items no longer get stuck in the line, pipes no longer clog up with a single item type.
- Heavy Assembler: with a recipe template set, item pipes also fill empty grid slots.
- Missing port type texts (large water, acid, high voltage).
- Blast furnace lava flows down on the sides.
- Dark shadow after old turbines were removed.

## 0.99.5-beta.1

Minecraft 1.21.1 · NeoForge 21.1.234

### Added
- **Conduit Frame**: a wall feed-through for pipes and cables with a selectable look.
- Command `/nsqteam achievements shared|individual`: team members share achievements or keep their own.
- Test build commands `/nuclearsq testbuild primary`, `extended` and `full` place a ready primary loop, the extended primary loop or the full cycle. They run on a real battery and turbine, no creative blocks.
- Compendium: new pages for the extended primary loop and the full cycle.
- Optional EMC values for ProjectE.
- The extended test build has a Cooling Tower, the full one a Cooling Tower XL.
- Ukrainian translation by zakharfsk, Simplified Chinese translation by yhk037.
- 17 repainted ore textures by superhatosh.
- KubeJS support for recipes: ingredients are visible and all custom recipe types have schemas.
- Containment: hydraulic water and feedwater from the treatment plant now have their own ports to the left of the bunker door.

### Changed
- Power generators rebalanced:
  - Solar Field 2,400 FE/t with a 1,000,000 FE buffer, Solar Panel 69 FE/t, Solar Collector 312 FE/t. Panel and collector have a small buffer, collector and field follow the sun.
  - Small Wind Turbine, Wind Turbine and Wind Power Plant four times as strong: 352, 1,760 and 7,040 FE/t.
  - Coal Generator 720 FE/t (3,200 with output cards).
  - Fuel Cell 15,000 FE/t, Gas Generator 10,000 FE/t, Radioisotope Generator (RTG) 3,600, 6,400 and 9,000 FE/t.
- Power cables move four times as much: Basic 4,096, Reinforced 32,768, Hardened 524,288, Superconducting 33,554,432 FE/t.
- Power cables fill all connected devices at the same time instead of one after another.
- Batteries charge evenly in parallel and in series. Batteries in series now charge together and only give energy until they are balanced.
- Emergency Cooling runs permanently while it has power. Boron is only added on a trigger or in manual mode. It pumps 320 instead of 80 mB/t, and so does its Containment feed-through.
- Containment feed-throughs no longer have a throughput limit.
- The Containment power port shows the real throughput instead of its own consumption.
- The Main Coolant Pump reports the real amount it moves.
- Inner Containment ports moved one field inward. Pipes no longer sink into the wall.
- Doors open away from the player who placed them.
- Plate Mill is cheaper (1 control board, 4 reactor casings, 4 steel sheets, 1 brass bearing) and finishes a run in 40 instead of 100 ticks.
- Machines are cheaper without Create: brass bearing, andesite casing, copper coil, Quantum Module, Quantum Computer, reinforced and hardened pressure chambers, Fusion parts and kits that use pressure chambers.
- The HARDCORE preset keeps the old, higher costs. NORMAL and RELAXED use the new costs. Assembler, JEI and the Compendium show the costs from the server config.
- The Compendium raw material list now stops at ingots, coal and redstone instead of showing ores.
- Cables go straight over outer block edges instead of forming a junction box.
- Cable supports go to the ceiling when it is closer than the floor (up to 8 blocks).
- Cables that run out of a wall hang from the ceiling.
- Cable supports are at least 4 blocks apart.
- The Cooling Tower evaporates much less water (one twentieth). The dryer passes dry steam from the separator straight through.
- The missing computing power hint now appears in chat instead of the action bar, so it is no longer cut off.

### Fixed
- Pipes no longer send fluid into dead-end branches.
- The Compendium fits again at GUI scale 3 and 4.
- Cables running out of a wall no longer show extra wall brackets up to the ceiling.

## 0.99.0-beta.1

Hello and welcome to SQ-Nuclear!

This is the first public release of the mod for Minecraft 1.21.1 (NeoForge). It brings fuel rod driven reactors, turbines, cooling loops, radiation, a data network and much more.

This is a beta, so expect bugs and balance changes. Please report problems on GitHub or on our Discord.

Detailed changes will be listed here from the next version on.
