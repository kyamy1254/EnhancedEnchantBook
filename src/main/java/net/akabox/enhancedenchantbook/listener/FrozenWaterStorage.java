package net.akabox.enhancedenchantbook.listener;

import java.util.*;

/** Versioned chunk-local journal. Only water levels may be restored. */
public final class FrozenWaterStorage {
    private FrozenWaterStorage() {}
    public record SavedIce(int x, int y, int z, int waterLevel, long expiresAt) {}
    public static String encode(Collection<SavedIce> records) {
        StringBuilder result = new StringBuilder("1\n");
        for (SavedIce ice : records)
            result.append(ice.x()).append(',').append(ice.y()).append(',').append(ice.z()).append(',')
                    .append(ice.waterLevel()).append(',').append(ice.expiresAt()).append('\n');
        return result.toString();
    }
    public static List<SavedIce> decode(String text, int chunkX, int chunkZ, int minY, int maxY) {
        if (text == null) return List.of();
        if (text.length() > 400_000 || !text.startsWith("1\n")) throw new IllegalArgumentException("Invalid ice journal version/size");
        var records = new ArrayList<SavedIce>();
        var positions = new HashSet<String>();
        for (String line : text.substring(2).split("\n")) {
            if (line.isEmpty()) continue;
            String[] parts = line.split(",",-1);
            if (parts.length != 5 || records.size() >= 4096) throw new IllegalArgumentException("Invalid ice journal record count/shape");
            SavedIce ice = new SavedIce(Integer.parseInt(parts[0]),Integer.parseInt(parts[1]),
                    Integer.parseInt(parts[2]),Integer.parseInt(parts[3]),Long.parseLong(parts[4]));
            if (ice.x() >> 4 != chunkX || ice.z() >> 4 != chunkZ || ice.y() < minY || ice.y() >= maxY
                    || ice.waterLevel() < 0 || ice.waterLevel() > 15 || ice.expiresAt() <= 0
                    || !positions.add(ice.x()+","+ice.y()+","+ice.z()))
                throw new IllegalArgumentException("Invalid ice journal coordinates/water/deadline");
            records.add(ice);
        }
        return List.copyOf(records);
    }
}
