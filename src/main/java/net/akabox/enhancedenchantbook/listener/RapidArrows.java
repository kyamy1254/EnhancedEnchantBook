package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import org.bukkit.entity.*;
import java.lang.classfile.ClassFile;
import java.lang.constant.*;
import java.lang.invoke.*;
import java.lang.reflect.*;
import java.util.*;
import static java.lang.classfile.ClassFile.*;
import static java.lang.constant.ConstantDescs.*;

/** Wrap the native hit method, after the final ProjectileHitEvent, without replacing its damage logic. */
public final class RapidArrows {
    private final EnhancedEnchantBookPlugin plugin;
    private final Map<Class<?>,Constructor<?>> constructors=new HashMap<>();
    private boolean warned;
    public RapidArrows(EnhancedEnchantBookPlugin plugin) { this.plugin=plugin; }
    private static Class<?> nativeType(String suffix) throws ClassNotFoundException { return Class.forName("net.minecraft."+suffix,false,RapidArrows.class.getClassLoader()); }
    static boolean wrapped(AbstractArrow arrow) {
        try { return arrow.getClass().getMethod("getHandle").invoke(arrow).getClass().getName().startsWith(RapidArrows.class.getPackageName()+".ScopedNative"); }
        catch(ReflectiveOperationException ex) { return false; }
    }
    /** Generate only a constructor and a native-super call. No runtime compiler or native JAR is needed. */
    static Class<?> defineScoped(Class<?> parent,Class<?> entityType,Class<?> level,Class<?> hit) throws ReflectiveOperationException {
        return defineScoped(parent,entityType,level,hit,true);
    }
    static Class<?> defineScoped(Class<?> parent,Class<?> entityType,Class<?> level,Class<?> hit,boolean initialize) throws ReflectiveOperationException {
        ClassDesc owner=ClassDesc.of(RapidArrows.class.getPackageName()+".ScopedNative"+parent.getSimpleName());
        ClassDesc superclass=ClassDesc.of(parent.getName()),methodHandle=ClassDesc.of(MethodHandle.class.getName());
        MethodTypeDesc constructor=MethodTypeDesc.of(CD_void,ClassDesc.of(entityType.getName()),ClassDesc.of(level.getName()));
        MethodTypeDesc nativeHit=MethodTypeDesc.of(CD_void,ClassDesc.of(hit.getName()));
        byte[] bytes=ClassFile.of().build(owner,cb->cb.withFlags(ACC_PUBLIC|ACC_FINAL).withSuperclass(superclass)
                .withField("HIT",methodHandle,ACC_PUBLIC|ACC_STATIC)
                .withMethodBody("<init>",constructor,ACC_PUBLIC,code->code.aload(0).aload(1).aload(2)
                        .invokespecial(superclass,"<init>",constructor).return_())
                .withMethodBody("onHitEntity",nativeHit,ACC_PROTECTED,code->code.aload(0).aload(1)
                        .getstatic(owner,"HIT",methodHandle)
                        .invokestatic(ClassDesc.of(RapidArrows.class.getName()),"hit",MethodTypeDesc.of(CD_void,CD_Object,CD_Object,methodHandle)).return_()));
        var lookup=MethodHandles.lookup().defineHiddenClass(bytes,false);
        Class<?> generated=lookup.lookupClass();
        MethodHandle original=lookup.findSpecial(parent,"onHitEntity",MethodType.methodType(void.class,hit),generated);
        if(initialize) generated.getField("HIT").set(null,original);
        return generated;
    }
    /** A denied collision never enters this method. Native damage cancellation and exceptions restore immediately. */
    public static void hit(Object nativeArrow,Object result,MethodHandle original) throws Throwable {
        Entity entity=(Entity)nativeArrow.getClass().getMethod("getBukkitEntity").invoke(nativeArrow);
        Object nativeVictim=result.getClass().getMethod("getEntity").invoke(result);
        Entity victim=(Entity)nativeVictim.getClass().getMethod("getBukkitEntity").invoke(nativeVictim);
        LivingEntity target=HomingTarget.owner(victim);
        boolean rapid=entity.getMetadata("eeb_rapid_shot").stream().anyMatch(value->value.getOwningPlugin() instanceof EnhancedEnchantBookPlugin);
        invokeHit(target,rapid,()->original.invoke(nativeArrow,result));
    }
    @FunctionalInterface interface Hit { void run() throws Throwable; }
    static void invokeHit(LivingEntity target,boolean rapid,Hit action) throws Throwable {
        if(!rapid || target==null) { action.run();return; }
        int ticks=target.getNoDamageTicks();double damage=target.getLastDamage();
        try { target.setNoDamageTicks(0);target.setLastDamage(0);action.run(); }
        finally { if(target.isValid()) { target.setNoDamageTicks(ticks);target.setLastDamage(damage); } }
    }
    /** Native serialization preserves potion contents, weapon, owner, pickup policy and persistent plugin data. */
    public AbstractArrow wrap(AbstractArrow arrow) {
        if(wrapped(arrow)) return arrow;
        Object replacement=null;
        try {
            Class<?> entity=nativeType("world.entity.Entity"),entityType=nativeType("world.entity.EntityType"),levelType=nativeType("world.level.Level");
            Object source=arrow.getClass().getMethod("getHandle").invoke(arrow);
            // Preserve foreign custom projectile subclasses; their overrides cannot safely be replaced.
            Class<?> parent=source.getClass();
            if(!Set.of("Arrow","SpectralArrow","ThrownTrident").contains(parent.getSimpleName())
                    || !parent.getPackageName().equals("net.minecraft.world.entity.projectile.arrow")) return arrow;
            Constructor<?> constructor=constructors.get(parent);
            if(constructor==null) {
                constructor=defineScoped(parent,entityType,levelType,nativeType("world.phys.EntityHitResult")).getConstructor(entityType,levelType);
                constructors.put(parent,constructor);
            }
            Object level=entity.getMethod("level").invoke(source);
            replacement=constructor.newInstance(entity.getMethod("getType").invoke(source),level);
            Class<?> reporter=nativeType("util.ProblemReporter"),provider=nativeType("core.HolderLookup$Provider");
            Class<?> output=nativeType("world.level.storage.TagValueOutput"),input=nativeType("world.level.storage.TagValueInput");
            Object problems=reporter.getField("DISCARDING").get(null),registry=entity.getMethod("registryAccess").invoke(source);
            Object snapshot=output.getMethod("createWithContext",reporter,provider).invoke(null,problems,registry);
            entity.getMethod("saveWithoutId",nativeType("world.level.storage.ValueOutput")).invoke(source,snapshot);
            Object tag=output.getMethod("buildResult").invoke(snapshot);
            Object data=input.getMethod("create",reporter,provider,nativeType("nbt.CompoundTag")).invoke(null,problems,registry,tag);
            entity.getMethod("load",nativeType("world.level.storage.ValueInput")).invoke(replacement,data);
            // A different UUID allows spawn rejection to leave the original projectile untouched.
            entity.getMethod("setUUID",UUID.class).invoke(replacement,UUID.randomUUID());
            AbstractArrow result=(AbstractArrow)entity.getMethod("getBukkitEntity").invoke(replacement);
            result.setVelocity(arrow.getVelocity());result.setVisibleByDefault(arrow.isVisibleByDefault());
            result.setPersistent(arrow.isPersistent());
            if(!(Boolean)level.getClass().getMethod("addFreshEntity",entity).invoke(level,replacement)) return arrow;
            arrow.remove();return result;
        } catch(ReflectiveOperationException | RuntimeException | LinkageError ex) {
            if(!warned) { warned=true;plugin.getLogger().warning("Scoped rapid-arrow bridge unavailable; preserving ordinary arrow behavior: "+ex); }
            if(replacement!=null) try { ((Entity)replacement.getClass().getMethod("getBukkitEntity").invoke(replacement)).remove(); } catch(ReflectiveOperationException ignored) {}
            return arrow;
        }
    }
}
