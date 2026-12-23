package dev.playertracker;

/** Eight-way arrow relative to where the player is facing. */
public final class Direction {
    // Clockwise from straight ahead: up, up-right, right, ... up-left
    private static final String[] ARROWS = {
        "\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196"
    };

    private Direction() {}

    public static String arrow(double dx, double dz, float yaw) {
        // Minecraft yaw: 0 = +Z (south), 90 = -X (west)
        double bearing = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
        int sector = (int) Math.round((bearing - yaw) / 45.0);
        return ARROWS[Math.floorMod(sector, 8)];
    }
}
