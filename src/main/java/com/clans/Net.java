package com.clans;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public final class Net {
    public static final int LISTAR = 0, ENTRAR = 1, SAIR = 2;

    public record Acao(int tipo, String clan) implements CustomPayload {
        public static final Id<Acao> ID = new Id<>(Identifier.of("clans", "acao"));
        public static final PacketCodec<RegistryByteBuf, Acao> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, Acao::tipo, PacketCodecs.STRING, Acao::clan, Acao::new);
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record Lista(NbtCompound dados, boolean abrir) implements CustomPayload {
        public static final Id<Lista> ID = new Id<>(Identifier.of("clans", "lista"));
        public static final PacketCodec<RegistryByteBuf, Lista> CODEC = PacketCodec.tuple(
                PacketCodecs.NBT_COMPOUND, Lista::dados, PacketCodecs.BOOL, Lista::abrir, Lista::new);
        public Id<? extends CustomPayload> getId() { return ID; }
    }
}
