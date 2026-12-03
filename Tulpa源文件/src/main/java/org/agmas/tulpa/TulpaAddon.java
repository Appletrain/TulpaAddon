
package org.agmas.tulpa;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.ResourceLocation;
import org.agmas.tulpa.events.TulpaEvents;
import org.agmas.tulpa.init.ModItems;
import org.agmas.tulpa.init.ModRoles;
import org.agmas.tulpa.init.ModModifiers;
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

        // 「恶魔契约」与「不存在的信」任何人可丢；「简易长矛」仅限小恶魔与图帕本人持有
        io.wifi.starrailexpress.rules.DropRules.canDrop.add((p) -> {
            var held = p.getMainHandItem();
            if (held.is(ModItems.DEVIL_CONTRACT) || held.is(ModItems.MYSTIC_LETTER)) {
                return true;
            }
            if (!held.is(ModItems.SIMPLE_SPEAR)) {
                return false;
            }
            var gameWorld = io.wifi.starrailexpress.cca.SREGameWorldComponent.KEY.get(p.level());
            return gameWorld != null
                    && (gameWorld.isRole(p, ModRoles.TULPA)
                            || gameWorld.isRole(p, org.agmas.tulpa.game.roles.neutral.DevilRole.DEVIL));
        });

        // 灵体状态（未变身图帕）不可碰撞
        io.wifi.starrailexpress.rules.CollisionRules.cantCollide.add(
            (p) -> {
                var comp = org.agmas.tulpa.cca.TulpaComponents.getTulpaComponent(p);
                if (comp == null || comp.isTransformed()) return false;
                var gameWorld = io.wifi.starrailexpress.cca.SREGameWorldComponent.KEY.get(((net.minecraft.server.level.ServerPlayer) p).serverLevel());
                return gameWorld != null && gameWorld.isRunning() && gameWorld.getRole(p) == ModRoles.TULPA;
            }
        );

        // 开局重置小恶魔的契约数据。
        // 不能依赖 RoleComponent.clear()——SRE 在结算前也会调一遍，
        // 会把契约完成数清零，导致跟随获胜永远判不出来。
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(serverWorld -> {
            for (var p : serverWorld.players()) {
                var comp = org.agmas.tulpa.cca.TulpaComponents.getDevilComponent(p);
                if (comp != null) comp.init();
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
