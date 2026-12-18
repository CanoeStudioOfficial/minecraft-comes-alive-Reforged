# Changelog

## [Unreleased]

### Added
- 移植高版本 MCA 数据驱动对话/交互系统：新增 `mca.dialogue` 包（`Dialogues`、`Question`、`Answer`、`Result`、`Actions`、`InteractionPredicate`、`Constraint`、`VillagerCommandHandler`），支持 `assets/mca/dialogues/*.json` 加载、`config/mca/dialogues` 注入覆盖，以及条件/权重/动作/约束判定。
- 新增高版本风格网络包：`InteractionDialogueInit`、`InteractionDialogueMessage`、`InteractionDialogueResponse`、`InteractionDialogueQuestionResponse`。
- 补齐 19 个高版本对话 JSON 资源（`adopt`、`apologize`、`chat`、`divorce`、`first`、`flirt`、`greet`、`hire`、`hug`、`joke`、`kiss`、`main`、`procreate`、`rock_paper_scissor`、`root`、`rumors`、`story` 等）及高版本英/中文对话语言包。
- 移植高版本 MCA 进度系统：补充 45 个进度定义（含冒险、家庭、村庄等级、婴儿熔炼、与原版兼容的配方解锁进度）及 7 个书籍奖励战利品表。
- 新增 10 个高版本自定义进度触发器：`baby`、`baby_dropped`、`baby_smelted`、`baby_sirben_smelted`、`generic_event`、`child_age_state_change`、`hearts`、`rank`、`family`、`villager_fate`，并接入生育、婚姻、家庭树、好感度、村庄等级、仆役指派、复活/镰刀、击杀死神、阅读邪教书、雇佣兵袭击、婴儿丢弃/熔炼等事件。
- 新增熔炉容器监听器 `SmeltAdvancementTracker`，按高版本机制追踪婴儿物品熔炼并触发对应进度。
- 移植原版 `EntityZombieVillager` 到 `EntityZombieVillagerMCA` 的实体替换，保留职业、自定义名、幼年状态与位置；补充僵尸村民红色显示名与右键省略号交互。
- 补齐 `villager_tracker_00` 至 `villager_tracker_31` 模型与 1.12.2 `angle` 物品属性，实现追踪器 32 帧方向切换。
- 补齐 `baby_boy_empty` / `baby_girl_empty` 物品模型；墓碑方块掉落对齐高版本（精准采集掉落墓碑，否则掉落材料并按概率掉落骷髅）。
- 新增直连 RetroFuture+ Village & Pillage 的兼容层 `RetroFutureCompat` / `RetroFutureCompatCalls`：直接调用其 `Raids`、`RaiderData`、`Crossbows`、`ItemCrossbow`、`EntityPillager`、`EntityRavager` 等 Java API，将 RetroFuture 的掠夺者与灾厄村民转换为 MCA 强盗并继承袭击波次、队长旗帜与装备；`EntityRavager` 会主动攻击 MCA 僵尸村民；MCA 强盗会使用 RetroFuture 弩进行装填与射击，并被 RetroFuture 袭击系统识别为灾厄村民成员。
- 移植冒险者与邪教徒职业：`ProfessionsMCA` 注册 `mca:adventurer`（探险家等级交易、指南针默认物品）与 `mca:cultist`（出售三本邪教书的隐秘职业，拥有 `SIRBEN` 特质的村民会被转为邪教徒）。
- 移植邪教徒完整仪式与远古邪教徒：新增 `mca.cult.CultRitual`，午夜降雪时用空桶给 RetroFuture 山羊挤奶会召唤 `EntityAncientCultist`（注册 ID 1126、僵尸村民渲染、坠入式掉落《远古瑟本人》并触发 `ancient_cultists` 进度）；新增 `RetroFutureCompat.isGoat` 直连 `EntityGoat`。
- 移植现代外观目录与遗传外观渲染：新增 `AppearanceCatalog`、`AppearanceStyle`、`GeneticAppearanceColors`、`GeneticVillagerTextureCache`，按肤色/黑色素/血红蛋白等基因计算肤色、发色与双色瞳颜色，并从 `assets/mca/skins/layers` 拼合肤色、脸型、发型、分层发型与职业服装图层；感染者自动使用僵尸服装与绿色肤色；外观风格通过 `EntityVillagerMCA.APPEARANCE_STYLE` 同步保存。
- 新增网络包 ID 33 `SetAppearance`；`GuiAppearanceEditor` 改为现代外观目录界面，可切换肤色、脸型、发型、分层发型与服装款式并实时同步到村民。
- 移植建筑房间/楼层识别：新增 `Room`、`RoomDetector`，按楼层与封闭空间拆分房间并分类为卧室、厨房、工坊、储藏、图书馆、农田、墓地、城镇中心等；`Building` 持久化房间列表，`Village` 提供按类型查询房间、房间总数与最高楼层；合并建筑时同步合并房间。
- 移植多层蓝图匹配：`McaStructure` 支持按楼层分组，新增 `McaBlueprintAssembler` 逐层比对结构模板并输出匹配层数；`McaBlueprintManager` 蓝图扫描改为多层匹配并在聊天栏提示匹配层数。
- 扩展对话动作系统：`Actions` 新增 `hearts`、`mood`、`toast`、`advancement`、`sound`、`give`、`take`、`set_profession`、`marry`、`divorce`、`engage` 等动作，并保留原有 7 种动作与 `command` 指令路由。
- 移植完整礼物系统：新增 `GiftManager`，按职业/特质/儿童判断礼物喜好倍率，覆盖食物、花卉、武器、工具、地图、书籍、邪教、贵重品、材料、垃圾等类别，输出 `gift.loved/liked/disliked/hated/fail` 反馈；新增邪教典籍特殊礼物链（邪教徒/瑟本特质村民喜爱，普通村民厌恶），并接入礼物饱和度、心情、好感与长期记忆。
- 移植冒险者专属玩法：新增 `AdventurerQuestManager` 与 `EntityAIAdventurerExplore`，冒险者会自主探索并在空闲时随机远行；支持探索、巡逻、侦察结构、清剿强盗四类任务，任务目标持久化在村民数据中，完成后对委托玩家发放绿宝石、指南针、好感与 `adventurer` 进度触发；对话新增任务接取/查询入口，击杀强盗会推进追捕任务。
- 新增 `assets/mca/dialogues/adventurer.json` 并加入对话索引。
- 增强建筑房间识别：`RoomDetector` 要求楼层最低可行走覆盖率，按不规则室内格及邻接家具分类，减少屋顶误判与异形房间被包围盒外部方块误分类。
- 新增多层蓝图拼装与重建：`McaBlueprintPlacer` 按层从低到高放置结构方块（跳过基岩/传送门等不可破坏方块）并记录结构坐标到 `McaStructureLocations` 世界存档数据；新增 `library1`、`bakery1`、`storehouse1` 三个多层结构模板（结构模板总数 12）。
- 扩展对话动作系统：`Actions` 新增 `sequence`/`actions` 顺序动作块、`random` 加权随机分支、`chance` 概率分支、`if` 条件动作块（支持 flag/memory、profession、trait、hearts_min、mood、age_group、chance 条件）、`flag` 长期记忆、`particle`、`animation` 与 `heal` 动作。
- 礼物偏好数据驱动化：新增 `GiftPreferences` 与 `assets/mca/api/gift_preferences.json`，支持 `config/mca/gift_preferences.json` 服务器覆盖与 `/mca admin reloadgift` 重载；`GiftManager.preferenceMultiplier` 优先使用配置，读取失败回退内置职业/特质规则；新增礼物反馈动画与 `gift.loved`/`gift.disliked` 音效。
- 新增交互动画与音效：`EntityVillagerMCA` 增加点头/摇头/拥抱/亲吻/欢呼/赠礼六种状态同步动画，渲染器实现对应动作；`SoundsMCA` 新增 `gift.loved`、`gift.disliked`、`interaction.hug`、`interaction.kiss`、`adventurer.quest` 音效事件；`hug.json` 接入拥抱/摇头动画。
- 冒险者玩法完善：侦察/剧情任务优先定位 `McaStructureLocations` 记录的真实结构坐标；新增 `story` 两阶段剧情任务（侦察结构→追捕强盗）与任务链完成计数、奖励加成；新增玩家任务日志与冒险者任务书 `ItemAdventurerJournal`（右键打开 `GuiAdventurerJournal`）；冒险者 AI 主动迎击强盗与感染者，击杀强盗可推进自身追捕/剧情任务。
- 管理命令新增 `/mca admin rooms`（显示附近村庄房间/楼层）、`build <structureId>`（按层放置蓝图）、`quest <type>`（给附近冒险者派发任务）、`cultist`（生成远古邪教徒）、`reloadgift`（重载礼物配置）。
- 现代外观新增眨眼表情层（使用 `face/normal/blink.png`）与按生物群系温度/降雪自动切换的冬装霜白叠层；`GeneticVillagerTextureCache` 缓存键包含眨眼与冬装状态。
- 补充中英文语言键与对话选项：`quest_story`、`adventurer.offer.story`、`adventurer.quest.structure`、任务类型/任务书 GUI/物品名与新增音效字幕。

