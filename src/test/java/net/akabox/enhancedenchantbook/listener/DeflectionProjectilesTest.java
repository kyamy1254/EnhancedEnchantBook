package net.akabox.enhancedenchantbook.listener;

import org.bukkit.Color;
import org.bukkit.entity.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class DeflectionProjectilesTest {

    @Test
    void classifiesSpectralArrow() {
        SpectralArrow arrow = OfflineFixtures.proxy(SpectralArrow.class, (name, args) -> null);
        assertEquals(DeflectionProjectiles.DeflectedType.SPECTRAL_ARROW, DeflectionProjectiles.classify(arrow));
    }

    @Test
    void classifiesTippedArrowWithBasePotion() {
        Arrow arrow = OfflineFixtures.proxy(Arrow.class, (name, args) -> {
            if (name.equals("getBasePotionType")) return PotionType.POISON;
            if (name.equals("getCustomEffects")) return List.of();
            return null;
        });
        assertEquals(DeflectionProjectiles.DeflectedType.TIPPED_ARROW, DeflectionProjectiles.classify(arrow));
    }

    @Test
    void classifiesTippedArrowWithCustomEffect() throws Exception {
        PotionEffect effect = OfflineFixtures.allocate(PotionEffect.class);
        Arrow arrow = OfflineFixtures.proxy(Arrow.class, (name, args) -> {
            if (name.equals("getBasePotionType")) return null;
            if (name.equals("getCustomEffects")) return List.of(effect);
            return null;
        });
        assertEquals(DeflectionProjectiles.DeflectedType.TIPPED_ARROW, DeflectionProjectiles.classify(arrow));
    }

    @Test
    void classifiesTippedArrowWithColor() {
        Arrow arrow = OfflineFixtures.proxy(Arrow.class, (name, args) -> {
            if (name.equals("getBasePotionType")) return null;
            if (name.equals("getCustomEffects")) return List.of();
            if (name.equals("getColor")) return Color.RED;
            return null;
        });
        assertEquals(DeflectionProjectiles.DeflectedType.TIPPED_ARROW, DeflectionProjectiles.classify(arrow));
    }

    @Test
    void classifiesRegularArrowWithoutEffects() {
        Arrow arrow = OfflineFixtures.proxy(Arrow.class, (name, args) -> {
            if (name.equals("getBasePotionType")) return null;
            if (name.equals("getCustomEffects")) return List.of();
            if (name.equals("getColor")) return null;
            return null;
        });
        assertEquals(DeflectionProjectiles.DeflectedType.REGULAR_ARROW, DeflectionProjectiles.classify(arrow));
    }

    @Test
    void classifiesTrident() {
        Trident trident = OfflineFixtures.proxy(Trident.class, (name, args) -> null);
        assertEquals(DeflectionProjectiles.DeflectedType.TRIDENT, DeflectionProjectiles.classify(trident));
    }

    @Test
    void classifiesFireballs() {
        LargeFireball large = OfflineFixtures.proxy(LargeFireball.class, (name, args) -> null);
        assertEquals(DeflectionProjectiles.DeflectedType.LARGE_FIREBALL, DeflectionProjectiles.classify(large));

        SmallFireball small = OfflineFixtures.proxy(SmallFireball.class, (name, args) -> null);
        assertEquals(DeflectionProjectiles.DeflectedType.SMALL_FIREBALL, DeflectionProjectiles.classify(small));

        WitherSkull skull = OfflineFixtures.proxy(WitherSkull.class, (name, args) -> null);
        assertEquals(DeflectionProjectiles.DeflectedType.WITHER_SKULL, DeflectionProjectiles.classify(skull));

        DragonFireball dragon = OfflineFixtures.proxy(DragonFireball.class, (name, args) -> null);
        assertEquals(DeflectionProjectiles.DeflectedType.DRAGON_FIREBALL, DeflectionProjectiles.classify(dragon));
    }

    @Test
    void classifiesWindCharges() {
        BreezeWindCharge breeze = OfflineFixtures.proxy(BreezeWindCharge.class, (name, args) -> null);
        assertEquals(DeflectionProjectiles.DeflectedType.BREEZE_WIND_CHARGE, DeflectionProjectiles.classify(breeze));

        WindCharge wind = OfflineFixtures.proxy(WindCharge.class, (name, args) -> null);
        assertEquals(DeflectionProjectiles.DeflectedType.WIND_CHARGE, DeflectionProjectiles.classify(wind));
    }

    @Test
    void classifiesShulkerBulletSnowballEgg() {
        ShulkerBullet bullet = OfflineFixtures.proxy(ShulkerBullet.class, (name, args) -> null);
        assertEquals(DeflectionProjectiles.DeflectedType.SHULKER_BULLET, DeflectionProjectiles.classify(bullet));

        Snowball snowball = OfflineFixtures.proxy(Snowball.class, (name, args) -> null);
        assertEquals(DeflectionProjectiles.DeflectedType.SNOWBALL, DeflectionProjectiles.classify(snowball));

        Egg egg = OfflineFixtures.proxy(Egg.class, (name, args) -> null);
        assertEquals(DeflectionProjectiles.DeflectedType.EGG, DeflectionProjectiles.classify(egg));
    }

    @Test
    void nullReturnsOther() {
        assertEquals(DeflectionProjectiles.DeflectedType.OTHER, DeflectionProjectiles.classify(null));
    }

    @Test
    @SuppressWarnings("unchecked")
    void classifiesIceBallWhenAvailableOn264Plus() throws Exception {
        Class<?> iceBallClass;
        try {
            iceBallClass = Class.forName("org.bukkit.entity.IceBall");
        } catch (ClassNotFoundException ignored) {
            // Paper 26.1.2〜26.3 では IceBall 未定義のため通常 Projectile が OTHER になることのみ検証
            Projectile generic = OfflineFixtures.proxy(Projectile.class, (name, args) -> null);
            assertEquals(DeflectionProjectiles.DeflectedType.OTHER, DeflectionProjectiles.classify(generic));
            return;
        }
        Projectile iceBall = OfflineFixtures.proxy((Class<Projectile>) iceBallClass, (name, args) -> null);
        assertEquals(DeflectionProjectiles.DeflectedType.ICE_BALL, DeflectionProjectiles.classify(iceBall));
    }
}
