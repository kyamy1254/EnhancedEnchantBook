package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import org.bukkit.Location;
import org.bukkit.entity.*;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.Vector;

/**
 * 偏向 (deflection) で反射する投擲物の種別判定および生成ディスパッチャー
 */
public final class DeflectionProjectiles {
    private DeflectionProjectiles() {}

    public enum DeflectedType {
        SPECTRAL_ARROW,
        TIPPED_ARROW,
        REGULAR_ARROW,
        TRIDENT,
        LARGE_FIREBALL,
        SMALL_FIREBALL,
        WITHER_SKULL,
        DRAGON_FIREBALL,
        WIND_CHARGE,
        BREEZE_WIND_CHARGE,
        SHULKER_BULLET,
        SNOWBALL,
        EGG,
        ICE_BALL,
        OTHER
    }

    /** Minecraft 26.4+ の IceBall クラスを共通JAR互換で動的解決する。 */
    private static final Class<? extends Projectile> ICE_BALL_CLASS = resolveIceBallClass();

    @SuppressWarnings("unchecked")
    private static Class<? extends Projectile> resolveIceBallClass() {
        try {
            Class<?> cls = Class.forName("org.bukkit.entity.IceBall");
            if (Projectile.class.isAssignableFrom(cls)) {
                return (Class<? extends Projectile>) cls;
            }
        } catch (ClassNotFoundException ignored) {
            // 26.1.2〜26.3 では未存在のため null
        }
        return null;
    }

    /**
     * 飛来した投擲物の種類を判定
     */
    public static DeflectedType classify(Projectile projectile) {
        if (projectile == null) return DeflectedType.OTHER;
        if (projectile instanceof SpectralArrow) return DeflectedType.SPECTRAL_ARROW;
        if (projectile instanceof Arrow arrow && (arrow.getBasePotionType() != null || !arrow.getCustomEffects().isEmpty() || arrow.getColor() != null)) {
            return DeflectedType.TIPPED_ARROW;
        }
        if (projectile instanceof Arrow) return DeflectedType.REGULAR_ARROW;
        if (projectile instanceof Trident) return DeflectedType.TRIDENT;
        if (projectile instanceof LargeFireball) return DeflectedType.LARGE_FIREBALL;
        if (projectile instanceof SmallFireball) return DeflectedType.SMALL_FIREBALL;
        if (projectile instanceof WitherSkull) return DeflectedType.WITHER_SKULL;
        if (projectile instanceof DragonFireball) return DeflectedType.DRAGON_FIREBALL;
        if (projectile instanceof BreezeWindCharge) return DeflectedType.BREEZE_WIND_CHARGE;
        if (projectile instanceof WindCharge) return DeflectedType.WIND_CHARGE;
        if (projectile instanceof ShulkerBullet) return DeflectedType.SHULKER_BULLET;
        if (projectile instanceof Snowball) return DeflectedType.SNOWBALL;
        if (projectile instanceof Egg) return DeflectedType.EGG;
        if (isIceBall(projectile)) return DeflectedType.ICE_BALL;
        return DeflectedType.OTHER;
    }

    private static boolean isIceBall(Projectile projectile) {
        if (ICE_BALL_CLASS != null && ICE_BALL_CLASS.isInstance(projectile)) {
            return true;
        }
        EntityType entityType = projectile.getType();
        return entityType != null && "ICE_BALL".equals(entityType.name());
    }

