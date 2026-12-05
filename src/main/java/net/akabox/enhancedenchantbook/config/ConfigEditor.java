package net.akabox.enhancedenchantbook.config;

import org.bukkit.configuration.Configuration;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

/**
 * 4つのYAML設定ファイル（config / enchantments / vanilla_limits / loot）の
 * 閲覧・検証付き編集（一時適用 / ファイル保存）・リセットを一括管理するエディタ。
 */
public final class ConfigEditor {

    /** 変更の反映方式。 */
    public enum PersistenceMode {
        TEMP,
        SAVE
    }

    /** 設定項目のスナップショット情報。 */
    public record SettingInfo(
            String key,
            String fileName,
            String yamlPath,
            Object currentValue,
            Object defaultValue,
            Object persistedValue,
            String typeName,
            String description,
            boolean modifiedFromDefault,
            boolean temporary,
            boolean restartRequired
    ) {}

    /** 編集・リセット操作の結果。 */
    public record EditResult(SettingInfo info, Object previousValue, PersistenceMode mode) {}

    /** 一時変更一括保存の結果。 */
    public record SaveResult(List<String> savedFiles, int savedKeyCount) {}

    private static final Set<String> EXCLUDED_KEYS = Set.of("balance-version", "settings-version", "display-color");

    private static final List<String> TIER_CHOICES = List.of(
            "COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC"
    );
    private static final List<String> ACTIVATION_MODES = List.of("ALWAYS", "SNEAK", "NOT_SNEAK");
    private static final List<String> GAUGE_STYLES = List.of("SUBTITLE", "BOSS_BAR");
    private static final List<String> PREVIEW_PARTICLES = List.of("HAPPY_VILLAGER", "END_ROD", "ELECTRIC_SPARK");
    private static final List<String> DRAGON_PARTS = List.of("HEAD", "BODY");
    private static final List<String> GAUGE_COLORS = List.of("DARK_GRAY", "RED", "GREEN", "YELLOW", "AQUA", "GOLD", "WHITE");

    private record ManagedFile(
            String scope,
            String fileName,
            Path path,
            boolean stripPrefix,
            YamlConfiguration working,
            YamlConfiguration persisted,
            YamlConfiguration defaults
    ) {
        String toYamlPath(String fullKey) {
            if (!stripPrefix) {
                return fullKey;
            }
            return fullKey.substring(scope.length() + 1);
        }

        String toFullKey(String yamlPath) {
            return stripPrefix ? scope + "." + yamlPath : yamlPath;
        }
    }

    private final Path dataDirectory;
    private final Map<String, ManagedFile> filesByScope;

