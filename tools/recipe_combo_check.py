#!/usr/bin/env python3
"""Recipe Engineer: per-mod-combination craftability check for spacexworks data recipes.

For each mod combination it evaluates every recipe's neoforge:conditions, then iterates to a fixpoint to find which
spacexworks items (and item variants) are obtainable using vanilla items, spacexworks items and loaded mods' content.
It also flags: active recipes that reference an unloaded mod (would be a load error), outputs with more than one
active recipe, and shapeless/shaped ingredient collisions with each other and with vanilla crafting recipes.

Usage: tools/recipe_combo_check.py [path/to/minecraft_1.21.1_client.jar]
"""
import glob, io, json, os, re, sys, zipfile, itertools

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src/main/resources/data")
JAVA = os.path.join(ROOT, "src/main/java/com/chazweimer/spacexworks")
JAR = sys.argv[1] if len(sys.argv) > 1 else os.path.expanduser(
    "~/.gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar")

COMBOS = {
    "vanilla": set(),
    "create": {"create"},
    "mekanism": {"mekanism"},
    "create+mekanism": {"create", "mekanism"},
    "full dev (create+mekanism+oritech+ae2+alltheores)": {"create", "mekanism", "oritech", "ae2", "alltheores"},
    "alltheores+oritech (no create/mek)": {"oritech", "alltheores"},
}
# Which mods fill the c: tags the recipes use (none of them are filled by vanilla or Create).
TAG_PROVIDERS = {"c:ingots/steel": {"mekanism", "alltheores"}, "c:ingots/osmium": {"mekanism", "alltheores"},
                 # Among the checked mods only All the Ores fills these; spacexworks custom parts will add them later.
                 "c:plates/steel": {"alltheores"}, "c:gears/steel": {"alltheores"}, "c:rods/steel": {"alltheores"}}
TAG_PROVIDERS.update({
                 "c:plates/iron": {"alltheores", "create"},
                 "c:plates/copper": {"alltheores", "create"},
                 "c:plates/brass": {"alltheores", "create"},
                 "c:plates/obsidian": {"create"},
                 "c:circuits/basic": {"mekanism"},
                 "c:circuits/advanced": {"mekanism"},
                 "c:circuits/elite": {"mekanism"},
                 "c:alloys/advanced": {"mekanism"},
                 "c:alloys/elite": {"mekanism"},
})
TAG_PROVIDERS.update({
                 "c:ingots/iron": {"minecraft"},
                 "c:ingots/copper": {"minecraft"},
                 "c:ingots/gold": {"minecraft"},
                 "c:dusts/redstone": {"minecraft"},
                 "c:slime_balls": {"minecraft"},
})
VANILLA_COMMON = {"c:ingots/iron": "minecraft:iron_ingot", "c:ingots/copper": "minecraft:copper_ingot",
                  "c:ingots/gold": "minecraft:gold_ingot", "c:dusts/redstone": "minecraft:redstone",
                  "c:slime_balls": "minecraft:slime_ball"}
FLUID_TAG_PROVIDERS = {"c:oxygen": {"mekanism"}, "spacexworks:rp1_feedstock": {"oritech"}}
TANK_MODS = {"create", "mekanism"}      # something that can hold a fluid and fill a bucket from it
FE_MODS = {"mekanism", "oritech"}       # an FE generator for the Giga Bay
# Phase 3: plain vanilla gets its FE from the Ground Support Generator (spacexworks), so the check no longer
# assumes outside FE. FE counts as available when the combo has an FE mod or the generator can be crafted.
# Pass --assume-fe to restore the old behaviour (FE assumed everywhere).

# ---------------------------------------------------------------- vanilla data
zf = zipfile.ZipFile(JAR)
VANILLA_ITEMS = {"minecraft:" + os.path.basename(n)[:-5] for n in zf.namelist()
                 if n.startswith("assets/minecraft/models/item/") and n.endswith(".json")}
