package org.agmas.tulpa.game.roles.neutral;

import io.wifi.starrailexpress.api.CustomWinnerRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.util.ShopEntry;
import org.agmas.tulpa.TulpaAddon;
import org.agmas.tulpa.cca.DevilPlayerComponent;
import org.agmas.tulpa.cca.TulpaComponents;
import org.agmas.tulpa.shop.TulpaShopHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Color;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * 小恶魔 - 中立隐藏角色
 * 50%概率出场（与图帕同池），场上限1只
 * 商店出售「简易长矛」与「恶魔契约」
 * 签署契约的玩家每死亡一次，契约完成数 +1；
 * 完成数达到 总人数/3（向下取整）时，小恶魔跟随获胜的一方一起获胜
 */
public class DevilRole extends CustomWinnerRole {
    private static final Logger LOGGER = LoggerFactory.getLogger("TulpaAddon-Devil");

    /** 服务端本局契约完成数快照（在 finalizeGame -> onEndGame 清空稀疏槽位之后仍保留供 didPlayerWin 读取） */
    private static final Map<UUID, Integer> ROUND_CONTRACTS_DONE = new ConcurrentHashMap<>();
    /** 服务端本局已签署恶魔契约的玩家集合（用于防重复签署，避免给非小恶魔创建稀疏槽位） */
    private static final Set<UUID> ROUND_SIGNED_PLAYERS = ConcurrentHashMap.newKeySet();

    public static final ResourceLocation DEVIL_ID = TulpaAddon.id("devil");
    public static final int DEVIL_COLOR = new Color(160, 50, 60).getRGB();

    public static final SRERole DEVIL;

    static {
        DEVIL = TMMRoles.registerRole(new DevilRole(
                DEVIL_ID,
                DEVIL_COLOR,
                false,          // isKillerTeam — false → 中立
                false,          // canUseKiller — false → 不用杀手的刀
                SRERole.MoodType.FAKE, // 假心情：getMood() 恒返 1，界面满格不动
                Integer.MAX_VALUE,
                false
        )
                // 关键：setComponentKey 必须写在 registerRole 之前。
                // TMMRoles.registerRole 内部只把「注册那一刻已非 null」的 componentKey 加入
                // TMMRoles.COMPONENT_KEYS；对局结束时 RoleMethodDispatcher.onEndGame 正是遍历
                // 那张表逐个 clear() + sync()。写在 registerRole 之后再挂，key 永远进不了表，
                // 组件数据（签署者名单、契约完成数）就不会被清空。
                .setComponentKey(TulpaComponents.DEVIL_PLAYER_KEY))
                .setCanSeeCoin(true)
                .setOccupiedRoleCount(1)
                .setCanBeRandomedByOtherRoles(false)
                .setDefaultMax(1)
                .setDefaultEnableChance(5000)  // 万分之5000 = 50%
                .setBeSeenInstinctType(io.wifi.starrailexpress.api.InstinctType.DEFAULT, io.wifi.starrailexpress.api.InstinctType.NONE)
                // 本能：不使用原版杀手直觉（那会给所有人套上红/橙/平民色）。
                // 观察者链上的高亮全部由 TulpaInstinctHandler 自定义，按契约签署状态分色。
                .setInstinctType(io.wifi.starrailexpress.api.InstinctType.NONE,
                        io.wifi.starrailexpress.api.InstinctType.NONE)
                .setCanUseInstinctAndNightVision(true);
    }

    public DevilRole(ResourceLocation id, int color, boolean isKillerTeam, boolean canUseKiller, SRERole.MoodType moodType, int maxSprintTime, boolean canRefreshTasks) {
        super(id, color, isKillerTeam, canUseKiller, moodType, maxSprintTime, canRefreshTasks);
    }

    @Override
    public List<ShopEntry> getShopEntries() {
        return TulpaShopHandler.getDevilEntries();
    }

    /**
     * 跟随获胜：不碰全局胜负，只回答「我算不算赢」。
     * 契约完成数达到 总人数/3（向下取整）时，跟随本局获胜的一方一起获胜。
     */
    @Override
    public boolean didPlayerWin(ServerPlayer player, boolean original, GameUtils.WinStatus winStatus) {
        if (winStatus == null || winStatus == GameUtils.WinStatus.NONE) return original;

        ServerLevel level = player.serverLevel();
        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(level);
        if (gameWorld == null) return original;

        // 显式门禁：只有小恶魔本人适用跟随获胜。
        // 不能依赖「非小恶魔组件里完成数恒为 0」这层隐式约定——一旦有别的代码
        // 往他人的 DevilPlayerComponent 记数，就会误判胜利。
        if (!gameWorld.isRole(player, DEVIL)) return original;

        DevilPlayerComponent comp = TulpaComponents.getDevilComponent(player);
        int done = Math.max(
                comp != null ? comp.getContractsDone() : 0,
                ROUND_CONTRACTS_DONE.getOrDefault(player.getUUID(), 0));

        // 结算时 GameUtils.finalizeGame 已先调 setPlayerCount(0)，getPlayerCount() 读到的是 0；
        // 开局人数不会被这一步清掉，用它做达标线。
        int need = DevilPlayerComponent.requiredContracts(gameWorld.getStartingPlayerCount());
        if (done >= need) {
            LOGGER.info("[Devil] {} follows the winner (contracts {}/{})",
                    player.getName().getString(), done, need);
            return true;
        }
        return original;
    }

    public static void resetRoundState() {
        ROUND_CONTRACTS_DONE.clear();
        ROUND_SIGNED_PLAYERS.clear();
    }

    public static boolean hasSignedThisRound(UUID uuid) {
        return uuid != null && ROUND_SIGNED_PLAYERS.contains(uuid);
    }

    public static void markSignedThisRound(UUID uuid) {
        if (uuid != null) {
            ROUND_SIGNED_PLAYERS.add(uuid);
        }
    }

    /**
     * 某个签署者死亡时，调用此方法为其小恶魔的契约完成数 +1。
     * 由死亡事件驱动，见 TulpaEvents。
     */
    public static void onSignerDeath(ServerPlayer signer) {
        if (signer == null) return;
        ServerLevel level = signer.serverLevel();
        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(level);
        if (gameWorld == null || !gameWorld.isRunning()) return;

        int playerCount = gameWorld.getStartingPlayerCount() > 0
                ? gameWorld.getStartingPlayerCount()
                : gameWorld.getPlayerCount();
        int need = DevilPlayerComponent.requiredContracts(playerCount);

        for (ServerPlayer sp : signer.server.getPlayerList().getPlayers()) {
            if (!gameWorld.isRole(sp, DEVIL)) continue;
            DevilPlayerComponent comp = TulpaComponents.getDevilComponent(sp);
            if (comp == null || !comp.isSigner(signer.getUUID())) continue;
            comp.addContract();
            ROUND_CONTRACTS_DONE.put(sp.getUUID(), comp.getContractsDone());
            LOGGER.info("[Devil] signer {} died, contracts {}/{}", signer.getName().getString(),
                    comp.getContractsDone(), need);
        }
    }

    public static void init() {
        LOGGER.info("Devil role registered: {}", DEVIL_ID);
    }
}
