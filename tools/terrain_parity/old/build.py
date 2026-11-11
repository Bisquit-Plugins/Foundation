#!/usr/bin/env python3
"""Compile source slices, never translated terrain formulas, against inert 1.12 stubs."""
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import urllib.request

ROOT = Path(__file__).resolve().parents[3]
REF = Path(os.environ.get("BISQUIT_REFERENCE", "/Users/yolki/IdeaProjects/BisquitSpace"))
BUILD = ROOT / "build/terrain_parity"
SRC = BUILD / "old-src"
GC = REF / "Galacticraft-Legacy/src/main/java"
GS = REF / "GalaxySpace/src/main/java"
AC = REF / "AsmodeusCore-src"
DE = REF / "AsmodeusCore-decompiled"
JDK = Path(os.environ.get("JAVA_HOME_21", "/Users/yolki/Library/Java/JavaVirtualMachines/temurin-21.0.11/Contents/Home"))
provenance = []


def mask(text):
    return re.sub(r'//[^\n]*|/\*[\s\S]*?\*/|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'',
                  lambda m: re.sub(r"[^\n]", " ", m[0]), text)


def method(text, name, occurrence=0):
    clean = mask(text)
    matches = list(re.finditer(r"(?:public|protected|private)\s+(?:static\s+)?(?:final\s+)?(?:[\w<>\[\].]+\s+)?" + name + r"\s*\([^)]*\)\s*\{", clean))
    m = matches[occurrence]
    start, pos, depth = m.start(), m.end(), 1
    while depth:
        depth += (clean[pos] == "{") - (clean[pos] == "}")
        pos += 1
    return text[start:pos]


def read(path):
    text = path.read_text()
    digest = hashlib.sha256(path.read_bytes()).hexdigest()
    if path.parent == BUILD / 'vanilla-1.12.2':
        expected = json.loads((Path(__file__).parent / 'vanilla-sha256.json').read_text())[path.name]
        if digest != expected:
            raise ValueError(f'1.12.2 source checksum mismatch: {path.name}')
    provenance.append({"source": str(path), "sha256": digest})
    return text


def write(name, text):
    path = SRC / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text)


def find(root, name):
    files = list(root.rglob(name + ".java"))
    assert len(files) == 1, (name, files)
    return files[0]


def flat(name, fields, methods, source, imports=""):
    text = read(source)
    write(name + ".java", COMMON + imports + "\npublic class " + name + " {\n" + fields + "\n" +
          "\n".join(method(text, m) for m in methods) + "\n}\n")


COMMON = """import java.util.*;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.*;
import net.minecraft.world.gen.*;
import micdoodle8.mods.galacticraft.core.perlin.generator.*;
import asmodeuscore.core.utils.worldengine.perlinnoise.PerlinNoise;
"""


def prepare():
    shutil.rmtree(SRC, ignore_errors=True)
    SRC.mkdir(parents=True)
    for path in (GC / "micdoodle8/mods/galacticraft/core/perlin").rglob("*.java"):
        write(str(path.relative_to(GC)), read(path))
    write('EnumCraterSize.java', re.sub(r'^package .*;', '', read(find(GC,'EnumCraterSize')), flags=re.M))
    for path in (DE / "asmodeuscore/core/utils/worldengine/perlinnoise").glob("*.java"):
        if path.stem not in ("GenNoiseTemplate", "PerlinNoise", "WhiteNoise"):
            continue
        text = read(path)
        # CFR loses the narrowing cast in this delegating constructor. No arithmetic changes.
        text = text.replace("scl_xz, sum, 3);", "scl_xz, sum, (byte)3);")
        write(str(path.relative_to(DE)), text)
    cache = BUILD / "vanilla-1.12.2"
    cache.mkdir(exist_ok=True)
    for name in ("NoiseGenerator", "NoiseGeneratorImproved", "NoiseGeneratorOctaves", "NoiseGeneratorSimplex", "NoiseGeneratorPerlin"):
        path = cache / (name + ".java")
        if not path.exists():
            url = "https://raw.githubusercontent.com/KealJones/mc-1.12.2-source_files/master/src/minecraft/net/minecraft/world/gen/" + name + ".java"
            urllib.request.urlretrieve(url, path)
        write("net/minecraft/world/gen/" + path.name, read(path))
    for path in (Path(__file__).parent / "stubs").rglob("*.java"):
        write(str(path.relative_to(Path(__file__).parent / "stubs")), path.read_text())
    build_engine()
    build_surface()
    build_asteroids()
    build_metadata()
    shutil.copy(Path(__file__).parent / "OldMain.java", SRC)
    (BUILD / "old-provenance.json").write_text(json.dumps(provenance, indent=2) + "\n")
    classes = BUILD / "old-classes"
    classes.mkdir(exist_ok=True)
    argfile = BUILD / "javac.args"
    argfile.write_text("\n".join(str(p) for p in SRC.rglob("*.java")))
    subprocess.run([str(JDK / "bin/javac"), "-d", str(classes), "@" + str(argfile)], check=True)