VTAGS = {}
for n in zf.namelist():
    if n.startswith("data/minecraft/tags/item/") and n.endswith(".json"):
        VTAGS["minecraft:" + n[len("data/minecraft/tags/item/"):-5]] = json.loads(zf.read(n))["values"]
def vtag(t, seen=()):
    out = set()
    for v in VTAGS.get(t, []):
        v = v["id"] if isinstance(v, dict) else v
        out |= vtag(v[1:], seen + (t,)) if v.startswith("#") else {v}
    return out
VANILLA_RECIPES = []
for n in zf.namelist():
    if n.startswith("data/minecraft/recipe/") and n.endswith(".json"):
        VANILLA_RECIPES.append(("minecraft:" + os.path.basename(n)[:-5], json.loads(zf.read(n))))

# ---------------------------------------------------------------- spacexworks items from the Java registries
items = set()
for f in glob.glob(os.path.join(JAVA, "registry", "*.java")):
    src = open(f).read()
    items |= set(re.findall(r'\bitem\("([a-z0-9_]+)"\)', src))
    items |= set(re.findall(r'blockItem\("([a-z0-9_]+)"', src))
    items |= set(re.findall(r'ITEMS\.register\("([a-z0-9_]+)"', src))
for p in re.findall(r'^\s+[A-Z0-9_]+\("([a-z0-9_]+)", Role\.', open(os.path.join(JAVA, "propellant/PropellantId.java")).read(), re.M):
    items.add(p + "_bucket")
for _reg in ("registry/ModProcessing.java", "registry/ModOil.java", "registry/ModFueling.java"):
    items |= set(re.findall(r'\bblock\("([a-z0-9_]+)"', open(os.path.join(JAVA, _reg)).read()))
# Phase 3 blocks are registered by kind name (controller + casing), so take them from the works recipes' results.
for _f in glob.glob(os.path.join(RES, "spacexworks/recipe/works/*.json")):
    _r = json.load(open(_f)).get("result", {}).get("id", "")
    if _r.startswith("spacexworks:"): items.add(_r.split(":")[1])
items |= set(re.findall(r'ITEMS\.register\("([a-z0-9_]+)"', open(os.path.join(JAVA, "registry/ModWorks.java")).read()))
items |= {"liquid_nitrogen_bucket", "crude_oil_bucket"}  # registered through a shared helper
for _spec in re.findall(r'^\s+[A-Z_]+\("([a-z0-9_]+)", \d+, \d+, \d+, \d+\);?', 
                        open(os.path.join(JAVA, "processing/ProcessSpec.java")).read(), re.M):
    items.add(_spec + "_controller")
items.discard("incomplete_merlin")  # sequenced-assembly transitional item, hidden from the creative tab
TARGETS = {"spacexworks:" + i for i in items}
for base, variants in {"untested_merlin": ["sea-level", "mvac"], "merlin_engine": ["sea-level", "mvac"]}.items():
    TARGETS.discard("spacexworks:" + base)
    TARGETS |= {f"spacexworks:{base}{{{v}}}" for v in variants}
TARGETS.add("spacexworks:falcon_vehicle{expendable}")
FLUIDS = {"spacexworks:" + i[:-7] for i in items if i.endswith("_bucket")}

def variant(id_, comps):
    comps = comps or {}
    cd = comps.get("minecraft:custom_data")
    if cd:
        m = re.search(r'type:\\?"([a-z-]+)', cd if isinstance(cd, str) else json.dumps(cd))
        if m: return f"{id_}{{{m.group(1)}}}"
    if "spacexworks:expendable" in comps: return id_ + "{expendable}"
    if id_ in ("spacexworks:untested_merlin",): return id_ + "{sea-level}"
    return id_

