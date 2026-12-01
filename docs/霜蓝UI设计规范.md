# PocketAgent 霜蓝 UI 设计规范

## 1. 设计定位

霜蓝来自旅游攻略小程序 `theme-next`：冷白渐变页面、蓝墨品牌强调、浅色玻璃胶囊、大圆角卡片、珊瑚橙只承担少量行动与提醒。Android Compose 端沿用同一套语义令牌，不把小程序的 rpx 数值直接抄成 dp。

- 气质：冷静、清爽、工具型、低压迫感
- 主底色：`#F3F4FC`，叠加左上冷蓝光晕与右上珊瑚浅光晕
- 品牌色：`#4A5FE0` / `#5B6FE9`
- 强调色：`#FF7A5C`，仅用于主行动、微状态和少量提示
- 文字层级：`#1B1D2E` / `#6A6E8C` / `#9CA0BA`

## 2. 颜色令牌

| 语义 | 浅色值 | Compose 用途 |
|---|---:|---|
| 页面底 | `#F3F4FC` | `background` |
| 主表面 | `#FFFFFF` | `surface`、卡片 |
| 次表面 | `#F7F8FD` | `surfaceVariant`、浅底块 |
| 普通描边 | `rgba(46,52,110,.12)` | 卡片边框、分隔线 |
| 浅描边 | `rgba(46,52,110,.07)` | 次级分隔线 |
| 轨道 | `#E9EBF7` | 开关轨道、占位底 |
| 主文本 | `#1B1D2E` | `onSurface` |
| 次文本 | `#6A6E8C` | `onSurfaceVariant` |
| 弱文本 | `#9CA0BA` | 辅助说明 |
| 品牌主色 | `#4A5FE0` | `primary` |
| 品牌亮色 | `#5B6FE9` | `secondary`、渐变上沿 |
| 品牌浅底 | `#E9EBFD` | `primaryContainer` |
| 品牌最浅底 | `#F4F5FE` | 选中浅底、思考卡 |
| 品牌描边 | `#CFD4F8` | `outline` |
| 珊瑚橙 | `#FF7A5C` | CTA、提醒 |
| 珊瑚浅底 | `#FFF0EB` | 警告/提示底 |
| 危险 | `#E0533F` | `error` |
| 危险浅底 | `#FDEDEA` | `errorContainer` |
| 成功 | `#2E9C7E` | `tertiary` |
| 警告 | `#E08A3C` | 高占用、注意状态 |

## 3. 圆角与间距

| 角色 | dp | 使用场景 |
|---|---:|---|
| shell | 32 | 大壳、页面卡片、设备框 |
| card | 22 | 普通信息卡 |
| inner | 12 | 内层信息块、小图标底板 |
| control | 14 | 输入框、小控件 |
| pill | 999 | 按钮、标签、头像圆钮 |

间距层级：`4 / 8 / 12 / 16 / 20 / 24 / 32 dp`。卡片默认外内边距 16 dp，标签内边距水平 12 dp、垂直 8 dp。

## 4. 组件落地

- `PocketTokens.kt`：间距、圆角、Shapes、阴影令牌。
- `PocketUI.kt`：`PocketCard`、`PocketCardRow`、`PocketPrimaryButton`、`PocketOutlinedButton`、`PocketChip`、`PocketSectionHeader`、`PocketTopBar`、`PocketAvatar`。
- `Theme.kt`：Material 颜色、Typography、Shapes 与额外玻璃色统一从主题读取。
- 对话页头像已改为品牌蓝渐变，不再使用棕色渐变。

## 5. 使用规则

1. 普通卡片使用 `PocketCard`，不要在页面里散落硬编码圆角和描边。
2. 主行动用 `PocketPrimaryButton`；次行动用 `PocketOutlinedButton`；筛选与角色用 `PocketChip`。
3. 珊瑚橙不铺满卡片，只出现在按钮、状态点或少量提示。
4. 深色模式用「冷调深蓝黑 + 低透品牌蓝描边」，不用中性灰；文字与描边按可读阈值提亮。
5. 新增页面优先复用 `PocketTopBar`、`FrostTopBar`、`PocketSectionHeader` 和 `PocketCard`，保证子页面与对话页同一套层级。

## 6. 顶栏毛玻璃（对照 lvyou `.theme-next .nav-bar`）

小程序原值：

```css
border: 1rpx solid rgba(46,52,110,.10);
border-radius: 999rpx;
background: rgba(255,255,255,.82);
backdrop-filter: blur(20rpx) saturate(150%);
box-shadow: 0 18rpx 46rpx rgba(46,52,110,.14);
```

Android 侧对应实现 `ui/components/FrostTopBar.kt`：

| 项 | 浅色 | 深色 |
|---|---|---|
| 胶囊填充 `navBarFill` | `#D1FFFFFF`（82% 白） | `#E8161B26`（冷蓝玻璃） |
| 描边 `navBarBorder` | `rgba(46,52,110,.10)` | `rgba(143,163,255,.20)` |
| 投影 `navBarShadow` | `rgba(46,52,110,.14)` | `rgba(0,0,0,.40)` |
| 模糊 | `Modifier.blur(26dp)`（API 31+ 真实高斯模糊） | 同左 |
| 形状 | 全圆胶囊 56dp | 同左 |

结构：`FrostTopBar { FrostBarIconButton + FrostTopBarTitle + FrostBarIconButton }`。
栏内按钮不带独立底色，靠胶囊玻璃承托，避免暗色下叠出灰方块。

## 7. 深色模式色板

| 语义 | 值 | 说明 |
|---|---:|---|
| 页面底 | `#0B0D14 → #101522` | 冷调深蓝黑，带纵向层次 |
| 主表面 | `#171B26` | 卡片、浮层 |
| 次表面 | `#1C212F` | 冷灰蓝，替代中性灰 |
| 普通描边 | `rgba(143,163,255,.24)` | 冷蓝描边，暗色下可见 |
| 浅描边 | `rgba(143,163,255,.12)` | 分隔线 |
| 主文本 | `#F1F3FA` | |
| 次文本 | `#A7AFC4` | 提亮，保证暗底可读 |
| 品牌主色 | `#9AABFF` | 亮蓝紫，压暗背景上更醒目 |
| 选中态 | `rgba(143,163,255,.18)` | 品牌蓝浅底，不用灰 |
| 玻璃（顶栏/侧栏） | `#E8161B26` / `#F0141822` | 冷调玻璃 |

## 8. 侧栏规则

- 容器：`drawerFill` 冷调玻璃渐变 + 右侧 28dp 大圆角 + 冷蓝 1dp 描边 + 柔和投影。
- 搜索框 / 新建按钮：玻璃填充 `glassFill` + 冷蓝描边，不再铺灰底。
- 功能入口高亮、会话选中：`selectionFill`（浅色品牌浅底 `#E9EBFD`，深色 18% 品牌蓝）。
- 会话图标底板：置顶用 `successContainer`，选中用 16% 品牌蓝，其余用 `thinkingBg`。
- 分区标题、会话次数等次级信息统一用 `onSurfaceVariant`。