def build_engine():
    path = DE / "asmodeuscore/core/utils/worldengine/WE_Biome.java"
    text = read(path)
    fields = "\n".join(line for line in text.splitlines() if re.match(r"    public (?:int|double|boolean) ", line))
    flat("WE_Biome", fields + '\npublic static class BiomeProperties extends Biome.BiomeProperties {public BiomeProperties(String name){super(name);}}\npublic String name; public WE_Biome(Biome.BiomeProperties p, int[] c) { name=p.biomeName; }',
         ["setAbsoluteValue", "setBiomeMap", "addBiomeToGeneration", "getBiomeAt", "getBiggestInterpolationQuality"], path)
    write("WE_ChunkProvider.java", COMMON + """public class WE_ChunkProvider {
        public World world; public Random rand = new Random(0);
        public List<WE_Biome> biomesList = new ArrayList<>(); public WE_Biome standardBiomeOnMap;
        public double biomemapPersistence=1, biomemapScaleX=1, biomemapScaleY=1;
        public int biomemapNumberOfOctaves=1;
    }""")
    flat("WE_TerrainGenerator", "", ["interpolatedBlock"],
         DE / "asmodeuscore/core/utils/worldengine/standardcustomgen/WE_TerrainGenerator.java")
    crater_source = AC / 'asmodeuscore/core/astronomy/dimension/world/worldengine/WE_ChunkProviderSpace.java'
    flat('WE_ChunkProviderSpace', '''private final Gradient noiseGen5; private Random rand; public int CRATER_PROB;
        public WE_ChunkProviderSpace(long seed,int probability) {this.rand=new Random(seed);this.CRATER_PROB=probability;
        this.noiseGen5 = new Gradient(this.rand.nextLong(), 1, 0.25F);}
        ''', ['createCraters','makeCrater','randFromPoint'], crater_source)
    base = read(AC / "asmodeuscore/core/astronomy/dimension/world/worldengine/biome/WE_BaseBiome.java")
    constructors = []
    for i in range(2):
        c = method(base, "WE_BaseBiome", i)
        if i == 1:
            c = c[:c.index("//-//")] + "}"
        constructors.append(c)
    write("WE_BaseBiome.java", COMMON + "public class WE_BaseBiome extends WE_Biome { static int[] colors={0,0,0};\n" +
          "\n".join(constructors) + "\n" + method(base, "setSize") + "\n}")
    config = []
    manifest = json.loads((ROOT / "tools/manifest/parity_worldgen.json").read_text())
    for body in manifest["bodies"]:
        provider = body["old_provider"]
        if not provider.startswith("WorldProvider"):
            continue
        source = read(find(GS, provider))
        settings = re.sub(r"//[^\n]*|/\*[\s\S]*?\*/", "", method(source, "genSettings"))
        calls = re.findall(r"WE_Biome\.setBiomeMap\([^;]+;|WE_Biome\.addBiomeToGeneration\(cp, new [\w_]+\([^;{]+", settings)
        emitted = []
        for call in calls:
            if "setBiomeMap" in call:
                emitted.append(call)
                continue
            name = re.search(r"new (\w+)", call)[1]
            if name != "WE_BaseBiome":
                bsource = read(find(GS, name))
                # Constructors retain their exact parameter expressions and terrain assignments.
                c = method(bsource, name)
                lines = c.splitlines()
                keep = [lines[0]]
                for line in lines[1:]:
                    if re.search(r"super\(|biome(?:Abs|MinValueOnMap|MaxValueOnMap|Persistence|NumberOfOctaves|ScaleX|ScaleY|SurfaceHeight|InterpolateQuality)\s*=|setAbsoluteValue\(\)", line):
                        keep.append(line)
                if not keep[0].rstrip().endswith("{"):
                    keep.insert(1, "{")
                keep.append("}")
                write(name + ".java", COMMON + "public class " + name + " extends WE_Biome { static int grasscolor=0;\n" + "\n".join(keep) + "\n}")
            call = call.rstrip()
            if call.endswith(")") and not call.endswith("));"):
                if call.endswith("))") or call.endswith("setAbsoluteValue())"):
                    call += ";"
                else:
                    call += ");"
            emitted.append(call)
        config.append('case "' + body["body"] + '": {\n' + "\n".join(emitted) + "\nbreak; }")
    write("EngineConfig.java", COMMON + """public class EngineConfig {
        static WE_ChunkProvider make(String body, long seed) {
        WE_ChunkProvider cp=new WE_ChunkProvider(); cp.world=new World(seed);
        WE_BiomeLayer layer=null, layerIce=null;
        WE_TerrainGenerator terrainGenerator=new WE_TerrainGenerator();
        switch(body) {""" + "\n".join(config) + "} return cp; }}")


