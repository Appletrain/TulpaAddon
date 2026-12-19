package org.agmas.tulpa;

import com.habitrain.core.api.role.v3.RoleBehaviorBootstrap;
import com.habitrain.core.api.role.v3.RoleBindings;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import org.agmas.tulpa.cca.TulpaComponents;
import org.agmas.tulpa.events.TulpaEvents;
import org.agmas.tulpa.game.roles.neutral.DevilRole;
import org.agmas.tulpa.init.ModRoles;
import org.agmas.tulpa.logic.TulpaTransformHandler;

public final class RoleProvider implements RoleBehaviorBootstrap {
    @Override public boolean requiresClient() { return true; }

    @Override
    public void register(RoleBindings registrar) {
        TulpaComponents.init();
        registrar.bind(ModRoles.TULPA);
        registrar.bind(DevilRole.DEVIL);
    }

    @Override
    public void onCommitted() {
        ModRoles.registerSkill();
        TulpaEvents.registerRoleEvents();
        io.wifi.starrailexpress.contract.match.PlayerRuleEvents.ALLOW_PICKUP
                .register(org.agmas.tulpa.events.TulpaPickupRules::allow);

        // 灵体状态（未变身图帕）不可碰撞（接入 SRE 5.0.0 可缓存规则，不直接强转 ServerPlayer）
        io.wifi.starrailexpress.rules.CollisionRules.cantCollide.add(
            io.wifi.starrailexpress.rules.CollisionRules.cacheable(p -> {
                if (p == null || p.level() == null || p.level().isClientSide()) return false;
                var comp = TulpaComponents.getTulpaComponent(p);
                if (comp == null || comp.isTransformed()) return false;
                var gameWorld = io.wifi.starrailexpress.util.CollisionRuntimeCache.getGameWorld(p);
                return gameWorld != null
                        && gameWorld.isRunning()
                        && io.wifi.starrailexpress.util.CollisionRuntimeCache.isRole(p, ModRoles.TULPA);
            })
        );

        // 开局重置服务端本局快照状态（稀疏槽位由 SRE RoleMethodDispatcher 按需初始化，不遍历全体玩家强制创建）
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(serverWorld -> {
            DevilRole.resetRoundState();
            TulpaTransformHandler.resetRoundState();
        });

        // 停服时独立隔离清理服务端本局快照状态，防止跨局/单机集成服状态串扰
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            try {
                DevilRole.resetRoundState();
                TulpaTransformHandler.resetRoundState();
            } catch (Throwable t) {
                TulpaAddon.LOGGER.error("Failed to reset Tulpa round state on SERVER_STOPPING", t);
            }
        });
    }
}
