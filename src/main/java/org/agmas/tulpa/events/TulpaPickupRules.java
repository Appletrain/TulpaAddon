package org.agmas.tulpa.events;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.util.SREItemUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.tulpa.cca.TulpaComponents;
import org.agmas.tulpa.cca.TulpaPlayerComponent;
import org.agmas.tulpa.game.roles.neutral.DevilRole;
import org.agmas.tulpa.init.ModItems;
import org.agmas.tulpa.init.ModRoles;

import java.util.UUID;

/** The letter remains available to its author and the bound player until death or transformation. */
public final class TulpaPickupRules {
    private TulpaPickupRules() {}

    public static boolean allow(Player player, ItemStack stack) {
        if (stack.is(ModItems.MYSTIC_LETTER)) return canPickupLetter(player);
        if (!stack.is(ModItems.SIMPLE_SPEAR)) return true;
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return (game != null && game.isRole(player, DevilRole.DEVIL))
                || !SREItemUtils.hasItem(player, ModItems.SIMPLE_SPEAR);
    }

    private static boolean canPickupLetter(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return true;
        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(player.level());
        if (gameWorld == null || !gameWorld.isRunning()) return true;
        for (ServerPlayer sp : serverPlayer.server.getPlayerList().getPlayers()) {
            if (!gameWorld.isRole(sp, ModRoles.TULPA)) continue;
            TulpaPlayerComponent comp = TulpaComponents.getTulpaComponent(sp);
            if (comp == null || comp.isTransformed()) continue;
            if (GameUtils.isPlayerSpectator(sp)) continue;
            UUID id = player.getUUID();
            return id.equals(sp.getUUID()) || id.equals(comp.getBoundPlayerUuid());
        }
        return true;
    }
}
