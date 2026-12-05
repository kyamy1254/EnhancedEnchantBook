package net.akabox.enhancedenchantbook.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.UUID;

/** UTF-8 upgrades add missing settings, preserving explicit values, lists and comments. */
public final class ConfigFiles {
    private ConfigFiles() {}
    public record Loaded(Path path, YamlConfiguration yaml, String original, boolean changed) {}
    public static Loaded read(Path directory, String name) throws IOException {
        if (!name.matches("[a-z_]+\\.yml")) throw new IOException("Invalid config filename: " + name);
        Path path=directory.resolve(name);
        YamlConfiguration defaults=new YamlConfiguration();
        try (var stream=ConfigFiles.class.getResourceAsStream("/"+name)) {
            if(stream==null) throw new IOException("Missing bundled config: "+name);
            try(var reader=new InputStreamReader(stream,StandardCharsets.UTF_8)) { defaults.load(reader); }
        } catch(org.bukkit.configuration.InvalidConfigurationException ex) { throw new IOException(ex); }
        String original=Files.exists(path) ? Files.readString(path,StandardCharsets.UTF_8) : null;
        var yaml=new YamlConfiguration();
        try { if(original!=null) yaml.loadFromString(original); }
        catch(org.bukkit.configuration.InvalidConfigurationException ex) { throw new IOException("Invalid config: "+path,ex); }
        yaml.setDefaults(defaults);
        if(!name.startsWith("messages_")) ConfigValidator.validate(name,yaml,defaults);
        boolean changed=updateRequestedDefaults(name,yaml);
        changed |= BalanceDefaults.upgrade(name,yaml,defaults);
        changed |= mergeMissing(yaml,defaults);
        if(!name.startsWith("messages_")) ConfigValidator.validate(name,yaml,defaults);
        return new Loaded(path,yaml,original,original==null || changed);
    }
    /** Apply each requested stock update once; retain operator overrides and back up on save. */
    private static boolean updateRequestedDefaults(String name,YamlConfiguration yaml) {
        if(!name.equals("enchantments.yml")) return false;
        int version=yaml.contains("settings-version",true) ? yaml.getInt("settings-version"):0;
        if(version>=4) return false;
        if(version<1) replaceStock(yaml,"enchantments.telepathy.name","精神感応","自動回収");
        if(version<2) {
            replaceStock(yaml,"enchantments.trajectory_view.name","弾道観測","弾道予測");
            replaceStock(yaml,"enchantments.homing_shot.max-level",1,3);
            replaceStock(yaml,"enchantments.homing_shot.lock-cone-degrees",8,12);
            String retention="enchantments.homing_shot.lock-retain-cone-degrees";
            if(!yaml.contains(retention,true)) yaml.set(retention,Math.max(27,yaml.getDouble("enchantments.homing_shot.lock-cone-degrees",12)));
            String nearClip="enchantments.trajectory_view.preview-min-distance";
            if(!yaml.contains(nearClip,true)) yaml.set(nearClip,Math.min(4,yaml.getDouble("enchantments.trajectory_view.preview-range",32)/4d));
            String oldTurn="enchantments.homing_shot.turn-degrees-per-tick";
            if(yaml.contains(oldTurn,true)) {
                Object legacy=yaml.get(oldTurn);
                if(!(legacy instanceof Number number) || !Double.isFinite(number.doubleValue()) || number.doubleValue()<.1 || number.doubleValue()>30)
                    throw new IllegalArgumentException(oldTurn+" must be a finite number in [0.1,30]");
                for(int level=1;level<=3;level++) {
                    String key=oldTurn+"-lv"+level;
                    if(!yaml.contains(key,true)) yaml.set(key,Math.max(.1,Math.min(30,number.doubleValue()*level/2d)));
                }
                yaml.set(oldTurn,null);
            }
        }
        if(version<3) replaceStock(yaml,"enchantments.homing_shot.lock-range",32,64);
        // Auto Shot has three standard levels; both earlier stock caps must migrate.
        replaceStock(yaml,"enchantments.auto_shot.max-level",1,3);
        replaceStock(yaml,"enchantments.auto_shot.max-level",2,3);
        yaml.set("settings-version",4);
        return true;
    }
    private static void replaceStock(YamlConfiguration yaml,String key,Object oldValue,Object newValue) {
        if(!yaml.contains(key,true)) return;
        Object current=yaml.get(key);
        boolean same=current instanceof Number a && oldValue instanceof Number b ? a.doubleValue()==b.doubleValue():java.util.Objects.equals(current,oldValue);
        if(same) yaml.set(key,newValue);
    }
    public static boolean mergeMissing(YamlConfiguration yaml, YamlConfiguration defaults) {
        boolean changed=false;
        for(String key:defaults.getKeys(true)) {
            if(defaults.get(key) instanceof ConfigurationSection || yaml.contains(key,true)) continue;
            String parent=key;
            while(parent.contains(".")) {
                parent=parent.substring(0,parent.lastIndexOf('.'));
                if(yaml.contains(parent,true) && !yaml.isConfigurationSection(parent))
                    throw new IllegalArgumentException("Setting section must be an object: "+parent);
            }
            yaml.set(key,defaults.get(key));
            yaml.setComments(key,defaults.getComments(key));
            yaml.setInlineComments(key,defaults.getInlineComments(key));
            changed=true;
        }
        if(yaml.options().getHeader().isEmpty()) yaml.options().setHeader(defaults.options().getHeader());
        return changed;
    }
    public static void save(Loaded loaded) throws IOException {
        if(!loaded.changed()) return;
        saveYaml(loaded.path(), loaded.yaml(), loaded.original());
    }
    /** YAML設定ファイルをバックアップ付きでUTF-8アトミック保存する。 */
    public static void saveYaml(Path path, YamlConfiguration yaml) throws IOException {
        String current = Files.exists(path) ? Files.readString(path, StandardCharsets.UTF_8) : null;
        saveYaml(path, yaml, current);
    }
    private static void saveYaml(Path path, YamlConfiguration yaml, String expectedOriginal) throws IOException {
        Path directory = path.getParent();
        Files.createDirectories(directory);
        // Abort if the operator edited the file while the new snapshot was being validated.
        String current = Files.exists(path) ? Files.readString(path, StandardCharsets.UTF_8) : null;
        if(!java.util.Objects.equals(current, expectedOriginal)) throw new IOException("Config changed during upgrade: " + path);
        if(current != null) {
            Path backup = directory.resolve("config-backups").resolve(UUID.randomUUID().toString());
            Files.createDirectories(backup); Files.copy(path, backup.resolve(path.getFileName()));
        }
        Path temporary = Files.createTempFile(directory, "eeb-config-", ".tmp");
        try {
            Files.writeString(temporary, yaml.saveToString(), StandardCharsets.UTF_8);
            try { Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch(AtomicMoveNotSupportedException ex) { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temporary); }
    }
}
