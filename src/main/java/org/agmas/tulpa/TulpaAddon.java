
package org.agmas.tulpa;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;
import org.agmas.tulpa.events.TulpaEvents;
import org.agmas.tulpa.init.ModItems;
import org.agmas.tulpa.init.ModModifiers;
import org.agmas.tulpa.network.PacketHandler;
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

        // 注册修饰词
        ModModifiers.init();

        // 注册网络处理器
        PacketHandler.register();
        TulpaEvents.registerGlobalEvents();

        // 「恶魔契约」「不存在的信」「简易长矛」均可按 Q 丢弃（简易长矛支持转交给队友）
        io.wifi.starrailexpress.rules.DropRules.canDrop.add((p) -> {
            var held = p.getMainHandItem();
            return held.is(ModItems.DEVIL_CONTRACT)
                    || held.is(ModItems.MYSTIC_LETTER)
                    || held.is(ModItems.SIMPLE_SPEAR);
        });

        LOGGER.info("Tulpa Addon loaded successfully!");
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
