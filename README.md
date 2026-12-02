# PaperGun

在 Paper / Purpur **1.21.x** 服务端实现「枪械」的轻量插件：给任意物品打上武器标记，右键射击、按 F 换弹，支持 7 种枪型、射线命中判定、霰弹散射、狙击爆头和火箭筒范围爆炸。

- 服务端：Paper / Purpur 1.21.x（编译目标 **1.21.11**）
- Java：**21**
- 可选依赖：**ProtocolLib**（装了才有"远处枪声"效果，不装不影响开枪）

## 功能一览

- **7 种枪型**：手枪、左轮、步枪、突击步枪、狙击步枪、霰弹枪、火箭筒
- **右键射击**：100 格射线检测，先测实体再测方块，取更近的命中
- **弹药与冷却**：弹匣、射击冷却、换弹状态都写进物品的 PersistentDataContainer，重登不丢
- **换弹**：主手按 F，换弹期间获得缓慢效果，切换物品会取消
- **自动武器**：突击步枪按住右键按冷却连发，左键或切枪停止
- **狙击爆头**：命中点高于目标身体 70% 高度时伤害 ×2.5
- **霰弹散射**：一发 5 颗弹丸，每颗独立射线判定
- **火箭筒**：虚拟抛射物飞行，命中实体/方块后 6 格范围爆炸，按距离衰减，**不破坏方块**
- **CraftEngine 集成**：优先调用 CraftEngine 官方 API（`CraftEngineItems`）读取物品真实 ID，API 不可用时回退到 PDC 键 `craftengine_id` 或 lore 中的 `craftengine:id:xxx`
- **动作栏 HUD**：实时显示弹药与换弹状态
- **配置持久化**：`plugins/PaperGun/guns.yml` 保存所有 CraftEngine 枪械配置，重启不丢

## 安装

1. 把 `PaperGun-1.2.0.jar` 放进 `plugins/`
2. （可选）同时安装 ProtocolLib 5.4.0+（远处枪声）
3. （可选）同时安装 CraftEngine（官方 API 识别，推荐）
4. 重启服务器，插件生成 `plugins/PaperGun/guns.yml`
5. 用命令给物品配置武器

## 命令

- `/papergun setweapon <类型> <弹匣>` —— 把主手物品设为武器
- `/papergun setceweapon <类型> <弹匣>` —— 把手持的 CraftEngine 物品设为武器（ID 由官方 API 自动读取）
- `/papergun setceweapon <craftengine:id> <类型> <弹匣>` —— 手动指定 ID 注册
- `/papergun ceinfo` —— 查看 CraftEngine 接入状态与手持物品 ID
- `/papergun ceinfo <craftengine:id>` —— 让 API 构建该物品再反查 ID，用于验证接入是否正常（控制台也可执行）
- `/papergun addrpg <弹匣>` —— 把主手物品设为火箭筒
- `/papergun listguns` —— 列出已注册配置
- `/papergun delgun <id>` —— 删除配置
- `/papergun reload` —— 重新读取 guns.yml

权限：`papergun.admin`（默认仅 OP）。

类型写法：`pistol`、`revolver`、`rifle`、`assault_rifle`、`sniper_rifle`、`shotgun`、`rpg`，也接受中文名与空格写法。

## 武器参数

- 手枪 pistol：弹匣 8，冷却 5.0s，伤害 4.0，换弹 2.0s
- 左轮 revolver：弹匣 6，冷却 10.0s，伤害 6.0，换弹 3.0s
- 步枪 rifle：弹匣 10，冷却 7.5s，伤害 5.0，换弹 2.5s
- 突击步枪 assault_rifle：弹匣 30，冷却 4.0s，伤害 4.5，换弹 3.5s，自动连发
- 狙击步枪 sniper_rifle：弹匣 5，冷却 25.0s，伤害 15.0，换弹 4.0s，爆头 ×2.5
- 霰弹枪 shotgun：弹匣 8，冷却 15.0s，伤害 3.0 ×5，换弹 4.5s，5 颗弹丸散射
- 火箭筒 rpg：弹匣 1，冷却 30.0s，伤害 20.0，换弹 3.0s，6 格爆炸且不破坏方块

## 配置文件

`plugins/PaperGun/guns.yml`：

```yaml
guns:
  - id: 'craftengine:id:mygun:pistol'
    type: PISTOL
    magazine: 15
```

用 `/papergun setceweapon` 添加会自动写入；也可以手改后 `/papergun reload`。
玩家拿到对应 CraftEngine 物品时（切换手持、右键、拾取）会自动套用配置并刷新 lore。

## 与 CraftEngine 的关系

PaperGun 把 CraftEngine 当作**软依赖**（`plugin.yml` 里 `softdepend`），没装也能正常运行。

识别物品 ID 的顺序：

1. **CraftEngine 官方 API** —— `net.momirealms.craftengine.bukkit.api.CraftEngineItems#getCustomItemId(ItemStack)`，直接拿到插件注册的真实 `namespace:id`；
2. **物品 PDC** —— 键 `papergun:craftengine_id`（本插件自动识别后写入）；
3. **Lore 标记** —— `craftengine:id:xxx`。

实现上用一个薄封装类 `CraftEngineHook` 隔离对 CraftEngine 类的静态引用，只有确认服务端装了 CraftEngine 且已启用时才会加载该类，因此没装 CraftEngine 的服务器不会出现 `NoClassDefFoundError`。如果运行期 API 调用抛异常，插件会立刻降级到第 2、3 步，并打一条日志。

用 `/papergun ceinfo` 可以查看当前走的是哪条路、CraftEngine 已加载多少物品、手持物品解析出的 ID。

## 与 ProtocolLib 的关系

插件把 ProtocolLib 当**软依赖**：装了它，火箭筒爆炸声对其他玩家会被替换成 `blast_far`（听感更远）；没装或协议不兼容时自动跳过，只打一条日志。射击、伤害、换弹均不依赖协议库。

## 构建

```bash
cd PaperGun
mvn clean package
```

产物：`PaperGun/target/PaperGun-1.2.0.jar`。GitHub Actions 也可手动触发 `.github/workflows/build.yml` 构建（JDK 21）。

## 目录结构

- `PaperGunPlugin`：入口，注册命令/监听器，启停时读写配置
- `WeaponType`：枪型枚举（弹匣、冷却、弹丸数、伤害、换弹时间、是否自动）
- `WeaponData`：PDC 读写、lore 生成、guns.yml 持久化
- `WeaponListener`：右键射击、F 换弹、自动连发、动作栏 HUD
- `ShootingMechanic`：射线命中、霰弹、狙击爆头、火箭筒爆炸
- `ReloadingMechanic`：换弹流程与取消判定
- `CraftEngineListener`：CraftEngine 物品自动套用配置
- `PaperGunCommand`：命令与 Tab 补全
- `SoundPacketHook`：可选 ProtocolLib 音效钩子

## 已知限制

- 换弹不消耗背包里的"子弹物品"，直接补满弹匣（设计取舍，便于小游戏服使用）
- 无配件、后坐力、耐久消耗
- 爆炸只对实体造成伤害，不破坏方块
- CraftEngine 只是按物品标识套配置，不做真实弹道模型
