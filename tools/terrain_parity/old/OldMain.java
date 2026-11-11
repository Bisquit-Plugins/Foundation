import java.io.*;
import java.nio.file.*;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.init.Blocks;
import net.minecraft.block.state.IBlockState;

/** Runs copied old methods. Input columns and normalized biome labels are supplied by compare.py. */
public class OldMain {
    private static int[][] places={{0,0},{10000,-7000},{-30000,45000}};
    private static int radius=128,step=4;
    private static Set<Long> requested;
    private static boolean bare;

    public static void main(String[] args) throws Exception {
        String body=args[0]; long seed=Long.parseLong(args[1]);
        bare=args.length>3 && args[3].equals("--bare");
        if(args.length>3 && !bare) {
            requested=new HashSet<>(); Set<Long> chunks=new LinkedHashSet<>();
            for(String line:Files.readAllLines(Path.of(args[3]))) {
                if(!line.matches("-?\\d+[, ]+-?\\d+")) continue;
                String[] pair=line.split("[, ]+"); int x=Integer.parseInt(pair[0]),z=Integer.parseInt(pair[1]);
                requested.add(key(x,z)); chunks.add(key(x>>4,z>>4));
            }
            places=chunks.stream().map(k->new int[]{(int)(long)k*16+8,(int)(k>>32)*16+8}).toArray(int[][]::new);
            radius=8;step=1;
        }
        List<String> labels=List.of(args[2].split(","));
        PrintWriter out=new PrintWriter(System.out);
        out.println("body,x,z,height,stone,fluid,biome,radius,center_y,raw_height");
        if(body.equals("asteroids") || body.equals("kuiper_belt")) {
            String provider=body.equals("asteroids")?"ChunkProviderAsteroids":"ChunkProviderKuiperBelt";
            Object instance=Class.forName(provider).getConstructor(long.class).newInstance(seed);
            Method centers=instance.getClass().getMethod("centers",int.class,int.class);
            for(int cx=-32;cx<32;cx++) for(int cz=-32;cz<32;cz++) {
                @SuppressWarnings("unchecked") List<int[]> found=(List<int[]>)centers.invoke(instance,cx,cz);
                out.printf("%s,%d,%d,%d,,,chunk,,%n",body,cx*16,cz*16,found.size());
                for(int[] c:found) out.printf("%s,%d,%d,,,,center,%d,%d%n",body,c[0],c[1],c[2],c[3]);
            }
        } else {
            WE_ChunkProvider cp=EngineConfig.make(body,seed);
            if(!cp.biomesList.isEmpty()) engine(body,seed,cp,labels,out);
            else surface(body,seed,labels,out);
        }
        out.flush();
    }

    private static long key(int x,int z){return (x&0xffffffffL)|((long)z<<32);}
    private static boolean wanted(int x,int z){return requested==null || requested.contains(key(x,z));}

    private static void engine(String body,long seed,WE_ChunkProvider cp,List<String> labels,PrintWriter out) {
        WE_TerrainGenerator generator=new WE_TerrainGenerator();
        int q=WE_Biome.getBiggestInterpolationQuality(cp);
        WE_ChunkProviderSpace craters=new WE_ChunkProviderSpace(seed,BodyMetadata.craters(body));
        if(labels.size()!=cp.biomesList.size()) throw new IllegalArgumentException("Biome label count differs for "+body);
        for(int[] place:places) {
            int startX=place[0]-radius,startZ=place[1]-radius;
            int size=radius*2+q*2;
            WE_Biome[][] region=new WE_Biome[size][size];
            for(int x=0;x<size;x++) for(int z=0;z<size;z++) region[x][z]=WE_Biome.getBiomeAt(cp,startX-q+x,startZ-q+z);
            for(int cx=startX>>4;cx<=(place[0]+radius-1)>>4;cx++) for(int cz=startZ>>4;cz<=(place[1]+radius-1)>>4;cz++) {
                WE_Biome[][] grid=new WE_Biome[16+2*q][16+2*q];
                boolean interpolate=false;
                WE_Biome first=null;
                for(int x=0;x<grid.length;x++) for(int z=0;z<grid.length;z++) {
                    int rx=cx*16-startX+x,rz=cz*16-startZ+z;
                    WE_Biome b=rx>=0&&rx<size&&rz>=0&&rz<size?region[rx][rz]:WE_Biome.getBiomeAt(cp,cx*16-q+x,cz*16-q+z);
                    grid[x][z]=b;
                    if(first==null) first=b; else if(first.id!=b.id) interpolate=true;
                }
                int[][] raw=new int[16][16];
                ChunkPrimer primer=new ChunkPrimer();
                for(int x=0;x<16;x+=step) for(int z=0;z<16;z+=step) {
                    raw[x][z]=Math.max(1,Math.min(255,MathHelper.floor(generator.interpolatedBlock(seed,cx*16,cz*16,x,z,grid,interpolate,q))));
                    for(int y=0;y<256;y++) {
                        if(y<=raw[x][z]) primer.setBlockState(x,y,z,Blocks.STONE.getDefaultState());
                        else if(y<=BodyMetadata.sea(body)) primer.setBlockState(x,y,z,BodyMetadata.fluid(body,-1000)?Blocks.WATER.getDefaultState():Blocks.ICE.getDefaultState());
                    }
                }
                if(!bare && craters.CRATER_PROB>0) craters.createCraters(cx,cz,primer);
                for(int x=0;x<16;x+=step) for(int z=0;z<16;z+=step) {
                    int bx=cx*16+x,bz=cz*16+z;
                    if(bx<startX||bx>=startX+radius*2||bz<startZ||bz>=startZ+radius*2||!wanted(bx,bz)) continue;
                    int stone=primer.stoneHeight(x,z);
                    out.printf("%s,%d,%d,%d,%d,%s,%s,,,%d%n",body,bx,bz,primer.height(x,z),stone,primer.topFluid(x,z),labels.get(grid[x+q][z+q].id-1),raw[x][z]);
                }
            }
        }
    }