- 房间识别升级为 3D 跨层：`Room` 新增 `topFloor`/`getFloorCount`/`isMultiFloor`；`RoomDetector` 通过楼梯/梯子/藤蔓等垂直连接体合并上下层房间为楼梯井/中庭多楼层房间（NBT 持久化）。
- 蓝图系统增强：`McaBlueprintPlacer` 支持 0/90/180/270 旋转、镜像、粒子预览、撤销快照；`ItemBlueprint` 可在蓝图 GUI 选择结构后右键方块按朝向放置，潜行镜像；新增管理命令 `preview`/`confirm`/`undo`。
- 新增大型结构模板：`manor1`（11x7x11 双楼层多房间）、`chapel1`、`market1`、`watchtower1`、`farmhouse1`，结构模板总数增至 17。
- 对话条件复用完整 `InteractionPredicate` 条件体系（如 gender/health/marriage/home/village/personality/pregnancy/advancement/rank/time/biome/constraints 等），并支持 `not`/`all`/`any` 复合条件；新增 `forget`/`remove_flag`/`xp`/`damage`/`drop`/`equip`/`teleport` 动作；`kiss.json` 接入亲吻/摇头动画。
- 礼物专属对话：新增 `GiftDialogue`，按礼物类别选择 `gift.loved/liked/disliked/hated.<category>` 文本，接入 `EntityVillagerMCA` 送礼反馈；补充中英文专属回复语言键。
- 骨骼级交互动画：`ModelVillagerMCA.setRotationAngles` 实现点头、摇头、拥抱、亲吻、欢呼、赠礼的头部与双臂骨骼姿态。
- 生成更多表情与冬装资源：新增 `face/normal/happy.png`、`sad.png`、`angry.png`、`blush.png`；批量生成 323 个 `clothing/winter` 独立冬装贴图，渲染缓存按寒冷群系/降雪优先使用 winter 目录；交互动画自动切换表情层。
- 新增真实 `.ogg` 音效资源与事件：`ambient/village_day.ogg`、`ambient/cult_whisper.ogg`、`ui/journal_open.ogg`、`action/quest_complete.ogg`、`action/hug.ogg`、`action/kiss.ogg`，新增 `ambient.village`、`ambient.cult_whisper`、`ui.journal_open`、`action.quest_complete` 事件并在村庄、仪式、任务书中播放。
- 冒险者玩法扩展：`McaStructureLocator` 在无记录结构时按模板签名自动扫描附近已加载区块中的天然/残留结构；`AdventurerSquadManager` 实现呼叫附近冒险者/守卫支援、猎手/护卫/侦察分工与编队站位；新增 `story_ruins`/`story_cult` 多分支剧情、章节日志、分支奖励与对话选项；`EntityAncientCultist` 击杀可推进 cult 分支；任务书加入冒险者交易与完成奖励。
- 管理命令扩充：新增 `preview`、`confirm`、`undo`、`spawn <profession> [count]`、`setprof`、`hearts`、`mood`、`journal` 及 Tab 补全。
- 玩家现代外观：新增 `PlayerAppearanceData` 持久化、`SetPlayerAppearance`/`SyncPlayerAppearance` 网络包、`/mca appearance` 编辑入口与 `GuiAppearanceEditor` 玩家模式；客户端新增 `PlayerAppearanceTextureCache`、`LayerPlayerAppearance` 与渲染层注册。默认保留正版/原版皮肤，仅同步主动通过 `/mca appearance` 设置过现代外观的玩家；资源包重载时清理动态贴图缓存。

