package net.minecraft.block.state;
public final class IBlockState {
    private final net.minecraft.block.Block block;
    public final boolean fluid;
    public IBlockState(net.minecraft.block.Block block, boolean fluid) { this.block=block; this.fluid = fluid; }
    public net.minecraft.block.Block getBlock(){return block;}
    public Material getMaterial(){return new Material(fluid);}
    public record Material(boolean liquid) { public boolean isLiquid(){return liquid;} }
}
