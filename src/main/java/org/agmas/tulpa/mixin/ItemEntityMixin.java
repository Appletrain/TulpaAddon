package org.agmas.tulpa.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.util.SREItemUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.tulpa.cca.TulpaComponents;
import org.agmas.tulpa.cca.TulpaPlayerComponent;
import org.agmas.tulpa.game.roles.neutral.DevilRole;
import org.agmas.tulpa.init.ModItems;
import org.agmas.tulpa.init.ModRoles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.UUID;

/**
 * 物品拾取限制：
 * 1. 简易长矛：除小恶魔外，其他玩家只能持有一把。
 * 2. 神秘信：场上存在活着的未变身图帕时，仅其绑定者可捡；
 *    图帕未绑定则无人可捡；图帕已死亡/已变身/场上无图帕时不限制。
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
    @Shadow
    public abstract ItemStack getItem();

    @WrapMethod(method = "playerTouch")
    public void tulpa$limitPickup(Player player, Operation<Void> original) {
        ItemStack stack = this.getItem();

        if (stack.is(ModItems.MYSTIC_LETTER)) {
            if (!tulpa$canPickupLetter(player)) return;
            original.call(player);
            return;
        }

        if (!stack.is(ModItems.SIMPLE_SPEAR)) {
            original.call(player);
            return;
        }

        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(player.level());
        if (gameWorld != null && gameWorld.isRole(player, DevilRole.DEVIL)) {
            original.call(player);
            return;
        }
        if (SREItemUtils.hasItem(player, ModItems.SIMPLE_SPEAR)) {
            return;
        }
        original.call(player);
    }

    /** 是否能捡起地上的神秘信 */
    private boolean tulpa$canPickupLetter(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return true;
        var server = serverPlayer.server;
        if (server == null) return true;

        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(player.level());
        if (gameWorld == null || !gameWorld.isRunning()) return true;

        UUID bound = null;
        UUID tulpaUuid = null;
        boolean foundAliveTulpa = false;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (!gameWorld.isRole(sp, ModRoles.TULPA)) continue;
            TulpaPlayerComponent comp = TulpaComponents.getTulpaComponent(sp);
            if (comp == null || comp.isTransformed()) continue;
            if (GameUtils.isPlayerSpectator(sp)) continue;
            foundAliveTulpa = true;
            bound = comp.getBoundPlayerUuid();
            tulpaUuid = sp.getUUID();
            break;
        }

        if (!foundAliveTulpa) return true;
        // 图帕本人可以捡起自己的信
        if (player.getUUID().equals(tulpaUuid)) return true;
        if (bound == null) return false;
        return player.getUUID().equals(bound);
    }
}
