#!/usr/bin/env python3
"""Writes the data and the plain asset files for blocks and items: recipes, loot, tags, ores, names, models. Run from anywhere.

Hand-written files stay as they are; everything listed here is written anew each time. Names live in names.json.
"""
import json
import pathlib
import shutil
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
DATA, ASSETS = ROOT / "src/main/resources/data", ROOT / "src/client/resources/assets/stellar_industries"
NS = "stellar_industries:"


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def own(name):
    """Names without a namespace are ours. A list means that any of them will do."""
    if isinstance(name, (list, tuple)):
        return [own(n) for n in name]
    if name.startswith("#"):
        return "#" + own(name[1:])
    return name if ":" in name else NS + name


# ---- blocks --------------------------------------------------------------------------------------------------
GROUND = ["moon_dust", "moon_soil", "moon_rock", "moon_basalt"]
ORES = {"bauxite": "raw_aluminum", "cassiterite": "raw_tin", "galena": "raw_lead"}
METALS = {"aluminum": True, "tin": True, "lead": True, "steel": False, "titanium": False}  # whether it is mined as raw lumps
MACHINES = ["hand_press", "coal_generator", "solar_panel", "battery_box", "electric_press", "crusher", "electric_furnace", "arc_furnace", "circuit_fabricator", "fluid_tank",
            "refinery", "electrolyzer", "oxygen_collector", "oxygen_compressor", "oxygen_sealer", "oxygen_bubbler", "fuel_pump", "assembly_gantry", "suit_bench"]
MOON_ORES = {"ilmenite_ore": "ilmenite", "lunar_ice_ore": "lunar_ice", "rare_earth_ore": "rare_earth", "helium3_regolith": "helium3_dust"}
cubes = ["silica_sand", "crumbling_rock", "hot_groove", "airlock_frame", "airlock_controller"] + list(MOON_ORES) + [p + o + "_ore" for o in ORES for p in ("", "deepslate_")] + [m + "_block" for m in METALS] + ["raw_" + m + "_block" for m in METALS if METALS[m]]
lines = ["aluminum_wire", "fluid_pipe"]
for b in cubes:
    write(ASSETS / f"models/block/{b}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": NS + "block/" + b}})
    write(ASSETS / f"blockstates/{b}.json", {"variants": {"": {"model": NS + "block/" + b}}})
    write(ASSETS / f"items/{b}.json", {"model": {"type": "minecraft:model", "model": NS + "block/" + b}})

# the old base: most of it plain cubes, some with another top, and a post
BASE_CUBES = ["base_plating", "cracked_base_plating", "base_rib", "base_floor", "base_grate", "base_stripes", "base_cable", "base_screen", "base_lamp", "red_base_lamp", "green_base_lamp", "dead_base_lamp", "supply_shelf"]
BASE_TOPS = {"base_console": ("base_console", "base_console_top"), "supply_crate": ("supply_crate", "supply_crate_top"), "base_tank": ("base_tank", "base_plating")}
ALONE = ["base_gate", "base_seal", "card_desk"]
OLD_BASE = BASE_CUBES + list(BASE_TOPS) + ["base_valve", "base_beam"]
for b in BASE_CUBES + ["base_gate", "base_seal"]:
    write(ASSETS / f"models/block/{b}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": NS + "block/" + b}})
for b, (around, top) in BASE_TOPS.items():
    write(ASSETS / f"models/block/{b}.json", {"parent": "minecraft:block/cube_bottom_top", "textures": {"side": NS + "block/" + around, "top": NS + "block/" + top, "bottom": NS + "block/base_plating" if b != "supply_crate" else NS + "block/supply_crate_top"}})
write(ASSETS / "models/block/base_beam.json", {"parent": "minecraft:block/block", "textures": {"particle": NS + "block/base_beam", "post": NS + "block/base_beam"}, "elements": [
    {"from": [5, 0, 5], "to": [11, 16, 11], "faces": {**{d: {"texture": "#post", "uv": [5, 0, 11, 16]} for d in ("north", "south", "east", "west")}, **{d: {"texture": "#post", "uv": [5, 0, 11, 6], "cullface": d} for d in ("up", "down")}}}]})
for b in BASE_CUBES + list(BASE_TOPS) + ["base_beam", "base_gate", "base_seal"]:
    write(ASSETS / f"blockstates/{b}.json", {"variants": {"": {"model": NS + "block/" + b}}})
for name, used in (("base_valve", False), ("base_valve_open", True)):
    write(ASSETS / f"models/block/{name}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": NS + "block/" + ("base_valve_open" if used else "base_valve")}})
write(ASSETS / "blockstates/base_valve.json", {"variants": {"open=false": {"model": NS + "block/base_valve"}, "open=true": {"model": NS + "block/base_valve_open"}}})
write(ASSETS / "models/block/card_desk.json", {"parent": "minecraft:block/block", "textures": {"particle": NS + "block/base_console", "side": NS + "block/base_console", "top": NS + "block/base_console_top", "bottom": NS + "block/base_plating", "card": NS + "block/gate_card"}, "elements": [
    {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {"up": {"texture": "#top"}, "down": {"texture": "#bottom", "cullface": "down"}, **{d: {"texture": "#side", "cullface": d} for d in ("north", "south", "east", "west")}}},
    {"from": [4, 20, 7.5], "to": [12, 28, 8.5], "rotation": {"origin": [8, 24, 8], "axis": "y", "angle": 22.5}, "shade": False, "faces": {"north": {"texture": "#card", "uv": [16, 0, 0, 16]}, "south": {"texture": "#card", "uv": [0, 0, 16, 16]}}}]})
