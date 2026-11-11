package net.minecraft.world.chunk;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
public final class ChunkPrimer {
    private final IBlockState[] states=new IBlockState[65536];
    public void setBlockState(int x,int y,int z,IBlockState state) { states[(x*16+z)*256+y]=state; }
    public IBlockState getBlockState(int x,int y,int z) { IBlockState s=states[(x*16+z)*256+y]; return s==null ? Blocks.AIR.getDefaultState() : s; }
    public int height(int x,int z) { for(int y=255;y>=0;y--) if(getBlockState(x,y,z)!=Blocks.AIR.getDefaultState() && !getBlockState(x,y,z).fluid) return y; return -1; }
    public int stoneHeight(int x,int z) { for(int y=255;y>=0;y--) if(getBlockState(x,y,z)==Blocks.STONE.getDefaultState()) return y; return -1; }
    public boolean topFluid(int x,int z) { for(int y=255;y>=0;y--) if(getBlockState(x,y,z)!=Blocks.AIR.getDefaultState()) return getBlockState(x,y,z).fluid; return false; }
}
