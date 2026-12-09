# KiraAddon 扩展范式笔记

> 用途：图帕(Tulpa) / 小恶魔(Devil) 构建前，先对齐独立扩展mod的标准做法。
> 参考：KiraAddon 完整源码（自己建独立 Gradle 项目，挂 SRE API，不污染主模组）。

---

## 1. 项目骨架

独立 Fabric mod 项目，依赖：
- `star_rail_express-4.3.0.jar`（主模组，含 API）
- `fabric-api`（事件、网络、渲染）
- **不要引用 Wathe 的库**（会崩）

入口类：

```java
public class KiraAddon implements ModInitializer {
    public static final String MOD_ID = "kiraaddon";
    
    public void onInitialize() {
        ModItems.init();       // 物品
        ModEntities.init();    // 实体（如有自定义实体）
        ModSounds.init();      // 音效（如有）
        ModRoles.init();       // 角色注册
        PacketHandler.register();  // 网络包
        KiraEvents.registerEvents(); // 事件监听
        // 动态控制角色最大数量（每秒一次）
        ServerTickEvents.END_SERVER_TICK.register(...);
        // 商店注册要在 SERVER_STARTED 后
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            KiraShopHandler.init();
        });
    }
    
    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
```

## 2. 角色注册（init/ModRoles.java）

```java
KIRA = TMMRoles.registerRole(new NormalRole(
        KIRA_ID,                       // ResourceLocation, 命名空间独立
        color,                         // ARGB
        false,                         // isInnocent 是否平民阵营
        true,                          // canUseKiller
        SRERole.MoodType.FAKE,         // 心情类型
        Integer.MAX_VALUE,             // 冲刺时长上限
        true                           // hideScoreboard
) {
    @Override
    public List<ShopEntry> getShopEntries() {
        return KiraShopHandler.getEntries();   // 自定义商店
    }
}.setComponentKey(KiraComponents.KIRA_PLAYER_KEY)
).setCanSeeCoin(true)
 .setOccupiedRoleCount(2)
 .setCanBeRandomedByOtherRoles(false);
```

身份特征：
- **Yoshikage Kira（杀手）**：`isInnocent=false, canUseKiller=true, MoodType.FAKE`
- **Josuke（义警）**：`isInnocent=true, canUseKiller=false, MoodType.REAL`，`setVigilanteTeam(true)`

### 角色配对（绑定关系的现成机制）

```java
// Kira 和 Josuke 成对出现
RoleAssignmentManager.addOccupationRole(KIRA, JOSUKE);
Harpymodloader.setRoleMaximum(KIRA_ID, 1);   // 上限
Harpymodloader.setRoleMaximum(JOSUKE_ID, 0); // 初始不刷，由绑定带出
```

**这直接可用作图帕的"绑定某玩家"机制参考。**

## 3. 商店（game/roles/xxx/ShopHandler.java）

```java
public class KiraShopHandler {
    public static ArrayList<ShopEntry> getEntries() {
        ArrayList<ShopEntry> list = new ArrayList<>();
        list.add(new ShopEntry(
            org.agmas.noellesroles.init.ModItems.FAKE_REVOLVER.getDefaultInstance(),
            10,                       // 价格
            ShopEntry.Type.WEAPON)); // 类型
        list.add(new ShopEntry(TMMItems.BLACKOUT.getDefaultInstance(), 100, ShopEntry.Type.TOOL));
        // 自定义条目：SheerHeartShopEntry 继承 ShopEntry（可自定义售出后的处理逻辑）
        list.add(new SheerHeartShopEntry(...));
        return list;
    }
    
    public static void init() {
        ShopContent.customEntries.put(ModRoles.KIRA_ID, getEntries());
        // customEntries: Map<ResourceLocation, ArrayList<ShopEntry>>
    }
}
```

要点：
- 重写 `getShopEntries()` 即可让角色商店走自定义条目
- `SERVER_STARTED` 时注册到 `ShopContent.customEntries`
- 自定义 `ShopEntry` 子类可在购买后执行特效（参考 SheerHeartShopEntry）

## 4. CCA 组件（cca/）

```java
// 组件键
public static final ComponentKey<KiraPlayerComponent> KIRA_PLAYER_KEY = ComponentRegistry.getOrCreate(
    ResourceLocation.fromNamespaceAndPath("kiraaddon", "kira_player"),
    KiraPlayerComponent.class);

// 组件类：RoleComponent + ServerTickingComponent
public class KiraPlayerComponent implements RoleComponent, ServerTickingComponent {
    // getPlayer() / init() / clear() / serverTick()
    // writeToSyncNbt / readFromSyncNbt
    // shouldSyncWith 默认只同步给自己；需要广播他人时放开
}
```

## 5. 技能（G键）

- 服务端：`RoleSkill.register(MOD_ROLE_ID, context -> {...})`
- 冷却：`SRERole.getCooldownComponent(player).setCooldown(GameConstants.getInTicks(0, 秒))`
- 目标技能：客户端发 `AbilityWithTargetC2SPacket`，服务端 `RoleSkill.beginUseWithTarget`
- Handle 类用 `服务器事件注册` 静态方法注册