def build_surface():
    moon = find(GC, "ChunkProviderMoon")
    m = read(moon)
    fields = '\n'.join(line for line in m.splitlines() if re.match(r"    private (?:final (?:Random|GradientNoise|World)|static final int) ", line))
    flat("ChunkProviderMoon", fields + '\npublic static final IBlockState BLOCK_LOWER=Blocks.STONE.getDefaultState();',
         ["ChunkProviderMoon", "setBlocksInChunk", "createCraters", "makeCrater", "randFromPoint"], moon)
    venus = find(GC, "ChunkProviderVenus")
    v = read(venus)
    fields = '\n'.join(line for line in v.splitlines() if re.match(r"    private (?:final )?(?:Random|NoiseGenerator\w+|GradientNoise|World|WorldType|double\[\]|float\[\]|Biome\[\]) ", line))
    flat("ChunkProviderVenus", fields + '\npublic static final IBlockState BLOCK_FILL=Blocks.STONE.getDefaultState();',
         ["ChunkProviderVenus", "setBlocksInChunk", "createLandPerBiome"], venus)
    lakes = AC / "asmodeuscore/core/astronomy/dimension/world/gen/ChunkProviderSpaceLakes.java"
    s = read(lakes)
    # Only shape methods and their state survive. Decoration/structure APIs are absent.
    fields = s[s.index('public enum GenType'):s.index('protected Random rand;')]
    fields += '''
        protected Random rand; protected World worldObj;
        private NoiseGeneratorOctaves noiseGen4,noiseGen5,noiseGen6,mobSpawnerNoise,field_147431_j,field_147432_k,field_147429_l;
        private NoiseGeneratorPerlin field_147430_m;
        private double[] stoneNoise,terrainCalcs,field_147426_g,field_147427_d,field_147428_e,field_147425_f;
        private float[] parabolicField;
        private Biome[] biomesForGeneration=Biome.biomes;
        private final Gradient noiseGen8,gcnoiseGen1,gcnoiseGen2,gcnoiseGen3,gcnoiseGen4,gcnoiseGen5,gcnoiseGen6,gcnoiseGen7;
        static List<GenBlocks> genBlocks=List.of();
        protected Biome[] getBiomesForGeneration(){return Biome.biomes;}
        protected boolean enableBiomeGenBaseBlock(){return false;}
        protected IBlockState getStoneBlock(){return Blocks.STONE.getDefaultState();}
        protected IBlockState getWaterBlock(){return Blocks.WATER.getDefaultState();}
        public void getCraterAdditions(ChunkPrimer p,int x,int y,int z){}
        public double getHeightModifier(){return 0;} public double getSmallFeatureHeightModifier(){return 0;}
        public double getMountainHeightModifier(){return 0;} public double getValleyHeightModifier(){return 0;}
        public int getCraterProbability(){return 0;} public int getWaterLevel(){return 0;}
        public boolean canGenerateWaterBlock(){return false;} protected GenType getGenType(){return GenType.GC;}
    '''
    flat("ChunkProviderSpaceLakes", fields,
         ["ChunkProviderSpaceLakes", "generateTerrain", "makeGCland", "makeLandPerBiome2", "lerp", "fade", "clamp", "getTerrainLevel", "createCraters", "makeCrater", "randFromPoint"], lakes)
    write("GenBlocks.java", COMMON + '''public class GenBlocks {
        public Object getWorldProvider(){return null;} public Biome getBiome(){return null;}
        public IBlockState getStoneBlock(){return Blocks.STONE.getDefaultState();}
    }''')
    bodies = json.loads((ROOT / "tools/manifest/parity_worldgen.json").read_text())["bodies"]
    for body in bodies:
        name = body["old_provider"]
        if not (name.startswith("ChunkProvider") and ';' not in name and name not in ("ChunkProviderMoon", "ChunkProviderVenus", "ChunkProviderAsteroids", "ChunkProviderKuiperBelt")):
            continue
        s = read(find(GS, name))
        names = ["getHeightModifier", "getSmallFeatureHeightModifier", "getMountainHeightModifier", "getValleyHeightModifier", "getWaterLevel", "getGenType", "canGenerateWaterBlock", "getCraterProbability"]
        if re.search(r"int getTerrainLevel\(", s):
            names.append("getTerrainLevel")
        methods = '\n'.join(method(s, n) for n in names)
        write(name + ".java", COMMON + "public class " + name + " extends ChunkProviderSpaceLakes {\n" +
              'public ' + name + '(World w,long seed,boolean f){super(w,seed,f);}\n' + methods + '\n}')
    build_layers()


