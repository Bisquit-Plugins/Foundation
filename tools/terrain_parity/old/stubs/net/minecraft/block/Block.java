package net.minecraft.block;
import net.minecraft.block.state.IBlockState;
public final class Block {
    private final IBlockState state;
    public Block(boolean fluid) { state = new IBlockState(this, fluid); }
    public IBlockState getDefaultState() { return state; }
}