    /**
     * 飛来した投擲物の種類に応じたカウンター投擲物を生成
     */
    public static Projectile spawnCounter(EnhancedEnchantBookPlugin plugin, Player player, Projectile incoming,
                                          Vector dir, double speed, double damageCap, Entity originalShooter) {
        Location spawnLoc = player.getEyeLocation().add(dir.clone().normalize());
        Projectile counter;

        DeflectedType type = classify(incoming);
        switch (type) {
            case SPECTRAL_ARROW -> {
                SpectralArrow arrow = player.getWorld().spawnArrow(spawnLoc, dir, (float) speed, 0.0f, SpectralArrow.class);
                arrow.setShooter(player);
                arrow.setCritical(false);
                arrow.setDamage(2.0);
                arrow.setGravity(true);
                arrow.setPersistent(false);
                arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                counter = arrow;
            }
            case TIPPED_ARROW -> {
                Arrow incomingArrow = (Arrow) incoming;
                Arrow arrow = player.getWorld().spawnArrow(spawnLoc, dir, (float) speed, 0.0f, Arrow.class);
                arrow.setShooter(player);
                arrow.setCritical(false);
                arrow.setDamage(2.0);
                arrow.setBasePotionType(incomingArrow.getBasePotionType());
                for (PotionEffect effect : incomingArrow.getCustomEffects()) {
                    arrow.addCustomEffect(effect, true);
                }
                if (incomingArrow.getColor() != null) {
                    arrow.setColor(incomingArrow.getColor());
                }
                arrow.setGravity(true);
                arrow.setPersistent(false);
                arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                counter = arrow;
            }
            case TRIDENT -> {
                Trident incomingTrident = (Trident) incoming;
                counter = player.getWorld().spawn(spawnLoc, Trident.class, t -> {
                    t.setVelocity(dir.clone().multiply(speed));
                    t.setShooter(player);
                    t.setDamage(incomingTrident.getDamage());
                    t.setItemStack(incomingTrident.getItemStack().clone());
                    t.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                });
            }
            case LARGE_FIREBALL -> {
                LargeFireball incomingFb = (LargeFireball) incoming;
                counter = player.getWorld().spawn(spawnLoc, LargeFireball.class, fb -> {
                    fb.setDirection(dir);
                    fb.setVelocity(dir.clone().multiply(speed * 0.5));
                    fb.setShooter(player);
                    fb.setYield(incomingFb.getYield());
                    fb.setIsIncendiary(incomingFb.isIncendiary());
                });
            }
            case SMALL_FIREBALL -> {
                SmallFireball incomingFb = (SmallFireball) incoming;
                counter = player.getWorld().spawn(spawnLoc, SmallFireball.class, fb -> {
                    fb.setDirection(dir);
                    fb.setVelocity(dir.clone().multiply(speed * 0.5));
                    fb.setShooter(player);
                    fb.setIsIncendiary(incomingFb.isIncendiary());
                });
            }
            case WITHER_SKULL -> {
                WitherSkull incomingSkull = (WitherSkull) incoming;
                counter = player.getWorld().spawn(spawnLoc, WitherSkull.class, skull -> {
                    skull.setDirection(dir);
                    skull.setVelocity(dir.clone().multiply(speed * 0.5));
                    skull.setShooter(player);
                    skull.setCharged(incomingSkull.isCharged());
                });
            }
            case DRAGON_FIREBALL -> {
                counter = player.getWorld().spawn(spawnLoc, DragonFireball.class, fb -> {
                    fb.setDirection(dir);
                    fb.setVelocity(dir.clone().multiply(speed * 0.5));
                    fb.setShooter(player);
                });
            }
            case BREEZE_WIND_CHARGE -> {
                counter = player.getWorld().spawn(spawnLoc, BreezeWindCharge.class, wc -> {
                    wc.setDirection(dir);
                    wc.setVelocity(dir.clone().multiply(speed));
                    wc.setShooter(player);
                });
            }
            case WIND_CHARGE -> {
                counter = player.getWorld().spawn(spawnLoc, WindCharge.class, wc -> {
                    wc.setDirection(dir);
                    wc.setVelocity(dir.clone().multiply(speed));
                    wc.setShooter(player);
                });
            }
            case SHULKER_BULLET -> {
                counter = player.getWorld().spawn(spawnLoc, ShulkerBullet.class, bullet -> {
                    bullet.setShooter(player);
                    if (originalShooter instanceof LivingEntity target) {
                        bullet.setTarget(target);
                    }
                    bullet.setVelocity(dir.clone().multiply(speed));
                });
            }
            case SNOWBALL -> {
                counter = player.getWorld().spawn(spawnLoc, Snowball.class, sb -> {
                    sb.setShooter(player);
                    sb.setVelocity(dir.clone().multiply(speed));
                });
            }
            case EGG -> {
                counter = player.getWorld().spawn(spawnLoc, Egg.class, egg -> {
                    egg.setShooter(player);
                    egg.setVelocity(dir.clone().multiply(speed));
                });
            }
            case ICE_BALL -> {
                if (ICE_BALL_CLASS != null) {
                    counter = player.getWorld().spawn(spawnLoc, ICE_BALL_CLASS, ib -> {
                        ib.setShooter(player);
                        ib.setVelocity(dir.clone().multiply(speed));
                    });
                } else {
                    counter = player.getWorld().spawn(spawnLoc, Snowball.class, sb -> {
                        sb.setShooter(player);
                        sb.setVelocity(dir.clone().multiply(speed));
                    });
                }
            }
            default -> {
                Arrow arrow = player.getWorld().spawnArrow(spawnLoc, dir, (float) speed, 0.0f, Arrow.class);
                arrow.setShooter(player);
                arrow.setCritical(false);
                arrow.setDamage(2.0);
                arrow.setGravity(true);
                arrow.setPersistent(false);
                arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                counter = arrow;
            }
        }

        counter.setMetadata("eeb_counter_damage_cap", new FixedMetadataValue(plugin, damageCap));
        return counter;
    }
}
