package org.agmas.tulpa.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.tulpa.TulpaAddon;

public record OpenTulpaRoleSelectS2CPacket() implements CustomPacketPayload {
    public static final Type<OpenTulpaRoleSelectS2CPacket> ID = new Type<>(TulpaAddon.id("open_tulpa_role_select"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenTulpaRoleSelectS2CPacket> CODEC = StreamCodec.ofMember(
            (packet, buf) -> {},
            buf -> new OpenTulpaRoleSelectS2CPacket()
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
