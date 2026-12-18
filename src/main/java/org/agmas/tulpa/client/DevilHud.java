package org.agmas.tulpa.client;

import io.wifi.starrailexpress.api.role.RoleClient;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.agmas.noellesroles.client.event.CommonHudRenderCallback;
import org.agmas.tulpa.cca.DevilPlayerComponent;
import org.agmas.tulpa.cca.TulpaComponents;
import org.agmas.tulpa.game.roles.neutral.DevilRole;

/**
 * 小恶魔的右下角契约信息。
 * 只在自己是小恶魔时显示，数据取自自己身上那份 DevilPlayerComponent
 * （shouldSyncWith 恒真，签署者名单与完成数都已同步到客户端）。
 */
public final class DevilHud {
    private static final int COLOR = 0xA88BE0;
    private static final int MARGIN = 6;

    private DevilHud() {}

    public static void register() {
        CommonHudRenderCallback.EVENT.register((graphics, deltaTracker) -> {
            Minecraft client = Minecraft.getInstance();
            if (client.player == null || client.level == null) return;
            if (!RoleClient.isRole(DevilRole.DEVIL)) return;
            DevilPlayerComponent comp = TulpaComponents.getDevilComponent(client.player);
            int signers = comp != null ? comp.getSignerCount() : 0;
            int contracts = comp != null ? comp.getContractsDone() : 0;

            Component line1 = Component.translatable("hud.tulpaaddon.devil.signers", signers);
            Component line2 = Component.translatable("hud.tulpaaddon.devil.contracts", contracts);

            int w = client.getWindow().getGuiScaledWidth();
            int h = client.getWindow().getGuiScaledHeight();
            graphics.drawString(client.font, line1, w - client.font.width(line1) - MARGIN, h - 30, COLOR);
            graphics.drawString(client.font, line2, w - client.font.width(line2) - MARGIN, h - 18, COLOR);
        });
    }
}