    public ConfigEditor(Path dataDirectory,
                        YamlConfiguration config,
                        YamlConfiguration enchantments,
                        YamlConfiguration vanillaLimits,
                        YamlConfiguration loot) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
        Map<String, ManagedFile> map = new LinkedHashMap<>();
        registerFile(map, "config", "config.yml", true, config);
        registerFile(map, "enchantments", "enchantments.yml", false, enchantments);
        registerFile(map, "vanilla_limits", "vanilla_limits.yml", true, vanillaLimits);
        registerFile(map, "loot", "loot.yml", true, loot);
        this.filesByScope = Collections.unmodifiableMap(map);
    }

    private void registerFile(Map<String, ManagedFile> map, String scope, String fileName,
                              boolean stripPrefix, YamlConfiguration working) {
        Objects.requireNonNull(working, fileName + " must not be null");
        YamlConfiguration defaults = extractDefaults(working);
        YamlConfiguration persisted = cloneYaml(working, defaults);
        map.put(scope, new ManagedFile(scope, fileName, dataDirectory.resolve(fileName),
                stripPrefix, working, persisted, defaults));
    }

    /** 編集可能な全設定キーを昇順で返す。 */
    public List<String> allKeys() {
        TreeSet<String> keys = new TreeSet<>();
        for (ManagedFile file : filesByScope.values()) {
            collectKeys(file, file.defaults, keys);
            collectKeys(file, file.persisted, keys);
            collectKeys(file, file.working, keys);
        }
        return List.copyOf(keys);
    }

    private static void collectKeys(ManagedFile file, Configuration source, Set<String> out) {
        if (source == null) {
            return;
        }
        for (String yamlPath : source.getKeys(true)) {
            if (isExcludedYamlPath(file, yamlPath)) {
                continue;
            }
            Object value = source.get(yamlPath);
            if (value instanceof ConfigurationSection) {
                continue;
            }
            out.add(file.toFullKey(yamlPath));
        }
    }

    private static boolean isExcludedYamlPath(ManagedFile file, String yamlPath) {
        if (EXCLUDED_KEYS.contains(yamlPath)) {
            return true;
        }
        // enchantments.yml のルート直下以外は設定項目だが、念のため defaults にない未知サブキーは維持しつつ
        // システムバージョンキーは常に除外する。
        return "enchantments.yml".equals(file.fileName) && !yamlPath.startsWith("enchantments.");
    }

    /** 指定キーの詳細情報を返す。 */
    public Optional<SettingInfo> inspect(String rawKey, String language) {
        ResolvedKey resolved = resolve(rawKey);
        if (resolved == null) {
            return Optional.empty();
        }
        return Optional.of(buildInfo(resolved.file, resolved.yamlPath, resolved.fullKey, language));
    }

    /** 条件に一致する設定項目一覧を返す（filter が null/空/all の場合は全件）。 */
    public List<SettingInfo> list(String filter, String language) {
        String normalized = filter == null ? "" : filter.trim().toLowerCase(Locale.ROOT);
        boolean showAll = normalized.isEmpty() || "all".equals(normalized);
        List<SettingInfo> results = new ArrayList<>();
        for (String fullKey : allKeys()) {
            if (!showAll && !matchesFilter(fullKey, normalized)) {
                continue;
            }
            inspect(fullKey, language).ifPresent(results::add);
        }
        return results;
    }

    private static boolean matchesFilter(String fullKey, String normalizedFilter) {
        String lower = fullKey.toLowerCase(Locale.ROOT);
        if (Set.of("config", "enchantments", "vanilla_limits", "loot").contains(normalizedFilter)) {
            return lower.startsWith(normalizedFilter + ".");
        }
        return lower.startsWith(normalizedFilter) || lower.contains(normalizedFilter);
    }

    /** 既定値と異なる項目、または一時変更中の項目一覧を返す。 */
    public List<SettingInfo> diff(String language) {
        List<SettingInfo> changed = new ArrayList<>();
        for (String fullKey : allKeys()) {
            SettingInfo info = inspect(fullKey, language).orElse(null);
            if (info != null && (info.temporary() || info.modifiedFromDefault())) {
                changed.add(info);
            }
        }
        return changed;
    }

    /**
     * 指定キーに新しい値を検証付きで適用する。
     * 失敗時はメモリ上の値もファイルも一切変更せず例外を送出する。
     */
    public EditResult edit(String rawKey, String rawValue, PersistenceMode mode, String language) throws IOException {
        Objects.requireNonNull(mode, "mode");
        ResolvedKey resolved = requireKey(rawKey, language);
        ManagedFile file = resolved.file;
        String yamlPath = resolved.yamlPath;

        Object currentValue = file.working.get(yamlPath);
        Object expectedTypeSample = resolveExpectedSample(file, yamlPath, currentValue);
        Object parsedValue = parseValue(resolved.fullKey, yamlPath, rawValue, expectedTypeSample, currentValue, language);

        validateCandidate(file, yamlPath, parsedValue, mode);

        if (mode == PersistenceMode.SAVE) {
            YamlConfiguration diskNext = cloneYaml(file.persisted, file.defaults);
            diskNext.set(yamlPath, parsedValue);
            copyDefaultsCommentsIfNeeded(diskNext, file.defaults, yamlPath);
            ConfigFiles.saveYaml(file.path, diskNext);
            file.persisted.set(yamlPath, cloneValue(parsedValue));
            copyDefaultsCommentsIfNeeded(file.persisted, file.defaults, yamlPath);
        }

        file.working.set(yamlPath, cloneValue(parsedValue));
        SettingInfo updated = buildInfo(file, yamlPath, resolved.fullKey, language);
        return new EditResult(updated, currentValue, mode);
    }

    /**
     * 指定キーを既定値へ戻す。
     */
    public EditResult reset(String rawKey, PersistenceMode mode, String language) throws IOException {
        Objects.requireNonNull(mode, "mode");
        ResolvedKey resolved = requireKey(rawKey, language);
        ManagedFile file = resolved.file;
        String yamlPath = resolved.yamlPath;

        if (!file.defaults.contains(yamlPath, true)) {
            throw new IllegalArgumentException("ja".equalsIgnoreCase(language)
                    ? "この項目には既定値が定義されていません: " + resolved.fullKey
                    : "No default value is defined for key: " + resolved.fullKey);
        }

        Object defaultValue = cloneValue(file.defaults.get(yamlPath));
        Object previousValue = file.working.get(yamlPath);

        validateCandidate(file, yamlPath, defaultValue, mode);

        if (mode == PersistenceMode.SAVE) {
            YamlConfiguration diskNext = cloneYaml(file.persisted, file.defaults);
            diskNext.set(yamlPath, cloneValue(defaultValue));
            ConfigFiles.saveYaml(file.path, diskNext);
            file.persisted.set(yamlPath, cloneValue(defaultValue));
        }

        file.working.set(yamlPath, cloneValue(defaultValue));
        SettingInfo updated = buildInfo(file, yamlPath, resolved.fullKey, language);
        return new EditResult(updated, previousValue, mode);
    }

    /**
     * メモリ上の一時変更をファイルへ保存する。
     */
    public SaveResult saveTemporary(String fileScope) throws IOException {
        String normalizedScope = (fileScope == null || fileScope.isBlank())
                ? "all"
                : fileScope.trim().toLowerCase(Locale.ROOT);
        if (!"all".equals(normalizedScope) && !filesByScope.containsKey(normalizedScope)) {
            throw new IllegalArgumentException("Unknown config scope: " + fileScope);
        }

        List<ManagedFile> targets = new ArrayList<>();
        Map<ManagedFile, Integer> tempCountByFile = new LinkedHashMap<>();
        for (ManagedFile file : filesByScope.values()) {
            if (!"all".equals(normalizedScope) && !file.scope.equals(normalizedScope)) {
                continue;
            }
            int tempKeys = countTemporaryKeys(file);
            if (tempKeys > 0) {
                // 保存前にメモリ上構成全体の妥当性を再検証
                ConfigValidator.validate(file.fileName, file.working, file.defaults);
                targets.add(file);
                tempCountByFile.put(file, tempKeys);
            }
        }

        List<String> savedFiles = new ArrayList<>();
        int totalSavedKeys = 0;
        for (ManagedFile file : targets) {
            YamlConfiguration snapshot = cloneYaml(file.working, file.defaults);
            ConfigFiles.saveYaml(file.path, snapshot);
            syncPersisted(file, snapshot);
            savedFiles.add(file.fileName);
            totalSavedKeys += tempCountByFile.get(file);
        }
        return new SaveResult(List.copyOf(savedFiles), totalSavedKeys);
    }

    /** 指定キーに対するTAB補完用の値候補リストを返す。 */
    public List<String> suggestValues(String rawKey) {
        ResolvedKey resolved = resolve(rawKey);
        if (resolved == null) {
            return List.of();
        }
        String fullKey = resolved.fullKey;
        String yamlPath = resolved.yamlPath;
        Object current = resolved.file.working.get(yamlPath);
        Object def = resolved.file.defaults.get(yamlPath);
        Object sample = resolveExpectedSample(resolved.file, yamlPath, current);

        if (sample instanceof Boolean) {
            return List.of("true", "false");
        }
        if ("config.language".equals(fullKey)) {
            return List.of("ja", "en");
        }
        if (yamlPath.endsWith(".tier")) {
            return TIER_CHOICES;
        }
        if (yamlPath.endsWith("activation-mode")) {
            return ACTIVATION_MODES;
        }
        if (yamlPath.endsWith("charge-gauge-style")) {
            return GAUGE_STYLES;
        }
        if (yamlPath.endsWith("preview-particle")) {
            return PREVIEW_PARTICLES;
        }
        if (yamlPath.endsWith("dragon-target-part")) {
            return DRAGON_PARTS;
        }

        LinkedHashSet<String> choices = new LinkedHashSet<>();
        if (yamlPath.contains("charge-gauge-") && yamlPath.endsWith("-color")) {
            addFormattedChoice(choices, current);
            addFormattedChoice(choices, def);
            choices.addAll(GAUGE_COLORS);
            return List.copyOf(choices);
        }
        if (sample instanceof List<?> || current instanceof List<?>) {
            addFormattedChoice(choices, current);
            addFormattedChoice(choices, def);
            if (current instanceof List<?> list && !list.isEmpty()) {
                choices.add("-" + list.getFirst());
            }
            choices.add("+minecraft:chests/");
            return List.copyOf(choices);
        }

        addFormattedChoice(choices, current);
        addFormattedChoice(choices, def);
        return List.copyOf(choices);
    }

    /** 一時変更または既定値と異なる設定が1件でもあるかを返す。 */
    public boolean hasTemporaryChanges() {
        for (ManagedFile file : filesByScope.values()) {
            if (countTemporaryKeys(file) > 0) {
                return true;
            }
        }
        return false;
    }

    /** 値の表示用文字列フォーマット。 */
    public static String formatValue(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof List<?> list) {
            if (list.isEmpty()) {
                return "[]";
            }
            List<String> items = new ArrayList<>(list.size());
            for (Object item : list) {
                items.add(String.valueOf(item));
            }
            return String.join(",", items);
        }
        return String.valueOf(value);
    }

    /** サーバー再起動を伴う設定項目かどうかを返す。 */
    public static boolean requiresRestart(String fullKey) {
        if (fullKey == null) {
            return false;
        }
        return fullKey.startsWith("config.datapack.")
                || "enchantments.overload.extra-charge-seconds".equals(fullKey)
                || (fullKey.startsWith("enchantments.")
                && (fullKey.endsWith(".enabled") || fullKey.endsWith(".max-level") || fullKey.endsWith(".tier")));
    }

    private void validateCandidate(ManagedFile file, String yamlPath, Object parsedValue, PersistenceMode mode) {
        YamlConfiguration workingNext = cloneYaml(file.working, file.defaults);
        workingNext.set(yamlPath, cloneValue(parsedValue));
        ConfigValidator.validate(file.fileName, workingNext, file.defaults);

        if (mode == PersistenceMode.SAVE) {
            YamlConfiguration diskNext = cloneYaml(file.persisted, file.defaults);
            diskNext.set(yamlPath, cloneValue(parsedValue));
            ConfigValidator.validate(file.fileName, diskNext, file.defaults);
        }
    }

    private static void syncPersisted(ManagedFile file, YamlConfiguration latest) {
        for (String existingKey : new ArrayList<>(file.persisted.getKeys(false))) {
            file.persisted.set(existingKey, null);
        }
        for (String key : latest.getKeys(true)) {
            Object val = latest.get(key);
            if (!(val instanceof ConfigurationSection)) {
                file.persisted.set(key, cloneValue(val));
            }
        }
    }

    private int countTemporaryKeys(ManagedFile file) {
        int count = 0;
        for (String fullKey : allKeysForFile(file)) {
            String yamlPath = file.toYamlPath(fullKey);
            Object cur = file.working.get(yamlPath);
            Object saved = file.persisted.get(yamlPath);
            if (!valuesEqual(cur, saved)) {
                count++;
            }
        }
        return count;
    }

    private List<String> allKeysForFile(ManagedFile file) {
        TreeSet<String> keys = new TreeSet<>();
        collectKeys(file, file.defaults, keys);
        collectKeys(file, file.persisted, keys);
        collectKeys(file, file.working, keys);
        return List.copyOf(keys);
    }

    private SettingInfo buildInfo(ManagedFile file, String yamlPath, String fullKey, String language) {
        Object current = file.working.get(yamlPath);
        Object def = file.defaults.contains(yamlPath, true) ? file.defaults.get(yamlPath) : null;
        Object persisted = file.persisted.get(yamlPath);
        boolean modified = def != null && !valuesEqual(current, def);
        boolean temp = !valuesEqual(current, persisted);
        String typeName = describeType(fullKey, yamlPath, resolveExpectedSample(file, yamlPath, current), language);
        String desc = ConfigDescriptions.describe(fullKey, file.defaults, yamlPath, language);
        return new SettingInfo(
                fullKey,
                file.fileName,
                yamlPath,
                current,
                def,
                persisted,
                typeName,
                desc,
                modified,
                temp,
                requiresRestart(fullKey)
        );
    }

    private ResolvedKey requireKey(String rawKey, String language) {
        ResolvedKey resolved = resolve(rawKey);
        if (resolved == null) {
            throw new IllegalArgumentException("ja".equalsIgnoreCase(language)
                    ? "指定された設定項目が見つかりません: " + rawKey
                    : "Unknown configuration key: " + rawKey);
        }
        return resolved;
    }

    private ResolvedKey resolve(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return null;
        }
        String normalized = rawKey.trim();
        int dot = normalized.indexOf('.');
        if (dot <= 0) {
            return null;
        }
        String scope = normalized.substring(0, dot).toLowerCase(Locale.ROOT);
        ManagedFile file = filesByScope.get(scope);
        if (file == null) {
            return null;
        }
        String remainder = normalized.substring(dot + 1);
        if (remainder.isBlank()) {
            return null;
        }
        String canonicalKey = scope + "." + remainder;
        String yamlPath = file.toYamlPath(canonicalKey);
        if (isExcludedYamlPath(file, yamlPath)) {
            return null;
        }
        boolean exists = file.defaults.contains(yamlPath, true)
                || file.working.contains(yamlPath, true)
                || file.persisted.contains(yamlPath, true);
        if (!exists) {
            return null;
        }
        Object sample = file.working.get(yamlPath);
        if (sample instanceof ConfigurationSection) {
            return null;
        }
        return new ResolvedKey(file, yamlPath, canonicalKey);
    }

    private record ResolvedKey(ManagedFile file, String yamlPath, String fullKey) {}

    private static Object resolveExpectedSample(ManagedFile file, String yamlPath, Object fallbackCurrent) {
        if (file.defaults.contains(yamlPath, true)) {
            Object def = file.defaults.get(yamlPath);
            if (def != null) {
                return def;
            }
        }
        if (fallbackCurrent != null) {
            return fallbackCurrent;
        }
        if (yamlPath.startsWith("limits.")) {
            return 1;
        }
        if (yamlPath.startsWith("enchanting_table.overlevel-chance-multipliers.")) {
            return 1.0;
        }
        return "";
    }

    private static Object parseValue(String fullKey, String yamlPath, String rawValue,
                                     Object expectedSample, Object currentValue, String language) {
        if (rawValue == null) {
            throw new IllegalArgumentException("Value cannot be null");
        }
        String trimmed = rawValue.trim();

        if (expectedSample instanceof Boolean) {
            if ("true".equalsIgnoreCase(trimmed)) {
                return Boolean.TRUE;
            }
            if ("false".equalsIgnoreCase(trimmed)) {
                return Boolean.FALSE;
            }
            throw new IllegalArgumentException("ja".equalsIgnoreCase(language)
                    ? "true または false を指定してください。"
                    : "Expected true or false.");
        }

        if (expectedSample instanceof Number) {
            double parsed;
            try {
                parsed = Double.parseDouble(trimmed);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("ja".equalsIgnoreCase(language)
                        ? "有効な数値を指定してください: " + rawValue
                        : "Expected a finite number: " + rawValue);
            }
            if (!Double.isFinite(parsed)) {
                throw new IllegalArgumentException("ja".equalsIgnoreCase(language)
                        ? "有限の数値を指定してください。"
                        : "Expected a finite number.");
            }
            if ((expectedSample instanceof Integer || expectedSample instanceof Long)
                    && !yamlPath.endsWith("tick-limit-ms")) {
                if (parsed != Math.rint(parsed) || parsed < Integer.MIN_VALUE || parsed > Integer.MAX_VALUE) {
                    throw new IllegalArgumentException("ja".equalsIgnoreCase(language)
                            ? "整数を指定してください: " + rawValue
                            : "Expected an integer: " + rawValue);
                }
                return (int) Math.round(parsed);
            }
            return parsed;
        }

        if (expectedSample instanceof List<?>) {
            return parseListValue(trimmed, currentValue);
        }

        String text = trimmed;
        if (text.length() >= 2 && ((text.startsWith("\"") && text.endsWith("\""))
                || (text.startsWith("'") && text.endsWith("'")))) {
            text = text.substring(1, text.length() - 1);
        }
        if ("config.language".equals(fullKey)) {
            return text.toLowerCase(Locale.ROOT);
        }
        if (yamlPath.endsWith(".tier") || yamlPath.endsWith("activation-mode")
                || yamlPath.endsWith("charge-gauge-style") || yamlPath.endsWith("preview-particle")
                || yamlPath.endsWith("dragon-target-part")) {
            return text.toUpperCase(Locale.ROOT);
        }
        return text;
    }

    private static List<String> parseListValue(String trimmed, Object currentValue) {
        if ("[]".equals(trimmed)) {
            return new ArrayList<>();
        }
        List<String> currentList = new ArrayList<>();
        if (currentValue instanceof List<?> existing) {
            for (Object item : existing) {
                currentList.add(String.valueOf(item));
            }
        }
        if (trimmed.startsWith("+") && trimmed.length() > 1) {
            String item = trimmed.substring(1).trim();
            if (!currentList.contains(item)) {
                currentList.add(item);
            }
            return currentList;
        }
        if (trimmed.startsWith("-") && trimmed.length() > 1) {
            String item = trimmed.substring(1).trim();
            if (!currentList.remove(item)) {
                throw new IllegalArgumentException("List does not contain: " + item);
            }
            return currentList;
        }
        String[] parts = trimmed.split(",");
        List<String> next = new ArrayList<>(parts.length);
        for (String part : parts) {
            String entry = part.trim();
            if (!entry.isEmpty()) {
                next.add(entry);
            }
        }
        return next;
    }

    private static String describeType(String fullKey, String yamlPath, Object sample, String language) {
        boolean isJa = "ja".equalsIgnoreCase(language);
        if (sample instanceof Boolean) {
            return isJa ? "真偽値 (true/false)" : "Boolean (true/false)";
        }
        if (sample instanceof Integer || sample instanceof Long) {
            if (yamlPath.endsWith("tick-limit-ms")) {
                return isJa ? "小数 (Double)" : "Decimal (Double)";
            }
            return isJa ? "整数 (Integer)" : "Integer";
        }
        if (sample instanceof Number) {
            return isJa ? "小数 (Double)" : "Decimal (Double)";
        }
        if (sample instanceof List<?>) {
            return isJa ? "文字列リスト (+追加 / -削除 / カンマ区切り)" : "String List (+add / -remove / comma-separated)";
        }
        if ("config.language".equals(fullKey)) {
            return isJa ? "選択肢 (ja / en)" : "Enum (ja / en)";
        }
        if (yamlPath.endsWith(".tier")) {
            return isJa ? "Tier (COMMON〜MYTHIC)" : "Tier (COMMON-MYTHIC)";
        }
        if (yamlPath.endsWith("activation-mode")) {
            return isJa ? "選択肢 (ALWAYS / SNEAK / NOT_SNEAK)" : "Enum (ALWAYS / SNEAK / NOT_SNEAK)";
        }
        return isJa ? "文字列 (String)" : "String";
    }

    private static boolean valuesEqual(Object a, Object b) {
        if (a == b) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        if (a instanceof Number na && b instanceof Number nb) {
            return Double.compare(na.doubleValue(), nb.doubleValue()) == 0;
        }
        return Objects.equals(a, b);
    }

    private static void addFormattedChoice(Set<String> choices, Object value) {
        if (value == null) {
            return;
        }
        choices.add(formatValue(value));
    }

    private static YamlConfiguration extractDefaults(YamlConfiguration yaml) {
        Configuration defaults = yaml.getDefaults();
        if (defaults instanceof YamlConfiguration ymlDefaults) {
            return ymlDefaults;
        }
        YamlConfiguration fallback = new YamlConfiguration();
        if (defaults != null) {
            for (String key : defaults.getKeys(true)) {
                Object val = defaults.get(key);
                if (!(val instanceof ConfigurationSection)) {
                    fallback.set(key, val);
                }
            }
        }
        return fallback;
    }

    private static YamlConfiguration cloneYaml(YamlConfiguration source, YamlConfiguration defaults) {
        YamlConfiguration clone = new YamlConfiguration();
        try {
            clone.loadFromString(source.saveToString());
        } catch (InvalidConfigurationException ex) {
            throw new IllegalStateException("Failed to clone configuration snapshot", ex);
        }
        clone.setDefaults(defaults);
        return clone;
    }

    private static void copyDefaultsCommentsIfNeeded(YamlConfiguration target, YamlConfiguration defaults, String yamlPath) {
        if (defaults == null) {
            return;
        }
        if (target.getComments(yamlPath).isEmpty() && !defaults.getComments(yamlPath).isEmpty()) {
            target.setComments(yamlPath, defaults.getComments(yamlPath));
        }
        if (target.getInlineComments(yamlPath).isEmpty() && !defaults.getInlineComments(yamlPath).isEmpty()) {
            target.setInlineComments(yamlPath, defaults.getInlineComments(yamlPath));
        }
    }

    private static Object cloneValue(Object value) {
        if (value instanceof List<?> list) {
            return new ArrayList<>(list);
        }
        return value;
    }
}
