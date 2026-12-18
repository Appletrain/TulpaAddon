
package org.agmas.tulpa;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.ResourceLocation;
import org.agmas.tulpa.cca.TulpaComponents;
import org.agmas.tulpa.events.TulpaEvents;
import org.agmas.tulpa.game.roles.neutral.DevilRole;
import org.agmas.tulpa.init.ModItems;
import org.agmas.tulpa.init.ModRoles;
import org.agmas.tulpa.init.ModModifiers;
import org.agmas.tulpa.logic.TulpaTransformHandler;
import org.agmas.tulpa.network.PacketHandler;
import org.agmas.tulpa.shop.TulpaShopHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TulpaAddon implements ModInitializer {
    public static final String MOD_ID = "tulpaaddon";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Loading Tulpa Addon...");

        // 确保双端/服务端启动即向 SparseRoleSlotKey.REGISTRY 注册槽位键
        TulpaComponents.init();

        // 注册物品
        ModItems.init();

        // 注册角色
        ModRoles.init();

        // 注册修饰词
        ModModifiers.init();

        // 注册网络处理器
        PacketHandler.register();

        // 注册事件监听器
        TulpaEvents.registerEvents();
        io.wifi.starrailexpress.contract.match.PlayerRuleEvents.ALLOW_PICKUP
                .register(org.agmas.tulpa.events.TulpaPickupRules::allow);

        // 「恶魔契约」「不存在的信」「简易长矛」均可按 Q 丢弃（简易长矛支持转交给队友）
        io.wifi.starrailexpress.rules.DropRules.canDrop.add((p) -> {
            var held = p.getMainHandItem();
            return held.is(ModItems.DEVIL_CONTRACT)
                    || held.is(ModItems.MYSTIC_LETTER)
                    || held.is(ModItems.SIMPLE_SPEAR);
        });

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
                LOGGER.error("Failed to reset Tulpa round state on SERVER_STOPPING", t);
            }
        });

        // SERVER_STARTED 注册商店内容
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            TulpaShopHandler.init();
            LOGGER.info("Tulpa shop initialized!");
        });

        LOGGER.info("Tulpa Addon loaded successfully!");
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