### Changed
- `GuiInteract` 改为高版本风格动态对话界面：新增 `Talk` 按钮，居中显示村民语句与动态回答列表，并在选择回答时向服务端发送对话消息；保留原 API 按钮菜单作为兼容入口。
- 本地化器 `Localizer` 支持加载高版本对话语言 JSON（`assets/mca/dialogues/lang/*.json`）、`/N` 随机变体、`%1$s` 定位参数与 `%supporter%`。
- 村民交互指令（跟随/停留/移动、工作、回家、交易、给予、收养、生育、离婚、执行/赦免、雇佣、道歉、招收村民、职业设置等）已接入对话 `command` 动作；村民新增被玩家攻击记录以支持 `hit_by` 约束。
- 将 `crystal_ball`、`tombstone`、`villager_spawner` 三个旧贴图统一重绘为 Jappa 风格。
- 婴儿物品丢弃时记录丢弃次数并提示不可丢弃消息，持续触发 `baby_dropped` 进度统计。
- `MCA` 模组依赖新增 `required-after:retrofuturevillageandpillage`；守卫索敌与远程武器判定接入 RetroFuture 袭击者与弩判定，土匪/守卫弓箭手可识别并使用 RetroFuture 弩。

## [1.0.0] - 2023-09-15

### Added
- This is a default template changelog that follows the [KeepAChangelog Convention](https://keepachangelog.com/en/1.1.0/)