write(ASSETS / "blockstates/card_desk.json", {"variants": {"": {"model": NS + "block/card_desk"}}})
for b in OLD_BASE:
    write(ASSETS / f"items/{b}.json", {"model": {"type": "minecraft:model", "model": NS + "block/" + b}})

# the launch pad: one plate, a curb on each side where it ends, and a grate where it goes on to all four
side = lambda t, uv, **f: {"texture": t, "uv": uv, **f}
TEX = {"particle": NS + "block/launch_pad_top", "top": NS + "block/launch_pad_top", "side": NS + "block/launch_pad_side", "edge": NS + "block/launch_pad_edge", "grate": NS + "block/launch_pad_grate"}
plate = {"from": [0, 0, 0], "to": [16, 4, 16], "faces": {"up": side("#top", [0, 0, 16, 16]), "down": side("#top", [0, 0, 16, 16], cullface="down"), **{d: side("#side", [0, 12, 16, 16], cullface=d) for d in ("north", "south", "east", "west")}}}
curb = {"from": [0, 3, 0], "to": [16, 4.6, 2.6], "faces": {"up": side("#edge", [0, 0, 16, 3]), "north": side("#edge", [0, 4, 16, 6]), "south": side("#edge", [0, 8, 16, 9]), "east": side("#edge", [0, 4, 3, 6]), "west": side("#edge", [0, 4, 3, 6])}}
grate = {"from": [1, 4, 1], "to": [15, 4.2, 15], "faces": {"up": side("#grate", [0, 0, 16, 16]), **{d: side("#grate", [0, 0, 16, 1]) for d in ("north", "south", "east", "west")}}}
for name, parts in {"launch_pad": [plate], "launch_pad_curb": [curb], "launch_pad_grate": [grate]}.items():
    write(ASSETS / f"models/block/{name}.json", {"parent": "minecraft:block/block", "textures": TEX, "elements": parts})
curbs = [curb, *({"from": a, "to": b, "faces": {k: side("#edge", [0, 0, 16, 3] if k == "up" else [0, 4, 16, 6]) for k in ("up", "north", "south", "east", "west")}} for a, b in (([0, 3, 13.4], [16, 4.6, 16]), ([0, 3, 2.6], [2.6, 4.6, 13.4]), ([13.4, 3, 2.6], [16, 4.6, 13.4])))]
write(ASSETS / "models/item/launch_pad.json", {"parent": "minecraft:block/block", "textures": TEX, "elements": [plate, *curbs]})
write(ASSETS / "items/launch_pad.json", {"model": {"type": "minecraft:model", "model": NS + "item/launch_pad"}})
write(ASSETS / "blockstates/launch_pad.json", {"multipart": [{"apply": {"model": NS + "block/launch_pad"}}] + [{"when": {d: "false"}, "apply": {"model": NS + "block/launch_pad_curb", **({"y": y} if y else {})}} for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))]
    + [{"when": {d: "true" for d in ("north", "east", "south", "west")}, "apply": {"model": NS + "block/launch_pad_grate"}}]})

# ground that lies in several pictures; the soft ones not turned, because their craters are all lit from the same side
for b, more in {"moon_dust": 5, "moon_soil": 3, "moon_rock": 2, "moon_basalt": 2}.items():
    names = [b] + [f"{b}_{i}" for i in range(1, more + 1)]
    for n in names:
        write(ASSETS / f"models/block/{n}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": NS + "block/" + n}} if b != "moon_dust" else
              {"parent": "minecraft:block/cube_bottom_top", "textures": {"top": NS + "block/" + n, "bottom": NS + "block/moon_soil", "side": NS + "block/moon_dust_side"}})
    write(ASSETS / f"blockstates/{b}.json", {"variants": {"": [{"model": NS + "block/" + n, "weight": {"moon_dust": 9, "moon_soil": 5}.get(b, 2) if n == b else 1, **({"y": y} if y else {})} for n in names for y in ((0, 90, 180, 270) if b in ("moon_rock", "moon_basalt") else (0,))]}})
    write(ASSETS / f"items/{b}.json", {"model": {"type": "minecraft:model", "model": NS + "block/" + b}})

TURN = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
for b, r in (("aluminum_wire", 2), ("fluid_pipe", 3)):
    def box(z0, z1, ends):
        lo, hi = 8 - r, 8 + r
        faces = {}
        for side in ("north", "south", "east", "west", "up", "down"):
            if side in ("north", "south"):
                if side in ends:
                    faces[side] = {"uv": [0, 0, 2 * r, 2 * r], "texture": "#end"}
            else:
                faces[side] = {"uv": [z0, 0, z1, 2 * r], "texture": "#side", **({"rotation": 90} if side in ("up", "down") else {})}
        return {"from": [lo, lo, z0], "to": [hi, hi, z1], "faces": faces}
    lo, hi = 8 - r, 8 + r
    core = {"from": [lo, lo, lo], "to": [hi, hi, hi], "faces": {s: {"uv": [0, 0, 2 * r, 2 * r], "texture": "#end"} for s in ("north", "south", "east", "west", "up", "down")}}
    tex = {"particle": NS + f"block/{b}_side", "side": NS + f"block/{b}_side", "end": NS + f"block/{b}_end"}
    write(ASSETS / f"models/block/{b}_core.json", {"parent": "minecraft:block/block", "textures": tex, "elements": [core]})
    write(ASSETS / f"models/block/{b}_arm.json", {"parent": "minecraft:block/block", "textures": tex, "elements": [box(0, lo, ())] + ([{"from": [lo - 1, lo - 1, 0], "to": [hi + 1, hi + 1, 1.5], "faces": {s: {"uv": [0, 8, 2 * r + 2, 9.5] if s not in ("north", "south") else [0, 8, 2 * r + 2, 10 + 2 * r], "texture": "#end"} for s in ("north", "south", "east", "west", "up", "down")}}] if b == "fluid_pipe" else [])})
    write(ASSETS / f"models/item/{b}.json", {"parent": "minecraft:block/block", "textures": tex, "elements": [box(0, 16, ("north", "south"))]})
    write(ASSETS / f"items/{b}.json", {"model": {"type": "minecraft:model", "model": NS + "item/" + b}})
    write(ASSETS / f"blockstates/{b}.json", {"multipart": [{"apply": {"model": NS + f"block/{b}_core"}}] + [{"when": {d: "true"}, "apply": {"model": NS + f"block/{b}_arm", **t}} for d, t in TURN.items()]})
