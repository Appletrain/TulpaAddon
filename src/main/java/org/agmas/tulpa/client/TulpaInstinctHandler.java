package org.agmas.tulpa.client;

import io.wifi.starrailexpress.api.role.RoleClient;
import io.wifi.starrailexpress.event.client.CommonInstinctEvents;
import io.wifi.starrailexpress.event.client.OnRenderRoleName;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import io.wifi.starrailexpress.util.TrueFalseResult;
import net.minecraft.world.entity.player.Player;
import io.wifi.starrailexpress.event.client.RoleInstinctEvents;
import org.agmas.tulpa.cca.DevilPlayerComponent;
import org.agmas.tulpa.cca.TulpaComponents;
import org.agmas.tulpa.cca.TulpaPlayerComponent;
import org.agmas.tulpa.game.roles.neutral.DevilRole;
import org.agmas.tulpa.init.ModRoles;

/**
 * 图帕的死后视界。
 *
 * 一、死亡天眼
 * 需求：图帕死亡后看其他玩家都是白色描边，只对图帕角色生效；图帕转成其他职业后恢复。
 *
 * 挂点定位（字节码级）：
 *   SRE 的 InstinctManager.getInstinctHighlight 有两路取色
 *     - 自己活着     -> getCommonAliveInstinct -> OBSERVER_HIGHLIGHT / TARGET_HIGHLIGHT
 *     - 自己非存活   -> CommonInstinctEvents.SPECTATOR_COMMON_EVENT
 *   图帕死后属于第二路，所以挂在 SPECTATOR_COMMON_EVENT 上。
 *
 * 判据用 SREClient.isRole(TULPA)：它内部按 identifier 比对客户端缓存的当前角色。
 * 图帕被换成其他职业后该判据即为假，回调直接 pass，天眼自动关闭——不需要另外判 transformed。
 *
 * 二、死后不显示职业信息
 * 需求：图帕死后看不到其他玩家的职业名。
 *
 * 挂点定位（字节码级）：
 *   职业名渲染唯一入口是 RoleNameRenderer.renderHud，开头挂 OnRenderRoleName.RENDER_ALL，
 *   返回值语义为：FALSE = 整段不画并 return；PASS = 交回默认逻辑继续判；其余（TRUE/custom）= 强制画。
 *   SRE 自己注册的那条只在「观者有死亡惩罚(DeathPenaltyComponent)」时返 FALSE，
 *   而没惩罚的死者拿到 PASS 之后，会在偏移 62 的 isPlayerAliveAndSurvivalIgnoreShitSplit 处判假，
 *   直接跳到 138 走渲染分支——也就是说「没惩罚的死者反而看得到职业名」。
 *   图帕死后没有死亡惩罚，正好落进这条默认分支，所以补一条自己的门禁把它挡掉。
 *
 * 两条都只在当前角色是图帕时生效，转职后自动失效。
 */
public final class TulpaInstinctHandler {
    /** 签过契约者的专属框色 #65645F */
    private static final int SIGNED_COLOR = new java.awt.Color(0x56, 0x2C, 0x81).getRGB();

    private TulpaInstinctHandler() {}

    public static void register() {
        CommonInstinctEvents.SPECTATOR_COMMON_EVENT.register((self, target, enabled) -> {
            // 本能总开关为假时不强开（与 SRE 原版死亡惩罚分支保持一致）
            if (!enabled) return TrueFalseAndCustomResult.pass();
            if (target == null) return TrueFalseAndCustomResult.pass();
            // 只描玩家，实体不管
            if (!(target instanceof Player)) return TrueFalseAndCustomResult.pass();
            // 只有当前角色是图帕才生效；转职后 identifier 不再匹配，自动失效
            if (!RoleClient.isRole(ModRoles.TULPA)) return TrueFalseAndCustomResult.pass();
            return TrueFalseAndCustomResult.custom(java.awt.Color.WHITE.getRGB());
        });

        // 小恶魔的契约透视：签过契约的人显示专属框色，没签的放行，交回原版杀手直觉链。
        // 注册键是小恶魔自身的角色 id，OBSERVER_HIGHLIGHT_EVENT 只在观察者是该角色时被查。
        // 签名名单由 DevilPlayerComponent 同步到客户端（shouldSyncWith 恒真），本地可读。
        RoleInstinctEvents.OBSERVER_HIGHLIGHT_EVENT.register(DevilRole.DEVIL_ID,
                (client, self, target, enabled) -> {
                    if (!enabled) return TrueFalseAndCustomResult.pass();
                    if (!(target instanceof Player tp)) return TrueFalseAndCustomResult.pass();
                    DevilPlayerComponent comp = TulpaComponents.getDevilComponent(self);
                    if (comp != null && comp.isSigner(tp.getUUID()))
                        return TrueFalseAndCustomResult.custom(SIGNED_COLOR);
                    return TrueFalseAndCustomResult.custom(java.awt.Color.GRAY.getRGB());
                });

        // 活着时透视被绑定的玩家：白色框。
        // 挂点说明：InstinctManager.getInstinctHighlight 分两路——观者存活走 getCommonAliveInstinct
        // （内部依次查 OBSERVER_HIGHLIGHT / TARGET_HIGHLIGHT），观者非存活走 SPECTATOR_COMMON_EVENT。
        // 「活着看到绑定者」属第一路，所以注册在 OBSERVER_HIGHLIGHT_EVENT 上，键是图帕自身角色 id。
        // 未绑定的目标交回 pass，走原版中立橙框，不改变其余人的观感。
        RoleInstinctEvents.OBSERVER_HIGHLIGHT_EVENT.register(ModRoles.TULPA_ID,
                (client, self, target, enabled) -> {
                    if (!enabled) return TrueFalseAndCustomResult.pass();
                    if (!(target instanceof Player tp)) return TrueFalseAndCustomResult.pass();
                    TulpaPlayerComponent comp = TulpaComponents.getTulpaComponent(self);
                    if (comp == null || !comp.isBound()) return TrueFalseAndCustomResult.pass();
                    if (tp.getUUID().equals(comp.getBoundPlayerUuid()))
                        return TrueFalseAndCustomResult.custom(java.awt.Color.WHITE.getRGB());
                    return TrueFalseAndCustomResult.pass();
                });

        // 图帕死后不显示职业信息
        OnRenderRoleName.RENDER_ALL.register((player, gui, delta, font) -> {
            if (!RoleClient.isRole(ModRoles.TULPA)) return TrueFalseResult.PASS;
            if (GameUtils.isPlayerAliveAndSurvivalIgnoreShitSplit(player)) return TrueFalseResult.PASS;
            return TrueFalseResult.FALSE;
        });
    }
}
