# iOS 编码规则

iOS 端（`App/` 与 `TDSCarKit.xcodeproj`）编码与提交前必须遵守的规则。每条规则都来自实际踩过的坑，出现同类问题先对照本文档排查。

## R1 · pbxproj 数组禁止空元素（双逗号）

**规则**：`project.pbxproj` 中所有数组（group 的 `children`、build phase 的 `files`、frameworks 等），元素之间必须是**单个逗号**分隔，末尾最后一个元素后不得再跟逗号。**连续双逗号 `,,`（空元素）会让 Apple 的 plist 解析器直接判整个文件无效**，xcodebuild 报：

```
xcodebuild: error: Unable to read project 'TDSCarKit.xcodeproj'.
    Reason: The project "TDSCarKit" is not a valid property list, and cannot be opened.
```

且这个错误发生在「读取工程」阶段——**任何 Swift 代码都还没开始编译**，日志里只会看到 JSON/plist 报错，容易误判成别的问题。

**历史教训**（同一问题已发生两次）：
- `79a07cf`「Fix Xcode project list separators after merge」首次修复；
- `04ab87a` / `f1e4331` 合并新增文件条目时再次引入，CI 构建失败，`ae3e605` 二次修复。

**易错场景**：手工或脚本往 `children` / `files` 数组中间插入新文件条目（尤其是追加到 PBXBuildFile、PBXFileReference、group children、Sources build phase 四处时），插入位置前后逗号处理不当就会产生 `,,`。

**提交前必须验证**（在仓库根目录执行，输出 `PBXPROJ OK` 才能提交）：

```bash
python - << 'EOF'
import re
s = open('TDSCarKit.xcodeproj/project.pbxproj', encoding='utf-8').read()
# 1. 无冲突标记
assert '<<<<<<<' not in s and '>>>>>>>' not in s, "存在未解决的合并冲突标记"
# 2. 无空数组元素（双逗号）
assert ',,' not in s, "pbxproj 存在连续双逗号（空数组元素）"
# 3. 语法可解析 + 对象 ID 定义/引用闭合
defs = set(re.findall(r'^([0-9A-F]{24}) = ', s, re.M))
dangling = sorted(r for r in set(re.findall(r'\b([0-9A-F]{24})\b', s)) - defs)
assert not dangling, f"悬空引用（引用了但未定义）: {dangling[:5]}"
print("PBXPROJ OK")
EOF
```

## R2 · pbxproj 编码与结构约定

- 文件必须是 UTF-8、**无 BOM**，首行 `// !$*UTF8*$!` 注释必须保留；
- 禁止出现除换行/制表符以外的控制字符；
- 无合并冲突标记（`<<<<<<<` / `=======` / `>>>>>>>`）；
- 每个对象 ID（24 位十六进制）必须**定义且恰好被引用**，悬空引用会让 Xcode 打开时报错；
- 保持现有紧凑单行 OpenStep 格式，不要用 Xcode「重排」整个文件，避免无意义的大 diff。

## R3 · iOS 侧改动的提交清单

1. 改了 Swift 代码：确认文件头 import 齐全、括号配对（Windows 无 swiftc，可用配对脚本 + 人工审查替代），最终以 Mac/CI 编译为准；
2. 动过 `TDSCarKit.xcodeproj`（新增/删除文件、改 target）：**必须跑 R1 的验证脚本**；
3. 合并冲突解决后：R1 脚本全部断言通过再提交；
4. CI 编译失败时先看失败阶段：卡在「读取工程 / not a valid property list」→ 查 R1/R2；卡在 Swift 编译 → 查 R4/R5 及代码本身。

## R4 · UIControl 子类禁止覆盖/遮挡 UIKit 保留属性名

**规则**：`UIControl`（及其子类 UIButton 等）自带 `state`、`selected`、`highlighted`、`enabled` 等属性。**在 UIControl 子类里声明同名属性，或在子类代码里用 `self.state = ...`、`self.selected = ...` 裸名读写，都会在 Swift 编译期报错**：

- 声明同名属性 → `invalid redeclaration of synthesized property '_state'` 或 `property 'state' with type 'Int' cannot override UIControl.State`（`state` 上的错在 `PosterHomeThemeV2.swift` PosterStatusChipView 出过，`0fc9d22` 修复为 `chipState`）；
- 裸名赋值 → `'selected' has been renamed to 'isSelected'`（`HomeTheme.swift:1354` 出过，`7650a3e` 修复为 `self.isSelected = selected`）。

**正确写法**：
- 自定义属性换名（`chipState` / `dockSelected`），避开 UIKit 保留名；
- 读写 UIKit 自带语义时用 Swift 名称：`isSelected` / `isHighlighted` / `isEnabled`，不要用 OC 名称 `selected` / `highlighted` / `enabled`。

## R5 · Combine `.store(in:)` 目标必须是集合类型

**规则**：`.sink(...).store(in: &xxx)` 的 `xxx` 必须是 `Set<AnyCancellable>` 或 `[AnyCancellable]`（var + inout）。声明成 `AnyCancellable?` 会报 `cannot convert value of type 'AnyCancellable?' to expected argument type 'Set<AnyCancellable>'`（`CarStatusViewController.swift` 两处，`7650a3e` 修复）。

**两种合法用法，先看清再写**：
- 多个订阅/反复订阅 → `private var cancellables: Set<AnyCancellable> = []` + `.store(in: &cancellables)`；
- 单个订阅、需要取消/替换 → `private var obs: AnyCancellable?` + 直接赋值 `obs = xxx.$state.sink {...}`（参考 `ReceiverViewController.ninebotVehicleObservation`），**不要**对 Optional 用 `.store(in:)`。
