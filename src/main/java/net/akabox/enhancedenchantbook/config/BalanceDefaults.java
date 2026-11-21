package net.akabox.enhancedenchantbook.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** User-authorized balance update replaces stock numbers once; operator overrides and gear remain intact. */
final class BalanceDefaults {
    private BalanceDefaults() {}
    static boolean upgrade(String name,YamlConfiguration yaml,ConfigurationSection defaults) throws IOException {
        if(name.startsWith("messages_") || !defaults.contains("balance-version")
                || yaml.contains("balance-version",true) && yaml.getInt("balance-version")>=1) return false;
        YamlConfiguration prior=new YamlConfiguration();
        try(var input=BalanceDefaults.class.getResourceAsStream("/balance-previous-defaults.yml")) {
            if(input==null) throw new IOException("Missing balance migration baseline");
            try(var reader=new InputStreamReader(input,StandardCharsets.UTF_8)) {prior.load(reader);}
        } catch(org.bukkit.configuration.InvalidConfigurationException ex) {throw new IOException(ex);}
        var section=prior.getConfigurationSection(name.replace(".yml",""));
        if(section!=null) for(String key:section.getKeys(true)) {
            if(section.get(key) instanceof ConfigurationSection) continue;
            if(!yaml.contains(key,true)) continue;
            Object current=yaml.get(key),old=section.get(key);
            if(current instanceof Number a && old instanceof Number b && a.doubleValue()==b.doubleValue()) yaml.set(key,defaults.get(key));
        }
        yaml.set("balance-version",1);return true;
    }
}
