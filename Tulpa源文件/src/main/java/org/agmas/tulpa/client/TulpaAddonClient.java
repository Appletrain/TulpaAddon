package org.agmas.tulpa.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import org.agmas.tulpa.client.screen.TulpaRoleSelectScreen;
import org.agmas.tulpa.client.screen.DevilContractScreen;
import org.agmas.tulpa.network.OpenDevilContractS2CPacket;
import org.agmas.tulpa.network.OpenTulpaRoleSelectS2CPacket;

public class TulpaAddonClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // 图帕死亡天眼：死后看其他玩家白色描边（仅当前角色为图帕时生效）
        TulpaInstinctHandler.register();

        // 小恶魔的右下角契约信息
        DevilHud.register();

        // 接收服务端通知：打开图帕选角界面
        ClientPlayNetworking.registerGlobalReceiver(OpenTulpaRoleSelectS2CPacket.ID, (payload, context) -> {
            context.client().execute(() -> {
                Minecraft.getInstance().setScreen(new TulpaRoleSelectScreen());
            });
        });

        // 接收服务端通知：打开恶魔契约界面
        ClientPlayNetworking.registerGlobalReceiver(OpenDevilContractS2CPacket.ID, (payload, context) -> {
            context.client().execute(() -> {
                Minecraft.getInstance().setScreen(new DevilContractScreen());
            });
        });
    }
}