    private static void surface(String body,long seed,List<String> labels,PrintWriter out) throws Exception {
        BodyMetadata.setup(body);
        World world=new World(seed);
        int zooms=body.equals("miranda")||body.equals("pluto")?5:4;
        String layerName=switch(body){case "venus"->"GenLayerVenusBiomes";case "io"->"GenLayerIoBiomes";case "pluto"->"GenLayerPlutoBiomes";case "miranda"->"GenLayerMirandaBiomes";default->null;};
        if(layerName!=null) {
            GenLayer layer=(GenLayer)Class.forName(layerName).getConstructor(long.class).newInstance(seed);
            for(int i=0;i<zooms;i++) layer=new GenLayerZoom(1000L+i,layer);
            GenLayer unzoomed=layer;
            GenLayer voronoi=new GenLayerVoronoiZoom(10L,layer);
            unzoomed.initWorldGenSeed(seed); voronoi.initWorldGenSeed(seed);
            world.layout=(x,z,g)->(g?unzoomed:voronoi).getInts(x,z,1,1)[0];
        }
        String provider=BodyMetadata.provider(body);
        Object instance=Class.forName(provider).getConstructor(World.class,long.class,boolean.class).newInstance(world,seed,false);
        Method crater=null;
        if(body.equals("moon")) {
            crater=instance.getClass().getDeclaredMethod("createCraters",int.class,int.class,ChunkPrimer.class);
            crater.setAccessible(true);
        } else if(instance instanceof ChunkProviderSpaceLakes lakes && lakes.getCraterProbability()>0) {
            crater=instance.getClass().getMethod("createCraters",int.class,int.class,ChunkPrimer.class);
        }
        Method fill;
        if(body.equals("venus")||body.equals("moon")) {
            fill=instance.getClass().getDeclaredMethod("setBlocksInChunk",int.class,int.class,ChunkPrimer.class);
            fill.setAccessible(true);
        } else fill=instance.getClass().getMethod("generateTerrain",int.class,int.class,ChunkPrimer.class);
        for(int[] place:places) for(int cx=(place[0]-radius)>>4;cx<=(place[0]+radius-1)>>4;cx++) for(int cz=(place[1]-radius)>>4;cz<=(place[1]+radius-1)>>4;cz++) {
            ChunkPrimer primer=new ChunkPrimer(); fill.invoke(instance,cx,cz,primer);
            int[][] raw=new int[16][16];
            for(int x=0;x<16;x+=step) for(int z=0;z<16;z+=step) raw[x][z]=primer.stoneHeight(x,z);
            if(!bare && crater!=null) crater.invoke(instance,cx,cz,primer);
            for(int x=0;x<16;x+=step) for(int z=0;z<16;z+=step) {
                int bx=cx*16+x,bz=cz*16+z;
                if(bx<place[0]-radius||bx>=place[0]+radius||bz<place[1]-radius||bz>=place[1]+radius||!wanted(bx,bz)) continue;
                int stone=primer.stoneHeight(x,z);
                out.printf("%s,%d,%d,%d,%d,%s,%s,,,%d%n",body,bx,bz,primer.height(x,z),stone,primer.topFluid(x,z),labels.get(world.layout.at(bx,bz,false)),raw[x][z]);
            }
        }
    }
}
