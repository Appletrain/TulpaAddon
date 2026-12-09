package org.agmas.tulpa.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.tulpa.TulpaAddon;

/** S2C：通知客户端打开恶魔契约的二选一界面 */
public record OpenDevilContractS2CPacket() implements CustomPacketPayload {
    public static final Type<OpenDevilContractS2CPacket> ID = new Type<>(TulpaAddon.id("open_devil_contract"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenDevilContractS2CPacket> CODEC = StreamCodec.ofMember(
            (packet, buf) -> {},
            buf -> new OpenDevilContractS2CPacket()
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
