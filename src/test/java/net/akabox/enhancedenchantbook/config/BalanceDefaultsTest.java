package net.akabox.enhancedenchantbook.config;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
class BalanceDefaultsTest {
    @TempDir Path directory;
    @Test void priorStockPricesChancesAndCapsUpgradeOnceWithOriginalBackup() throws Exception {
        String original="villagers:\n  librarian-master-chance: 0.35\nfishing:\n  treasure-chance: 0.15\n";
        Files.writeString(directory.resolve("loot.yml"),original);
        var loaded=ConfigFiles.read(directory,"loot.yml");assertEquals(.05,loaded.yaml().getDouble("villagers.librarian-master-chance"));
        assertEquals(.03,loaded.yaml().getDouble("fishing.treasure-chance"));ConfigFiles.save(loaded);
        assertFalse(ConfigFiles.read(directory,"loot.yml").changed());
        try(var files=Files.walk(directory.resolve("config-backups"))) {assertTrue(files.filter(Files::isRegularFile).anyMatch(p->{try{return Files.readString(p).equals(original);}catch(Exception e){return false;}}));}
    }
    @Test void customValuesAndPostUpgradeChoicesAreNeverOverwritten() throws Exception {
        Files.writeString(directory.resolve("enchantments.yml"),"settings-version: 4\nenchantments:\n  agility:\n    speed-bonus-lv1: 0.03\n  auto_shot:\n    cooldown-ms: 1200\n");
        var loaded=ConfigFiles.read(directory,"enchantments.yml");assertEquals(.03,loaded.yaml().getDouble("enchantments.agility.speed-bonus-lv1"));
        assertEquals(1200,loaded.yaml().getInt("enchantments.auto_shot.cooldown-ms"));ConfigFiles.save(loaded);
        loaded.yaml().set("enchantments.agility.speed-bonus-lv1",.05);loaded.yaml().save(loaded.path().toFile());
        assertEquals(.05,ConfigFiles.read(directory,"enchantments.yml").yaml().getDouble("enchantments.agility.speed-bonus-lv1"));
    }
    @Test void defaultEquivalentOldConfigsReallyApplyTheNewCombatAndVanillaValues() throws Exception {
        Files.writeString(directory.resolve("enchantments.yml"),"settings-version: 4\nenchantments:\n  agility:\n    speed-bonus-lv1: 0.05\n  auto_shot:\n    cooldown-ms: 1000\n");
        var enchants=ConfigFiles.read(directory,"enchantments.yml").yaml();assertEquals(.01,enchants.getDouble("enchantments.agility.speed-bonus-lv1"));
        assertEquals(400,enchants.getInt("enchantments.auto_shot.cooldown-ms"));
        Files.writeString(directory.resolve("vanilla_limits.yml"),"enabled: true\nlimits:\n  protection: 10\n  efficiency: 10\n  quick_charge: 5\n");
        var limits=ConfigFiles.read(directory,"vanilla_limits.yml").yaml();assertEquals(6,limits.getInt("limits.protection"));assertEquals(8,limits.getInt("limits.efficiency"));assertEquals(3,limits.getInt("limits.quick_charge"));
    }
}