# ---------------------------------------------------------------- conditions
def cond_ok(c, mods):
    t = c["type"]
    if t == "neoforge:mod_loaded": return c["modid"] in mods or c["modid"] in ("minecraft", "neoforge", "spacexworks")
    if t == "neoforge:not": return not cond_ok(c["value"], mods)
    if t == "neoforge:and": return all(cond_ok(x, mods) for x in c["values"])
    if t == "neoforge:or": return any(cond_ok(x, mods) for x in c["values"])
    if t == "neoforge:true": return True
    if t == "neoforge:false": return False
    if t == "neoforge:tag_empty":
        return not ((TAG_PROVIDERS.get(c["tag"], set()) & (mods | {"minecraft"})) or LOCAL_TAGS.get(c["tag"]))
    raise ValueError("unknown condition " + t)

# ---------------------------------------------------------------- recipe model
def ingredient_items(ing):
    """-> list of alternatives; each alternative is ('item', id) | ('tag', tag)."""
    if isinstance(ing, list): return [a for x in ing for a in ingredient_items(x)]
    if "ingredient" in ing: return ingredient_items(ing["ingredient"])
    if ing.get("type") == "neoforge:components":
        its = ing["items"] if isinstance(ing["items"], list) else [ing["items"]]
        return [("item", variant(i, ing.get("components"))) for i in its]
    if "item" in ing: return [("item", ing["item"])]
    if "tag" in ing: return [("tag", ing["tag"])]
    raise ValueError(ing)

class R:
    def __init__(self, rid, d):
        self.id, self.d = rid, d
        self.conds = d.get("neoforge:conditions", [])
        self.type = d["type"]
        self.items_in, self.fluids_in, self.outs, self.fluid_outs = [], [], [], []
        t = self.type
        if t in ("minecraft:crafting_shapeless",):
            self.items_in = [ingredient_items(i) for i in d["ingredients"]]
        elif t == "minecraft:crafting_shaped":
            self.items_in = [ingredient_items(v) for v in d["key"].values()]
        elif t == "create:mixing":
            for i in d["ingredients"]:
                if i.get("type") == "neoforge:single": self.fluids_in.append(("fluid", i["fluid"]))
                elif i.get("type") == "neoforge:tag" and "amount" in i: self.fluids_in.append(("ftag", i["tag"]))
                else: self.items_in.append(ingredient_items(i))
            for r in d["results"]:
                (self.fluid_outs if r["id"] in FLUIDS else self.outs).append(r["id"])
        elif t == "create:sequenced_assembly":
            self.items_in = [ingredient_items(d["ingredient"])]
            for step in d["sequence"]:
                for i in step["ingredients"][1:]: self.items_in.append(ingredient_items(i))
            self.outs = [variant(d["results"][0]["id"], d["results"][0].get("components"))]
        elif t == "mekanism:combining":
            self.items_in = [ingredient_items(d["main_input"]), ingredient_items(d["extra_input"])]
            self.outs = [d["output"]["id"]]
        elif t == "spacexworks:giga_bay":
            self.items_in = [ingredient_items(i) for i in d["ingredients"]]
            if "merlins" in d:
                self.items_in += [[("item", "spacexworks:merlin_engine{sea-level}")], [("item", "spacexworks:merlin_engine{mvac}")]]
            if "refurbish" in d:  # restores a used engine of that type: needs one already
                self.items_in.append([("item", "spacexworks:merlin_engine{" + d["refurbish"]["engine_type"] + "}")])
            self.items_in += [[("item", "spacexworks:" + p)] for p in
                              ("giga_bay_controller", "giga_bay_casing", "giga_bay_frame", "giga_bay_glass",
                               "giga_bay_item_port", "giga_bay_energy_port")]
        else:
            raise ValueError(rid + " " + t)
        if not self.outs and "result" in d:
            self.outs = [variant(d["result"]["id"], d["result"].get("components"))]
    def active(self, mods): return all(cond_ok(c, mods) for c in self.conds)
    def mod_refs(self):
        refs = set()
        for alts in self.items_in:
            for kind, v in alts:
                ns = v.split(":")[0]
                if kind == "item" and ns not in ("minecraft", "spacexworks"): refs.add(ns)
        refs |= {self.type.split(":")[0]} - {"minecraft", "spacexworks"}
        for kind, v in self.fluids_in:
            if kind == "fluid" and v.split(":")[0] not in ("minecraft", "spacexworks"): refs.add(v.split(":")[0])
        return refs

