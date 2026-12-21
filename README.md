# Village Life

A Forge mod for **Minecraft 26.2** (Forge 65.1.10). Villagers work together like a real village: **Miners** dig up ores, **smiths** smelt them in furnaces and craft iron gear, and **Fighters** gear up and protect the village. Nothing gets spawned in out of nowhere: every sword a Fighter holds was mined, smelted and crafted by villagers.

## New jobs
| Job | Workstation | What they do |
|---|---|---|
| **Miner** | **Mining Table** | Works at the Mining Table for 30 seconds at a time, digging (you hear and see the stone breaking). Each trip brings up **2-4 raw iron and 1-3 coal**, often some **raw copper**, sometimes **raw gold**, and rarely a **diamond**. Then the Miner walks to the nearest smith and **hands over the ores**. Miners also trade: they buy coal and cobblestone and sell ores, torches, redstone, lapis and more. |
| **Fighter** | **Weapon Rack** | Takes a **weapon and armor from the blacksmith's chest** and **attacks monsters** that come near the village, day and night. Fighters wake up to fight and don't run away in a panic. They don't trade. |

Place a Mining Table or a Weapon Rack near an unemployed villager and it takes the job, just like vanilla workstations.

### Miner's Home
Villages (plains, desert, savanna, snowy and taiga) can now generate a **Miner's Home**: a cobblestone and oak house with **two Mining Tables**, two beds upstairs and a chest with mining loot (coal, raw iron, copper, gold, torches, a pickaxe and sometimes a diamond). The villagers living there become Miners. It only shows up in **new chunks**, so explore new land or start a new world. Weapon Racks still have to be placed by you.

**Recipes:**
- Mining Table: iron pickaxe on top, 3 planks in the middle, 3 cobblestone on the bottom
- Weapon Rack: two swords in the top corners, then stick, plank, stick, then planks in the bottom corners

## Smiths actually work now
**Weaponsmiths, toolsmiths and armorers** (the "smiths") do real work during work hours:
1. **Smelting:** they take the raw ores and coal they got from Miners to a **furnace or blast furnace** near their workstation, put the ores in and add coal as fuel. The furnace smelts them normally.
2. **Collecting:** when the ingots are ready, they come back and take them out.
3. **Crafting:** at their workstation (you hear the anvil), they turn iron ingots into gear:
   - Weaponsmith: iron sword (2 iron), iron axe (3)
   - Toolsmith: iron pickaxe (3), shovel (1), hoe (2)
   - Armorer: iron helmet (5), chestplate (8), leggings (7), boots (4)

   They make what the chest doesn't have yet first, and only make extra copies when they have lots of iron.
4. **Storing:** finished gear goes into the **blacksmith's chest**: the chest or barrel nearest to their workstation, within 12 blocks. Things they don't use (gold ingots, copper ingots, diamonds) go in there too.

Fighters get their gear from that chest. You can take things out of it too, and put iron gear in to equip your Fighters faster.

**Tips:**
- A village blacksmith house already has a furnace and a chest. If yours doesn't, place a furnace and a chest near the smith's workstation.
- Smiths only use furnaces near their workstation that they filled themselves, so they won't take stuff out of your own furnaces.
- Fighters wear the armor, but villagers can't show armor on their bodies, so you only see the weapon in their arms. The armor still protects them.

## Building
The jar is built by GitHub Actions (`.github/workflows/build.yml`): open the **Actions** tab, then the newest run, and download **villagelife-jar**.