def build_asteroids():
    for name, root in (("ChunkProviderAsteroids", GC), ("ChunkProviderKuiperBelt", GS)):
        path = find(root, name)
        s = read(path)
        fields = 'private static final int CHUNK_SIZE_Y=256;\n' + '\n'.join(line for line in s.splitlines() if re.search(r"(?:MIN|MAX)_ASTEROID_(?:Y|RADIUS)\s*=|ASTEROID_CHANCE\s*=", line))
        start = s.index('this.asteroidDensity =')
        end = s.index(';', s.index('this.asteroidDensity.amplitude', start)) + 1
        init = s[start:end]
        gen = method(s, "generateTerrain")
        gate = re.search(r"if \(this.randFromPointPos[\s\S]*?int size = [^;]+;", gen)[0]
        # The original center-selection block, executed once per owning chunk rather than 36 overlapping chunks.
        write(name + '.java', COMMON + 'import micdoodle8.mods.galacticraft.core.perlin.NoiseModule;\npublic class ' + name + ' {\n' + fields + '''
            private Random rand; private NoiseModule asteroidDensity;
            public ''' + name + '''(long seed) {rand=new Random(seed);
            ''' + init + ''' }
            public List<int[]> centers(int cx,int cz) {
                List<int[]> result=new ArrayList<>(); Random random=new Random();
                final int asteroidChance=ASTEROID_CHANCE,rangeY=MAX_ASTEROID_Y-MIN_ASTEROID_Y,rangeSize=MAX_ASTEROID_RADIUS-MIN_ASTEROID_RADIUS;
                for(int x=cx*16;x<cx*16+16;x+=2) for(int z=cz*16;z<cz*16+16;z+=2) {
                ''' + gate + '''
                result.add(new int[]{x,z,size,y}); } } return result;
            }
            ''' + method(s, 'randFromPointPos') + '\n}')


def build_layers():
    cache = BUILD / 'vanilla-1.12.2'
    for name in ('GenLayer', 'GenLayerZoom', 'GenLayerVoronoiZoom'):
        path = cache / (name + '.java')
        if not path.exists():
            urllib.request.urlretrieve('https://raw.githubusercontent.com/KealJones/mc-1.12.2-source_files/master/src/minecraft/net/minecraft/world/gen/layer/' + path.name, path)
        s = read(path)
        if name == 'GenLayer':
            fields = 'protected long baseSeed,worldGenSeed,chunkSeed; protected GenLayer parent; public int[] getInts(int x,int z,int w,int h){throw new UnsupportedOperationException();}'
            flat(name, fields, ['GenLayer','initWorldGenSeed','initChunkSeed','nextInt','selectRandom','selectModeOrRandom'], path)
        else:
            s = re.sub(r'^package .*;|^import .*;', '', s, flags=re.M)
            write(name + '.java', COMMON + s)
    for name, root in [('GenLayerVenusBiomes', GC), ('GenLayerIoBiomes', GS), ('GenLayerPlutoBiomes', GS), ('GenLayerMirandaBiomes', GS)]:
        s = read(find(root, name))
        write(name + '.java', COMMON + 'public class ' + name + ' extends GenLayer { private Biome[] biomes=Biome.biomes;\n' +
              'public ' + name + '(long seed){super(seed);}\n' + method(s, 'getInts') + '\n}')