## 6. 网络包（network/）

- `PacketHandler.register()` 里用 Fabric 的 `PayloadTypeRegistry` + `ServerPlayNetworking.registerGlobalReceiver`
- 例：KiraC2SPacket（客户端→服务端）、JosukeSkillC2SPacket

## 7. 事件（events/KiraEvents.java）

- 静态 `registerEvents()`，在入口类里调用
- 事件源全部来自 SRE API：`OnPlayerDeath` / `OnKillPlayerTriggered` / `AllowPlayerPunching` / `AllowGameEnd` 等

## 8. 物品 / 实体 / 音效

- ModItems/ModEntities/ModSounds 独立 init
- 自定义实体需要 EntityType 注册 + Renderer 客户端注册 + 模型

## 9. 关键约束（来自SRE文档）

- **不能改主模组源码**（io/wifi/starrailexpress/*），不加破坏性改动
- 先查已有 API/事件，能复用就复用，不造重复轮子
- 不引入 Wathe 库
- AI 若产生代码应有 README、注意保留原作者版权
- 网络同步压力大，尽量不同步，能本地算就本地算
- 构建：`GRADLE_USER_HOME=E:\gradle_home ./gradlew build`

---

## 10. 图帕 / 小恶魔 设计对照表

| 设计项 | 图帕(Tulpa) | 小恶魔 | KiraAddon参照物 |
|---|---|---|---|
| 阵营 | ？ | ？ | Kira=杀手 / Josuke=义警 |
| 是否占用角色池 | ？ | ？ | setOccupiedRoleCount |
| 商店 | 图帕商店 | 契约（消耗品） | KiraShopHandler |
| 绑定/签约 | 绑定玩家 | 其他玩家签契约 | RoleAssignmentManager / 右键实体 |
| 状态存储 | ？ | ？ | CCA组件绑定setComponentKey |
| 触发效果 | 图帕变指定职业 | 多选一效果 | RoleSkill / 事件回调 |

**待主人确认的设计点：阵营归属、绑定交互方式、技能触发形式、契约效果清单**


【2026-09-06 角色变换事件链路确认】

## ModdedRoleAssigned.EVENT（角色分配/变换时触发）
1. 内部先 `RoleInitialItems.addInitialItemsForRole(player, role)` — 自动发初始物品（映射表+getDefaultItems）
2. 再 `RoleMethodDispatcher.onInit(role, server, player)` — 调用角色的onInit初始化
3. 最后执行所有监听器

## ModdedRoleRemoved.EVENT（角色移除/变换前触发）
1. 先 `RoleMethodDispatcher.onRemoveRole(role, server, player)` — 调用角色的清理逻辑
2. 再执行所有监听器

## 图帕变身流程（参考SREClassChangeGameMode.performRoleTransformation）
```
1. clearInventoryExceptKeysAndLetters(player) → 清背包（保留KEY和LETTER）
2. 移除旧修饰符：(worldModifierComponent.removeModifier + ModifierRemoved.EVENT)
3. ModdedRoleRemoved.EVENT.invoker().removeModdedRole(player, oldRole) — 角色清理
4. RoleUtils.removeAllEffects(player) — 清药水效果
5. RoleUtils.removeAllPlayerAttributes(player) — 清属性
6. gameWorldComponent.addRole(player, newRole, false) — 切换职业（关键！）
7. 金币计算（阵营转变时按比例，同阵营100%继承）
8. ModdedRoleAssigned.EVENT.invoker().assignModdedRole(player, newRole) — 自动发初始物品+onInit
9. roleWorldComponent.sync() + worldModifierComponent.sync()
```

## RoleData生命周期（SRERoleDataPlayerComponent）
- `serverInit()`：根据playerRole.getRoleDataFunc()创建roleData，然后init()
- `clientInit()`：客户端侧根据roleDataFunc创建，调initOnClient()
- `clear()`：调roleData.clear()后置空
- 从SRERole.setRoleData(Function<RoleDataContext, RoleData>)注册

## 右键交互范式（KiraAddon KiraEvents）
```java
UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
    if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
    if (level.isClientSide()) return InteractionResult.PASS;
    if (!(entity instanceof Player target)) return InteractionResult.PASS;
    // 角色检查 + 逻辑
    return InteractionResult.SUCCESS; // 或PASS
});
```

## 职业注册字段
- setBeSeenInstinctType(off, on) — 被直觉扫描时的结果
- setKillerTeammateScreenVisibility(enabled, canBeSeen)
- setCanSeeCoin(false) — 看不到硬币
- setOccupiedRoleCount(1) — 每局最多1个
- setCanBeRandomedByOtherRoles(false) — 不进入其他角色的随机池


---
# 图帕实现补充笔记（2026-09-06 10:25）

## 已完成的源码调研（等待机制确认期间）

### 1. 角色变换完整流程（来自SREClassChangeGameMode.performRoleTransformation）
```
1. clearInventoryExceptKeysAndLetters(player) — 清背包（保留KEY/LETTER/AREA_MAP）
2. 移除旧修饰符：worldModifierComponent.removeModifier + ModifierRemoved.EVENT
3. ModdedRoleRemoved.EVENT.invoker().removeModdedRole(player, oldRole)
4. RoleUtils.removeAllEffects(player) — 清药水
5. RoleUtils.removeAllPlayerAttributes(player) — 清属性
6. gameWorldComponent.addRole(player, newRole, false) — 核心切换
7. 金币计算：阵营转变按比例 / 同阵营100%
8. ModdedRoleAssigned.EVENT.invoker().assignModdedRole(player, newRole)
   → 内部自动做两件事：RoleInitialItems.addInitialItemsForRole + RoleMethodDispatcher.onInit
9. roleWorldComponent.sync() + worldModifierComponent.sync()
```

### 2. 初始物品分发逻辑（RoleInitialItems）
- 优先查 INITIAL_ITEMS_MAP（role → List<Supplier<ItemStack>>）
- 查不到回退到 role.getDefaultItems()（自定义职业走这条路！）
- 图帕不需要注册INITIAL_ITEMS_MAP，直接重写getDefaultItems()即可

### 3. 隐身机制确认（EntityMixinForInvisible）
- 挂隐身效果的玩家：对普通玩家隐身（除非杀手同队可互见）
- 对旁观者：默认可见（除非有DEATH_PENALTY）
- 创造OP始终可见
- 图帕可直接用原版隐身药水效果，无需额外mixin

### 4. RoleData范式（SlipperyGhostRoleData）
- 继承SimpleRoleData，只需：
  - 构造器(context)
  - serverTick()(每tick检查isRole/存活后处理逻辑)
  - init()重置字段 + sync()
  - writeToSyncNbt/readFromSyncNbt
- 角色类中通过 `setRoleData((ctx) -> new TulpaRoleData(ctx))` 注册

### 5. 右键交互范式（KiraAddon UseEntityCallback）
```java
UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
    if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
    if (level.isClientSide()) return InteractionResult.PASS;
    if (!(entity instanceof Player target)) return InteractionResult.PASS;
    // 角色检查 + 逻辑 + displayClientMessage反馈
    return InteractionResult.SUCCESS; // 或PASS
});
```

### 6. 职业切换注意点
- addRole(true/false) — 第二参数含义需确认（是否广播）
- 金币按阵营转变方向计算（变杀手给基础+20%旧金币，变平民给50+50%旧金币）
- 切换后要手动sync两个组件

### 7. 待主人确认后要实现的
- [ ] TulpaRoleData（继承SimpleRoleData，存boundPlayerUuid/transformed）
- [ ] TulpaEvents（右键绑定逻辑）
- [ ] 信件物品监听（UseItemCallback/右键使用）
- [ ] 直觉免疫已在ModRoles中注册完成
- [ ] 变身逻辑（复刻performRoleTransformation流程）


---
## API签名备忘（2026-09-06 10:26）

### ShopEntry（io.wifi.starrailexpress.util.ShopEntry）
继承 wathe.util.ShopEntry
构造器: ShopEntry(ItemStack, int价格, ShopEntry.Type)
方法:
  - isSafeTime(Player) → boolean   // 是否安全时间可购买
  - canDisplay(Player) → boolean   // 是否显示
  - onBuy(Player) → boolean        // 购买回调
  - stack() → ItemStack
  - canBuy(Player) → boolean

### ShopContent（io.wifi.starrailexpress.game.ShopContent）
- static Map<Identifier, List<ShopEntry>> customEntries
- static List<ShopEntry> getShopEntries(Identifier roleId)
- 自定义职业商店：直接 put 到 customEntries


<!-- 存档标记 2026-09-06 16:02 -->
```java
package org.agmas.tulpa.init;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.util.ShopEntry;
import org.agmas.tulpa.TulpaAddon;
import org.agmas.tulpa.cca.TulpaComponents;
import org.agmas.tulpa.shop.TulpaShopHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.awt.Color;
import net.minecraft.resources.ResourceLocation;

public class ModRoles {
    private static final Logger LOGGER = LoggerFactory.getLogger("TulpaAddon-Roles");

    public static final ResourceLocation TULPA_ID = TulpaAddon.id("tulpa");
    public static final int TULPA_COLOR = new Color(180, 180, 220).getRGB();

    public static final SRERole TULPA;

    static {
        TULPA = TMMRoles.registerRole(new NormalRole(
                TULPA_ID,
                TULPA_COLOR,
                false,          // isKillerTeam — false → 中立
                false,          // canUseKiller — false → 无刀
                SRERole.MoodType.REAL,
                Integer.MAX_VALUE,
                false
        ) {
            @Override
            public List<ShopEntry> getShopEntries() {
                return TulpaShopHandler.getEntries();
            }
        }.setComponentKey(TulpaComponents.TULPA_PLAYER_KEY))
                .setCanSeeCoin(false)
                .setOccupiedRoleCount(1)
                .setCanBeRandomedByOtherRoles(false);
    }

    public static void init() {
        LOGGER.info("Registered Tulpa role: {}", TULPA_ID);
    }
}

```
