package net.minecraft.world.biome;
public class Biome {
    public static Biome[] biomes;
    public final int id;
    private final float height, variation;
    public Biome(int id,float height,float variation) { this.id=id; this.height=height; this.variation=variation; }
    public float getBaseHeight() { return height; }
    public float getHeightVariation() { return variation; }
    public static int getIdForBiome(Biome biome) { return biome.id; }
    public static class BiomeProperties { public final String biomeName; public BiomeProperties(String name) { biomeName=name; } }
}