RECIPES = []
for f in sorted(glob.glob(os.path.join(RES, "spacexworks/recipe/**/*.json"), recursive=True)):
    rid = "spacexworks:" + os.path.relpath(f, os.path.join(RES, "spacexworks/recipe"))[:-5]
    RECIPES.append(R(rid, json.load(open(f))))

# Item tags shipped by spacexworks. Other mods' entries in the same c: tag are still counted through TAG_PROVIDERS.
LOCAL_TAGS = {}
for _ns in ("c", "spacexworks"):
    for _f in glob.glob(os.path.join(RES, _ns, "tags/item/**/*.json"), recursive=True):
        _base = os.path.join(RES, _ns, "tags/item")
        LOCAL_TAGS[_ns + ":" + os.path.relpath(_f, _base)[:-5].replace(os.sep, "/")] = json.load(open(_f))["values"]

def _local_values(v):
    out = []
    for e in LOCAL_TAGS.get(v, []):
        eid = e["id"] if isinstance(e, dict) else e
        if eid.startswith("#"): out.append(("tag", eid[1:]))
        else: out.append(("item", eid))
    return out

def alt_ok(kind, v, mods, have, assumed_tags=()):
    if kind == "item":
        ns = v.split(":")[0]
        if ns == "minecraft": return v in VANILLA_ITEMS
        if ns == "spacexworks": return v in have
        return ns in mods
    if v in assumed_tags: return True
    active_mods = mods | {"minecraft"}
    external = bool(TAG_PROVIDERS.get(v, set()) & active_mods)
    if v in LOCAL_TAGS:
        return external or any(alt_ok(k, x, mods, have, assumed_tags) for k, x in _local_values(v))
    if v in TAG_PROVIDERS: return external
    if v.startswith("minecraft:"): return bool(vtag(v))
    if v.startswith("c:"): return v == "c:dyes"  # vanilla dyes are in c:dyes via NeoForge
    return False

def fluid_ok(kind, v, mods, fl):
    if kind == "fluid": return v == "minecraft:water" or v in fl or v.split(":")[0] in mods
    return bool(FLUID_TAG_PROVIDERS.get(v, set()) & mods) or v in fl

def fluid_tag_sources(tag, seen=()):
    """Fluid namespaces/ids in a fluid tag: ("fluid", id) or ("mod", modid) providers."""
    parts = tag.split(":", 1)
    path = os.path.join(RES, parts[0], "tags/fluid", parts[1] + ".json")
    out = set()
    for provider in FLUID_TAG_PROVIDERS.get(tag, set()):
        out.add(("mod", provider))
    if os.path.exists(path):
        for e in json.load(open(path))["values"]:
            eid = e["id"] if isinstance(e, dict) else e
            if eid.startswith("#"):
                if eid[1:] not in seen:
                    out |= fluid_tag_sources(eid[1:], seen + (tag,))
            else:
                out.add(("fluid", eid))
    return out

def feedstock_available(fl, mods):
    for kind, v in fluid_tag_sources("spacexworks:refinery_feedstock"):
        if kind == "mod" and v in mods: return True
        if kind == "fluid" and v in fl: return True
    return False

