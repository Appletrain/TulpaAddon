package org.agmas.tulpa.logic;

import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.util.CollisionRuntimeCache;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.agmas.tulpa.TulpaAddon;
import org.agmas.tulpa.cca.TulpaComponents;
import org.agmas.tulpa.cca.TulpaPlayerComponent;
import org.agmas.tulpa.init.ModRoles;
import pro.fazeclan.river.stupid_express.constants.SEModifiers;

/**
 * 图帕选择"亡命徒"时的专用路径。
 *
 * 不走普通变身，而是给图帕挂上 SRE 原生的"难民"修饰符后立刻击杀，
 * 之后完全交给 SRE 自己的难民机制：
 *   死亡 -> 排入 120 秒复活队列 -> 原生 reviveLooseEnd 变身亡命徒 -> 进入亡命时刻。
 * 这样无需在本模组里复刻黑屏、时间加时、技能封锁、发光等任何效果。
 */
public final class TulpaLooseEndPath {

    private TulpaLooseEndPath() {
    }

    /** 亡命徒角色的 identifier path */
    public static final String LOOSE_END_PATH = "loose_end";

    public static boolean isLooseEnd(ResourceLocation roleId) {
        return roleId != null && LOOSE_END_PATH.equals(roleId.getPath());
    }

    /**
     * 执行亡命徒路径。成功返回 true（调用方据此消耗信件）。
     */
    public static boolean enterLooseEnd(ServerPlayer selector, ServerPlayer tulpa) {
        ServerLevel level = tulpa.serverLevel();
        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(level);
        if (gameWorld == null || !gameWorld.isRunning()) {
            return false;
        }
        if (!gameWorld.isRole(tulpa, ModRoles.TULPA)) {
            return false;
        }
        if (TulpaTransformBlacklist.isRestricted(TMMRoles.LOOSE_END)) {
            return false;
        }
        WorldModifierComponent modifiers = WorldModifierComponent.KEY.get(level);
        if (modifiers == null) {
            return false;
        }

        // 若图帕已死亡（旁观），先复活才能被击杀
        if (GameUtils.isPlayerSpectator(tulpa)) {
            GameUtils.revivePlayer(tulpa, selector.getX(), selector.getY(), selector.getZ());
            TulpaAddon.LOGGER.info("[Tulpa] {} revived by {} for loose end path",
                    tulpa.getName().getString(), selector.getName().getString());
        }

        // 1. 挂上难民修饰符（addModifier 默认自带同步）
        modifiers.addModifier(tulpa.getUUID(), SEModifiers.REFUGEE);

        // 2. 标记为已变身，避免灵体隐身/无碰撞逻辑继续干预
        TulpaTransformHandler.markTransformed(tulpa.getUUID());
        TulpaPlayerComponent tulpaComp = TulpaComponents.getTulpaComponent(tulpa);
        if (tulpaComp != null) {
            tulpaComp.setTransformed(true);
            tulpaComp.setTransformedRoleId(TMMRoles.LOOSE_END.identifier().toString());
        }
        CollisionRuntimeCache.invalidateEntity(tulpa);

        // 3. 击杀（forceDeath 绕过护盾与各类 allowDeath 拦截，确保一定进入难民死亡流程）
        GameUtils.killPlayer(tulpa, true, null, GameConstants.DeathReasons.GENERIC, true);

        TulpaAddon.LOGGER.info("[Tulpa] {} entered loose end path, will revive in 120s",
                tulpa.getName().getString());
        return true;
    }
}
