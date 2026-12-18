package org.agmas.tulpa.network;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import org.agmas.tulpa.TulpaAddon;

public record SpearStabC2SPacket(int targetId) implements CustomPacketPayload {
    /** 命中后给长矛上物品冷却的时长（tick）。长矛是一次性消耗品，
     *  冷却挂在商店层是为了限制连买，而不是限制这一根的使用。 */
    private static final int SPEAR_SHOP_COOLDOWN_TICKS = 600;

    public static final Type<SpearStabC2SPacket> ID = new Type<>(TulpaAddon.id("spear_stab"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SpearStabC2SPacket> CODEC = StreamCodec.ofMember(
            (packet, buf) -> buf.writeVarInt(packet.targetId()),
            buf -> new SpearStabC2SPacket(buf.readVarInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static class Receiver implements ServerPlayNetworking.PlayPayloadHandler<SpearStabC2SPacket> {
        @Override
        public void receive(SpearStabC2SPacket payload, ServerPlayNetworking.Context context) {
            ServerPlayer attacker = context.player();
            ServerLevel level = attacker.serverLevel();

            // 游戏必须在运行
            SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(level);
            if (gameWorld == null || !gameWorld.isRunning()) return;
            if (!PlayerParticipation.isActive(attacker)) return;
            if (attacker.hasEffect(org.agmas.noellesroles.init.ModEffects.SAFE_TIME)
                    || attacker.hasEffect(org.agmas.noellesroles.init.ModEffects.USED_BANED)
                    || (attacker.hasEffect(org.agmas.noellesroles.init.ModEffects.TIME_STOP)
                        && !org.agmas.noellesroles.content.effects.TimeStopEffect.canMovePlayers.contains(attacker.getUUID()))) {
                return;
            }
            if (attacker.getCooldowns().isOnCooldown(org.agmas.tulpa.init.ModItems.SIMPLE_SPEAR)) return;

            // 目标必须是存活的其他玩家
            if (!(level.getEntity(payload.targetId()) instanceof ServerPlayer target)) return;
            if (target == attacker || !GameUtils.isPlayerAliveAndSurvivalIgnoreShitSplit(target)) return;

            // 服务端校验主手必须是矛（防伪造包）
            var heldStack = attacker.getMainHandItem();
            if (!(heldStack.getItem() instanceof org.agmas.tulpa.content.item.SimpleSpearItem)) return;

            // 服务端校验距离 ≤ 5格
            double dist = attacker.distanceTo(target);
            if (dist > 5.0d) return;

            // SRE角色钩子：允许角色拦截
            var role = gameWorld.getRole(attacker);
            if (role != null && !role.onUseKnifeHit(attacker, target)) return;

            // 执行击杀
            GameUtils.killPlayer(target, true, attacker, io.wifi.starrailexpress.game.GameConstants.DeathReasons.KNIFE);
            level.playSound(null, attacker.blockPosition(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0f, 0.9f);

            // 商店冷却：命中后给长矛挂物品冷却（SRE 的 tryBuy 用 isOnCooldown 当门禁，
            // 所以物品冷却会挡商店；挂在商店层的意义是限制连买，不是限制使用）
            attacker.getCooldowns().addCooldown(org.agmas.tulpa.init.ModItems.SIMPLE_SPEAR, SPEAR_SHOP_COOLDOWN_TICKS);

            // 矛是一次性消耗品，命中后整根消耗
            heldStack.shrink(1);
            if (heldStack.isEmpty()) {
                attacker.getInventory().setItem(attacker.getInventory().selected, ItemStack.EMPTY);
            }
            level.playSound(null, attacker.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 0.8f, 0.8f);
        }
    }
}