def check(name, mods, fe=None, supply=()):
    if fe is None:
        fe = bool(FE_MODS & mods) or "--assume-fe" in sys.argv
        if not fe:
            base = set(check(name, mods, fe=False)[1])
            fe = {"spacexworks:ground_support_generator_controller", "spacexworks:ground_support_generator_casing"} <= base
    act = [r for r in RECIPES if r.active(mods)]
    problems = []
    seed_tags = set()
    seed_items = {x for x in supply if x.endswith("_bucket")}
    seed_fluids = {x for x in supply if not x.endswith("_bucket")}
    for r in act:
        bad = r.mod_refs() - mods
        if bad: problems.append(f"LOAD ERROR: {r.id} is active but references unloaded {sorted(bad)}")
    have, fl, how = set(seed_items), set(seed_fluids), {}
    changed = True
    while changed:
        changed = False
        for r in act:
            if r.type == "spacexworks:giga_bay" and not fe: continue
            if all(any(alt_ok(k, v, mods, have, seed_tags) for k, v in alts) for alts in r.items_in) and \
               all(fluid_ok(k, v, mods, fl) for k, v in r.fluids_in):
                for o in r.outs:
                    if o not in have: have.add(o); how[o] = r.id; changed = True
                for o in r.fluid_outs:
                    if o not in fl: fl.add(o); changed = True
        # tank mods: fill a bucket from a tank of the fluid / pour a bucket into a tank
        if TANK_MODS & mods:
            for fid in FLUIDS:
                b = fid + "_bucket"
                if fid in fl and b not in have: have.add(b); how[b] = "fill bucket from tank"; changed = True
                if b in have and fid not in fl: fl.add(fid); changed = True
        # Processing multiblocks: ASU takes air; the refinery takes crude oil or naphtha. Both need FE.
        if fe:
            common_ports = {"spacexworks:process_energy_port", "spacexworks:process_fluid_output"}
            asu = common_ports | {"spacexworks:air_separation_unit_controller", "spacexworks:air_separation_unit_casing"}
            refinery = common_ports | {"spacexworks:rp1_refinery_controller", "spacexworks:rp1_refinery_casing",
                                       "spacexworks:process_fluid_input"}
            if asu <= have and "spacexworks:densified_lox_early" not in fl:
                fl.add("spacexworks:densified_lox_early"); changed = True
            if refinery <= have and feedstock_available(fl, mods) and "spacexworks:densified_rp1_early" not in fl:
                fl.add("spacexworks:densified_rp1_early"); changed = True
            if (refinery <= have or asu <= have):
                products = []
                if refinery <= have: products.append("spacexworks:densified_rp1_early")
                if asu <= have: products.append("spacexworks:densified_lox_early")
                for fid in products:
                    b = fid + "_bucket"
                    if fid in fl and b not in have:
                        have.add(b); how[b] = "fill bucket at processing output port"; changed = True
            if refinery <= have:
                for fid in FLUIDS:
                    if fid + "_bucket" in have and fid not in fl and feedstock_available({fid}, set()):
                        fl.add(fid); changed = True
            # Vanilla fix: pump jack over an underground deposit makes crude oil (vanilla source).
            jack = {"spacexworks:pump_jack_controller", "spacexworks:pump_jack_casing", "spacexworks:process_energy_port"}
            if jack <= have and "spacexworks:crude_oil" not in fl:
                fl.add("spacexworks:crude_oil"); how["spacexworks:crude_oil"] = "pump jack over an oil deposit"; changed = True
            if jack <= have and "spacexworks:crude_oil" in fl and "spacexworks:crude_oil_bucket" not in have:
                have.add("spacexworks:crude_oil_bucket"); how["spacexworks:crude_oil_bucket"] = "fill bucket at pump jack output port"; changed = True
            # Vanilla fix: ASU in nitrogen mode makes liquid nitrogen.
            if asu <= have and "spacexworks:liquid_nitrogen" not in fl:
                fl.add("spacexworks:liquid_nitrogen"); how["spacexworks:liquid_nitrogen"] = "ASU in LN2 mode"; changed = True
            if asu <= have and "spacexworks:liquid_nitrogen_bucket" not in have:
                have.add("spacexworks:liquid_nitrogen_bucket"); how["spacexworks:liquid_nitrogen_bucket"] = "fill bucket at ASU output port"; changed = True
            # Vanilla fix: LN2 chiller raises one grade per pass.
            if "spacexworks:ln2_chiller" in have and "spacexworks:liquid_nitrogen" in fl:
                for a, b in (("densified_rp1_early", "densified_rp1_mid"), ("densified_rp1_mid", "densified_rp1_late"),
                             ("densified_lox_early", "densified_lox_mid"), ("densified_lox_mid", "densified_lox_late")):
                    a, b = "spacexworks:" + a, "spacexworks:" + b
                    if (a in fl or a + "_bucket" in have) and b not in fl:
                        fl.add(b); how[b] = "LN2 chiller"; changed = True
                    if b in fl and b + "_bucket" not in have:
                        have.add(b + "_bucket"); how[b + "_bucket"] = "fill bucket at LN2 chiller"; changed = True
            # Phase 4: pump jack gas mode makes natural gas from the same deposit; the LN2 chiller liquefies it into liquid methane.
            if jack <= have and "spacexworks:natural_gas" not in fl:
                fl.add("spacexworks:natural_gas"); how["spacexworks:natural_gas"] = "pump jack gas mode over an oil deposit"; changed = True
            if jack <= have and "spacexworks:natural_gas" in fl and "spacexworks:natural_gas_bucket" not in have:
                have.add("spacexworks:natural_gas_bucket"); how["spacexworks:natural_gas_bucket"] = "fill bucket at pump jack output port"; changed = True
            if "spacexworks:ln2_chiller" in have and "spacexworks:liquid_nitrogen" in fl \
                    and ("spacexworks:natural_gas" in fl or "spacexworks:natural_gas_bucket" in have) \
                    and "spacexworks:liquid_methane" not in fl:
                fl.add("spacexworks:liquid_methane"); how["spacexworks:liquid_methane"] = "LN2 chiller liquefies natural gas"; changed = True
            if "spacexworks:liquid_methane" in fl and "spacexworks:liquid_methane_bucket" not in have:
                have.add("spacexworks:liquid_methane_bucket"); how["spacexworks:liquid_methane_bucket"] = "fill bucket at LN2 chiller"; changed = True
            # Buckets: any fluid a machine outputs can be bucketed at its port; a filled bucket pours into a machine.
            for fid in FLUIDS:
                if fid + "_bucket" in have and fid not in fl:
                    fl.add(fid); changed = True
        # Phase 3: the Steel Forge turns 2 iron + 1 coal into a steel ingot (needs FE).
        if fe and {"spacexworks:steel_forge_controller", "spacexworks:steel_forge_casing"} <= have \
                and "spacexworks:steel_ingot" not in have:
            have.add("spacexworks:steel_ingot"); how["spacexworks:steel_ingot"] = "Steel Forge"; changed = True
        # Phase 3: the Rolling Mill rolls steel ingots into steel plates and rods (needs FE).
        mill = {"spacexworks:rolling_mill_controller", "spacexworks:rolling_mill_casing"}
        if fe and mill <= have and "spacexworks:steel_ingot" in have:
            for part in ("spacexworks:steel_plate", "spacexworks:steel_rod"):
                if part not in have: have.add(part); how[part] = "Rolling Mill"; changed = True
        # Phase 3: the Engine Assembly Bay builds Merlins and a placeholder Raptor (needs FE and the Merlin parts).
        bay = {"spacexworks:engine_assembly_bay_controller", "spacexworks:engine_assembly_bay_casing"}
        merlin_parts = {"spacexworks:turbopump_assembly", "spacexworks:injector_faceplate", "spacexworks:cooled_chamber",
                        "spacexworks:nozzle_jacket", "spacexworks:engine_controller", "spacexworks:thrust_gimbal",
                        "spacexworks:wiring_harness", "spacexworks:cryo_seal"}
        if fe and bay <= have and merlin_parts <= have and "spacexworks:untested_raptor" not in have:
            have.add("spacexworks:untested_raptor"); how["spacexworks:untested_raptor"] = "Engine Assembly Bay"; changed = True
        # Phase 4: the engine test stand turns an untested Raptor into a Raptor engine (on methalox).
        stands = [i for i in have if i.startswith("spacexworks:") and "test_stand" in i and not i.endswith("controller")]
        if stands and "spacexworks:untested_raptor" in have and "spacexworks:raptor_engine" not in have:
            have.add("spacexworks:raptor_engine"); how["spacexworks:raptor_engine"] = "engine test stand"; changed = True
        # Phase 4 payload item: the Payload Bay integrates a payload fairing with a mission patch (patch is a catalyst, not used up).
        if fe and {"spacexworks:payload_bay_controller", "spacexworks:payload_bay_casing"} <= have \
                and {"spacexworks:payload_fairing", "spacexworks:mission_patch"} <= have and "spacexworks:payload" not in have:
            have.add("spacexworks:payload"); how["spacexworks:payload"] = "Payload Bay"; changed = True
        # test stands turn untested Merlins into engines (buckets pour straight into the stand)
        for t in ("sea-level", "mvac"):
            e, u = f"spacexworks:merlin_engine{{{t}}}", f"spacexworks:untested_merlin{{{t}}}"
            if e not in have and u in have and ({"spacexworks:test_stand", "spacexworks:horizontal_test_stand"} & have) \
                    and "spacexworks:test_stand_controller" in have \
                    and "spacexworks:densified_lox_early_bucket" in have and "spacexworks:densified_rp1_early_bucket" in have:
                have.add(e); how[e] = "test stand"; changed = True
    missing = sorted(TARGETS - have)
    # duplicate outputs
    outs = {}
    for r in act:
        for o in r.outs: outs.setdefault(o, []).append(r.id)
    dups = {o: v for o, v in outs.items() if len(v) > 1}
    return act, have, missing, problems, dups, how

