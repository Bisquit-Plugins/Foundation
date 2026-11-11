package net.minecraft.world;
import net.minecraft.world.biome.Biome;
import net.minecraft.util.math.BlockPos;
public final class World {
    public interface Layout { int at(int x,int z,boolean generation); }
    public final Object provider=null;
    private final long seed;
    public Layout layout=(x,z,g)->0;
    public World(long seed){this.seed=seed;}
    public long getSeed(){return seed;}
    public Biome getBiome(BlockPos p){return Biome.biomes[layout.at(p.x(),p.z(),false)];}
    public World getBiomeProvider(){return this;}
    public World getWorldInfo(){return this;}
    public WorldType getTerrainType(){return WorldType.DEFAULT;}
    public Biome[] getBiomes(Biome[] reuse,int x,int z,int w,int h){return region(x,z,w,h,false);}
    public Biome[] getBiomesForGeneration(Biome[] reuse,int x,int z,int w,int h){return region(x,z,w,h,true);}
    private Biome[] region(int x,int z,int w,int h,boolean g){Biome[] a=new Biome[w*h]; for(int i=0;i<a.length;i++) a[i]=Biome.biomes[layout.at(x+i%w,z+i/w,g)]; return a;}
}
