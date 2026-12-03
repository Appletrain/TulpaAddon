package org.agmas.tulpa.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import org.agmas.tulpa.TulpaAddon;

public class PacketHandler {
    public static void register() {
        // C2S: 选角结果
        PayloadTypeRegistry.playC2S().register(TulpaRoleSelectC2SPacket.ID, TulpaRoleSelectC2SPacket.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TulpaRoleSelectC2SPacket.ID, new TulpaRoleSelectC2SPacket.Receiver());

        // C2S: 长矛刺击（小恶魔专属武器）
        PayloadTypeRegistry.playC2S().register(SpearStabC2SPacket.ID, SpearStabC2SPacket.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SpearStabC2SPacket.ID, new SpearStabC2SPacket.Receiver());

        // S2C: 通知客户端打开选角界面
        PayloadTypeRegistry.playS2C().register(OpenTulpaRoleSelectS2CPacket.ID, OpenTulpaRoleSelectS2CPacket.CODEC);

        // C2S: 恶魔契约的选择结果
        PayloadTypeRegistry.playC2S().register(DevilContractChoiceC2SPacket.ID, DevilContractChoiceC2SPacket.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(DevilContractChoiceC2SPacket.ID, new DevilContractChoiceC2SPacket.Receiver());

        // S2C: 通知客户端打开恶魔契约界面
        PayloadTypeRegistry.playS2C().register(OpenDevilContractS2CPacket.ID, OpenDevilContractS2CPacket.CODEC);

        TulpaAddon.LOGGER.info("Tulpa network packets registered");
    }
}