for f in ("crude_oil", "rocket_fuel", "liquid_oxygen"):
    write(ASSETS / f"models/block/{f}.json", {"textures": {"particle": NS + f"block/{f}_still"}})
    write(ASSETS / f"blockstates/{f}.json", {"variants": {"": {"model": NS + "block/" + f}}})
write(ASSETS / "models/block/airlock_door.json", {"textures": {"particle": NS + "block/airlock_frame"}})
write(ASSETS / "blockstates/airlock_door.json", {"variants": {"": {"model": NS + "block/airlock_door"}}})
for m in MACHINES:
    write(ASSETS / f"blockstates/{m}.json", {"variants": {f"facing={d}": {"model": NS + "block/" + m, **({"y": y} if y else {})} for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
    write(ASSETS / f"items/{m}.json", {"model": {"type": "minecraft:model", "model": NS + "item/" + m}})

# ---- items ---------------------------------------------------------------------------------------------------
items = ["rocket_nose_t1", "rocket_hull_t1", "rocket_engine_t1", "basic_fins", "landing_legs", "flight_data", "basic_chip", "silicon_wafer", "solar_cell", "motor", "battery", "valve", "filter",
         "sealed_fabric", "pressure_glass_lens", "silica", "ilmenite", "oxygen_tank_small", "oxygen_tank_medium", "oxygen_tank_large", "crude_oil_bucket", "rocket_fuel_bucket", "liquid_oxygen_bucket",
         "lunar_ice", "helium3_dust", "rare_earth", "sensor", "small_rocket_tube", "satellite_carrier", "station_kit", "rescue_beacon", "orbital_suit", "lunar_suit", "emergency_suit", "eva_shell", "assault_shell", "cave_shell", "lava_shell", "reentry_pack", "heat_tile", "thermal_cloth", "lead_lining"]
for m, mined in METALS.items():
    items += [m + "_ingot", m + "_nugget", m + "_plate"] + (["raw_" + m, m + "_dust"] if mined else [])
items += ["iron_dust", "copper_dust", "gold_dust"]
MOBS = {"moondust_hare": ("moon_fluff", 1, 2), "glass_crab": ("crab_glass", 0, 2), "hollow_suit": ("suit_scrap", 1, 3)}
items += [d[0] for d in MOBS.values()] + [m + "_spawn_egg" for m in MOBS]
items += ["lunar_mech_crab_king_spawn_egg", "separation_blueprint", "crab_bearing", "crab_relic_case", "magnetic_boots", "blink_thruster", "static_gloves", "gate_card"]
# things one can hold that are solid: tools/art/items3d.py makes their models
SOLID = {"rocket_t1", "rocket_nose_t1", "rocket_hull_t1", "rocket_engine_t1", "basic_fins", "landing_legs", "small_rocket_tube", "oxygen_tank_small", "oxygen_tank_medium", "oxygen_tank_large", "battery", "motor", "valve", "filter",
         "sensor", "orbital_suit", "magnetic_boots", "blink_thruster", "static_gloves", "rescue_beacon", "satellite_carrier", "station_kit", "crab_bearing", "crab_relic_case", "lunar_suit", "emergency_suit", "eva_shell", "assault_shell", "cave_shell", "lava_shell", "reentry_pack"}
for i in SOLID:
    assert '"stellar_industries:rig"' in (ASSETS / f"items/{i}.json").read_text(), i + " must be a solid model"
for i in items:
    if i in SOLID:
        continue
    write(ASSETS / f"models/item/{i}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": NS + "item/" + i}})
    write(ASSETS / f"items/{i}.json", {"model": {"type": "minecraft:model", "model": NS + "item/" + i}})

# ---- loot ----------------------------------------------------------------------------------------------------
OUT = DATA / "stellar_industries"


def loot(block, entries):
    write(OUT / f"loot_table/blocks/{block}.json", {"type": "minecraft:block", "pools": [{"entries": entries, "rolls": 1}], "random_sequence": NS + "blocks/" + block})


for b in ["launch_pad"] + GROUND + [c for c in cubes if not c.endswith("_ore") and c not in ("silica_sand", "helium3_regolith", "hot_groove")] + lines + MACHINES + [b for b in OLD_BASE if not b.startswith("supply")]:
    loot(b, [{"type": "minecraft:item", "condition": {"type": "minecraft:survives_explosion"}, "name": NS + b}])


def ore(block, drop, bonus="minecraft:ore_drops", count=None):
    modifiers = ([{"type": "minecraft:set_count", "count": count}] if count else []) + [{"type": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": bonus}, {"type": "minecraft:explosion_decay"}]
    loot(block, [{"type": "minecraft:alternatives", "children": [{"type": "minecraft:item", "condition": "minecraft:tool/can_silk_touch", "name": NS + block},
                                                                  {"type": "minecraft:item", "modifier": modifiers, "name": NS + drop}]}])


for o, raw in ORES.items():
    ore(o + "_ore", raw)
    ore("deepslate_" + o + "_ore", raw)
for o, thing in MOON_ORES.items():
    ore(o, thing, count={"type": "minecraft:uniform", "min": 1, "max": 2} if o in ("lunar_ice_ore", "ilmenite_ore") else None)
ore("silica_sand", "silica", count={"type": "minecraft:uniform", "min": 2, "max": 3})



def chest(name, rolls, *things):
    """Things as (name, weight, low, high)."""
    write(OUT / f"loot_table/chests/{name}.json", {"type": "minecraft:chest", "pools": [{"rolls": {"type": "minecraft:uniform", "min": rolls[0], "max": rolls[1]}, "entries": [
        {"type": "minecraft:item", "name": own(n), "weight": w, "modifier": [{"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}]} for n, w, low, high in things]}], "random_sequence": NS + "chests/" + name})


chest("base_quarters", (6, 9), ("minecraft:bread", 10, 2, 5), ("minecraft:dried_kelp", 8, 3, 8), ("minecraft:carrot", 8, 2, 6), ("minecraft:book", 6, 1, 3), ("sealed_fabric", 6, 1, 4), ("suit_scrap", 6, 1, 3), ("battery", 4, 1, 2), ("minecraft:music_disc_mellohi", 1, 1, 1))
chest("base_command", (6, 9), ("basic_chip", 8, 1, 3), ("sensor", 6, 1, 2), ("minecraft:map", 5, 1, 2), ("minecraft:redstone", 8, 4, 10), ("rescue_beacon", 3, 1, 1), ("titanium_ingot", 6, 1, 3), ("minecraft:gold_ingot", 5, 2, 5))
chest("base_laboratory", (7, 10), ("silicon_wafer", 8, 2, 5), ("basic_chip", 7, 1, 3), ("pressure_glass_lens", 6, 1, 2), ("helium3_dust", 7, 2, 6), ("rare_earth", 6, 1, 4), ("crab_glass", 5, 1, 3), ("filter", 6, 1, 2), ("minecraft:diamond", 2, 1, 2))
chest("base_workshop", (7, 10), ("steel_plate", 9, 3, 8), ("aluminum_plate", 9, 4, 10), ("titanium_ingot", 6, 2, 5), ("motor", 6, 1, 2), ("valve", 6, 1, 3), ("small_rocket_tube", 5, 1, 3), ("minecraft:iron_pickaxe", 3, 1, 1), ("oxygen_tank_medium", 3, 1, 1))
chest("dungeon_supplies", (5, 7), ("oxygen_tank_medium", 9, 1, 1), ("minecraft:bread", 8, 2, 5), ("minecraft:golden_carrot", 5, 2, 4), ("minecraft:torch", 7, 6, 14), ("filter", 6, 1, 2), ("battery", 5, 1, 2), ("steel_ingot", 7, 2, 6), ("titanium_ingot", 5, 1, 3), ("basic_chip", 4, 1, 2), ("minecraft:arrow", 5, 6, 14), ("rescue_beacon", 2, 1, 1))
chest("dungeon_vault", (8, 11), ("titanium_ingot", 9, 4, 9), ("rare_earth", 7, 3, 7), ("helium3_dust", 7, 4, 10), ("minecraft:diamond", 6, 2, 5), ("sensor", 6, 1, 3), ("oxygen_tank_large", 5, 1, 1), ("minecraft:gold_ingot", 6, 4, 10), ("minecraft:enchanted_golden_apple", 1, 1, 1), ("minecraft:netherite_scrap", 2, 1, 1))
chest("station_supplies", (7, 9), ("minecraft:bread", 9, 3, 6), ("minecraft:golden_carrot", 6, 2, 5), ("oxygen_tank_medium", 6, 1, 1), ("filter", 6, 1, 2), ("aluminum_plate", 8, 4, 10), ("rescue_beacon", 5, 1, 1), ("minecraft:glass", 7, 4, 10), ("minecraft:cookie", 6, 4, 9))
write(DATA / "stellar_industries/worldgen/structure/moon_base.json", {"type": NS + "moon_base", "biomes": NS + "moon_plains", "spawn_overrides": {}, "step": "surface_structures"})
write(DATA / "stellar_industries/worldgen/structure_set/moon_bases.json", {"placement": {"type": "minecraft:random_spread", "salt": 731904221, "separation": 14, "spacing": 30}, "structures": [{"structure": NS + "moon_base", "weight": 1}]})

for m, (drop, low, high) in MOBS.items():
    pools = [{"entries": [{"type": "minecraft:item", "modifier": [{"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}},
                                                                  {"type": "minecraft:enchanted_count_increase", "count": {"type": "minecraft:uniform", "min": 0, "max": 1}, "enchantment": "minecraft:looting"}], "name": NS + drop}], "rolls": 1}]
    write(OUT / f"loot_table/entities/{m}.json", {"type": "minecraft:entity", "pools": pools, "random_sequence": NS + "entities/" + m})

for b, drop in (("supply_crate", ("minecraft:bread", "minecraft:string", "minecraft:iron_nugget", "aluminum_nugget")), ("supply_shelf", ("tin_plate", "minecraft:paper", "minecraft:redstone", "minecraft:glass_bottle"))):
    loot(b, [{"type": "minecraft:item", "weight": 3, "name": own(d), "modifier": [{"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 3}}]} for d in drop] + [{"type": "minecraft:empty", "weight": 6}])

# ---- what suits can do: whoever adds one only has to put it under the right tags -------------------------------------
LATER = {"heat": ["acid_suit", "cryo_suit", "stellar_suit", "beach_shirt"], "radiation": ["mars_suit", "diving_suit_1", "diving_suit_2", "diving_suit_3", "acid_suit", "cryo_suit", "stellar_suit", "lead_shell"]}
TRAITS = {"sealed": ["orbital_suit", "lunar_suit", "emergency_suit"], "night": ["lunar_suit", "cave_shell"], "radiation": ["lunar_suit", "lava_shell"], "heat": ["lava_shell"], "lamp": ["cave_shell"], "jets": ["eva_shell"], "armor": ["assault_shell"]}
for t, who in TRAITS.items():
    write(OUT / f"tags/item/trait/{t}.json", {"values": [NS + w for w in who] + [{"id": NS + w, "required": False} for w in LATER.get(t, [])]})

# ---- tags ----------------------------------------------------------------------------------------------------
solid = ["launch_pad"] + GROUND + cubes + MACHINES + OLD_BASE + ALONE
for t in ("blocks_motion", "blocks_motion_no_leaves", "blocks_motion_in_heightmap", "blocks_motion_in_heightmap_no_leaves"):
    write(DATA / f"minecraft/tags/block/{t}.json", {"values": [NS + b for b in solid]})
write(DATA / "minecraft/tags/block/mineable/pickaxe.json", {"values": [NS + b for b in ["launch_pad", "moon_rock", "moon_basalt", "fluid_pipe"] + [c for c in cubes if c not in ("silica_sand", "helium3_regolith")] + MACHINES + [b for b in OLD_BASE if b != "supply_crate"]]})
write(DATA / "minecraft/tags/block/mineable/axe.json", {"values": [NS + "supply_crate"]})
write(DATA / "minecraft/tags/block/mineable/shovel.json", {"values": [NS + b for b in ("moon_dust", "moon_soil", "silica_sand", "helium3_regolith")]})
write(DATA / "minecraft/tags/block/needs_stone_tool.json", {"values": [NS + c for c in cubes if c.endswith("_ore")]})
write(OUT / "tags/block/keeps_prints.json", {"values": [NS + b for b in ("moon_dust", "moon_soil", "helium3_regolith")]})
write(OUT / "tags/block/moon_ground.json", {"values": [NS + b for b in GROUND + ["ilmenite_ore", "helium3_regolith", "rare_earth_ore"]]})
loot("hot_groove", [{"type": "minecraft:item", "name": NS + "moon_dust"}])
write(OUT / "tags/block/magnetic.json", {"values": ["minecraft:iron_block", "minecraft:iron_bars", "minecraft:iron_trapdoor", "minecraft:iron_door", "minecraft:hopper", "#minecraft:anvil"] + [NS + m + "_block" for m in METALS] + [NS + "airlock_frame", NS + "airlock_controller", NS + "airlock_door", NS + "launch_pad"] + [NS + b for b in OLD_BASE + ALONE if not b.startswith("supply")]})
write(OUT / "tags/block/airtight.json", {"values": [NS + "airlock_frame", NS + "airlock_controller", NS + "airlock_door"]})
HARM = {"suffocation": "drowning", "cold": "freezing", "heat": "burning", "reentry": "burning", "orbital_fall": None, "moon_fall": None}
for name, effects in HARM.items():
    write(OUT / f"damage_type/{name}.json", {"exhaustion": 0.0, "message_id": "stellar_industries." + name, "scaling": "never", **({"effects": effects} if effects else {})})
for t in ("bypasses_armor", "bypasses_shield", "no_knockback"):
    write(DATA / f"minecraft/tags/damage_type/{t}.json", {"values": [NS + h for h in HARM]})
write(DATA / "minecraft/tags/damage_type/bypasses_invulnerability.json", {"values": [NS + "reentry"]})  # nothing that could be saved is left
write(OUT / "tags/item/shells.json", {"values": [NS + s for s in ("eva_shell", "assault_shell", "cave_shell", "lava_shell")]})
write(OUT / "tags/item/oxygen_bottles.json", {"values": [NS + f"oxygen_tank_{s}" for s in ("small", "medium", "large")]})

# ---- recipes -------------------------------------------------------------------------------------------------
shutil.rmtree(OUT / "recipe", ignore_errors=True)


def result(name, count=1):
    return {"id": own(name), **({"count": count} if count > 1 else {})}


def shaped(name, count, pattern, **key):
    write(OUT / f"recipe/{name}.json", {"type": "minecraft:crafting_shaped", "key": {k: own(v) for k, v in key.items()}, "pattern": pattern, "result": result(name, count)})


def shapeless(name, count, *things, file=None):
    write(OUT / f"recipe/{file or name}.json", {"type": "minecraft:crafting_shapeless", "ingredients": [own(t) for t in things], "result": result(name, count)})


def cook(kind, name, thing, ticks, xp, file=None):
    write(OUT / f"recipe/{file or name + '_from_' + kind + '_' + thing.split(':')[-1]}.json", {"type": "minecraft:" + kind, "cookingtime": ticks, "experience": xp, "group": name.split(":")[-1], "ingredient": own(thing), "result": result(name)})


def machine(kind, file, ticks, energy, things=(), out=(), fluids=(), fluid_out=()):
    r = {"type": NS + kind}
    if things:
        r["ingredients"] = [{"item": own(t), **({"count": n} if n > 1 else {})} for t, n in things]
    if fluids:
        r["fluids"] = [{"fluid": own(f), "mb": n} for f, n in fluids]
    if out:
        r["results"] = [{**result(o[0], o[1]), **({"chance": o[2]} if len(o) > 2 else {})} for o in out]
    if fluid_out:
        r["fluid_results"] = [{"fluid": own(f), "mb": n} for f, n in fluid_out]
    r["energy"], r["ticks"] = energy, ticks
    write(OUT / f"recipe/{kind}/{file}.json", r)


for m, mined in METALS.items():
    shaped(m + "_block", 1, ["###"] * 3, **{"#": m + "_ingot"})
    shapeless(m + "_ingot", 9, m + "_block", file=m + "_ingot_from_block")
    shapeless(m + "_nugget", 9, m + "_ingot")
    write(OUT / f"recipe/{m}_ingot_from_nuggets.json", {"type": "minecraft:crafting_shaped", "key": {"#": NS + m + "_nugget"}, "pattern": ["###"] * 3, "result": result(m + "_ingot")})
    machine("pressing", m + "_plate", 100, 2000, [(m + "_ingot", 1)], [(m + "_plate", 1)])
    if mined:
        shaped("raw_" + m + "_block", 1, ["###"] * 3, **{"#": "raw_" + m})
        shapeless("raw_" + m, 9, "raw_" + m + "_block", file="raw_" + m + "_from_block")
        o = next(k for k, v in ORES.items() if v == "raw_" + m)
        for thing in ("raw_" + m, o + "_ore", "deepslate_" + o + "_ore", m + "_dust"):
            cook("smelting", m + "_ingot", thing, 200, 0.7)
            cook("blasting", m + "_ingot", thing, 100, 0.7)
        machine("crushing", m + "_dust", 160, 3200, [("raw_" + m, 1)], [(m + "_dust", 2)])
for m in ("iron", "copper", "gold"):
    cook("smelting", f"minecraft:{m}_ingot", m + "_dust", 200, 0.7, f"{m}_ingot_from_smelting_dust")
    cook("blasting", f"minecraft:{m}_ingot", m + "_dust", 100, 0.7, f"{m}_ingot_from_blasting_dust")
    machine("crushing", m + "_dust", 160, 3200, [(f"minecraft:raw_{m}", 1)], [(m + "_dust", 2)])
machine("crushing", "sand", 120, 2400, [("minecraft:gravel", 1)], [("minecraft:sand", 1), ("minecraft:flint", 1, 0.25)])
machine("crushing", "gravel", 120, 2400, [("minecraft:cobblestone", 1)], [("minecraft:gravel", 1)])
cook("blasting", "steel_ingot", "minecraft:iron_ingot", 400, 0.5)
machine("arc_smelting", "steel_ingot", 160, 9600, [("minecraft:iron_ingot", 2), ("#minecraft:coals", 1)], [("steel_ingot", 2)])
machine("arc_smelting", "titanium_ingot", 300, 24000, [("ilmenite", 2), ("#minecraft:coals", 1)], [("titanium_ingot", 1)])
machine("heating", "silicon_wafer", 160, 2560, [("silica", 2)], [("silicon_wafer", 1)])
machine("heating", "pressure_glass_lens", 200, 3200, [("silica", 2), ("lead_nugget", 2)], [("pressure_glass_lens", 1)])
machine("fabricating", "basic_chip", 240, 5760, [("silicon_wafer", 1), ("tin_ingot", 1), ("minecraft:redstone", 2)], [("basic_chip", 1)])
machine("fabricating", "solar_cell", 200, 4800, [("silicon_wafer", 1), ("aluminum_plate", 1)], [("solar_cell", 1)])
machine("refining", "rocket_fuel", 20, 600, fluids=[("crude_oil", 50)], fluid_out=[("rocket_fuel", 40)])
machine("electrolysis", "oxygen", 20, 800, fluids=[("minecraft:water", 20)], fluid_out=[("liquid_oxygen", 20), ("hydrogen", 40)])
machine("assembly", "rocket_nose_t1", 200, 4000, [("aluminum_plate", 6), ("minecraft:redstone_torch", 1)], [("rocket_nose_t1", 1)])
machine("assembly", "rocket_hull_t1", 400, 8000, [("aluminum_plate", 12), ("steel_plate", 6)], [("rocket_hull_t1", 1)])
machine("assembly", "rocket_engine_t1", 400, 8000, [("steel_plate", 6), ("valve", 2), ("minecraft:flint_and_steel", 1), ("flight_data", 1)], [("rocket_engine_t1", 1)])
machine("assembly", "basic_fins", 160, 3200, [("aluminum_plate", 4), ("minecraft:iron_nugget", 4)], [("basic_fins", 1)])
machine("assembly", "landing_legs", 200, 4000, [("steel_plate", 4), ("motor", 1)], [("landing_legs", 1)])
machine("assembly", "station_kit", 500, 15000, [("aluminum_plate", 24), ("steel_plate", 8), ("solar_cell", 4), ("basic_chip", 2), ("sealed_fabric", 4)], [("station_kit", 1)])
machine("assembly", "rocket_t1", 600, 18000, [("rocket_nose_t1", 1), ("rocket_hull_t1", 1), ("rocket_engine_t1", 1), ("basic_fins", 1), ("landing_legs", 1)], [("rocket_t1", 1)])

A, S, T = "aluminum_plate", "steel_plate", "tin_plate"
IRON, COPPER, RED = "minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:redstone"
shaped("hand_press", 1, ["III", " I ", "CCC"], I=IRON, C="minecraft:cobblestone")
shaped("coal_generator", 1, [" A ", "CFC", "AAA"], A=A, C=COPPER, F="minecraft:furnace")
shaped("aluminum_wire", 6, ["WWW", "AAA", "WWW"], W="#minecraft:wool", A="aluminum_ingot")
shaped("motor", 1, [" S ", "CRC", " S "], S=S, C=COPPER, R=RED)
shaped("battery", 1, [" R ", "TLT", "TLT"], R=RED, T=T, L="lead_ingot")
shaped("valve", 2, [" N ", "NSN", " N "], N="tin_nugget", S=S)
shaped("filter", 2, ["PPP", "CCC", "PPP"], P="minecraft:paper", C="minecraft:charcoal")
shaped("sealed_fabric", 2, ["WNW", "NSN", "WNW"], W="#minecraft:wool", N="aluminum_nugget", S=("minecraft:slime_ball", "minecraft:honeycomb", "minecraft:dried_kelp"))
shaped("battery_box", 1, ["AAA", "BBB", "AAA"], A=A, B="battery")
shaped("electric_press", 1, ["IMI", "IHI", "III"], I=IRON, M="motor", H="hand_press")
shaped("crusher", 1, ["S S", "FMF", "SSS"], S=S, F="minecraft:flint", M="motor")
shaped("electric_furnace", 1, ["AAA", "CFC", "AAA"], A=A, C=COPPER, F="minecraft:furnace")
shaped("arc_furnace", 1, ["SCS", "CEC", "SSS"], S=S, C="minecraft:copper_block", E="electric_furnace")
shaped("circuit_fabricator", 1, ["AMA", "ARA", "AAA"], A=A, M="motor", R="minecraft:redstone_block")
shaped("solar_panel", 1, ["CCC", "AAA"], C="solar_cell", A=A)
shaped("fluid_pipe", 6, ["TTT", "   ", "TTT"], T=T)
shaped("fluid_tank", 1, ["SLS", "L L", "SLS"], S=S, L="pressure_glass_lens")
shaped("refinery", 1, ["SVS", "CCC", "SVS"], S=S, V="valve", C=COPPER)
shaped("electrolyzer", 1, ["AVA", "BAB", "AVA"], A=A, V="valve", B="battery")
shaped("oxygen_collector", 1, ["AFA", "AMA", "AFA"], A=A, F="filter", M="motor")
shaped("oxygen_compressor", 1, ["AVA", "AMA", "AAA"], A=A, V="valve", M="motor")
shaped("oxygen_sealer", 1, ["AFA", "ACA", "AFA"], A=A, F="filter", C="basic_chip")
shaped("oxygen_bubbler", 1, [" L ", "LOL", " A "], L="pressure_glass_lens", O="oxygen_compressor", A=A)
shaped("launch_pad", 3, ["SSS", "TTT"], S=S, T="minecraft:stone")
shaped("assembly_gantry", 1, ["SMS", "SCS", "S S"], S=S, M="motor", C="minecraft:iron_chain")
shaped("fuel_pump", 1, ["VMV", "SSS"], V="valve", M="motor", S=S)
shaped("oxygen_tank_small", 1, [" V ", "T T", "TTT"], V="valve", T=T)
shaped("oxygen_tank_medium", 1, [" O ", "SOS", " S "], O="oxygen_tank_small", S=S)
shaped("oxygen_tank_large", 1, [" O ", "TOT", " T "], O="oxygen_tank_medium", T="titanium_plate")

shaped("sensor", 1, [" M ", "CBC", " M "], M=("minecraft:amethyst_shard", "minecraft:quartz"), B="basic_chip", C=COPPER)
shaped("suit_bench", 1, ["ALA", "ASA", "A A"], A=A, L="minecraft:loom", S="sensor")
shapeless("thermal_cloth", 2, "sealed_fabric", "sealed_fabric", "moon_fluff")
shapeless("lead_lining", 1, "lead_plate", "lead_plate", "sealed_fabric")
machine("heating", "heat_tile", 120, 1920, [("silica", 1), ("minecraft:clay_ball", 2)], [("heat_tile", 2)])
machine("tailoring", "reentry_pack", 200, 0, [("sealed_fabric", 6), ("minecraft:string", 8), ("heat_tile", 4), ("valve", 1)], [("reentry_pack", 1)])
machine("tailoring", "emergency_suit", 100, 0, [("sealed_fabric", 3), ("oxygen_tank_small", 1)], [("emergency_suit", 1)])
machine("tailoring", "lunar_suit", 300, 0, [("orbital_suit", 1), ("titanium_plate", 4), ("thermal_cloth", 6), ("lead_lining", 2)], [("lunar_suit", 1)])
machine("tailoring", "eva_shell", 240, 0, [("suit_scrap", 4), ("motor", 2), ("valve", 2), ("minecraft:string", 4)], [("eva_shell", 1)])
machine("tailoring", "assault_shell", 240, 0, [("suit_scrap", 4), ("steel_plate", 8), ("titanium_plate", 4)], [("assault_shell", 1)])
machine("tailoring", "cave_shell", 240, 0, [("crab_glass", 4), ("thermal_cloth", 4), ("battery", 1)], [("cave_shell", 1)])
machine("tailoring", "lava_shell", 300, 0, [("heat_tile", 12), ("rare_earth", 4), ("titanium_plate", 4), ("sealed_fabric", 4)], [("lava_shell", 1)])
machine("tailoring", "orbital_suit", 200, 0, [("sealed_fabric", 8), ("pressure_glass_lens", 1), ("oxygen_tank_small", 1)], [("orbital_suit", 1)])
shaped("small_rocket_tube", 1, ["AGA", "AGA", "AGA"], A=A, G="minecraft:gunpowder")
shaped("satellite_carrier", 1, [" S ", "STS", "S S"], S=S, T="small_rocket_tube")
shaped("rescue_beacon", 1, [" S ", "TBT"], S="sensor", T=T, B="battery")
shaped("airlock_frame", 4, ["ASA", "S S", "ASA"], A=A, S=S)
shaped("airlock_controller", 1, ["C", "F"], C="basic_chip", F="airlock_frame")
shapeless("minecraft:water_bucket", 1, "lunar_ice", "minecraft:bucket", file="water_bucket_from_lunar_ice")
machine("refining", "rocket_fuel_from_hydrogen", 20, 600, fluids=[("hydrogen", 50)], fluid_out=[("rocket_fuel", 40)])
cook("smelting", "minecraft:light_gray_stained_glass", "moon_dust", 200, 0.1, "glass_from_moon_dust")

# ---- the ground of Earth --------------------------------------------------------------------------------------
W = OUT / "worldgen"


def feature(name, value, placement):
    write(W / f"feature/{name}.json", value)
    write(W / f"placed_feature/{name}.json", {"feature": NS + name, "placement": placement + [{"type": "minecraft:biome"}]})


for o, (size, count, low, high) in {"bauxite": (9, 14, 24, 104), "cassiterite": (8, 10, 16, 88), "galena": (7, 8, -32, 40)}.items():
    feature(o + "_ore", {"type": "minecraft:ore", "discard_chance_on_air_exposure": 0.0, "size": size, "targets": [
        {"state": NS + p + o + "_ore", "target": {"predicate_type": "minecraft:tag_match", "tag": f"minecraft:{t}_ore_replaceables"}} for p, t in (("", "stone"), ("deepslate_", "deepslate"))]},
            [{"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
             {"type": "minecraft:height_range", "height": {"type": "minecraft:trapezoid", "max_inclusive": {"absolute": high}, "min_inclusive": {"absolute": low}}}])


def is_not(tag):
    return {"type": "minecraft:not", "predicate": {"type": "minecraft:matching_block_tag", "tag": "minecraft:" + tag}}


def provider(block):
    return {"type": "minecraft:simple", "state": own(block)}


lake = {"type": "minecraft:lake", "fluid": provider("crude_oil"), "barrier": provider("minecraft:coarse_dirt"), "can_place_feature": {"type": "minecraft:true"},
        "can_replace_with_air_or_fluid": is_not("features_cannot_replace"), "can_replace_with_barrier": is_not("lava_pool_stone_cannot_replace")}
feature("oil_lake", lake, [{"type": "minecraft:rarity_filter", "chance": 34}, {"type": "minecraft:in_square"}, {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"}])
feature("silica_sand", {"type": "minecraft:disk", "state_provider": provider("silica_sand"), "target": {"type": "minecraft:matching_blocks", "blocks": ["minecraft:dirt", "minecraft:grass_block", "minecraft:sand", "minecraft:gravel", "minecraft:clay"]},
                        "radius": {"type": "minecraft:uniform", "min_inclusive": 2, "max_inclusive": 4}, "half_height": 2},
        [{"type": "minecraft:rarity_filter", "chance": 2}, {"type": "minecraft:in_square"}, {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG"},
         {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:matching_fluids", "fluids": "minecraft:water", "state": {"source": "true"}}}])

# ---- the logbook ---------------------------------------------------------------------------------------------
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from journal import CHAPTERS  # noqa: E402

spoken = {}
for name, order, place, title, steps in CHAPTERS:
    spoken[f"journal.stellar_industries.{name}"] = title
    out = []
    for step, icon, check, about, needs, gift, en, zh in steps:
        key = f"journal.stellar_industries.{name}.{step}"
        spoken[key], spoken[key + ".more"] = (en[0], zh[0]), (en[1], zh[1])
        out.append({"id": step, "text": key, "icon": own(icon), "check": NS + check, **({"of": about if about and about.startswith("#") else own(about) if check in ("item", "placed") else about} if about else {}),
                    **({"needs": [own(n) for n in needs]} if needs else {}), **({"gift": [{"item": own(g), "count": n} for g, n in gift]} if gift else {})})
    write(DATA / f"stellar_industries/stellar_industries/journal/{name}.json", {"order": order, "title": f"journal.stellar_industries.{name}", "place": place, "steps": out})

# ---- names ---------------------------------------------------------------------------------------------------
names = {**json.loads((pathlib.Path(__file__).parent / "names.json").read_text(encoding="utf-8")), **spoken}
blocks = set(solid + lines + OLD_BASE + ALONE + ["airlock_door", "crude_oil", "rocket_fuel", "liquid_oxygen", "hydrogen"])
for k, language in enumerate(("en_us", "zh_cn")):
    path = ASSETS / f"lang/{language}.json"
    lang = json.loads(path.read_text(encoding="utf-8"))
    for key, both in names.items():
        if "." not in key:
            key = ("block." if key in blocks else "item.") + "stellar_industries." + key
        lang[key] = both[k]
    for name in blocks | set(items):
        key = ("block." if name in blocks else "item.") + "stellar_industries." + name
        if key not in lang:
            raise SystemExit("no name for " + name)
    path.write_text(json.dumps(lang, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
print(len(blocks), "blocks,", len(items), "items")
