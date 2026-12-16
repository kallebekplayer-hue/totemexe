package com.nahidwin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.nahidwin.NahIdWin;
import com.nahidwin.combat.SlicePlanes;
import com.nahidwin.config.ClientConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Camera da cutscene e efeitos no corpo do alvo. O modelo de qualquer mob e capturado vertice a vertice
 * e recortado por planos: fatias, pescoco cortado, dissolucao. Cada corte ganha uma tampa de carne com
 * osso, para mostrar o interior do mob. Tambem esmaga o mob (contra o chao ou de lado) e o deixa
 * flutuando, sempre iluminado, na cena do espaco.
 */
@Mod.EventBusSubscriber(modid = NahIdWin.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class CineFx {
    private static final ResourceLocation FLESH = NahIdWin.id("textures/entity/flesh.png");

    private enum Mode { DISSOLVE, SLICE, SQUASH, CRUSH, SPACE }

    private static final class Body {
        Mode mode;
        int age, total;
        float ax, az, stagger, pop, neck;
        long seed;
        boolean side;
    }

    private static final Map<Integer, Body> BODIES = new HashMap<>();
    private static boolean rendering;

    private static int camLeft, camFocus = -1;
    private static float camZoom, camYaw, camPitch, zoomNow;
    private static boolean camStarted;
    private static long camLast;

    private static int pendingCam = -1;
    private static boolean camOverride;

    // ---------------------------------------------------------------- API (chamada por ClientFx)
    static void camera(int focus, int ticks, float zoom) {
        camFocus = focus;
        camLeft = ticks;
        camZoom = zoom;
    }

    static void stopCamera() {
        camLeft = 0;
        camStarted = false;
    }

    /** Prende a camera a uma entidade (camera da cutscene). id < 0 devolve a camera ao jogador. */
    static void cameraEntity(int id) {
        if (id < 0) restoreCamera();
        else pendingCam = id;
    }

    private static void restoreCamera() {
        pendingCam = -1;
        if (!camOverride) return;
        camOverride = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.setCameraEntity(mc.player);
    }

    private static Body body(int id, Mode mode, int total) {
        Body b = new Body();
        b.mode = mode;
        b.total = total;
        BODIES.put(id, b);
        return b;
    }

    static void slice(int id, int total, long seed, float ax, float az, float stagger) {
        Body b = body(id, Mode.SLICE, total);
        b.seed = seed;
        b.ax = ax;
        b.az = az;
        b.stagger = Math.max(1, stagger);
    }

    static void squash(int id, int total, boolean side, float ax, float az) {
        Body b = body(id, Mode.SQUASH, total);
        b.side = side;
        b.ax = ax;
        b.az = az;
    }

    static void crush(int id, int total, float pop, float neck) {
        Body b = body(id, Mode.CRUSH, total);
        b.pop = pop;
        b.neck = Mth.clamp(neck, 0.4F, 0.95F);
    }

    static void space(int id, int total) { body(id, Mode.SPACE, total); }
    static void dissolve(int id, int ticks) { body(id, Mode.DISSOLVE, ticks); }
    static void cancel(int entityId) { BODIES.remove(entityId); }

    static void clear() {
        BODIES.clear();
        stopCamera();
        restoreCamera();
    }

    static void tick() {
        if (camLeft > 0) camLeft--;
        BODIES.values().removeIf(b -> ++b.age > b.total);
        Minecraft mc = Minecraft.getInstance();
        if (pendingCam >= 0 && mc.level != null) {
            Entity e = mc.level.getEntity(pendingCam);
            if (e != null) {
                mc.setCameraEntity(e);
                camOverride = true;
                pendingCam = -1;
            }
        }
        if (camOverride) {
            Entity ce = mc.getCameraEntity();
            if (ce == null || ce.isRemoved()) restoreCamera();
        }
    }

    static boolean cameraActive() { return camLeft > 0 || camOverride; }

    // ---------------------------------------------------------------- camera (olhar para uma entidade)
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        Entity focus = mc.level == null || camLeft <= 0 || !ClientConfig.CAMERA_EFFECTS.get()
                ? null : mc.level.getEntity(camFocus);
        long now = System.nanoTime();
        float dt = Math.min(0.1F, (now - camLast) / 1.0E9F);
        camLast = now;
        if (focus == null) {
            if (camLeft <= 0) camStarted = false;
            zoomNow = 0;
            return;
        }
        float partial = (float) event.getPartialTick();
        Vec3 d = focus.getPosition(partial).add(0, focus.getBbHeight() * 0.6, 0).subtract(event.getCamera().getPosition());
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
        float pitch = (float) -(Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG);
        if (!camStarted) {
            camStarted = true;
            camYaw = event.getYaw();
            camPitch = event.getPitch();
        }
        float k = 1 - (float) Math.exp(-dt * 6);
        camYaw += Mth.wrapDegrees(yaw - camYaw) * k;
        camPitch += (pitch - camPitch) * k;
        float w = Mth.clamp((camLeft - partial) / 10, 0, 1);
        zoomNow += (camZoom * w - zoomNow) * k;
        event.setYaw(event.getYaw() + Mth.wrapDegrees(camYaw - event.getYaw()) * w);
        event.setPitch(Mth.lerp(w, event.getPitch(), camPitch));
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onFov(ViewportEvent.ComputeFov event) {
        if (zoomNow > 0 && ClientConfig.CAMERA_EFFECTS.get()) event.setFOV(event.getFOV() * (1 - zoomNow));
    }

    // ---------------------------------------------------------------- corpo do alvo
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRender(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity e = event.getEntity();
        Body b = BODIES.get(e.getId());
        if (b == null || rendering) return;

        float partial = event.getPartialTick();
        float age = b.age + partial;
        PoseStack pose = event.getPoseStack();
        if (b.mode == Mode.SQUASH) {
            squash(pose, b, age);
            return; // o proprio mob e desenhado, ja achatado
        }
        event.setCanceled(true); // o mob normal nao aparece; desenhamos os pedacos

        Minecraft mc = Minecraft.getInstance();
        Capture capture = new Capture();
        @SuppressWarnings("unchecked")
        EntityRenderer<Entity> renderer = (EntityRenderer<Entity>) (EntityRenderer<?>) mc.getEntityRenderDispatcher().getRenderer(e);
        rendering = true;
        try {
            renderer.render(e, Mth.rotLerp(partial, e.yRotO, e.getYRot()), partial, pose, capture, event.getPackedLight());
        } finally {
            rendering = false;
        }

        Matrix4f m = new Matrix4f(pose.last().pose());
        float height = e.getBbHeight();
        MultiBufferSource out = event.getMultiBufferSource();
        int light = event.getPackedLight();

        switch (b.mode) {
            case DISSOLVE -> {
                if (age >= b.total * 0.75F) return;
                float p = Mth.clamp(age / (b.total * 0.667F), 0, 1);
                float cut = height * (1.5F - 1.6F * p);
                Vector3f origin = m.transformPosition(new Vector3f(0, cut, 0));
                Vector3f normal = m.transformDirection(new Vector3f(0, -1, 0)).normalize();
                capture.replay(out, List.of(new Plane(origin, normal)), v -> {}, false, light, false);
            }
            case SPACE -> {
                Vector3f c = m.transformPosition(new Vector3f(0, height * 0.5F, 0));
                Quaternionf q = new Quaternionf().rotationY(Mth.sin(age * 0.02F) * 0.5F + age * 0.004F)
                        .rotateX(Mth.sin(age * 0.031F) * 0.15F).rotateZ(Mth.sin(age * 0.017F) * 0.1F);
                capture.replay(out, List.of(), rotateAround(c, q, new Vector3f()), true, light, false);
            }
            case CRUSH -> crush(capture, out, m, b, age, height, light);
            case SLICE -> slice(capture, out, m, b, age, height, light);
            default -> {}
        }
    }

    private static void squash(PoseStack pose, Body b, float age) {
        float p = 1 - (float) Math.pow(1 - Mth.clamp(age / 3, 0, 1), 3);
        float wob = Mth.sin(age * 1.7F) * 0.025F * (float) Math.exp(-age * 0.12F);
        if (!b.side) {
            pose.scale(1 + 0.45F * p, 1 - 0.93F * p + wob, 1 + 0.45F * p);
        } else {
            float a = (float) Math.atan2(-b.az, b.ax);
            pose.mulPose(Axis.YP.rotation(a));
            pose.scale(1 - 0.93F * p + wob, 1 + 0.08F * p, 1 + 0.5F * p);
            pose.mulPose(Axis.YP.rotation(-a));
        }
    }

    private static void crush(Capture capture, MultiBufferSource out, Matrix4f m, Body b, float age, float height, int light) {
        Vector3f o = m.transformPosition(new Vector3f(0, height * b.neck, 0));
        Vector3f up = m.transformDirection(new Vector3f(0, 1, 0)).normalize();
        capture.replay(out, List.of(new Plane(o, new Vector3f(up).negate())), v -> {}, false, light, true);
        if (age >= b.pop) return; // a cabeca estourou
        float p = Mth.clamp(age / b.pop, 0, 1);
        Vector3f hc = m.transformPosition(new Vector3f(0, height * (b.neck + (1 - b.neck) * 0.5F), 0));
        float sxz = 1 - 0.55F * p * p, sy = 1 + 0.25F * p;
        float jx = Mth.sin(age * 2.3F) * 0.03F * p * height, jz = Mth.cos(age * 2.9F) * 0.03F * p * height;
        capture.replay(out, List.of(new Plane(o, up)), v -> {
            float lx = (v.x - hc.x) * sxz, ly = (v.y - hc.y) * sy, lz = (v.z - hc.z) * sxz;
            v.x = hc.x + lx + jx;
            v.y = hc.y + ly;
            v.z = hc.z + lz + jz;
        }, false, light, true);
    }

    private static void slice(Capture capture, MultiBufferSource out, Matrix4f m, Body b, float age, float height, int light) {
        List<SlicePlanes.Plane> defs = SlicePlanes.generate(b.seed, b.ax, b.az, height);
        int n = defs.size();
        int active = 0;
        for (int i = 0; i < n; i++) if (age >= i * b.stagger) active++;
        float burstAt = (n - 1) * b.stagger + 14;
        float fly = Math.max(0, age - burstAt);
        if (fly > 34) return;

        Vector3f center = m.transformPosition(new Vector3f(0, height * 0.5F, 0));
        Vector3f[] normal = new Vector3f[n];
        Vector3f[] origin = new Vector3f[n];
        for (int i = 0; i < n; i++) {
            SlicePlanes.Plane d = defs.get(i);
            normal[i] = m.transformDirection(new Vector3f((float) d.nx(), (float) d.ny(), (float) d.nz())).normalize();
            origin[i] = new Vector3f(center).add(new Vector3f(normal[i]).mul((float) d.off()));
        }
        for (int mask = 0; mask < (1 << active); mask++) {
            List<Plane> keep = new ArrayList<>();
            Vector3f dirSum = new Vector3f(), shift = new Vector3f(), pc = new Vector3f(center);
            for (int i = 0; i < active; i++) {
                float sign = (mask >> i & 1) == 1 ? 1 : -1;
                Vector3f nn = new Vector3f(normal[i]).mul(sign);
                keep.add(new Plane(origin[i], nn));
                dirSum.add(nn);
                float gap = Mth.clamp((age - i * b.stagger) / 5, 0, 1) * 0.1F;
                shift.add(new Vector3f(nn).mul(gap));
                pc.add(new Vector3f(nn).mul(0.22F * height));
            }
            Quaternionf q = new Quaternionf();
            if (fly > 0) {
                Random r = new Random(b.seed * 31 + mask);
                Vector3f dn = dirSum.lengthSquared() < 1.0E-4F ? new Vector3f(0, 1, 0) : new Vector3f(dirSum).normalize();
                float speed = 0.2F + 0.14F * r.nextFloat();
                shift.add(dn.x * speed * fly, dn.y * speed * fly + (0.4F + 0.3F * r.nextFloat()) * fly - 0.05F * fly * fly, dn.z * speed * fly);
                Vector3f axis = new Vector3f(dn).cross(0, 1, 0);
                if (axis.lengthSquared() < 1.0E-4F) axis.set(1, 0, 0);
                q.rotationAxis(fly * (r.nextFloat() - 0.5F) * 0.35F, axis.normalize());
            }
            capture.replay(out, keep, rotateAround(pc, q, shift), false, light, true);
        }
    }

    private static Move rotateAround(Vector3f pivot, Quaternionf q, Vector3f shift) {
        return v -> {
            Vector3f l = new Vector3f(v.x - pivot.x, v.y - pivot.y, v.z - pivot.z);
            q.transform(l);
            v.x = pivot.x + l.x + shift.x;
            v.y = pivot.y + l.y + shift.y;
            v.z = pivot.z + l.z + shift.z;
            Vector3f n = new Vector3f(v.nx, v.ny, v.nz);
            q.transform(n);
            v.nx = n.x;
            v.ny = n.y;
            v.nz = n.z;
        };
    }

    // ---------------------------------------------------------------- captura, corte e tampas
    private record Plane(Vector3f o, Vector3f n) {}

    private static final class Vertex {
        float x, y, z, u, v, nx, ny, nz;
        int r = 255, g = 255, b = 255, a = 255, u1, v1, u2, v2;

        Vertex copy() {
            Vertex c = new Vertex();
            c.x = x; c.y = y; c.z = z; c.u = u; c.v = v; c.nx = nx; c.ny = ny; c.nz = nz;
            c.r = r; c.g = g; c.b = b; c.a = a; c.u1 = u1; c.v1 = v1; c.u2 = u2; c.v2 = v2;
            return c;
        }

        static Vertex between(Vertex p, Vertex q, float t) {
            Vertex c = p.copy();
            c.x = Mth.lerp(t, p.x, q.x);
            c.y = Mth.lerp(t, p.y, q.y);
            c.z = Mth.lerp(t, p.z, q.z);
            c.u = Mth.lerp(t, p.u, q.u);
            c.v = Mth.lerp(t, p.v, q.v);
            return c;
        }
    }

    private static final class Recorder implements VertexConsumer {
        final List<Vertex> vertices = new ArrayList<>();
        private Vertex last;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            last = new Vertex();
            last.x = x; last.y = y; last.z = z;
            vertices.add(last);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            last.r = r; last.g = g; last.b = b; last.a = a;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            last.u = u; last.v = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            last.u1 = u; last.v1 = v;
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            last.u2 = u; last.v2 = v;
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            last.nx = x; last.ny = y; last.nz = z;
            return this;
        }
    }

    private interface Move {
        void apply(Vertex v);
    }

    private static float dist(Vertex p, Plane pl) {
        return (p.x - pl.o.x) * pl.n.x + (p.y - pl.o.y) * pl.n.y + (p.z - pl.o.z) * pl.n.z;
    }

    private static final class Capture implements MultiBufferSource {
        private final Map<RenderType, Recorder> layers = new LinkedHashMap<>();

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            return layers.computeIfAbsent(type, k -> new Recorder());
        }

        /**
         * Redesenha a parte que fica do lado das normais de todos os planos, depois de mover cada
         * vertice. Com caps, fecha cada corte com carne, gordura e osso.
         */
        void replay(MultiBufferSource out, List<Plane> keep, Move move, boolean bright, int light, boolean caps) {
            layers.forEach((type, recorder) -> {
                if (type.mode() != VertexFormat.Mode.QUADS) return;
                VertexConsumer consumer = out.getBuffer(type);
                List<Vertex> all = recorder.vertices;
                for (int i = 0; i + 3 < all.size(); i += 4) {
                    List<Vertex> poly = new ArrayList<>(all.subList(i, i + 4));
                    for (Plane pl : keep) {
                        poly = clip(poly, pl);
                        if (poly.size() < 3) break;
                    }
                    if (poly.size() < 3) continue;
                    for (int j = 1; j + 1 < poly.size(); j += 2) {
                        emit(consumer, poly.get(0), move, bright);
                        emit(consumer, poly.get(j), move, bright);
                        emit(consumer, poly.get(j + 1), move, bright);
                        emit(consumer, poly.get(Math.min(j + 2, poly.size() - 1)), move, bright);
                    }
                }
            });
            if (caps && !keep.isEmpty()) drawCaps(out, keep, move, bright, light);
        }

        private Recorder firstQuads() {
            for (Map.Entry<RenderType, Recorder> en : layers.entrySet()) {
                if (en.getKey().mode() == VertexFormat.Mode.QUADS) return en.getValue();
            }
            return null;
        }

        private static final class Seg {
            final Vector3f a, b;
            final int idx;
            Seg(Vector3f a, Vector3f b, int idx) { this.a = a; this.b = b; this.idx = idx; }
        }

        private static final class Group {
            final List<Seg> segs = new ArrayList<>();
            int last;
            boolean touches(Seg s) {
                for (Seg o : segs) {
                    if (o.a.distanceSquared(s.a) < 4.0E-4F || o.a.distanceSquared(s.b) < 4.0E-4F
                            || o.b.distanceSquared(s.a) < 4.0E-4F || o.b.distanceSquared(s.b) < 4.0E-4F) return true;
                }
                return false;
            }
        }

        private void drawCaps(MultiBufferSource out, List<Plane> keep, Move move, boolean bright, int light) {
            Recorder src = firstQuads();
            if (src == null) return;
            VertexConsumer vc = out.getBuffer(RenderType.entityCutoutNoCull(FLESH));
            for (int k = 0; k < keep.size(); k++) {
                Plane pk = keep.get(k);
                List<Seg> segs = new ArrayList<>();
                for (int i = 0; i + 3 < src.vertices.size(); i += 4) {
                    List<Vertex> poly = new ArrayList<>(src.vertices.subList(i, i + 4));
                    for (int m = 0; m < keep.size() && poly.size() >= 3; m++) {
                        if (m != k) poly = clip(poly, keep.get(m));
                    }
                    if (poly.size() < 3) continue;
                    Vector3f first = null, second = null;
                    for (int a = 0; a < poly.size(); a++) {
                        Vertex p = poly.get(a), q = poly.get((a + 1) % poly.size());
                        float dp = dist(p, pk), dq = dist(q, pk);
                        if ((dp >= 0) != (dq >= 0)) {
                            float t = dp / (dp - dq);
                            Vector3f x = new Vector3f(Mth.lerp(t, p.x, q.x), Mth.lerp(t, p.y, q.y), Mth.lerp(t, p.z, q.z));
                            if (first == null) first = x;
                            else if (second == null) second = x;
                        }
                    }
                    if (first != null && second != null) segs.add(new Seg(first, second, i / 4));
                }
                // agrupa os segmentos em contornos (um por cubo do modelo)
                List<Group> groups = new ArrayList<>();
                for (Seg s : segs) {
                    Group home = null;
                    for (java.util.Iterator<Group> it = groups.iterator(); it.hasNext(); ) {
                        Group g = it.next();
                        if (s.idx - g.last <= 5 && g.touches(s)) {
                            if (home == null) {
                                home = g;
                            } else {
                                home.segs.addAll(g.segs);
                                home.last = Math.max(home.last, g.last);
                                it.remove();
                            }
                        }
                    }
                    if (home == null) {
                        home = new Group();
                        groups.add(home);
                    }
                    home.segs.add(s);
                    home.last = s.idx;
                }
                for (Group g : groups) fan(vc, g, pk, move, bright, light);
            }
        }

        private void fan(VertexConsumer vc, Group g, Plane pk, Move move, boolean bright, int light) {
            Vector3f c = new Vector3f();
            for (Seg s : g.segs) c.add(s.a).add(s.b);
            c.div(g.segs.size() * 2.0F);
            float r = 0.001F;
            for (Seg s : g.segs) r = Math.max(r, Math.max(s.a.distance(c), s.b.distance(c)));
            Vector3f n = new Vector3f(pk.n).normalize();
            Vector3f ex = Math.abs(n.y) < 0.9F ? new Vector3f(0, 1, 0).cross(n).normalize() : new Vector3f(1, 0, 0).cross(n).normalize();
            Vector3f ey = new Vector3f(n).cross(ex).normalize();
            Vertex cv = capVertex(c, c, ex, ey, r, n, light, bright);
            for (Seg s : g.segs) {
                Vertex a = capVertex(s.a, c, ex, ey, r, n, light, bright);
                Vertex b = capVertex(s.b, c, ex, ey, r, n, light, bright);
                emit(vc, a, move, false);
                emit(vc, b, move, false);
                emit(vc, cv, move, false);
                emit(vc, cv, move, false);
            }
        }

        private static Vertex capVertex(Vector3f p, Vector3f c, Vector3f ex, Vector3f ey, float r, Vector3f n,
                                        int light, boolean bright) {
            Vertex v = new Vertex();
            v.x = p.x; v.y = p.y; v.z = p.z;
            Vector3f d = new Vector3f(p).sub(c);
            v.u = 0.5F + d.dot(ex) / (2 * r);
            v.v = 0.5F + d.dot(ey) / (2 * r);
            v.nx = -n.x; v.ny = -n.y; v.nz = -n.z;
            v.u1 = 0;
            v.v1 = 10;
            int l = bright ? 0xF000F0 : light;
            v.u2 = l & 0xFFFF;
            v.v2 = l >> 16 & 0xFFFF;
            return v;
        }

        private static List<Vertex> clip(List<Vertex> quad, Plane pl) {
            List<Vertex> result = new ArrayList<>(6);
            for (int i = 0; i < quad.size(); i++) {
                Vertex p = quad.get(i), q = quad.get((i + 1) % quad.size());
                float dp = dist(p, pl), dq = dist(q, pl);
                if (dp >= 0) result.add(p);
                if ((dp >= 0) != (dq >= 0)) result.add(Vertex.between(p, q, dp / (dp - dq)));
            }
            return result;
        }

        private static void emit(VertexConsumer c, Vertex source, Move move, boolean bright) {
            Vertex v = source.copy();
            move.apply(v);
            if (bright) {
                v.u2 = 240;
                v.v2 = 240;
            }
            c.addVertex(v.x, v.y, v.z)
                    .setColor(v.r, v.g, v.b, v.a)
                    .setUv(v.u, v.v)
                    .setUv1(v.u1, v.v1)
                    .setUv2(v.u2, v.v2)
                    .setNormal(v.nx, v.ny, v.nz);
        }
    }

    private CineFx() {}
}
