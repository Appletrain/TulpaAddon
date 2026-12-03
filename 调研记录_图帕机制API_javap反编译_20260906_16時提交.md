
# 图帕机制 - API调研记录
时间：2026-09-06 16:00-16:07（主人离线自主推进）

## 调研结论（反编译字节码确认）
- SRECustomRoleGameMode.tickServerGameLoop() 周期性触发角色分配
- 分配调用 SREGameWorldComponent.addRole(Player, SRERole, boolean)
- addRole后触发 ModdedRoleAssigned.EVENT（Fabric事件）
- ChangeRoleCommand 完整逻辑：清任务→清旧角色修饰符/状态→addRole(,,false)→自动发放新角色初始物品→触发ModdedRoleAssigned事件
- 结论：图帕用 addRole 即可完成"变身"，无需自建切换

## 文件清单
- TulpaAddon.java - 已注册ModItems/ModRoles/PacketHandler/TulpaEvents/商店
- ModItems - MYSTIC_LETTER物品
- ModRoles - TULPA中立角色注册（含商店入口）
- TulpaPlayerComponent / TulpaComponents - CCA组件骨架
- TulpaShopHandler - 商店注册（put覆盖）
- MysticLetterItem - 右键TODO待机制确认
- TulpaEvents.java - 空壳待实现
- PacketHandler.java - 空壳待实现

## 已编译验证
16:03 编译通过，MysticLetterItem.class 存在
