package net.akabox.eebtest;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import javax.tools.ToolProvider;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Real ServerPlayer with an in-memory transport; independent of client protocol versions. */
final class NativeTestPlayer {
    private static Object transport;
    @SuppressWarnings("unchecked")
    static List<String> drainBreakEffects() {
        try { return (List<String>)transport.getClass().getMethod("drainBreakEffects").invoke(transport); }
        catch(ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
    }
    @SuppressWarnings("unchecked")
    static List<String> drainSounds() {
        try { return (List<String>)transport.getClass().getMethod("drainSounds").invoke(transport); }
        catch(ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
    }
    @SuppressWarnings("unchecked")
    static List<String> drainParticles() {
        try { return (List<String>)transport.getClass().getMethod("drainParticles").invoke(transport); }
        catch(ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
    }
    @SuppressWarnings("unchecked")
    static List<String> drainGlows() {
        try { return (List<String>)transport.getClass().getMethod("drainGlows").invoke(transport); }
        catch(ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
    }
    @SuppressWarnings("unchecked")
    static List<String> drainSubtitles() {
        try { return (List<String>)transport.getClass().getMethod("drainSubtitles").invoke(transport); }
        catch(ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    @SuppressWarnings("unchecked")
    static List<double[]> drainGrowthPoints() {
        try { return (List<double[]>)transport.getClass().getMethod("drainGrowthPoints").invoke(transport); }
        catch(ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
    }
    @SuppressWarnings("unchecked")
    static List<String> drainTargetTeams() {
        try { return (List<String>)transport.getClass().getMethod("drainTargetTeams").invoke(transport); }
        catch(ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
    }
    static void usingBow(Player player,boolean start) {
        try {
            Object handle=player.getClass().getMethod("getHandle").invoke(player);
            if(start) {
                Class<?> hand=Class.forName("net.minecraft.world.InteractionHand");
                handle.getClass().getMethod("startUsingItem",hand).invoke(handle,hand.getField("MAIN_HAND").get(null));
            } else handle.getClass().getMethod("stopUsingItem").invoke(handle);
        } catch(ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
    }
    static Player create(World world, Path directory) throws Exception {
        Files.createDirectories(directory);
        String source = """
            package net.akabox.eebtest.memory;
            import net.minecraft.network.*;
            import net.minecraft.network.protocol.*;
            import io.netty.channel.*;
            import io.netty.channel.embedded.EmbeddedChannel;
            public final class MemoryConnection extends Connection {
                private final java.util.List<String> breaks = new java.util.ArrayList<>();
                private final java.util.List<String> sounds = new java.util.ArrayList<>();
                public java.util.List<String> drainSounds() {
                    var result=java.util.List.copyOf(sounds); sounds.clear(); return result;
                }
                private final java.util.List<String> particles = new java.util.ArrayList<>();
                public java.util.List<String> drainParticles() {
                    var result=java.util.List.copyOf(particles); particles.clear(); return result;
                }
                private final java.util.List<String> glows = new java.util.ArrayList<>();
                public java.util.List<String> drainGlows() {
                    var result=java.util.List.copyOf(glows);glows.clear();return result;
                }
                private final java.util.List<String> subtitles=new java.util.ArrayList<>();
                public java.util.List<String> drainSubtitles() {
                    var result=java.util.List.copyOf(subtitles);subtitles.clear();return result;
                }
                private static String subtitleText(Object packet) {
                    try {
                        Object text;
                        try { text=packet.getClass().getMethod("getText").invoke(packet); }
                        catch(NoSuchMethodException newer) { text=packet.getClass().getMethod("text").invoke(packet); }
                        return ((net.minecraft.network.chat.Component)text).getString();
                    } catch(ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
                }
                private final java.util.List<double[]> growthPoints=new java.util.ArrayList<>();
                public java.util.List<double[]> drainGrowthPoints() {
                    var result=java.util.List.copyOf(growthPoints);growthPoints.clear();return result;
                }
                private final java.util.List<String> targetTeams=new java.util.ArrayList<>();
                public java.util.List<String> drainTargetTeams() {
                    var result=java.util.List.copyOf(targetTeams);targetTeams.clear();return result;
                }
                private static String teamColor(Object parameters) {
                    try {
                        Object color;
                        try { color=parameters.getClass().getMethod("getColor").invoke(parameters); }
                        catch(NoSuchMethodException newerVersion) { color=parameters.getClass().getMethod("color").invoke(parameters); }
                        if(color instanceof java.util.Optional<?> optional) color=optional.orElse(null);
                        return color instanceof Enum<?> value ? value.name():"NONE";
                    } catch(ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
                }
                private void record(Packet<?> packet) {
                    if(packet.getClass().getSimpleName().equals("ClientboundSetSubtitleTextPacket"))
                        subtitles.add(subtitleText(packet));
                    if(packet instanceof net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket team)
                        targetTeams.add(team.getName()+"|"+team.getTeamAction()+"|"+team.getPlayerAction()+"|"
                                +team.getParameters().map(MemoryConnection::teamColor).orElse("NONE")+"|"+String.join(",",team.getPlayers()));
                    if(packet instanceof net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket particle
                            && particle.getParticle().getType()==net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER)
                        growthPoints.add(new double[]{particle.getX(),particle.getY(),particle.getZ()});
                    if(packet instanceof net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket metadata)
                        for(var value:metadata.packedItems()) if(value.id()==0 && value.value() instanceof Byte flags)
                            glows.add(metadata.id()+":"+((flags&0x40)!=0));
                    if(packet instanceof net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket particle)
                        particles.add(net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(particle.getParticle().getType()).toString());
                    if(packet instanceof net.minecraft.network.protocol.game.ClientboundSoundPacket sound)
                        sounds.add(sound.getSound().value().location().toString());
                    if(!packet.getClass().getSimpleName().equals("ClientboundLevelEventPacket")) return;
                    try {
                        if(((Number)packet.getClass().getMethod("getType").invoke(packet)).intValue()==2001)
                            breaks.add(packet.getClass().getMethod("getPos").invoke(packet).toString());
                    } catch(ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
                }
                public java.util.List<String> drainBreakEffects() {
                    var result=java.util.List.copyOf(breaks); breaks.clear(); return result;
                }
                public MemoryConnection() {
                    super(PacketFlow.SERVERBOUND);
                    channel = new EmbeddedChannel();
                    address = new java.net.InetSocketAddress("127.0.0.1", 25580);
                }
                @Override public <T extends PacketListener> void setupInboundProtocol(ProtocolInfo<T> protocol, T listener) {
                    try {
                        var field = Connection.class.getDeclaredField("packetListener");
                        field.setAccessible(true); field.set(this, listener);
                    } catch (ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
                }
                @Override public void setupOutboundProtocol(ProtocolInfo<?> protocol) {}
                @Override public void send(Packet<?> packet) { record(packet); }
                @Override public void send(Packet<?> packet, ChannelFutureListener listener) { record(packet); }
                @Override public void send(Packet<?> packet, ChannelFutureListener listener, boolean flush) { record(packet); }
                @Override public void flushChannel() {}
            }
            """;
        Path sourceFile = directory.resolve("MemoryConnection.java"); Files.writeString(sourceFile,source,StandardCharsets.UTF_8);
        List<String> jars = new ArrayList<>();
        for (String root : List.of("versions", "libraries")) try (var files = Files.walk(Path.of(root))) {
            files.filter(p -> p.toString().endsWith(".jar")).forEach(p -> jars.add(p.toAbsolutePath().toString()));
        }
        var compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new IllegalStateException("Integration tests require a JDK 25, not a JRE");
        int code = compiler.run(null,null,null,"-proc:none","-encoding","UTF-8","-classpath",String.join(java.io.File.pathSeparator,jars),
                "-d",directory.toString(),sourceFile.toString());
        if (code != 0) throw new IllegalStateException("Could not compile the test transport for " + Bukkit.getVersion());
        ClassLoader parent = NativeTestPlayer.class.getClassLoader();
        // Lifetime matches the test server; leave loader open while the player is connected.
        var loader = new URLClassLoader(new java.net.URL[]{directory.toUri().toURL()},parent);
        Object connection = loader.loadClass("net.akabox.eebtest.memory.MemoryConnection").getConstructor().newInstance();
        transport=connection;
        Object server = Bukkit.getServer().getClass().getMethod("getServer").invoke(Bukkit.getServer());
        Object level = world.getClass().getMethod("getHandle").invoke(world);
        Class<?> profileClass=Class.forName("com.mojang.authlib.GameProfile");
        Object profile=profileClass.getConstructor(UUID.class,String.class).newInstance(UUID.nameUUIDFromBytes("EEBTest".getBytes(StandardCharsets.UTF_8)),"EEBTest");
        Class<?> informationClass=Class.forName("net.minecraft.server.level.ClientInformation");
        Object information=informationClass.getMethod("createDefault").invoke(null);
        Class<?> serverClass=Class.forName("net.minecraft.server.MinecraftServer");
        Class<?> levelClass=Class.forName("net.minecraft.server.level.ServerLevel");
        Class<?> playerClass=Class.forName("net.minecraft.server.level.ServerPlayer");
        Object player=playerClass.getConstructor(serverClass,levelClass,profileClass,informationClass).newInstance(server,level,profile,information);
        Class<?> cookieClass=Class.forName("net.minecraft.server.network.CommonListenerCookie");
        Object cookie=cookieClass.getMethod("createInitial",profileClass,boolean.class).invoke(null,profile,false);
        Object list=serverClass.getMethod("getPlayerList").invoke(server);
        Class.forName("net.minecraft.server.players.PlayerList").getMethod("placeNewPlayer",Class.forName("net.minecraft.network.Connection"),playerClass,cookieClass)
                .invoke(list,connection,player,cookie);
        return (Player)playerClass.getMethod("getBukkitEntity").invoke(player);
    }
}
