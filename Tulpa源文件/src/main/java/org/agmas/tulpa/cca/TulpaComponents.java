package org.agmas.tulpa.cca;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.SparseRoleSlotKey;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.agmas.tulpa.TulpaAddon;
import org.agmas.tulpa.game.roles.neutral.DevilRole;
import org.agmas.tulpa.init.ModRoles;
import org.ladysnake.cca.api.v3.component.sync.AutoSyncedComponent;

public class TulpaComponents {
    public static final SparseRoleSlotKey<TulpaPlayerComponent> TULPA_PLAYER_KEY = SparseRoleSlotKey.getOrCreate(
            ResourceLocation.fromNamespaceAndPath(TulpaAddon.MOD_ID, "tulpa_player"),
            TulpaPlayerComponent.class,
            TulpaPlayerComponent::new);

    public static final SparseRoleSlotKey<DevilPlayerComponent> DEVIL_PLAYER_KEY = SparseRoleSlotKey.getOrCreate(
            ResourceLocation.fromNamespaceAndPath(TulpaAddon.MOD_ID, "devil_player"),
            DevilPlayerComponent.class,
            DevilPlayerComponent::new);

    public static void init() {
        // 触发静态字段初始化，确保双端在收到同步帧前已向 SparseRoleSlotKey.REGISTRY 注册完毕
    }

    private static <C extends AutoSyncedComponent> C getActiveOrRoleSlot(
            Player player, SparseRoleSlotKey<C> key, SRERole expectedRole) {
        if (player == null) {
            return null;
        }
        C existing = key.getNullable(player);
        if (existing != null) {
            return existing;
        }
        if (player.level() == null || player.level().isClientSide()) {
            return null;
        }
        if (expectedRole != null) {
            SREGameWorldComponent gw = SREGameWorldComponent.KEY.getNullable(player.level());
            if (gw != null && gw.isRole(player, expectedRole)) {
                return key.get(player);
            }
        }
        return null;
    }

    public static TulpaPlayerComponent getTulpaComponent(Player player) {
        return getActiveOrRoleSlot(player, TULPA_PLAYER_KEY, ModRoles.TULPA);
    }

    public static DevilPlayerComponent getDevilComponent(Player player) {
        return getActiveOrRoleSlot(player, DEVIL_PLAYER_KEY, DevilRole.DEVIL);
    }
}