def build_metadata():
    ac = read(AC / 'asmodeuscore/core/astronomy/dimension/world/gen/ACBiome.java')
    values = {m[1]: (m[2], m[3]) for m in re.finditer(r'public static Biome (\w+) = [^\n]+?setBaseHeight\(([^)]+)\).setHeightVariation\(([^)]+)\)', ac)}
    setups, providers, fluids, seas, craters = [], [], [], [], []
    for body in json.loads((ROOT / 'tools/manifest/parity_worldgen.json').read_text())['bodies'][:22]:
        name, provider = body['body'], body['old_provider']
        if name in ('asteroids', 'kuiper_belt'):
            continue
        path = find(GS if provider != 'ChunkProviderMoon' and provider != 'ChunkProviderVenus' else GC, provider)
        s = read(path)
        if provider.startswith('WorldProvider'):
            settings = re.sub(r'//[^\n]*|/\*[\s\S]*?\*/', '', method(s,'genSettings'))
            sea = re.search(r'terrainGenerator.worldSeaGen\s*=\s*(true|false)',settings)
            sea = sea is None or sea[1] == 'true'
            y = re.search(r'terrainGenerator.worldSeaGenMaxY\s*=\s*(\d+)',settings)
            y = int(y[1]) if y else 63
            block = re.search(r'terrainGenerator.worldSeaGenBlock\s*=\s*([^;]+)',settings)
            fluid = sea and block is not None and ('WATER' in block[1] or 'LAVA' in block[1])
            fluids.append(f'case "{name}": return {str(fluid).lower()} && height < {y};')
            seas.append(f'case "{name}": return {y if sea else -1};')
            crater = re.search(r'\.CRATER_PROB\s*=\s*(\d+)',settings)
            craters.append(f'case "{name}": return {crater[1] if crater else 0};')
            continue
        providers.append(f'case "{name}": return "{provider}";')
        if name == 'venus':
            v = read(find(GC, 'BiomeVenus'))
            heights = re.findall(r'baseHeight\(([^)]+)\).heightVariation\(([^)]+)\)',v)[:3]
        elif name == 'moon':
            heights = [('0.1F','0.2F')]
        else:
            biome_method = method(s, 'getBiomesForGeneration')
            refs = re.findall(r'ACBiome\.(\w+)',biome_method)
            registration = read(GS / 'galaxyspace/systems/SolarSystem/SolarSystemBodies.java')
            registered = next((line for line in registration.splitlines() if 'setProviderData' in line and provider.replace('ChunkProvider','WorldProvider') + '.class' in line), '')
            registered_refs = re.findall(r'ACBiome\.(\w+)',registered)
            if registered_refs:
                refs = registered_refs
            if not refs:
                biome_provider = read(find(GS, provider.replace('ChunkProvider','BiomeProvider')))
                refs = list(dict.fromkeys(re.findall(r'ACBiome\.(\w+)',biome_provider)))
            assert refs, f'No old biome height source for {name}'
            heights = [values[b] for b in refs]
        setups.append(f'case "{name}": Biome.biomes=new Biome[]{{' + ','.join(f'new Biome({i},{h},{v})' for i,(h,v) in enumerate(heights)) + '}; break;')
        fluid = 'canGenerateWaterBlock' in s and 'return true;' in method(s,'canGenerateWaterBlock')
        y = re.search(r'return (\d+)',method(s,'getWaterLevel'))[1] if 'getWaterLevel' in s else '63'
        fluids.append(f'case "{name}": return {str(fluid).lower()} && height < {int(y)-1};')
    write('BodyMetadata.java', COMMON + 'public class BodyMetadata { static void setup(String body){switch(body){' + ''.join(setups) + '}}\nstatic String provider(String body){switch(body){' + ''.join(providers) + 'default: throw new IllegalArgumentException(body);}}\nstatic boolean fluid(String body,int height){switch(body){' + ''.join(fluids) + 'default:return false;}}\nstatic int sea(String body){switch(body){' + ''.join(seas) + 'default:return -1;}}\nstatic int craters(String body){switch(body){' + ''.join(craters) + 'default:return 0;}}}')


if __name__ == "__main__":
    prepare()
