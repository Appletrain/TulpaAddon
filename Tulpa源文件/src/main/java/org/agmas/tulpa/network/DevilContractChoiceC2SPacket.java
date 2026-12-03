package org.agmas.tulpa.network;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.tulpa.TulpaAddon;
import org.agmas.tulpa.logic.DevilContractHandler;

/** C2S：玩家的契约选择。0 = 拿 200 金币，1 = 重新随机身份，2 = 重置技能冷却 */
public record DevilContractChoiceC2SPacket(int choice) implements CustomPacketPayload {
    public static final Type<DevilContractChoiceC2SPacket> ID = new Type<>(TulpaAddon.id("devil_contract_choice"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DevilContractChoiceC2SPacket> CODEC = StreamCodec.ofMember(
            (packet, buf) -> buf.writeVarInt(packet.choice()),
            buf -> new DevilContractChoiceC2SPacket(buf.readVarInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static class Receiver implements ServerPlayNetworking.PlayPayloadHandler<DevilContractChoiceC2SPacket> {
        @Override
        public void receive(DevilContractChoiceC2SPacket payload, ServerPlayNetworking.Context context) {
            ServerPlayer player = context.player();
            DevilContractHandler.applyChoice(player, payload.choice());
        }
    }
}
