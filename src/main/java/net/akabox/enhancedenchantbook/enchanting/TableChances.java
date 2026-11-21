package net.akabox.enhancedenchantbook.enchanting;

/** Preview and result use the same seed-keyed rolls; reinserting cannot shop for a better chance. */
public final class TableChances {
    private TableChances() {}
    public static double roll(int seed,int button,int salt) {
        long mixed=((long)seed<<32)^((long)button*0x9E3779B97F4A7C15L)^salt;
        mixed=(mixed^(mixed>>>30))*0xBF58476D1CE4E5B9L;
        mixed=(mixed^(mixed>>>27))*0x94D049BB133111EBL;
        mixed^=mixed>>>31;
        return (mixed>>>11)*0x1.0p-53;
    }
    public static boolean allowed(int seed,int button,int salt,double chance) {
        return chance>0 && (chance>=1 || roll(seed,button,salt)<chance);
    }
    public static int customLevel(int seed,int button,int key,int offered) {
        return net.akabox.enhancedenchantbook.loot.RewardBooks.level(offered,.25,new java.util.Random(((long)seed<<32)^button^key));
    }
}
