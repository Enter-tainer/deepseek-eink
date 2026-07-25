# DeepSeek E-Ink

> 🤖 **本项目由 [GLM-5.2](https://chatglm.cn)（智谱 AI）编写**，通过 Claude Code 交互驱动完成。完整开发过程见 commit 历史。

一个 [LSPosed](https://github.com/LSPosed/LSPosed) 模块（libxposed API 102），把 **DeepSeek** 安卓客户端（`com.deepseek.chat`）适配到 **墨水屏平板** 上——把低对比度、带颜色和阴影的界面改成干净的黑白高对比界面，默认折叠冗长的思考过程（CoT），并用音量键翻页。

为 **汉王 N10Pro3**（Android 14）开发，针对 **DeepSeek 2.2.2**（version code 233）测试。混淆类签名锁定该版本；单色化和音量键 hook 较通用。

## 为什么需要

DeepSeek 的界面是给彩色 LCD/OLED 屏设计的：带色调的背景、柔和阴影、蓝色高亮，还有流式输出时不断滚动屏幕的思考过程。在墨水屏上，这些全部变成低对比度的残影——难读，流式输出时不断重排尤其难受（墨水屏刷新慢）。本模块把渲染改成适合墨水屏的样式：

- **纯黑白界面。** 每个 paint 颜色按亮度量化为黑或白；大块填充容器变成白底加细黑描边；所有描边强制黑色。位图内容（图片、头像）保持不变。
- **无阴影。** Paint 阴影层、模糊蒙版、View/RenderNode elevation、ambient/spot 阴影色，以及 Compose 的 `SimpleDropShadow` painter 全部禁用——阴影在墨水屏上就是污渍。
- **思考过程默认折叠。** DeepSeek 的"深度思考"推理过程会内联流式输出并占满屏幕。本模块强制它折叠（只显示"已思考（用时 N 秒）"标题），想看时点一下展开。深度思考本身照常运行。
- **音量键翻页。** 音量下/上键派发一次滑动手势，按一屏翻页，替代默认音量行为。

## 截图

| 首页 | 对话（CoT 已折叠） |
|------|----------------------|
| ![首页](docs/screenshots/01-home.png) | ![对话](docs/screenshots/02-cot-collapsed.png) |

## 原理

App 是 Jetpack Compose 写的（直接 hook 了它的 `AndroidCanvas`、`AndroidPaint` 包装类和 `f34` 颜色转换工具），所以 hook 拦截的是 paint 设置和绘制调用，而非主题资源。

| 文件 | 职责 |
|------|------|
| `HookEntry.java` | 模块入口；生命周期、亮色窗口、音量键 hook。 |
| `MonochromeRenderer.java` | paint 颜色量化、描边强制黑色、大块填充补边、阴影/elevation 禁用、Compose drop-shadow painter 禁用。 |
| `ThinkingCollapse.java` | hook `h00.f`（思考块展开状态 getter，读取 `uo.e`——一个 Compose `SnapshotStateMap`，语义反转：`false` = 展开），强制返回折叠态。 |
| `PageScroller.java` | 为音量键翻页合成滑动手势。 |
| `StreamPager.java` | 预留接口。DeepSeek 的流式自动跟随是 measure 驱动的（回答 item 增高时 `firstVisibleItemOffset` 递增，没有 scroll API 可拦截）；逐 token 的蠕动靠折叠 CoT 解决，而非节流列表。 |

### 混淆类映射（DeepSeek 2.2.2）

| 混淆名 | 含义 |
|------------|---------|
| `hb` | Compose `AndroidCanvas`（底层 `Canvas` 在字段 `a`） |
| `qe` | Compose `AndroidPaint`（底层 `Paint` 在字段 `b`） |
| `ye` | Compose `AndroidPath`（底层 `Path` 在字段 `a`） |
| `f34` | Compose 颜色转换（`Z(ColorLong)` → ARGB） |
| `pq4` | `LazyListState` |
| `h00` | 思考块展开状态 getter |
| `uo` | 聊天消息 view-state（`uo.e` = 展开状态 map） |
| `mn2` | Compose drop-shadow painter |

## 环境要求

- 已 root 并装有 **LSPosed**（或 Xposed）框架的设备。
- **DeepSeek 2.2.2**（hook 匹配该版本的混淆名）。
- 墨水屏或任何 Android 8.0+（minSdk 23）设备。

## 构建

Gradle 8.9，Android SDK 35（compileSdk），Java 17：

```bash
export ANDROID_HOME=/path/to/Android/Sdk
gradle :app:assembleDebug
```

debug APK 输出到 `app/build/outputs/apk/debug/app-debug.apk`。

## 安装

1. 安装 APK：`adb install -r app-debug.apk`
2. 打开 LSPosed Manager，启用 **DeepSeek E-Ink** 模块，作用域勾选 `com.deepseek.chat`。
3. 强制停止并重开 DeepSeek：
   `adb shell am force-stop com.deepseek.chat && adb shell am start -n com.deepseek.chat/.MainActivity`

用 logcat 标签 `DeepSeekEInk` 确认 hook 已加载：

```bash
adb logcat -s LSPosedFramework | grep DeepSeekEInk
```

## 状态与说明

- 在汉王 N10Pro3 上验证可用：单色渲染、阴影消除、CoT 默认折叠、音量键翻页。
- CoT 折叠 hook 是粗暴的：每次 recompose 都强制折叠，所以手动展开后下次 recompose 会再折回去。墨水屏上基本不需要展开，可接受，但特此说明。
- 混淆类名会随 DeepSeek 版本更新失效；升级 app 后需重新反编译并重新映射。

## 许可证

MIT——见 [LICENSE](LICENSE)。