# ---------------------------------------------------------------- collisions
def expand(alts, mods):
    s = set()
    for k, v in alts:
        if k == "item": s.add(v)
        elif v in TAG_PROVIDERS or v in LOCAL_TAGS:
            for p in TAG_PROVIDERS.get(v, set()) & (mods | {"minecraft"}):
                s.add(VANILLA_COMMON[v] if p == "minecraft" else f"{p}:{v}")
            s |= expand(_local_values(v), mods)
        elif v.startswith("minecraft:"): s |= vtag(v)
        else: s.add("#" + v)
    return s
def shapeless_sets(d, mods):
    return [expand(ingredient_items(i), mods) for i in d["ingredients"]]
def multiset_overlap(a, b):
    if len(a) != len(b): return False
    # bipartite perfect matching (small n)
    n = len(a); match = [-1] * n
    def try_(i, seen):
        for j in range(n):
            if j not in seen and a[i] & b[j]:
                seen.add(j)
                if match[j] < 0 or try_(match[j], seen): match[j] = i; return True
        return False
    return all(try_(i, set()) for i in range(n))
def shaped_grid(d, mods):
    pat = d["pattern"]; key = {k: expand(ingredient_items(v), mods) for k, v in d["key"].items()}
    return [[key[c] if c != " " else None for c in row] for row in pat]
