# 更新记录

## AMD OpenGL compatibility for all 19 Fabric builds — 2026-12-18

- Fixed an OpenGL crash that could occur on some AMD graphics drivers when toggling Iris shaders near large groups of dropped items.
- Carbon now sends shader source as null-terminated UTF-8, following Minecraft's workaround for [MC-223021](https://bugs.mojang.com/browse/MC-223021).

## 26.4.9-fabric.1 — 2026-12-16

- Added Minecraft 26.4 support for Fabric. Install Fabric API for 26.4 and use Java 25.
- Adapted item, outline and shadow drawing to the new render pass layouts and pipeline variants. The Vulkan path also supports Improved Transparency.
- Updated the in-game settings screen for the new GUI extraction API.
- Test note for Windows: repeated resource reloads sometimes terminated the client on Temurin 25.0.5.1, including in a control run without Carbon. The underlying cause remains unconfirmed. With `-Xss4M` in the test JVM, 15 consecutive OpenGL reloads and 6 Vulkan reloads completed. Further testing is needed to establish whether this prevents the crash on other systems.

## 1.16.5.9-fabric.20 — 2026-12-04

- Fix a crash when picking up enchanted items with Iris installed and shaders disabled. The pickup animation renders the item model and glint in separate buffers, independent of the ground-item batches. ([#4](https://github.com/wwwzzzxxx/Carbon-Fabric/issues/4))

## Native Vulkan rendering on Minecraft 26.2 and 26.3 — 2026-12-01

- Released `26.2.9-fabric.18` and `26.3.9-fabric.17`. Carbon detects the active graphics backend and batches repeated opaque dropped-item models and entity shadows on Vulkan.
- Enchanted and translucent items use Minecraft's native rendering path. On 26.3, shadow batching supports Improved Transparency.
- Tested both versions on OpenGL and Vulkan, including Vulkan with Sodium 0.9.2. Resource reloads and camera movement were checked in-game.

## Visible-item limits and entity shadows — 2026-11-11

- Use Carbon's visible-item selection with Tweakeroo's configured item limit. Batched and native items share the same budget; zero limits and facing away submit no item models or shadows.
- Retain dropped-item shadow batching and stationary shadow data across all supported versions, including the 1.16.5 OptiFine G8 path.
- Apply the 26.1.2 item-limit extraction hook in `extractLevel` and preserve per-version renderer adapters.

## 1.21.5.9-fabric.11 与 1.21.8.9-fabric.9 — 2026-11-10

- 固定镜头下，同一 tick 内已核验可见的静止掉落物在实体提交前恢复模型和阴影批次。F3 继续按实体计数。
- 扫视时按当前视锥复用静止分区。开启光影包或加载 Tweakeroo 等需要原版筛选的模组时，沿用对应兼容路径。

## 1.21.5 和 1.21.8 的静止掉落物可见性 — 2026-11-10

- 复用原版已经选中的静止掉落物。转动镜头时按空间分区核对当前视锥，边缘物品交回原版筛选，并按原来的顺序合并可见名单。
- 区块加载、物品移动、拾取和包围盒变化会使缓存失效。实体阴影、F3 计数和逐帧插值沿用对应渲染路径。Tweakeroo、EntityCulling 和启用光影包时保留原版筛选。

## 1.16.5 的实体阴影 — 2026-11-10

- 原版阴影纹理和采样方式下，将掉落物阴影绘制范围裁到实际覆盖区域。自定义资源沿用对应的阴影绘制路径。
- OpenGL 4.3 路径保留静止物品的阴影接收面，视角变化时更新绘制区间。移动物品按当前帧插值并上传移动部分。
- 开启 Tweakeroo 掉落物限额时，在原版完成选择后合批已选物品的阴影。

## 1.21.5 和 1.21.8 的掉落物提交 — 2026-11-10

- 原版每帧完成可见性筛选后，同一 tick 内可见名单相同的静止普通物品可以复用已上传的模型与阴影实例。移动物品继续按帧插值，开启光影包或依赖原版实体提交的模组使用原有兼容路径。
- 跳过 Iris 实体分组中对空集合的重复清空。普通静态模型的附魔检查复用同 tick 的结果，物品组件变动会使该结果失效。
- 1.21.8 复用静止物品的阴影数据，空场景和背向时跳过空批次的 OpenGL 状态读写。

## 静止掉落物直接提交与阴影合批 — 2026-11-10

- 1.21.10、1.21.11、26.1.2、26.2 和 26.3 在原版筛选后直接提交经过验证的静止物品，复用模型批次和当帧可用的实体状态。
- 从原版已提取的阴影形状、坐标和透明度构建 GPU 阴影批次。可见集合相同时复用阴影实例数据。
- 移动物品、光影包、自定义阴影贴图及依赖原版实体提交的模组使用对应兼容路径。

## 静止掉落物的阴影与渲染状态复用 — 2026-11-09

- 1.16.5 在标准渲染路径中合批绘制实体阴影，按当前可见集合复用静止的模型实例和阴影实例。
- 1.21.5 在原版筛选后复用相同可见集合的静止阴影数据。
- 1.21.10、1.21.11、26.1.2、26.2 和 26.3 复用静止普通掉落物的原版渲染状态和阴影结果。镜头位移、物品移动和光照变化会重新提取对应状态。26.2 从首个可见掉落物开始准备缓存。

## 高版本掉落物模型复用 — 2026-11-09

- 1.21.5、1.21.8、1.21.10、26.1.2 和 26.2 在已有物品渲染状态时直接使用它，静态层匹配后复用模型和批次。仍核对实际四边形、材质、染色、附魔、变换与边界，动态模型继续按当前状态处理。

## 扫视复用和背向空提交 — 2026-11-08

- 1.17.1、1.19.4、1.20.1、1.20.2、1.20.6 和 1.21.1 复用静止掉落物的实例数据，按当前视锥提交可见区间。可见物品相同时复用静态阴影顶点，整批在视锥之外时跳过逐个筛选。
- 1.20.4 已有的实例缓存也复用静态阴影，并在整批处于视锥之外时跳过逐个筛选。
- 固定镜头下已全部可见的实例在同一 tick 内复用选择。镜头变化、场景失效或进入下一 tick 后重新检查。
- 没有待提交的掉落物模型或阴影时跳过 OpenGL 状态读取和恢复。1.21.5 将掉落物和通用阴影程序的初始化推迟到首次有效提交。

## 高版本渲染回归 — 2026-11-08

- 1.21.8、1.21.10、26.1.2、26.2 和 26.3 在 Iris 关闭光影时恢复原生 OpenGL 批处理，并在退回标题画面时释放旧世界缓存。
- 1.21.5 和 1.21.8 的掉落物由原版选择可见实体。Carbon 在物品进入原版渲染器后提交批次。
- 1.21.11 和 26.3 复用原版当帧的物品模型状态。每帧核对模型、染色及特殊渲染条件，移除重复的模型解析。

## 1.21.11.9-fabric.2 — 2026-11-08

- Iris 已安装且光影关闭时，使用原生 OpenGL 的掉落物批处理。开启光影时沿用 Iris 的绘制路径。
- 退回标题画面后释放掉落物渲染缓存和旧世界引用。

## 1.16.5.9-fabric.9 — 2026-11-08

- 已缓存的普通掉落物整组在原版视距或视锥外时，跳过实例刷新。回到可见区域后继续按当前视角和实体状态绘制。

## 1.18.2.9-fabric.12 与 1.20.4.9-fabric.5 — 2026-11-08

- 扫视时保留普通静止掉落物的 GPU 实例数据，并按当前视角提交可见区间。支持只按耐久度切换外观的模型。
- 开启光影、精确模型或 Tweakeroo 掉落物限额时走相应的兼容路径。移动物品沿用逐帧插值。
- 在退回标题画面后清理实体批次和 GPU 缓冲。

## 1.16.5.9-fabric.8 — 2026-11-08

- 分开拾取动画和地面掉落物的绘制缓冲，避免拾取期间提前提交地面批次。拾取后的场景只移除对应实例。
- 转到画面边缘时复用已上传的实例数据。仍由原版选择可见实体，并按帧计算实际物品位置。

## 1.16.5.9-fabric.7 — 2026-11-08

- 把掉落物实例数据与镜头可见性分开缓存。Sodium 筛选使用当帧实际视锥，区块可见图改变后立即重新筛选。
- 在 OptiFine 已选定可见实体后合批普通掉落物，保留自定义物品规则和特殊渲染状态的兼容路径。

## 1.16.5.9-fabric.6 — 2026-11-08

- 为 1.16.5 增加掉落物专用 GPU 批次，复用固定视角的可见物品并按帧插值。堆叠仍按原版规则绘制副本，F3 按实体计数。
- 保留耐久材质变体、Tweakeroo 实体选择、TweakerMore 精确模型和箱子图标。开启 Iris 光影或使用 OptiFine 时走对应的兼容路径。

## 视锥裁剪回归 — 2026-11-08

- 世界掉落物进入批次前按当前视锥筛选。视角变化使旧模型、阴影和变换批次立即失效。
- 固定视角下复用可见批次。EntityCulling 的遮挡判断和 Tweakeroo 的显示上限继续由原版实体遍历处理。

## 1.17.1.9-fabric.3 和 1.20.4.9-fabric.3 — 2026-11-08

- 1.17.1 接入 Iris 1.2.7 关闭光影时的实体缓冲，恢复掉落物实例绘制。
- Tweakeroo 启用掉落物显示上限时，由原版遍历筛选实体，Carbon 合批绘制同一批物品。运行中切换上限会更新选择和缓存。

## 1.18.2.9-fabric.9 — 2026-11-06

- TweakerMore 精确掉落物模型开启时保留原实体渲染器的尺度、朝向、数量与变换标记，再使用通用模型批处理；选项运行时切换立即生效。
- 为专用批处理补回 F3 可见实体计数，按原生视锥与已编译区块规则统计实体，不把堆叠模型副本算作多个实体。

## 1.18.2.9-fabric.8 — 2026-11-05

- 为批量绘制的可见物品更新 EntityCulling 的出镜状态，修复 tickCulling 跳过客户端物品物理更新、只随稀疏服务端位置包跳动的问题。
- 缓存复用帧和缓存构建帧均同步可见状态，使用原生视锥判定并保留 EntityCulling 的遮挡状态。
- 可选联动通过运行时接口发现，未安装 EntityCulling 时不加载其类。

## 1.18.2.9-fabric.7 — 2026-11-05

- 新实体与运动中的掉落物在当前帧完成实例更新，避免跨帧缓存预算保留旧插值位置；运动开始时丢弃尚未完成的更新，按当前帧重建。
- 专用收集路径补齐原版新实体首帧的旧坐标初始化。
- 复用绘制循环中的矩阵临时缓冲，避免大量不同模型时耗尽 LWJGL MemoryStack。
- 构建禁用常驻 Gradle 守护进程。

## 1.18.2.9-fabric.6 — 2026-11-05

- 在 Iris 已安装但光影关闭时继续适配分段缓冲的提交回调，修复通用管线漏画物品与未提交实例持续累积。
- 通用着色器按底层原始 RenderType 识别附魔和覆盖层状态。

## 1.18.2.9-fabric.5 — 2026-11-05

- 适配 Iris 1.18 实体渲染上下文的缓冲包装，保留包装行为并识别真实缓冲所有者，使标准阴影模型进入实例化路径。
- 在旧 Iris 分段缓冲的 clearRenderState 阶段提交实例，保留原始透明度与排序状态。
- 识别缓冲代理字段时按类缓存反射元数据，避免逐物品重复枚举字段。
- 关闭优化时保留原始缓冲获取路径。
- 修正专用顶点着色器的相机空间光照法线及 8 位量化，与 1.18 原生绘制对齐。
- 保留清理 ClientLevel 引用与模型捕获原生内存释放。

## 1.18.2.9-fabric.2 — 2026-11-05

- 清理掉落物缓存时释放对 ClientLevel 的引用，避免断开后由 Carbon 保留旧世界。

## 1.18.2.9-fabric.1 — 2026-11-05

- 将 1.20.1 Forge 0.9 移植到 Minecraft 1.18.2 Fabric，替换加载器事件、配置与客户端命令。
- 适配 1.18 的缓冲区、矩阵、纹理、NBT 和渲染接口；释放模型捕获使用的原生内存。
- 协商 OpenGL 4.3 上下文并保留 3.3 / 3.2 回退。
- 适配 Iris 1.6.11 的内部包名、材质设置、ShaderKey 和批量实体透明度接口。
- 在实际绘制前刷新管线，处理切换光影后的旧资源引用；补齐通用绘制的纹理采样器与光照状态。
- 保留普通掉落物、附魔光效、原版阴影及可选视觉物理旋转。特殊模型保留原生提交。
## 1.20.1.9 — 2026-11-04

- 修复光影下物理化掉落物仍以原版旋转投射阴影的问题，阴影使用与主画面一致的朝向、翻滚、接地高度与堆叠位置。
- 平面物品按旋转后的厚度逐层放置，避免副本共面闪烁；立体方块参考 [ItemPhysic Lite](https://github.com/CreativeMD/ItemPhysicLite/blob/1.21/src/main/java/team/creative/itemphysiclite/ItemPhysicLite.java) 使用约 ±0.15 格的有限散布与小幅高度差，取消整块高度逐层抬升。计算着色器、顶点回退与 Iris 阴影使用相同偏移。
- 统一物理朝向的角度单位，主画面与阴影均由实体朝向转换为弧度。
- 修复拾取动画副本被掉落物缓存接管而停留在原地的问题，物品与圆形阴影沿用原版拾取动画的提交坐标。
- 参考 ItemPhysic Lite 的落地规则，平面物品落地立即平放，立体物品停止翻滚并保留着地朝向，移除停止后的平滑回正。
- 保留已降低的加载器声明与 0.8 缓存更新预算。
- 视频制作目录 `release-video/` 排除 Git，保留本地文件。

## 1.20.1.8 — 2026-11-04

- 同步 0.8，默认保留 0.7 的跳过视锥与遮挡检查行为，距离限制始终有效，仅转向时继续复用场景。
- 新增 `cacheUpdateBudgetMs`，默认 2 毫秒，范围 0–20 毫秒，0 表示立即完成；过期物品排队分帧更新，实例与阴影准备完成后一起切换。
- 重建间复用方块光照与阴影接收面缓存，补充方块、光照、区块、物品状态和物理旋转的失效处理。
- 按实体 tick 与物品版本缓存接管资格和燃烧状态，避免未燃烧物品重复查询防火数据；不改变游戏 tick、碰撞或拾取。
- 加载器约束下调至 Forge 47.0.0 及以上（构建使用 47.4.22）。
- Forge 配置页加入预算滑块；仅对带 NBT 的已缓存物品检查原地 NBT 修改，避免遗漏失效。
- 构建、实机功能回归与单次性能成绩统一记录在主分支 0.8 多版本报告。

## 1.20.1.7 — 2026-11-03

- 同步主分支 0.4～0.7 的物品渲染功能，模组、命令和资源命名空间更名为 Carbon / `carbon`。
- 普通附魔模型与光效参与实例化，附魔状态按 tick 缓存并在物品数据变化时失效。
- 扩展至标准物品模型提交，保留调用者的姿态与光照；新增默认开启的 `optimizeDroppedItems`。
- 新增默认关闭的 GPU 物理旋转，保留局部翻滚轴、平滑落地与固定微小高度偏移。
- 保留地面阴影实例化、静止场景复用与可见性配置。
- 加入中英文配置翻译、SVG 封面和模组图标，迁移旧客户端配置。
- 保留 Forge 独立配置界面；光影访问集中在专用联动类。
- 修复 Oculus 光影下原生程序绑定缓存与实例化程序不同步导致的 Uniform 上传错误，普通、附魔、物理化和通用路径复查通过。
- 后台验证 10000 个无重力、无碰撞实体的单模组平均帧率，结果统一保存在主分支报告。

## 1.20.1.3 — 2026-11-02

- 优化帧时间稳定性，减少大量掉落物场景中的周期性重建开销。
- 静止物品的实例记录可跨 tick 复用，继续校验动画时钟、物品状态、光照和区块变化。
- 摄像机在未跨越物品渲染距离边界时复用实例记录，阴影距离衰减改由 GPU 计算。
- 仅让参与批处理的物品栈变化使缓存失效，减少无关背包操作的影响。
- 未变化的模型和阴影缓冲跳过内存比较与重复上传。
- 保留可变 NBT 的逐帧快照检查，正确处理 NBT 原地修改与附魔光效回退。
- 保留独立配置界面和 Embeddium 可见性检查开关，继续使用标准 Mixin，无内嵌第三方库。
- 修正干净构建复用编译缓存时可能缺失 Mixin 映射文件的问题，确保正式包包含完整映射。

各分支的平均帧率与 1% low 对比统一保存在 `master` 分支的 `BENCHMARK.md`。
