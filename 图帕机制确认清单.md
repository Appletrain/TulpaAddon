# 图帕机制确认清单
（2026-09-06 更新：追加API调研结果）

## 待主人确认的问题

【绑定关系】
1. 绑定方式：购买「不存在的信件」后，右键图帕实体完成绑定？
   - 还是说图帕自己右键绑定者？
2. 绑定后图帕的名字栏/头顶如何显示？是否改为「主人名字 + 图帕」？

【变身机制】
3. 绑定的玩家右键图帕 → 图帕变身成该玩家当前职业？
4. 变身是永久性的还是每次重进游戏需要重新变身？
5. 图帕变身后要继承的职业是：现在绑定的玩家职业？还是最后一次右键时的职业？

【图帕本体】
6. 图帕未变身前是什么状态？隐形？跟随绑定者？
7. 图帕死亡后如何复活？重生点在哪？

【职业继承】
8. 变身成职业后，那些需要玩家操作的功能（比如杀手技能）由谁触发？
   - A: 图帕自己自动使用
   - B: 绑定者右键图帕 → 弹界面让绑定者选择操作
   - C: 其他方案

【老板键】
9. 图帕的当前说话/提示用什么颜色区分？

## API调研结论（已从SRE字节码确认）

### 角色切换的官方路径
- `SRECustomRoleGameMode.tickServerGameLoop()` 会定期触发角色轮换
- 轮换时调用 `SREGameWorldComponent.addRole(Player, SRERole, boolean)`
- 添加角色后触发 `ModdedRoleAssigned.EVENT`（Fabric事件，两个参数：Player + SRERole）
- 事件签名：`void assignModdedRole(Player player, SRERole role)`

### 移除角色
- `ModdedRoleRemoved.EVENT`：`void removeModdedRole(Player player, SRERole role)`

### SREGameWorldComponent 关键方法
```java
addRole(Player, SRERole)              // 添加角色（带同步）
addRole(Player, SRERole, boolean)     // 第三个参数可能是是否同步
addRole(UUID, SRERole, boolean)
getRole(Player) -> SRERole
getRole(UUID) -> SRERole
getRoles() -> HashMap<UUID, SRERole>
setRoles(List<UUID>, SRERole)         // 批量设置
resetRole(SRERole)                    // 重置某个角色
clearRoleMap(boolean)
syncRoles()
isRole(Player, SRERole) -> boolean
isRunning() -> boolean
getGameStatus() -> GameStatus
```

### ChangeRoleCommand 还原出的逻辑
```
1. SREPlayerTaskComponent.clear(); sync()
2. 获取当前角色 oldRole = gameWorld.getRole(player)
3. 备份背包中oldRole的默认物品（可能防止丢失）
4. 清理旧角色相关（修饰符、药水效果、属性等）
5. gameWorld.addRole(player, newRole, false)
6. newRole 的初始物品自动发放
7. ModdedRoleAssigned.EVENT.invoker().assignModdedRole(player, newRole)
   → 此事件触发角色初始化（getDefaultItems发放等）
8. 发成功消息
```

### 关键结论
- **SRE已经有现成的角色变换流程**，图帕变身只需要：
  1. 保存"图帕当前伪装职业"到RoleData/Component
  2. 调用 `gameWorldComponent.addRole(tulpaPlayer, targetRole, false)` 
  3. ModdedRoleAssigned 会自动发放目标职业的初始物品
- **初始物品**：`SRERole.getDefaultItems()` 返回List<ItemStack>，ChangeRoleCommand里有筛选保留的逻辑
- **事件订阅方式**：`ModdedRoleAssigned.EVENT.register((player, role) -> {...})`

### 下一步待做
- [ ] 等主人回答上方机制问题
- [ ] 确认图帕的SRERole怎么跟"伪装职业"联动（可能需要自定义RoleComponent记录伪装状态）
- [ ] 编码实现 TulpaEvents.java 中的绑定交互 + 信件右键流程
