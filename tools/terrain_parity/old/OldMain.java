import java.io.*;
import java.nio.file.*;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.util.math.MathHelper;

/** Runs copied old methods. Input columns and normalized biome labels are supplied by compare.py. */
public class OldMain {
    private static final int[][] PLACES={{0,0},{10000,-7000},{-30000,45000}};

    public static void main(String[] args) throws Exception {
        String body=args[0]; long seed=Long.parseLong(args[1]);
        List<String> labels=List.of(args[2].split(","));
        PrintWriter out=new PrintWriter(System.out);
        out.println("body,x,z,height,stone,fluid,biome,radius,center_y");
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

    private static void engine(String body,long seed,WE_ChunkProvider cp,List<String> labels,PrintWriter out) {
        WE_TerrainGenerator generator=new WE_TerrainGenerator();
        int q=WE_Biome.getBiggestInterpolationQuality(cp);
        if(labels.size()!=cp.biomesList.size()) throw new IllegalArgumentException("Biome label count differs for "+body);
        for(int[] place:PLACES) {
            int startX=place[0]-128,startZ=place[1]-128;
            int size=256+q*2;
            WE_Biome[][] region=new WE_Biome[size][size];
            for(int x=0;x<size;x++) for(int z=0;z<size;z++) region[x][z]=WE_Biome.getBiomeAt(cp,startX-q+x,startZ-q+z);
            for(int cx=startX>>4;cx<=(place[0]+127)>>4;cx++) for(int cz=startZ>>4;cz<=(place[1]+127)>>4;cz++) {
                WE_Biome[][] grid=new WE_Biome[16+2*q][16+2*q];
                boolean interpolate=false;
                WE_Biome first=null;
                for(int x=0;x<grid.length;x++) for(int z=0;z<grid.length;z++) {
                    int rx=cx*16-startX+x,rz=cz*16-startZ+z;
                    WE_Biome b=rx>=0&&rx<size&&rz>=0&&rz<size?region[rx][rz]:WE_Biome.getBiomeAt(cp,cx*16-q+x,cz*16-q+z);
                    grid[x][z]=b;
                    if(first==null) first=b; else if(first.id!=b.id) interpolate=true;
                }
                for(int x=0;x<16;x+=4) for(int z=0;z<16;z+=4) {
                    int bx=cx*16+x,bz=cz*16+z;
                    if(bx<startX||bx>=startX+256||bz<startZ||bz>=startZ+256) continue;
                    int stone=Math.max(1,Math.min(255,MathHelper.floor(generator.interpolatedBlock(seed,cx*16,cz*16,x,z,grid,interpolate,q))));
                    out.printf("%s,%d,%d,%d,%d,%s,%s,,%n",body,bx,bz,stone,stone,BodyMetadata.fluid(body,stone),labels.get(grid[x+q][z+q].id-1));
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
        Method fill;
        if(body.equals("venus")||body.equals("moon")) {
            fill=instance.getClass().getDeclaredMethod("setBlocksInChunk",int.class,int.class,ChunkPrimer.class);
            fill.setAccessible(true);
        } else fill=instance.getClass().getMethod("generateTerrain",int.class,int.class,ChunkPrimer.class);
        for(int[] place:PLACES) for(int cx=(place[0]-128)>>4;cx<=(place[0]+127)>>4;cx++) for(int cz=(place[1]-128)>>4;cz<=(place[1]+127)>>4;cz++) {
            ChunkPrimer primer=new ChunkPrimer(); fill.invoke(instance,cx,cz,primer);
            for(int x=0;x<16;x+=4) for(int z=0;z<16;z+=4) {
                int bx=cx*16+x,bz=cz*16+z;
                if(bx<place[0]-128||bx>=place[0]+128||bz<place[1]-128||bz>=place[1]+128) continue;
                int stone=primer.height(x,z);
                out.printf("%s,%d,%d,%d,%d,%s,%s,,%n",body,bx,bz,stone,stone,BodyMetadata.fluid(body,stone),labels.get(world.layout.at(bx,bz,false)));
            }
        }
    }
}