def grids_overlap(g1, g2):
    def eq(g, h):
        if len(g) != len(h) or any(len(x) != len(y) for x, y in zip(g, h)): return False
        return all((a is None and b is None) or (a is not None and b is not None and a & b)
                   for x, y in zip(g, h) for a, b in zip(x, y))
    return eq(g1, g2) or eq([r[::-1] for r in g1], g2)

def collisions(act, mods):
    out = []
    ours = [(r.id, r.d) for r in act if r.type.startswith("minecraft:crafting")]
    vanilla = [(i, d) for i, d in VANILLA_RECIPES if d["type"] in ("minecraft:crafting_shapeless", "minecraft:crafting_shaped")]
    for (i1, d1), (i2, d2) in itertools.combinations(ours + vanilla, 2):
        if not (i1.startswith("spacexworks:") or i2.startswith("spacexworks:")): continue
        if d1["type"] != d2["type"]: continue
        try:
            if d1["type"] == "minecraft:crafting_shapeless":
                hit = multiset_overlap(shapeless_sets(d1, mods), shapeless_sets(d2, mods))
            else:
                hit = grids_overlap(shaped_grid(d1, mods), shaped_grid(d2, mods))
        except Exception as e:
            continue
        if hit: out.append(f"{i1} <-> {i2}")
    return out

