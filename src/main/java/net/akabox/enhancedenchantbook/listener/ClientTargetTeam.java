package net.akabox.enhancedenchantbook.listener;

import net.akabox.enhancedenchantbook.EnhancedEnchantBookPlugin;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import java.lang.reflect.*;
import java.util.*;

/** Private team packets color an outline without registering or changing any real team. */
final class ClientTargetTeam {
    @FunctionalInterface interface Sender { void send(Player viewer,Object packet) throws ReflectiveOperationException; }
    private record View(String entry,Object team,Scoreboard scoreboard) {}
    private record Property(Method read,Method write) {}
    record ColorBinding(Method setter,Object value) {}
    private final EnhancedEnchantBookPlugin plugin;
    private final Sender sender;
    private final Map<UUID,View> views=new HashMap<>();
    private final List<Property> properties=new ArrayList<>();
    private Constructor<?> scoreboardConstructor,teamConstructor;
    private Method findTeam,getPlayers,setColor,createTeam,removeTeam,addEntry,getVisibility,setVisibility,getCollision,setCollision;
    private Object red,add,defaults;
    private boolean prepared,warned;

    ClientTargetTeam(EnhancedEnchantBookPlugin plugin,Sender sender) { this.plugin=plugin;this.sender=sender; }
    private void prepare() throws ReflectiveOperationException {
        if(prepared) return;
        Class<?> scoreboard=Class.forName("net.minecraft.world.scores.Scoreboard");
        Class<?> team=Class.forName("net.minecraft.world.scores.PlayerTeam");
        Class<?> formatting=Class.forName("net.minecraft.ChatFormatting");
        Class<?> packet=Class.forName("net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket");
        Class<?> action=Class.forName("net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket$Action");
        scoreboardConstructor=scoreboard.getConstructor();teamConstructor=team.getConstructor(scoreboard,String.class);
        findTeam=scoreboard.getMethod("getPlayersTeam",String.class);
        getPlayers=team.getMethod("getPlayers");
        Class<?> modernColor=null;
        try { modernColor=Class.forName("net.minecraft.world.scores.TeamColor"); }
        catch(ClassNotFoundException ignored) { }
        ColorBinding color=colorBinding(team,formatting,modernColor);
        setColor=color.setter();red=color.value();
        createTeam=packet.getMethod("createAddOrModifyPacket",team,boolean.class);
        removeTeam=packet.getMethod("createRemovePacket",team);
        addEntry=packet.getMethod("createPlayerPacket",team,String.class,action);
        add=action.getField("ADD").get(null);
        properties.clear();
        for(String[] names:new String[][]{
                {"getDisplayName","setDisplayName"},{"getPlayerPrefix","setPlayerPrefix"},
                {"getPlayerSuffix","setPlayerSuffix"},{"isAllowFriendlyFire","setAllowFriendlyFire"},
                {"canSeeFriendlyInvisibles","setSeeFriendlyInvisibles"},{"getDeathMessageVisibility","setDeathMessageVisibility"}}) {
            Method read=team.getMethod(names[0]);properties.add(new Property(read,team.getMethod(names[1],read.getReturnType())));
        }
        getVisibility=team.getMethod("getNameTagVisibility");
        setVisibility=team.getMethod("setNameTagVisibility",getVisibility.getReturnType());
        getCollision=team.getMethod("getCollisionRule");
        setCollision=team.getMethod("setCollisionRule",getCollision.getReturnType());
        // Plain Scoreboard, never ServerScoreboard: setters cannot broadcast team changes.
        defaults=teamConstructor.newInstance(scoreboardConstructor.newInstance(),"eeb_defaults");
        prepared=true;
    }
    private Object nativeBoard(Player player) throws ReflectiveOperationException {
        Object board=player.getScoreboard();return board.getClass().getMethod("getHandle").invoke(board);
    }
    static ColorBinding colorBinding(Class<?> team,Class<?> legacyColor,Class<?> modernColor) throws ReflectiveOperationException {
        try {
            return new ColorBinding(team.getMethod("setColor",legacyColor),legacyColor.getField("RED").get(null));
        } catch(NoSuchMethodException | NoSuchFieldException oldSignatureMissing) {
            if(modernColor==null) throw oldSignatureMissing;
            return new ColorBinding(team.getMethod("setColor",Optional.class),Optional.of(modernColor.getField("RED").get(null)));
        }
    }
    static String visibilityForViewer(String rule,boolean sameTeam) {
        return switch(rule) {
            case "HIDE_FOR_OTHER_TEAMS" -> sameTeam ? "ALWAYS":"NEVER";
            case "HIDE_FOR_OWN_TEAM" -> sameTeam ? "NEVER":"ALWAYS";
            default -> rule;
        };
    }
    static String collisionForViewer(String rule,boolean sameTeam) {
        return switch(rule) {
            case "PUSH_OTHER_TEAMS" -> sameTeam ? "NEVER":"ALWAYS";
            case "PUSH_OWN_TEAM" -> sameTeam ? "ALWAYS":"NEVER";
            default -> rule;
        };
    }
    @SuppressWarnings("unchecked") void show(Player viewer,Entity target) {
        try {
            prepare();
            String entry=target instanceof Player player ? player.getName():target.getUniqueId().toString();
            View view=views.get(viewer.getUniqueId());
            if(view!=null && (!view.entry().equals(entry) || view.scoreboard()!=viewer.getScoreboard())) { clear(viewer);view=null; }
            boolean first=view==null;
            if(first) {
                String name;
                do { name="eeb_"+UUID.randomUUID().toString().replace("-","").substring(0,12); }
                while(viewer.getScoreboard().getTeam(name)!=null);
                Object team=teamConstructor.newInstance(scoreboardConstructor.newInstance(),name);
                ((Collection<String>)getPlayers.invoke(team)).add(entry);
                view=new View(entry,team,viewer.getScoreboard());views.put(viewer.getUniqueId(),view);
            }
            Object board=nativeBoard(viewer),real=findTeam.invoke(board,entry);
            Object source=real==null ? defaults:real;
            for(Property property:properties) property.write().invoke(view.team(),property.read().invoke(source));
            boolean sameTeam=real!=null && real==findTeam.invoke(board,viewer.getName());
            String visibility=visibilityForViewer(((Enum<?>)getVisibility.invoke(source)).name(),sameTeam);
            String collision=collisionForViewer(((Enum<?>)getCollision.invoke(source)).name(),sameTeam);
            setVisibility.invoke(view.team(),getVisibility.getReturnType().getField(visibility).get(null));
            setCollision.invoke(view.team(),getCollision.getReturnType().getField(collision).get(null));
            setColor.invoke(view.team(),red);
            sender.send(viewer,createTeam.invoke(null,view.team(),first));
            if(!first) sender.send(viewer,addEntry.invoke(null,view.team(),entry,add));
        } catch(ReflectiveOperationException | RuntimeException exception) {
            warn(exception);clear(viewer);
        }
    }
    void clear(Player viewer) {
        View view=views.remove(viewer.getUniqueId());
        if(view==null || !viewer.isOnline()) return;
        try {
            sender.send(viewer,removeTeam.invoke(null,view.team()));
            // Use the current real team, including changes another plugin made while locked.
            Object real=findTeam.invoke(nativeBoard(viewer),view.entry());
            if(real!=null) sender.send(viewer,addEntry.invoke(null,real,view.entry(),add));
        } catch(ReflectiveOperationException | RuntimeException exception) { warn(exception); }
    }
    private void warn(Exception exception) {
        if(!warned) { warned=true;plugin.getLogger().warning("Private red highlight unavailable; retaining real teams: "+exception); }
    }
}
