# 图帕(Tulpa)角色实现规划

> 整理时间：2026-09-06
> 基于 KiraAddon-main 扩展范式 + StarRailExpress-master 源码调研
> 2026-09-06 晚：主人已确认全量玩法机制，本文档为准

## 一、角色设计定稿

### 身份信息
- 职业ID：`tulpa`
- 显示名：图帕
- 初始阵营：中立（无碰撞灵体）
- 角色颜色：未知（TULPA_COLOR = 180,180,220 待确认是否沿用）

### 机制流程（主人已确认版）

1. **状态一 · 未绑定期**
   - 隐身（对所有人不可见）
   - 无碰撞体积（物理上不存在）
   - 免疫杀手直觉（透视扫不到）
   - 纯粹的旁观者灵体

2. **状态二 · 已绑定（未变身）**
   - 关系建立方式：图帕右键普通玩家 → 绑定成功
   - 只去掉隐身（变为可见）
   - 依然无碰撞体积（看得见摸不着）
   - 依然免疫杀手直觉（待确认）

3. **状态三 · 变身完成（独立玩家）**
   - 绑定者购买「不存在的信件」→ 图帕按Q键丢出 → 绑定者捡起
   - 绑定者右键信 → 自动打开图帕职业池选职界面
   - 图帕变身成所选职业
   - 碰撞体积恢复、彻底成为实体玩家
   - 此后与绑定者再无任何关系
   - **不可再次绑定/变身——一生一次，选完定终身**

### 关键补充
- 绑定关系：图帕右键别人建立，绑定者不需要持有任何道具
- 信件购买条件：必须已绑定才能在图帕商店购买
- 变身入口：信右键即开选职界面（不是右键图帕）
- 图帕的选职界面：卡牌网格 + 文本搜索框（参考SRE CustomRoleSelectScreen）

## 二、技术方案

### 2.1 项目骨架
- 参照 KiraAddon 的结构，Gradle 项目
- Minecraft 1.21.1 / Fabric Loader / Java 21
- 依赖：SRE主模组 + CCA

### 2.2 角色注册范式
```java
public static final SRERole TULPA = TMMRoles.registerRole(new NormalRole(
        TULPA_ID,
        color,
        false,   // isKillerTeam?
        true,    // isNeutral?
        SRERole.MoodType.REAL,
        Integer.MAX_VALUE,
        false
) {
    @Override
    public List<ShopEntry> getShopEntries() {
        return TulpaShopHandler.getEntries();
    }
}.setComponentKey(TulpaComponents.TULPA_PLAYER_KEY))
        .setCanSeeCoin(true)
        .setOccupiedRoleCount(1)
        .setCanBeRandomedByOtherRoles(false)
        .setMax(1)
        .setEnableChance(10);  // 0.1%稀有出场率，场上至多一只
```

### 2.3 三态切换逻辑参考实现

- **隐身**：`EntityMixinForInvisible` 处理——带隐身效果的实体对普通玩家不可见
- **直觉免疫**：参考捣蛋鬼
```java
// InstinctType机制
.setBeSeenInstinctType(InstinctType.DEFAULT, InstinctType.NONE)
```
- **碰撞体积取消**：`setNoClip` 或类似实体属性

### 2.4 状态存储（CCA组件 TulpaPlayerComponent）
```java
UUID boundPlayerUuid = null;   // 绑定者
boolean hasBound = false;      // 是否已绑定
boolean hasTransformed = false; // 是否已变身（终身一次）
```
- 序列化到 NBT 持久化

### 2.5 交互事件链

1. **TulpaEvents.java**
   - `UseEntityCallback`：图帕右键玩家 → 建立绑定（已绑定/已变身则拒绝）
2. **TulpaShopHandler.java**
   - 商店条目：信（价格待定），条件：hasBound == true
3. **MysticLetterItem.java**
   - 右键信 → 打开选职界面（仅绑定者可触发）
4. **选职界面 TulpaRoleSelectScreen**
   - 搜索框过滤 + 卡牌点击选职
   - C2S Packer 通知服务端
5. **服务端变身执行**
   - 参照 ChangeRoleCommand 逻辑（清背包→清效果→addRole→发初始物品）
   - 同时清理图帕三态（碰撞恢复、角色替换）

### 2.6 已知API确认结果
- `gameWorldComponent.addRole(tulpaPlayer, targetRole, false)`
- `ModdedRoleAssigned.EVENT` 自动发初始物品
- 事件签名：`void assignModdedRole(Player player, SRERole role)`
- javap确认jar签名：`setMax(int)` / `setEnableChance(int)`（注意！发布jar与源码方法名不同）

## 三、代码状态

### 已完成
- [x] 项目骨架结构、Gradle构建通过
- [x] ModItems / ModRoles / ModShopHandler / 包结构
- [x] MysticLetterItem（stacksTo 1，右键占位实现）
- [x] TulpaPlayerComponent(CCA) 基础字段
- [x] 图帕角色注册链 + 0.1%稀有出场率
- [x] 商店ShopEntry注册（Kira手写ShopEntry可直接塞customEntries）
- [x] 选职界面骨架（搜索框 + 卡片列表 + C2S/S2C）已移植

### 待实现
- [ ] 图帕三态切换逻辑（绑定前/后/变身后）
- [ ] TulpaEvents 右键绑定交互
- [ ] TulpaShopHandler 绑定条件限制
- [ ] MysticLetterItem 右键开选职界面
- [ ] 变身执行逻辑（服务端，参考ChangeRoleCommand）
- [ ] 选职界面信号完整性测试

## 四、文件存放
- 项目路径：`Tulpa构建文件\Tulpa源文件`
- 参考项目：`KiraAddon-main\KiraAddon`
- 主模组源码：`StarRailExpress-master`
