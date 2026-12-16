package com.nahidwin.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Planos de corte do final "fatiar". Servidor e cliente geram os mesmos a partir da semente. */
public final class SlicePlanes {
    public static final int COUNT = 4;

    /** Normal (mundo) e deslocamento (blocos) a partir do centro do corpo. */
    public record Plane(double nx, double ny, double nz, double off) {}

    public static List<Plane> generate(long seed, double sideX, double sideZ, double height) {
        Random r = new Random(seed);
        double dx = sideZ, dz = -sideX; // frente = perpendicular ao eixo lateral
        List<Plane> out = new ArrayList<>();
        // 0: corte vertical pelo meio (normal = lateral)
        out.add(new Plane(sideX, 0, sideZ, (r.nextDouble() - 0.5) * 0.2));
        // 1: corte horizontal na cintura, levemente inclinado
        double tilt = (r.nextDouble() - 0.5) * 0.3;
        out.add(norm(sideX * tilt, 1, sideZ * tilt, (r.nextDouble() - 0.5) * height * 0.3));
        // 2: corte vertical frente/tras
        out.add(new Plane(dx, 0, dz, (r.nextDouble() - 0.5) * 0.2));
        // 3: diagonal
        out.add(norm(sideX * 0.8, 0.9, sideZ * 0.8, (r.nextDouble() - 0.5) * height * 0.25));
        return out;
    }

    private static Plane norm(double x, double y, double z, double off) {
        double l = Math.sqrt(x * x + y * y + z * z);
        return new Plane(x / l, y / l, z / l, off);
    }

    private SlicePlanes() {}
}
