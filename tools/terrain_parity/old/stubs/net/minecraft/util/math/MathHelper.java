package net.minecraft.util.math;
public final class MathHelper {
    private static final float[] SIN=new float[65536];
    static { for(int i=0;i<65536;i++) SIN[i]=(float)Math.sin(i*Math.PI*2/65536); }
    public static float sin(float x){return SIN[(int)(x*10430.378F)&65535];}
    public static float cos(float x){return SIN[(int)(x*10430.378F+16384F)&65535];}
    public static int floor(double x){int i=(int)x;return x<i?i-1:i;}
    public static int floor(float x){int i=(int)x;return x<i?i-1:i;}
    public static long lfloor(double x){long i=(long)x;return x<i?i-1:i;}
    public static float sqrt(float x){return (float)Math.sqrt(x);}
    public static double clampedLerp(double a,double b,double t){return t<0?a:t>1?b:a+(b-a)*t;}
}
