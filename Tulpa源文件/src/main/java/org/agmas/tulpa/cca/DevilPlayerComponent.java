package org.agmas.tulpa.cca;

import io.wifi.starrailexpress.api.RoleComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.ladysnake.cca.api.v3.component.tick.ClientTickingComponent;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 小恶魔的个人组件：记录恶魔契约的签署者与完成数。
 * 签署者死亡一次，契约完成数 +1。
 * 完成数达到 总人数/3（向下取整）时，小恶魔跟随获胜的一方一起获胜。
 */
public class DevilPlayerComponent implements ServerTickingComponent, ClientTickingComponent, RoleComponent {
    private final Player player;
    private SREGameWorldComponent gameWorldComponent = null;

    /** 已签署契约的玩家 UUID（每人只能签一次） */
    private final Set<UUID> signers = new HashSet<>();
    /** 契约完成数 */
    private int contractsDone = 0;

    public DevilPlayerComponent(Player player) {
        this.player = player;
    }

    /** 已签署契约的人数 */
    public int getSignerCount() {
        return signers.size();
    }

    public int getContractsDone() {
        return contractsDone;
    }

    public void addContract() {
        contractsDone++;
        sync();
    }

    public boolean isSigner(UUID uuid) {
        return signers.contains(uuid);
    }

    public void addSigner(UUID uuid) {
        signers.add(uuid);
        sync();
    }

    /** 达成条件所需数量：总人数 / 3 向下取整（至少 1） */
    public static int requiredContracts(int playerCount) {
        return Math.max(1, playerCount / 3);
    }

    public void sync() {
        TulpaComponents.DEVIL_PLAYER_KEY.sync(this.player);
    }

    @Override
    public Player getPlayer() {
        return this.player;
    }

    @Override
    public void init() {
        signers.clear();
        contractsDone = 0;
        sync();
    }

    /**
     * 刻意不清数据。
     * SRE 在开局与结算前各调一次 clear()；结算那一刻的胜负判定
     * （SREMurderGameMode.isPlayerTheWinner）排在 clear() 之后，
     * 在这里清空会把契约完成数归零，跟随获胜永远达不成。
     * 真正的重置改由 OnGameStarted 事件统一触发（见 TulpaAddon）。
     */
    @Override
    public void clear() {
    }

    @Override
    public boolean shouldSyncWith(ServerPlayer player) {
        return true;
    }

    @Override
    public void serverTick() {
    }

    @Override
    public void clientTick() {
    }

    @Override
    public void writeToSyncNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putInt("ContractsDone", contractsDone);
        ListTag list = new ListTag();
        for (UUID u : signers) {
            list.add(StringTag.valueOf(u.toString()));
        }
        tag.put("Signers", list);
    }

    @Override
    public void readFromSyncNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        contractsDone = tag.getInt("ContractsDone");
        signers.clear();
        ListTag list = tag.getList("Signers", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            try {
                signers.add(UUID.fromString(list.getString(i)));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }
}
