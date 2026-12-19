package org.agmas.tulpa.client;

import io.wifi.starrailexpress.api.registry.RoleClientBootstrap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import org.agmas.tulpa.cca.TulpaComponents;
import org.agmas.tulpa.client.screen.TulpaRoleSelectScreen;
import org.agmas.tulpa.client.screen.DevilContractScreen;
import org.agmas.tulpa.content.item.SimpleSpearItem;
import org.agmas.tulpa.network.OpenDevilContractS2CPacket;
import org.agmas.tulpa.network.OpenTulpaRoleSelectS2CPacket;
import org.agmas.tulpa.network.SpearStabC2SPacket;

public class TulpaAddonClient implements RoleClientBootstrap.Initializer {
    @Override
    public void onInitializeClient() {
        // 确保客户端在收到服务端稀疏槽位同步帧前已注册 SparseRoleSlotKey
        TulpaComponents.init();

        // 注册长矛客户端刺击发包器，避免 SimpleSpearItem 公共类直接引用 ClientPlayNetworking
        SimpleSpearItem.clientStabSender = targetId -> ClientPlayNetworking.send(new SpearStabC2SPacket(targetId));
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
