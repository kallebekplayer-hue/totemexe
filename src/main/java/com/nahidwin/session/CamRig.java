package com.nahidwin.session;

import com.nahidwin.entity.VfxEntity;
import com.nahidwin.entity.VfxType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Camera de cutscene: uma entidade invisivel que o cliente usa como ponto de vista. */
final class CamRig {
    private final VfxEntity entity;
    private Vec3 pos, look;
    private float yaw, pitch;
    private boolean first = true;

    CamRig(ServerLevel level, Vec3 pos, Vec3 look) {
        this.pos = pos;
        this.look = look;
        this.entity = VfxEntity.spawn(level, VfxType.CAMERA, pos, 1, 100000);
        apply();
    }

    int id() { return entity.getId(); }
    Vec3 pos() { return pos; }

    void snap(Vec3 p, Vec3 l) {
        pos = p;
        look = l;
        apply();
    }

    void ease(Vec3 p, Vec3 l, double k) {
        pos = pos.add(p.subtract(pos).scale(k));
        look = look.add(l.subtract(look).scale(k));
        apply();
    }

    void discard() { entity.discard(); }

    private void apply() {
        Vec3 d = look.subtract(pos);
        float y = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
        float p = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        if (first) {
            first = false;
            yaw = y;
        } else {
            yaw += Mth.wrapDegrees(y - yaw); // continuo: sem saltos de 360 graus
        }
        pitch = Mth.clamp(p, -89, 89);
        entity.setPos(pos.x, pos.y - entity.getEyeHeight(), pos.z);
        entity.setYRot(yaw);
        entity.setXRot(pitch);
    }
}
