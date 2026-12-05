package net.akabox.enhancedenchantbook.listener;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import java.lang.reflect.*;
import sun.misc.Unsafe;

/** Lightweight substitutes only; no Bukkit server, world physics or native registry is started. */
final class OfflineFixtures {
    private static final Unsafe UNSAFE;
    static {
        try { Field f=Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);UNSAFE=(Unsafe)f.get(null); }
        catch(ReflectiveOperationException ex) { throw new ExceptionInInitializerError(ex); }
    }
    static <T> T allocate(Class<T> type) throws InstantiationException { return type.cast(UNSAFE.allocateInstance(type)); }
    static void field(Object object,String name,Object value) throws Exception {
        Field field=object.getClass().getDeclaredField(name);field.setAccessible(true);field.set(object,value);
    }
    interface Call { Object invoke(String name,Object[] args) throws Exception; }
    @SuppressWarnings("unchecked") static <T> T proxy(Class<T> type,Call call) {
        return (T)Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},(self,method,args)-> {
            if(method.getName().equals("equals")) return self==args[0];
            if(method.getName().equals("hashCode")) return System.identityHashCode(self);
            Object value=call.invoke(method.getName(),args==null?new Object[0]:args);
            if(value!=null || !method.getReturnType().isPrimitive()) return value;
            if(method.getReturnType()==boolean.class) return false;
            if(method.getReturnType()==int.class) return 0;
            if(method.getReturnType()==long.class) return 0L;
            if(method.getReturnType()==float.class) return 0f;
            if(method.getReturnType()==double.class) return 0d;
            return null;
        });
    }
    public static final class Stack extends ItemStack {
        Material type;int amount;
        public Stack() { super(Material.STONE); }
        @Override public Material getType() { return type; }
        @Override public int getAmount() { return amount; }
        @Override public void setAmount(int amount) { this.amount=amount; }
        @Override public Stack clone() { return stack(type,amount); }
    }
    static Stack stack(Material type,int amount) {
        try { var stack=allocate(Stack.class);stack.type=type;stack.amount=amount;return stack; }
        catch(InstantiationException ex) { throw new AssertionError(ex); }
    }
}
