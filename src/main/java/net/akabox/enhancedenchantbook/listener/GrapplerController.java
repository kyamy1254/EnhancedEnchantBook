package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import net.akabox.enhancedenchantbook.enchantment.impl.ranged.GrapplerEnchant;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CrossbowMeta;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * グラップラー (grappler) の射程インジケーター・無重力アンカー発射・引き寄せ・落下保護を管理するコントローラ
 */
public final class GrapplerController implements Listener {

    public static final NamespacedKey ANCHOR_KEY = new NamespacedKey("enhancedenchantbook", "grappler_anchor");
    private static final double PARTICLE_SPACING = 0.35;
    private static final double PARTICLE_Y_OFFSET = 0.15;
    private static final long ARROW_TIMEOUT_TICKS = 80L;
    private static final double ENTITY_RAY_SIZE = 0.4;
    private static final Set<EntityType> NON_PULLABLE_TYPES = EnumSet.of(
            EntityType.ENDER_DRAGON,
            EntityType.WITHER,
            EntityType.ARMOR_STAND,
            EntityType.MARKER,
            EntityType.INTERACTION,
            EntityType.PAINTING,
            EntityType.ITEM_FRAME,
            EntityType.GLOW_ITEM_FRAME,
            EntityType.LEASH_KNOT,
            EntityType.AREA_EFFECT_CLOUD,
            EntityType.BLOCK_DISPLAY,
            EntityType.ITEM_DISPLAY,
            EntityType.TEXT_DISPLAY
    );

    private final EnhancedEnchantBookPlugin plugin;
    private final Map<UUID, Session> activeSessions = new HashMap<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final Map<UUID, FallProtection> fallProtections = new HashMap<>();
    private final Map<UUID, NamedTextColor> indicatorColors = new HashMap<>();
    private final BukkitTask indicatorTask;
    private int indicatorTicks;

    /**
     * グラップラー使用後の着地落下保護状態。
     * 落下ダメージを受けずに着地完了・安全媒体進入・期限切れとなった場合は自動解除する。
     */
    public static final class FallProtection {
        private final long expiresAtMs;
        private final long launchGraceUntilMs;
        private boolean leftGround;
        private int groundedChecks;

        public FallProtection(long expiresAtMs, long nowMs, boolean wasAirborne) {
            this.expiresAtMs = expiresAtMs;
            this.launchGraceUntilMs = nowMs + (wasAirborne ? 150L : 350L);
            this.leftGround = wasAirborne;
            this.groundedChecks = 0;
        }

        public boolean isExpired(long nowMs) {
            return nowMs > expiresAtMs;
        }

        /**
         * プレイヤーの接地状態および安全媒体（水中・登攀・飛行）から保護を解除すべきか判定する。
         */
        public boolean shouldClear(boolean onGround, boolean inSafeMedium, long nowMs) {
            if (isExpired(nowMs) || inSafeMedium) {
                return true;
            }
            if (!onGround) {
                leftGround = true;
                groundedChecks = 0;
                return false;
            }
            if (!leftGround) {
                return nowMs >= launchGraceUntilMs;
            }
            groundedChecks++;
            return groundedChecks >= 2;
        }
    }

    private record HeldGrappler(ItemStack item, EquipmentSlot hand, int level) {}

    private static final class Session {
        final Arrow arrow;
        final int level;
        BukkitTask trailTask;
        BukkitTask timeoutTask;
        Location lastTrailLoc;

        Session(Arrow arrow, int level, Location startLoc) {
            this.arrow = arrow;
            this.level = level;
            this.lastTrailLoc = startLoc;
        }
    }

