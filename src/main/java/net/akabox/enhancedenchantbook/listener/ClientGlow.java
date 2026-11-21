package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import org.bukkit.entity.*;
import java.lang.reflect.*;
import java.util.List;

/** Sends a private metadata view. Never changes Entity#setGlowing or potion effects. */
public final class ClientGlow {
    private final EnhancedEnchantBookPlugin plugin;
    private final ClientTargetTeam colors;
    private Method getData,getValue,createValue,send;
    private Field flags,connection;
    private Constructor<?> packet;
    private boolean warned,prepared;
    public ClientGlow(EnhancedEnchantBookPlugin plugin) { this.plugin=plugin;colors=new ClientTargetTeam(plugin,this::sendPacket); }
    private void sendPacket(Player viewer,Object value) throws ReflectiveOperationException {
        Object nativeViewer=viewer.getClass().getMethod("getHandle").invoke(viewer);
        send.invoke(connection.get(nativeViewer),value);
    }
    public void show(Player viewer,Entity target,boolean selected) {
        boolean valid=viewer.isOnline() && viewer.getWorld().equals(target.getWorld()) && target.isValid();
        try {
            if(!valid) return;
            Object nativeTarget=target.getClass().getMethod("getHandle").invoke(target);
            Object nativeViewer=viewer.getClass().getMethod("getHandle").invoke(viewer);
            if(!prepared) {
                Class<?> entity=Class.forName("net.minecraft.world.entity.Entity");
                Class<?> accessor=Class.forName("net.minecraft.network.syncher.EntityDataAccessor");
                Class<?> data=Class.forName("net.minecraft.network.syncher.SynchedEntityData");
                Class<?> value=Class.forName("net.minecraft.network.syncher.SynchedEntityData$DataValue");
                flags=entity.getDeclaredField("DATA_SHARED_FLAGS_ID");flags.setAccessible(true);
                getData=entity.getMethod("getEntityData");getValue=data.getMethod("get",accessor);
                createValue=value.getMethod("create",accessor,Object.class);
                packet=Class.forName("net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket").getConstructor(int.class,List.class);
                connection=Class.forName("net.minecraft.server.level.ServerPlayer").getField("connection");
                send=connection.getType().getMethod("send",Class.forName("net.minecraft.network.protocol.Packet"));
                prepared=true;
            }
            if(selected) colors.show(viewer,target);
            Object shared=flags.get(null);
            byte actual=(Byte)getValue.invoke(getData.invoke(nativeTarget),shared);
            Object value=createValue.invoke(null,shared,AimingMath.glowFlags(actual,selected));
            send.invoke(connection.get(nativeViewer),packet.newInstance(target.getEntityId(),List.of(value)));
        } catch(ReflectiveOperationException | RuntimeException exception) {
            if(selected) colors.clear(viewer);
            if(!warned) { warned=true;plugin.getLogger().warning("Private target highlight unavailable: "+exception); }
        } finally { if(!selected || !valid) colors.clear(viewer); }
    }
}
