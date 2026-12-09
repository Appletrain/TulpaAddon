# TulpaAddon - 残月列车图帕角色扩展

## 构建与工作区接入（Scheme A）
- 工具链基线：Minecraft `1.21.1`（Official Mojang Mappings）、Java `21`、Fabric Loom `1.17.13`、Fabric Loader `0.18.2`、Fabric API `0.116.13+1.21.1`、`star_rail_express` `5.0.0`。
- 依赖解析：`star_rail_express:5.0.0:dev` 通过 `mavenLocal()` / `Appletrain` GitHub Packages 解析（也支持在本地 `libs/` 放覆盖包）；`wathe` / `sre-lib` / `ratatouille` 统一从工作区 `shared-libs/` 解析。
- 构建命令：
  - Linux / macOS：`./gradlew build --no-daemon`
  - Windows PowerShell：`.\gradlew.bat build --no-daemon`
- 成品输出：构建后自动复制到工作区 `dist/TulpaAddon-1.0.0.jar`（独立构建回退至 `build/release/`）。
- 历史调研与机制清单文档已归档在 `docs/` 目录。

## 已确认API（来自SRE反编译）

### 角色注册
- `ModRoles.TULPA` — 角色定义
- 角色分配: `SREGameWorldComponent.addRole(player, role, boolean)`

### 关键事件
- `ModdedRoleAssigned.EVENT` — 回调签名: `(Player, SRERole)`；角色分配后自动发放初始物品
- `ModdedRoleRemoved.EVENT` — 回调签名: `(Player, SRERole)`
- `OnPlayerDeath.EVENT` — 回调签名: `(Player, Identifier)`
- `OnPlayerKilledPlayer.EVENT` — 回调签名: `(ServerPlayer, ServerPlayer, DeathReason)`
- `OnKillerCohortDisplay` — 杀手视角身份显示钩子

### 角色切换参考
- 参考实现: `SRECustomRoleGameMode` + `ChangeRoleCommand`（实际类名，非SREClassChangeGameMode）
- 切换流程: 清任务 → 备份旧角色默认物品 → `addRole(player, newRole, false)` → 自动发初始物品 → 触发ModdedRoleAssigned

### 图帕特殊机制
- 直觉免疫: `setBeSeenInstinctType(InstinctType.DEFAULT, InstinctType.NONE)` + `setNeutralForKiller(true)`
- 隐身: SRE已有`EntityMixinForInvisible`处理带原版隐身效果的实体

### RoleData生命周期
- `SRERoleDataPlayerComponent.serverInit()` — 按roleDataFunc创建
- 图帕建议继承`SimpleRoleData`，覆写:
  - `serverTick()` — 检测存活/游戏状态
  - `init()` — 重置字段同步
  - `writeToSyncNbt()` / `readFromSyncNbt()` — NBT同步
- 注册: `setRoleData((ctx) -> new TulpaRoleData(ctx))`

## 待办
- [ ] 等主人确认机制清单（Tulpa待确认.txt）
- [ ] TulpaEvents: 右键绑定交互、信件右键流程、角色变身
- [ ] PacketHandler: 客户端与服务端通信

## 部署注意
- 版本目录确认以 `logs/latest.log` 修改时间为准
- AutoModpack配置中 `allowRemoteNonModpackDeletions` 须为 false
