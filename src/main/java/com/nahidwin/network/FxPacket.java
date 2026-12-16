package com.nahidwin.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** Servidor -> cliente: efeitos de camera, tela, corpo do alvo e som. */
public record FxPacket(Kind kind, int duration, float intensity, int entityId,
                       double x, double y, double z, String sound) {

    public enum Kind {
        SOUND, SHAKE, DARKEN, AWAKEN, SILENCE, DISTORT, FLASH, TITLE, RESET, CINE, DISSOLVE, CUT_END,
        /** fatias: entityId=alvo, duration=total, x/z=eixo lateral, y=semente, intensity=intervalo entre cortes */
        SLICE,
        /** esmagar: intensity>0.5 = esmagado de lado (x/z = eixo lateral), senao contra o chao */
        SQUASH,
        /** cabeca apertada: duration=total, intensity=tick do estouro, y=altura do pescoco (fracao) */
        CRUSH,
        /** espaco: duration=tempo; entityId>=0 = corpo do alvo flutuando */
        SPACE,
        /** camera presa a uma entidade; -1 devolve ao jogador */
        CAMERA,
        BLACKOUT, BLOODSCREEN
    }

    public static FxPacket screen(Kind kind, int duration, float intensity, int entityId) {
        return new FxPacket(kind, duration, intensity, entityId, 0, 0, 0, "");
    }

    public static FxPacket sound(ResourceLocation id, double x, double y, double z, float pitch) {
        return new FxPacket(Kind.SOUND, 0, pitch, -1, x, y, z, id.toString());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeEnum(kind);
        buf.writeVarInt(duration);
        buf.writeFloat(intensity);
        buf.writeInt(entityId);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeUtf(sound);
    }

    public static FxPacket decode(FriendlyByteBuf buf) {
        return new FxPacket(buf.readEnum(Kind.class), buf.readVarInt(), buf.readFloat(), buf.readInt(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readUtf());
    }
}