ok = True
remaining = 0
for name, mods in COMBOS.items():
    act, have, missing, problems, dups, how = check(name, mods)
    cols = collisions(act, mods)
    print(f"== {name}: {len(act)} spacexworks recipes active; {len(TARGETS & have)}/{len(TARGETS)} items obtainable"
          + ("" if (FE_MODS & mods or "--assume-fe" in sys.argv or
                    {"spacexworks:ground_support_generator_controller", "spacexworks:ground_support_generator_casing"}
                    <= set(check(name, mods, fe=False)[1])) else "  [no FE source: Giga Bay recipes not counted]"))
    for p in problems: print("   " + p); ok = False
    crude = ("spacexworks:crude_oil", "spacexworks:crude_oil_bucket")
    with_fe = set(check(name, mods, fe=True)[1])
    with_crude = set(check(name, mods, fe=True, supply=crude)[1])
    tiers = ("spacexworks:densified_rp1_mid_bucket", "spacexworks:densified_rp1_late_bucket")
    with_tiers = set(check(name, mods, fe=True, supply=crude + tiers)[1])
    for m in missing:
        if m in with_fe: print("   needs FE power (no FE generator in this combo): " + m)
        elif m in with_crude:
            print("   REMAINING GAP (no crude oil source in this combo): " + m); remaining += 1
        elif m in with_tiers:
            print("   REMAINING GAP (mid/late RP-1 needs Create + Oritech): " + m); remaining += 1
        else: print("   MISSING: " + m); ok = False
    for required in ("spacexworks:wrench", "spacexworks:densified_lox_early_bucket",
                     "spacexworks:rp1_refinery_controller", "spacexworks:air_separation_unit_controller"):
        if required not in with_fe:
            print("   REQUIRED ITEM MISSING: " + required); ok = False
    falcon_sources = sorted(r.id for r in act if any(o.split("{")[0] == "spacexworks:falcon_vehicle" for o in r.outs))
    expected_falcon = ["spacexworks:falcon_vehicle_expendable_giga_bay", "spacexworks:falcon_vehicle_giga_bay"]
    if falcon_sources != expected_falcon or any(r.type != "spacexworks:giga_bay" for r in act if r.id in falcon_sources):
        print("   FALCON SOURCE ERROR: Falcon 9 must come only from the two Giga Bay recipes: " + str(falcon_sources))
        ok = False
    if "spacexworks:densified_rp1_early_bucket" not in with_crude:
        print("   REQUIRED ITEM MISSING: early RP-1 even with crude oil supplied"); ok = False
    for o, v in sorted(dups.items()): print(f"   info: {len(v)} recipes for {o}: {v}")
    for c in cols: print("   COLLISION: " + c); ok = False
if remaining: ok = False
print("RESULT:", "PASS (no gaps)" if ok else ("FAIL" if not remaining else f"FAIL ({remaining} gap entries)"))
if "-v" in sys.argv:
    for name, mods in COMBOS.items():
        _, _, _, _, _, how = check(name, mods)
        print(name, json.dumps(how, indent=1, sort_keys=True))
sys.exit(0 if ok else 1)
