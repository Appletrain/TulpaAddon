package org.agmas.tulpa.network;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.agmas.tulpa.TulpaAddon;
import org.agmas.tulpa.cca.TulpaComponents;
import org.agmas.tulpa.cca.TulpaPlayerComponent;
import org.agmas.tulpa.init.ModRoles;
import org.agmas.tulpa.content.item.MysticLetterItem;
import org.agmas.tulpa.logic.TulpaLooseEndPath;
import org.agmas.tulpa.logic.TulpaTransformHandler;

public record TulpaRoleSelectC2SPacket(ResourceLocation roleId) implements CustomPacketPayload {
    public static final Type<TulpaRoleSelectC2SPacket> ID = new Type<>(TulpaAddon.id("tulpa_role_select"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TulpaRoleSelectC2SPacket> CODEC = StreamCodec.ofMember(
            (packet, buf) -> buf.writeResourceLocation(packet.roleId()),
            buf -> new TulpaRoleSelectC2SPacket(buf.readResourceLocation())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static class Receiver implements ServerPlayNetworking.PlayPayloadHandler<TulpaRoleSelectC2SPacket> {
        @Override
        public void receive(TulpaRoleSelectC2SPacket payload, ServerPlayNetworking.Context context) {
            ServerPlayer selector = context.player();
            SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(selector.level());
            if (gameWorld == null || !gameWorld.isRunning()) return;
            if (!PlayerParticipation.isActive(selector)) return;
            if (selector.hasEffect(org.agmas.noellesroles.init.ModEffects.SAFE_TIME)
                    || selector.hasEffect(org.agmas.noellesroles.init.ModEffects.USED_BANED)) return;

            // 变身/复活前先校验实际持有「不存在的信」，防止无信伪造包
            boolean hasLetter = false;
            var checkInv = selector.getInventory();
            for (int i = 0; i < checkInv.getContainerSize(); i++) {
                if (checkInv.getItem(i).getItem() instanceof MysticLetterItem) {
                    hasLetter = true;
                    break;
                }
            }
            if (!hasLetter) return;

            // 选择者的身份：必须是某图帕的绑定者（死图帕允许持信者复活）
            // 遍历所有在线玩家找到对应的图帕
            ServerPlayer tulpa = null;
            ServerPlayer deadTulpa = null;
            for (ServerPlayer onlinePlayer : selector.server.getPlayerList().getPlayers()) {
                if (onlinePlayer == selector) continue;
                if (!gameWorld.isRole(onlinePlayer, ModRoles.TULPA)) continue;
                TulpaPlayerComponent tulpaComp = TulpaComponents.getTulpaComponent(onlinePlayer);
                if (tulpaComp == null || tulpaComp.isTransformed()
                        || TulpaTransformHandler.hasTransformedThisRound(onlinePlayer.getUUID())) continue;
                if (selector.getUUID().equals(tulpaComp.getBoundPlayerUuid())) {
                    tulpa = onlinePlayer;
                    break;
                }
                // 备选：任意一个已死亡的图帕，持信即可复活
                if (deadTulpa == null && GameUtils.isPlayerSpectator(onlinePlayer)) {
                    deadTulpa = onlinePlayer;
                }
            }
            if (tulpa == null) {
                tulpa = deadTulpa;
            }

            if (tulpa == null) return;

            // 活图帕须同维度且在近距范围内（保留选人界面轻微移动容错）
            if (!GameUtils.isPlayerSpectator(tulpa)
                    && (selector.level() != tulpa.level() || selector.distanceToSqr(tulpa) > 16.0D)) {
                return;
            }

            // 亡命徒走专用路径：挂难民修饰符 + 击杀，之后由 SRE 原生机制在 120 秒后变身并进入亡命时刻
            boolean ok;
            if (TulpaLooseEndPath.isLooseEnd(payload.roleId())) {
                ok = TulpaLooseEndPath.enterLooseEnd(selector, tulpa);
            } else {
                // 普通角色：图帕活着直接变身，死了先复活再变身
                ok = TulpaTransformHandler.reviveAndTransform(selector, tulpa, payload.roleId());
            }
            if (!ok) return;

            // 变身成功后才消耗信件
            var inv = selector.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (s.getItem() instanceof MysticLetterItem) {
                    s.shrink(1);
                    TulpaAddon.LOGGER.info("[Tulpa] {} consumed Mystic Letter after successful transform",
                            selector.getName().getString());
                    break;
                }
            }
        }
    }
}