    public GrapplerController(EnhancedEnchantBookPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        this.indicatorTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickIndicator, 2L, 2L);
    }

    private boolean soundsEnabled() {
        return plugin.getConfigManager().getConfig().getBoolean("effects.sounds", true)
                && plugin.getConfigManager().getEnchantmentsConfig().getBoolean("enchantments.grappler.sound", true);
    }

    private boolean particlesEnabled() {
        return plugin.getConfigManager().getConfig().getBoolean("effects.particles", true)
                && plugin.getConfigManager().getEnchantmentsConfig().getBoolean("enchantments.grappler.particle-effect", true);
    }

    private GrapplerEnchant getEnchant() {
        if (plugin.getRegistry() == null) {
            return null;
        }
        return (GrapplerEnchant) plugin.getRegistry().getEnchant("grappler");
    }

    private HeldGrappler findHeldGrappler(Player player, GrapplerEnchant grappler) {
        ItemStack main = player.getInventory().getItemInMainHand();
        if (main.getType() == Material.CROSSBOW) {
            int level = grappler.getLevel(main);
            if (level > 0) {
                return new HeldGrappler(main, EquipmentSlot.HAND, Math.min(3, level));
            }
        }
        ItemStack off = player.getInventory().getItemInOffHand();
        if (off.getType() == Material.CROSSBOW) {
            int level = grappler.getLevel(off);
            if (level > 0) {
                return new HeldGrappler(off, EquipmentSlot.OFF_HAND, Math.min(3, level));
            }
        }
        return null;
    }

    /** 射程・クールダウン・矢装填状態からサブタイトルインジケーターの色を決定する。 */
    public static NamedTextColor resolveIndicatorColor(boolean onCooldown, boolean inRange, boolean loadedWithArrow) {
        if (onCooldown) {
            return NamedTextColor.GRAY;
        }
        if (!inRange) {
            return NamedTextColor.RED;
        }
        return loadedWithArrow ? NamedTextColor.GREEN : NamedTextColor.YELLOW;
    }

    /** クロスボウに矢（通常矢・光の矢・効果付き矢）が装填されているか判定する。 */
    static boolean isLoadedWithArrow(ItemStack item) {
        if (item == null || item.getType() != Material.CROSSBOW || !(item.getItemMeta() instanceof CrossbowMeta meta)) {
            return false;
        }
        if (!meta.hasChargedProjectiles()) {
            return false;
        }
        return meta.getChargedProjectiles().stream().anyMatch(
                p -> p != null && (p.getType() == Material.ARROW
                        || p.getType() == Material.SPECTRAL_ARROW
                        || p.getType() == Material.TIPPED_ARROW));
    }

    /** 発射時の耐久消費によりクロスボウが破損する状態か判定する。 */
    static boolean wouldBreakTool(ItemStack item, int cost) {
        if (item == null || cost <= 0 || !item.hasItemMeta()) {
            return false;
        }
        if (!(item.getItemMeta() instanceof Damageable damage) || damage.isUnbreakable()) {
            return false;
        }
        int max = damage.hasMaxDamage() ? damage.getMaxDamage() : item.getType().getMaxDurability();
        return max > 0 && damage.getDamage() + cost >= max;
    }

    /** 耐久値不足時のアクションバー通知コンポーネントを生成する。 */
    public static Component durabilityWarningComponent(String lang) {
        return Component.text("en".equalsIgnoreCase(lang) ? "Not enough durability!" : "耐久値が足りません！",
                NamedTextColor.RED);
    }

    /** 2tickごとに着地済み・安全媒体進入済みの落下保護を自動解除する。 */
    private void updateFallProtections(long now) {
        if (fallProtections.isEmpty()) {
            return;
        }
        var it = fallProtections.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            Player p = Bukkit.getPlayer(entry.getKey());
            if (p == null || !p.isOnline() || p.isDead()) {
                it.remove();
                continue;
            }
            boolean inSafeMedium = p.isInWater() || p.isClimbing() || p.isFlying();
            if (entry.getValue().shouldClear(p.isOnGround(), inSafeMedium, now)) {
                it.remove();
            }
        }
    }

    /** 指定プレイヤーにグラップラー由来の有効な落下ダメージ保護が残っているか返す。 */
    public boolean hasActiveFallProtection(UUID uuid) {
        if (uuid == null) {
            return false;
        }
        FallProtection protection = fallProtections.get(uuid);
        return protection != null && !protection.isExpired(System.currentTimeMillis());
    }

    /** グラップラーで引き寄せ可能なエンティティ種別かを判定する純粋ヘルパー。 */
    public static boolean isPullableEntityType(EntityType type) {
        return type != null && !NON_PULLABLE_TYPES.contains(type);
    }

    private static boolean isPullableEntity(Player shooter, Entity entity) {
        if (entity == null || !entity.isValid() || entity.isDead()) {
            return false;
        }
        if (entity instanceof Item item) {
            UUID owner = item.getOwner();
            return owner == null || owner.equals(shooter.getUniqueId());
        }
        if (entity instanceof LivingEntity living) {
            if (!isPullableEntityType(living.getType())) {
                return false;
            }
            if (living instanceof Player targetPlayer) {
                return !targetPlayer.getUniqueId().equals(shooter.getUniqueId())
                        && targetPlayer.getGameMode() != GameMode.SPECTATOR;
            }
            return true;
        }
        return false;
    }

    private static boolean hasTargetInRange(Player player, double range) {
        Location eye = player.getEyeLocation();
        RayTraceResult ray = player.getWorld().rayTrace(
                eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true,
                ENTITY_RAY_SIZE, entity -> isPullableEntity(player, entity));
        if (ray != null && (ray.getHitBlock() != null || ray.getHitEntity() != null)) {
            return true;
        }
        // ドロップアイテムは当たり判定が小さいためレイ付近のスイープ確認も行う
        Vector start = eye.toVector();
        Vector dir = eye.getDirection().normalize();
        Vector end = start.clone().add(dir.multiply(range));
        BoundingBox box = BoundingBox.of(start, end).expand(0.8);
        for (Entity candidate : player.getWorld().getNearbyEntities(box)) {
            if (candidate instanceof Item && isPullableEntity(player, candidate)) {
                Vector center = candidate.getLocation().toVector().add(new Vector(0.0, 0.15, 0.0));
                if (GrapplerEnchant.segmentDistanceSquared(start, end, center) <= 0.64) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 2tickごとに所持者のクールダウン・射程・装填状態をサブタイトルで表示する。 */
    private void tickIndicator() {
        indicatorTicks++;
        GrapplerEnchant grappler = getEnchant();
        long now = System.currentTimeMillis();
        updateFallProtections(now);

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (grappler == null || !grappler.isEnabled() || player.isDead()
                    || player.getGameMode() == GameMode.SPECTATOR) {
                clearIndicator(player);
                continue;
            }
            HeldGrappler held = findHeldGrappler(player, grappler);
            if (held == null) {
                clearIndicator(player);
                continue;
            }

            boolean onCooldown = isOnCooldown(player, now);
            boolean inRange = !onCooldown && hasTargetInRange(player, grappler.getMaxRange(held.level()));
            NamedTextColor color = resolveIndicatorColor(onCooldown, inRange, isLoadedWithArrow(held.item()));

            NamedTextColor prev = indicatorColors.get(player.getUniqueId());
            if (prev != color || indicatorTicks % 10 == 0) {
                indicatorColors.put(player.getUniqueId(), color);
                Title title = Title.title(
                        Component.empty(),
                        Component.text("_", color),
                        Title.Times.times(Duration.ZERO, Duration.ofMillis(1500), Duration.ZERO)
                );
                player.showTitle(title);
            }
        }
    }

    private void clearIndicator(Player player) {
        if (indicatorColors.remove(player.getUniqueId()) != null && player.isOnline()) {
            player.showTitle(Title.title(
                    Component.empty(),
                    Component.empty(),
                    Title.Times.times(Duration.ZERO, Duration.ofMillis(1), Duration.ZERO)
            ));
        }
    }

    private boolean isOnCooldown(Player player, long now) {
        Long until = cooldowns.get(player.getUniqueId());
        if (until != null) {
            if (now < until) {
                return true;
            }
            cooldowns.remove(player.getUniqueId());
        }
        return player.hasCooldown(Material.CROSSBOW);
    }

    private void applyCooldown(Player player, long ticks) {
        if (ticks <= 0) {
            return;
        }
        cooldowns.put(player.getUniqueId(), System.currentTimeMillis() + ticks * 50L);
        player.setCooldown(Material.CROSSBOW, (int) Math.min(Integer.MAX_VALUE, ticks));
    }

    /**
     * RIGHT_CLICK_AIR は初期状態で cancelled=true となるため ignoreCancelled を付けず、
     * useItemInHand() == DENY のみ無視する。
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent event) {
        if (event.useItemInHand() == Event.Result.DENY) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        EquipmentSlot hand = event.getHand();
        if (hand != EquipmentSlot.HAND && hand != EquipmentSlot.OFF_HAND) {
            return;
        }

        Player player = event.getPlayer();
        if (action == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null
                && event.getClickedBlock().getType().isInteractable() && !player.isSneaking()) {
            return;
        }

        ItemStack item = event.getItem();
        if (item == null || item.getType() != Material.CROSSBOW) {
            return;
        }
        GrapplerEnchant grappler = getEnchant();
        if (grappler == null || !grappler.isEnabled()) {
            return;
        }
        int level = Math.min(3, grappler.getLevel(item));
        if (level <= 0) {
            return;
        }
        if (!(item.getItemMeta() instanceof CrossbowMeta meta) || !isLoadedWithArrow(item)) {
            // 未装填または花火装填時は通常の装填・発射処理へ委ねる
            return;
        }

        // 装填済みの矢をグラップラー用無重力アンカー矢として即座に発射する
        event.setCancelled(true);
        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        if (activeSessions.containsKey(uuid) || isOnCooldown(player, now)) {
            return;
        }

        double effectiveRange = grappler.getMaxRange(level);
        Location eye = player.getEyeLocation();
        if (!hasTargetInRange(player, effectiveRange)) {
            applyCooldown(player, grappler.getFailureCooldownTicks());
            if (soundsEnabled()) {
                player.playSound(player.getLocation(), Sound.ENTITY_ARROW_HIT_PLAYER, 1.0f, 1.0f);
            }
            return;
        }

        int durabilityCost = grappler.getDurabilityCost();
        if (player.getGameMode() != GameMode.CREATIVE && grappler.isToolProtectionEnabled()
                && wouldBreakTool(item, durabilityCost)) {
            player.sendActionBar(durabilityWarningComponent(plugin.getConfigManager().getLanguage()));
            if (soundsEnabled()) {
                player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.4f, 1.5f);
            }
            return;
        }

        // 装填済みの矢を1射分消費し、発射時に耐久値を消費する
        meta.setChargedProjectiles(null);
        item.setItemMeta(meta);
        if (hand == EquipmentSlot.OFF_HAND) {
            player.getInventory().setItemInOffHand(item);
        } else {
            player.getInventory().setItemInMainHand(item);
        }
        if (player.getGameMode() != GameMode.CREATIVE && durabilityCost > 0) {
            player.damageItemStack(hand, durabilityCost);
        }

        Arrow arrow = player.launchProjectile(Arrow.class);
        arrow.setDamage(0.0);
        arrow.setGravity(false);
        arrow.setCritical(false);
        arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        arrow.getPersistentDataContainer().set(ANCHOR_KEY, PersistentDataType.BYTE, (byte) 1);

        Vector dir = eye.getDirection();
        if (dir.lengthSquared() > 1e-8) {
            arrow.setVelocity(dir.normalize().multiply(grappler.getArrowSpeed()));
        }

        if (soundsEnabled()) {
            player.playSound(player.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1.0f, 1.0f);
        }
        applyCooldown(player, grappler.getCooldownTicks());

        Session session = new Session(arrow, level, arrow.getLocation().clone());
        activeSessions.put(uuid, session);

        session.trailTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!arrow.isValid() || arrow.isDead() || !player.isOnline()) {
                endSession(uuid);
                return;
            }
            Location current = arrow.getLocation();
            // 矢は通常ドロップアイテムと衝突判定を持たないため、移動線分とのスイープ判定で捕捉する
            if (current.getWorld().equals(session.lastTrailLoc.getWorld())) {
                Item hitItem = findHitItemAlongSegment(player, session.lastTrailLoc, current, grappler.getItemHitRadius());
                if (hitItem != null) {
                    pullTargetEntity(player, hitItem, grappler, session.level, false);
                    endSession(uuid);
                    return;
                }
            }
            if (!particlesEnabled()) {
                session.lastTrailLoc = current.clone();
                return;
            }
            if (!current.getWorld().equals(session.lastTrailLoc.getWorld())) {
                session.lastTrailLoc = current.clone();
                return;
            }
            double dist = current.distance(session.lastTrailLoc);
            if (dist >= PARTICLE_SPACING) {
                Particle particle = particleForLevel(session.level);
                World world = current.getWorld();
                Vector step = current.toVector().subtract(session.lastTrailLoc.toVector()).normalize()
                        .multiply(PARTICLE_SPACING);
                Location cursor = session.lastTrailLoc.clone();
                int points = Math.min(32, (int) (dist / PARTICLE_SPACING));
                for (int i = 0; i < points; i++) {
                    cursor.add(step);
                    world.spawnParticle(particle, cursor.getX(), cursor.getY() + PARTICLE_Y_OFFSET, cursor.getZ(),
                            1, 0.0, 0.0, 0.0, 0.0);
                }
                session.lastTrailLoc = current.clone();
            }
        }, 1L, 1L);

        session.timeoutTask = Bukkit.getScheduler().runTaskLater(plugin, () -> endSession(uuid), ARROW_TIMEOUT_TICKS);
    }

    private static Particle particleForLevel(int level) {
        return switch (level) {
            case 2 -> Particle.SPLASH;
            case 3 -> Particle.ENCHANTED_HIT;
            default -> Particle.CLOUD;
        };
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Arrow arrow)) {
            return;
        }
        if (!arrow.getPersistentDataContainer().has(ANCHOR_KEY, PersistentDataType.BYTE)) {
            return;
        }
        if (!(arrow.getShooter() instanceof Player player)) {
            arrow.remove();
            return;
        }

        UUID uuid = player.getUniqueId();
        Entity hitEntity = event.getHitEntity();
        if (hitEntity != null) {
            if (hitEntity instanceof Item item) {
                event.setCancelled(true);
                Session session = endSession(uuid);
                GrapplerEnchant grappler = getEnchant();
                if (session != null && grappler != null && grappler.isEnabled() && isPullableEntity(player, item)) {
                    pullTargetEntity(player, item, grappler, session.level, false);
                }
                return;
            }
            // LivingEntity等は直後の EntityDamageByEntityEvent で軽微ダメージと引き寄せを確定させる
            // 保護プラグイン等でダメージイベントが発火・拒否された場合の保険として1tick後にセッションを片付ける
            Bukkit.getScheduler().runTask(plugin, () -> {
                Session active = activeSessions.get(uuid);
                if (active != null && active.arrow.equals(arrow)) {
                    endSession(uuid);
                }
            });
            return;
        }

        Session session = endSession(uuid);
        if (session == null || event.getHitBlock() == null) {
            return;
        }
        if (!player.isOnline() || player.isDead() || !player.getWorld().equals(arrow.getWorld())) {
            return;
        }

        GrapplerEnchant grappler = getEnchant();
        if (grappler == null || !grappler.isEnabled()) {
            return;
        }

        double effectiveRange = grappler.getMaxRange(session.level);
        Vector impulse = GrapplerEnchant.calculateImpulse(
                player.getLocation().toVector(),
                arrow.getLocation().toVector(),
                player.getVelocity(),
                player.isOnGround(),
                player.isGliding(),
                effectiveRange,
                grappler.getPullBaseSpeed(),
                grappler.getPullDistanceFactor(),
                grappler.getPullMaxDistanceSpeed(),
                grappler.getGlidingMaxSpeed()
        );
        if (impulse == null) {
            return;
        }

        // 騎乗中は乗物に引き寄せが阻まれるため自動で降車させる
        if (player.isInsideVehicle()) {
            player.leaveVehicle();
        }
        boolean airborne = !player.isOnGround();
        player.setVelocity(impulse);
        player.setFallDistance(0.0f);

        int protSeconds = grappler.getFallDamageProtectionSeconds();
        if (protSeconds > 0) {
            long now = System.currentTimeMillis();
            fallProtections.put(uuid, new FallProtection(now + protSeconds * 1000L, now, airborne));
        }

        if (airborne) {
            // 空中チェイン発動: クールダウンを即時リセットして連続フックを可能にする
            cooldowns.remove(uuid);
            player.setCooldown(Material.CROSSBOW, 0);
            if (soundsEnabled()) {
                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 2.0f);
            }
        }
        if (soundsEnabled()) {
            player.playSound(player.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_1, 1.0f, 1.2f);
        }
    }

    /**
     * アンカー矢がエンティティに命中した際、許可対象には軽微な矢ダメージと引き寄せを適用する。
     * アイテムや非対象エンティティはダメージを与えない。
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAnchorDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Arrow arrow)) {
            return;
        }
        if (!arrow.getPersistentDataContainer().has(ANCHOR_KEY, PersistentDataType.BYTE)) {
            return;
        }
        if (!(arrow.getShooter() instanceof Player player)) {
            event.setCancelled(true);
            if (arrow.isValid()) {
                arrow.remove();
            }
            return;
        }
        UUID uuid = player.getUniqueId();
        Session session = activeSessions.get(uuid);
        GrapplerEnchant grappler = getEnchant();
        Entity target = event.getEntity();

        if (session == null || grappler == null || !grappler.isEnabled() || !isPullableEntity(player, target)) {
            event.setCancelled(true);
            endSession(uuid);
            return;
        }
        if (target instanceof Item item) {
            event.setCancelled(true);
            pullTargetEntity(player, item, grappler, session.level, false);
            endSession(uuid);
            return;
        }

        double dmg = grappler.getEntityDamage();
        if (dmg <= 0.0) {
            event.setCancelled(true);
        } else {
            event.setDamage(dmg);
        }
        int level = session.level;
        endSession(uuid);
        pullTargetEntity(player, target, grappler, level, true);
    }

    private static Item findHitItemAlongSegment(Player shooter, Location from, Location to, double hitRadius) {
        double radius = Math.max(0.1, hitRadius);
        double radiusSq = radius * radius;
        Vector a = from.toVector();
        Vector b = to.toVector();
        BoundingBox box = BoundingBox.of(a, b).expand(radius);
        Item closest = null;
        double closestDistSq = Double.MAX_VALUE;
        for (Entity entity : to.getWorld().getNearbyEntities(box)) {
            if (entity instanceof Item item && isPullableEntity(shooter, item)) {
                Vector center = item.getLocation().toVector().add(new Vector(0.0, 0.15, 0.0));
                double distSq = GrapplerEnchant.segmentDistanceSquared(a, b, center);
                if (distSq <= radiusSq && distSq < closestDistSq) {
                    closest = item;
                    closestDistSq = distSq;
                }
            }
        }
        return closest;
    }

    private void pullTargetEntity(Player shooter, Entity target, GrapplerEnchant grappler, int level, boolean delayOneTick) {
        if (!shooter.isOnline() || shooter.isDead() || !shooter.getWorld().equals(target.getWorld())) {
            return;
        }
        Runnable apply = () -> {
            if (!shooter.isOnline() || shooter.isDead() || !target.isValid() || target.isDead()
                    || !shooter.getWorld().equals(target.getWorld())) {
                return;
            }
            if (target.isInsideVehicle()) {
                target.leaveVehicle();
            }
            Vector pull = GrapplerEnchant.calculateEntityPullImpulse(
                    shooter.getLocation().add(0.0, 0.6, 0.0).toVector(),
                    target.getLocation().toVector(),
                    grappler.getEntityPullSpeed(),
                    grappler.getMaxRange(level)
            );
            if (pull == null) {
                return;
            }
            target.setVelocity(pull);
            if (soundsEnabled()) {
                shooter.playSound(shooter.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 0.9f, 1.25f);
            }
        };
        if (delayOneTick) {
            Bukkit.getScheduler().runTask(plugin, apply);
        } else {
            apply.run();
        }
    }

    /** グラップラー使用後の着地落下ダメージを保護時間内に1回だけ無効化する。 */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFallDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || event.getCause() != EntityDamageEvent.DamageCause.FALL) {
            return;
        }
        FallProtection protection = fallProtections.remove(player.getUniqueId());
        if (protection == null || protection.isExpired(System.currentTimeMillis())) {
            return;
        }
        event.setCancelled(true);
        if (soundsEnabled()) {
            player.playSound(player.getLocation(), Sound.BLOCK_SLIME_BLOCK_FALL, 1.0f, 1.2f);
        }
    }

    private Session endSession(UUID uuid) {
        Session session = activeSessions.remove(uuid);
        if (session == null) {
            return null;
        }
        if (session.trailTask != null) {
            session.trailTask.cancel();
        }
        if (session.timeoutTask != null) {
            session.timeoutTask.cancel();
        }
        if (session.arrow != null && session.arrow.isValid()) {
            session.arrow.remove();
        }
        return session;
    }

    private void cleanupPlayer(Player player) {
        UUID uuid = player.getUniqueId();
        endSession(uuid);
        cooldowns.remove(uuid);
        fallProtections.remove(uuid);
        clearIndicator(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cleanupPlayer(event.getPlayer());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        cleanupPlayer(event.getEntity());
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        cleanupPlayer(event.getPlayer());
    }

    public void shutdown() {
        indicatorTask.cancel();
        for (UUID uuid : activeSessions.keySet().toArray(UUID[]::new)) {
            endSession(uuid);
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            clearIndicator(player);
        }
        cooldowns.clear();
        fallProtections.clear();
        indicatorColors.clear();
    }
}
