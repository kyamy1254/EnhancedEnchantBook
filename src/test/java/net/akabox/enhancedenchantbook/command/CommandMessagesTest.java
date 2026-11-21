package net.akabox.enhancedenchantbook.command;

import net.akabox.enhancedenchantbook.config.ConfigFiles;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;

class CommandMessagesTest {
    @TempDir Path directory;
    @Test void existingPrefixesAndCustomStylesSurviveTheCommandMessageUpgrade() throws Exception {
        for(String language:List.of("ja","en")) {
            String name="messages_"+language+".yml";
            String original="# operator message\nprefix: 'custom-prefix '\nstyle-error: 'custom-error '\n";
            Files.writeString(directory.resolve(name),original);
            var loaded=ConfigFiles.read(directory,name); ConfigFiles.save(loaded);
            assertEquals("custom-prefix ",loaded.yaml().getString("prefix"));
            assertEquals("custom-error ",loaded.yaml().getString("style-error"));
            assertTrue(loaded.yaml().contains("command-help-title-admin",true));
            assertTrue(Files.readString(loaded.path()).contains("operator message"));
            assertFalse(ConfigFiles.read(directory,name).changed());
        }
        try(var files=Files.walk(directory.resolve("config-backups"))) {
            assertEquals(2,files.filter(Files::isRegularFile).count());
        }
    }
    @Test void bothLanguagesHaveTheSameCommandFieldsAndPlaceholders() throws Exception {
        YamlConfiguration ja=ConfigFiles.read(directory,"messages_ja.yml").yaml();
        YamlConfiguration en=ConfigFiles.read(directory,"messages_en.yml").yaml();
        Set<String> jaKeys=new TreeSet<>(),enKeys=new TreeSet<>();
        for(String key:ja.getKeys(false)) if(key.startsWith("command-") || key.startsWith("style-") || key.startsWith("panel-") || key.equals("gui-view-only")) jaKeys.add(key);
        for(String key:en.getKeys(false)) if(key.startsWith("command-") || key.startsWith("style-") || key.startsWith("panel-") || key.equals("gui-view-only")) enKeys.add(key);
        assertFalse(jaKeys.isEmpty()); assertEquals(jaKeys,enKeys);
        Pattern placeholders=Pattern.compile("\\{[a-z-]+}");
        for(String key:jaKeys) {
            assertNotNull(ja.getString(key),key); assertNotNull(en.getString(key),key);
            assertFalse(ja.getString(key).isBlank(),key); assertFalse(en.getString(key).isBlank(),key);
            assertEquals(placeholders.matcher(ja.getString(key)).results().map(match->match.group()).sorted().toList(),
                    placeholders.matcher(en.getString(key)).results().map(match->match.group()).sorted().toList(),key);
        }
    }
}
