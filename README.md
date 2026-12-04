# ChinGlish 1.4.9

> 一个无广告的安卓「离线中英词典 + DeepSeek 深度问答」小工具。
> 最低 Android 8.0（minSdk 26）。
>
> **下载 / 更新**：<https://github.com/ssyPromax/ChinGlish/releases/latest>  
> **源码仓库**：<https://github.com/ssyPromax/ChinGlish>
>
> 显示名 **ChinGlish**；包名 `com.ciwen.app`。可直接覆盖安装旧版并保留数据。

## 本版改动（1.4.9）

- **DeepSeek 回答不再逐字上屏**：生成过程中只显示「正在生成…」，等整段回答完成后一次性渲染显示。
- **回答分层配色**：
  - 词条详解：单词用绿色大号粗体，音标/词形灰色，词性标签深绿粗体，英文例句白色，中文翻译灰色，「易错点」编号红色；
  - 普通 Markdown：标题、粗体、列表序号使用不同层级的绿色强调。
- 版本号：versionCode 17 / versionName 1.4.9。

![生成中](docs/v14_9_loading.png)

![整段生成后](docs/v14_9_full.png)

## 本版改动（1.4.8）

- **关于界面与 List 统一风格**：图标 + 名称 + 版本号 + 介绍 + GitHub 链接 + 检查更新/立即更新/查看 Release + 关闭，深浅色一致。
- **应用内自动更新**：发现新版后点「立即更新」，App 自己下载 APK → 校验包名 / 版本号 / 签名 → 调起系统安装界面，确认即覆盖安装并保留数据；首次需要允许一次「安装未知应用」。商店渠道不显示任何更新入口。
- **首次启动询问权限**：弹窗说明国产系统限制后台，可一键开启通知权限、跳转「自启动」设置；菜单里新增「权限与自启动」入口，支持「不再提示」。
- 下载时显示百分比进度；从「安装未知应用」设置返回后直接复用已下载的安装包，不会重复下载。
- 版本号：versionCode 16 / versionName 1.4.8。

![关于（深色）](docs/v14_7_about.png)

![权限引导（深色）](docs/v14_7_permission.png)

发现新版后可直接在关于页更新：

![有新版可立即更新](docs/v14_8_update.png)

![系统安装界面](docs/v14_8_installer.png)

## 本版改动（1.4.6）

- **中文查词卡片增加可点击英文词**：输入中文查到词条后，卡片底部会从英文释义中提取最多 6 个英文词；点击任意英文词，会把它填入搜索框并自动查这个英文词。
- 版本号：versionCode 14 / versionName 1.4.6。

![中文卡片英文词](docs/v14_6_english_chips.png)

点击 `apple` 后自动切换为英文词条：

![点击英文词后的结果](docs/v14_6_english_lookup.png)

## 本版改动（1.4.5）

- **图标字母列对齐**：改用 `photo-wash-icon` 技能的等宽字体 + 列网格排版，`C` 正对 `E`、`H` 正对 `N`，两行不再左右错位；`tools/make_icons.py` 改为调用技能脚本，以后重新生成也保持一致。
- 版本号：versionCode 13 / versionName 1.4.5。

## 本版改动（1.4.4）

- **版本更新通知**：App 启动/回到前台时，最多每 12 小时静默检查一次 GitHub 最新 Release；发现更高版本时通过系统通知提醒，点击通知直接打开 APK 下载地址。
- Android 13+ 首次需要通知权限；同一版本只提醒一次，可在系统通知设置中关闭。
- 这是**本地通知**：App 打开或回到前台时才检查；没有服务器/FCM 常驻推送，App 完全关闭时不会主动收到新版本通知。
- 版本号：versionCode 12 / versionName 1.4.4。

![版本更新通知](docs/v14_4_notification.png)

## 本版改动（1.4.3）

- 「新对话」快捷卡从反色样式改成与「生词本 / 查询历史」一致的白色卡片（深色主题下为同一深色卡片），文字颜色同步调整。
- 版本号：versionCode 11 / versionName 1.4.3。

![三张白色快捷卡](docs/v14_3_home.png)

## 本版改动（1.4.2）

- 搜索框有输入时隐藏「查词与问答」和「本地词典离线查词 · DeepSeek 深度问答」；清空输入后恢复。
- 「本地词典 · 离线」从词卡上方移到 **「复制」按钮右侧**，作为词卡来源标注。
- 版本号：versionCode 10 / versionName 1.4.2。

预览（搜索态）：

![搜索态](docs/v14_2_search.png)

## 本版改动（1.4.1）

- **修复查询历史刷屏**：实时输入不再每个字母写入历史；查询稳定 1.2 秒后才记录，单字母前缀不自动记录；按发送/选择候选/发送句子时立即记录。
- **修复整句被当成聊天**：发送陈述句/段落时，自动包装成「翻译 + 语法结构 + 重点词汇 + 语气/易错点」的分析请求；明显问句和命令仍按正常对话处理。系统提示词也增加了同样的规则。
- 版本号：versionCode 9 / versionName 1.4.1。

## 界面（1.4.0 起）

- **界面风格对齐 List / ToDoList**：
  - 浅色薰衣草灰 `#F3F1F8` / 深色近黑紫 `#121016` 背景；
  - 白色 / 深紫卡片、1dp 细边框、18–28dp 圆角；
  - 顶栏改为 46dp 图标 + 30sp 粗体 **ChinGlish** + 线性太阳/月亮 + 三点菜单；
  - 三张快捷卡（新对话 / 生词本 / 查询历史），新对话使用反色高亮卡；
  - 绿色强调色 `#3F8F4F`（深色 `#6BC47E`），用于链接、发送键、快捷词、对话框按钮；
  - 输入框、词条卡、对话气泡、菜单、关于/设置/历史/生词本弹窗、状态栏与导航栏统一为同一套视觉。
- 功能不变：离线查词、DeepSeek 流式问答、生词本、查询历史、检查更新、分享/划词。
- 图标保持 1.3.3 的重虚化 + 5% 白蒙版 + `#2E2620` 深色字母；字母改为等宽字体的**列对齐**排版（`C` 正对 `E`、`H` 正对 `N`），与 List 的新图标一致。

预览：

![深色](docs/v14_dark.png)
![浅色](docs/v14_light.png)
![查词](docs/v14_light_word.png)
![关于](docs/v14_about.png)

图标：

![图标](docs/icon_preview_512.png)

## 它是什么

- **离线查词，零广告**：内置 59,136 个英汉词条、39,051 条词形还原（ran→run）、117,175 个汉英词条；输入即查，不需要联网、没有开屏、没有信息流。
- **同一个输入框里问 DeepSeek**：单词卡下方直接点「造句 / 例句 / 同义反义 / 搭配 / 语法」；整句出现「翻译 / 语法 / 地道表达 / 讲解」。流式输出、可多轮追问、可停止。
- **词条详解格式**：直接输入英文单词发送，按 `单词 / 音标 / 词形变化` 开头，按词性给释义 + 例句 + 翻译，固定搭配逐条带例句，最后是易错点与近义词/反义词。
- **快速入口**：桌面小组件、长按图标快捷方式、系统分享/划词入口。
- **主题**：右上角太阳/月亮线性图标切换深色/浅色，选择会保存。
- **本地数据**：生词本、查询历史、API Key 全部保存在手机本地。
- **干净权限**：只申请 `INTERNET` 和 `POST_NOTIFICATIONS`（版本更新提醒）；没有广告/统计 SDK；只在发送问答、点击快捷按钮或检查更新时访问网络。

## 安装

1. 从 [Releases](https://github.com/ssyPromax/ChinGlish/releases/latest) 下载 `chinglish-1.4.9.apk`。
2. 传到手机后点开安装；系统提示「安装未知应用」时允许。
3. 首次启动会把内置词典解压到 App 私有目录（约 25 MB，通常几秒）。
4. 点击顶部「未配置 DeepSeek · 点此填写 API Key」，或 **⋮ → 设置 DeepSeek**：
   - 到 <https://platform.deepseek.com> 创建 API Key；
   - 粘贴 Key 保存。**不填 Key 也能正常离线查词。**

> 旧版（词问 1.0 / ChinGlish 1.1 / 1.2）可直接覆盖安装，设置、生词本和 API Key 会保留。

## 使用

- **查英文**：输入 `apple`、`serendipity`、`ran`，获得音标、考试标签、释义、词形变化；可朗读、收藏、复制。
- **查中文**：输入 `苹果`，显示拼音与英文释义；输入前缀会出现候选。
- **词条详解**：输入一个英文单词（如 `control`）直接点纸飞机，DeepSeek 按词条结构回答。
- **问 DeepSeek**：查到词后点下方快捷按钮；整句会显示翻译/语法/地道表达/讲解。也可以直接在输入框里提问。
- **多轮对话**：回答后直接输入下一句；顶部「新对话」清空上下文。
- **分享/划词**：在浏览器、微信等 App 中选中文字 → 分享 → 「ChinGlish」；或选中文字菜单里的「ChinGlish」。
- **朗读**：单词卡右上角 🔊（系统 TTS，需要手机装有英语语音包）。
- **生词本/历史**：顶部小按钮进入，点条目回填输入框；可清空。
- **主题**：右上角太阳/月亮图标切换；选择会持久保存。
- **发送/停止**：纸飞机发送；流式回答中按钮变成方形停止键。
- **检查更新**：**⋮ → 关于 → 检查更新**；会自动读取 GitHub Releases 的最新版本。
- **GitHub**：**⋮ → 关于 → GitHub 仓库**。

## 隐私与费用

- API Key 存放在 App 私有 `SharedPreferences`（未额外加密）；请求只发送到 `https://api.deepseek.com/chat/completions`。
- 「检查更新」只访问 `https://api.github.com/repos/ssyPromax/ChinGlish/releases/latest`。
- App 不包含广告或统计 SDK；不申请存储、电话、定位、麦克风等权限；只额外申请通知权限用于版本更新提醒；`allowBackup=false`。
- App 本身免费；DeepSeek API 按 token 计费，费用以官网价格为准。日常查词不产生任何费用。

## 已知限制

- 本地词典只覆盖单词/词形，**整句离线翻译未内置**。国行机没有 Google Play 服务，ML Kit 离线翻译不可用；自带离线模型会让 APK 增加约 100 MB～400 MB，暂未做。整句翻译走 DeepSeek，需要联网和 API Key。
- 本地词典的释义、例句、真人发音不如商业词典完整；专业词可交给 DeepSeek。
- TTS 依赖手机系统语音包，无语音包时会提示不可用。
- 词条格式由提示词约束，最终排版取决于 DeepSeek 是否严格遵循；后续可加客户端二次排版。
- 仅个人自用版本；未上架应用商店。

## 测试记录

在 Android 16 x86_64 模拟器（API 36，WHPX）上验证了：

- 安装、覆盖升级、离线查词、词形还原、中文反查、相近词/无结果、整句入口；
- 深色/浅色切换与持久化；标题图标、快速按钮、无麦克风、纸飞机发送按钮；
- 界面风格重构：浅/深色主页、三张快捷卡、词条卡、用户/AI 气泡、菜单、设置/关于弹窗实拍验证；
- 查询历史：快速输入 `hello` 只记录 `hello`，单字母 `a` 不自动入历史；
- 整句发送：句子显示为「整句 · …」并进入翻译/语法分析提示词；问句仍走普通对话；
- 搜索态：有输入时隐藏「查词与问答」标题，清空后恢复；「本地词典 · 离线」位于「复制」右侧；
- 中文查词：输入「苹果」出现「英文」词条 chips；点击 `apple` 后输入框变为 `apple` 并自动显示英文词卡；
- 流式生成过程中按钮变方形停止键、结束后恢复（本地 SSE mock）；
- 词条详解请求内容：确认发给 DeepSeek 的 prompt 包含 `单词 / 音标 / 词形变化`、词性例句、固定搭配、易错点、近反义词等约束；
- 分享/划词入口、设置对话框、生词本、查询历史、401 错误提示；
- 关于页、GitHub 仓库按钮、检查更新（发布 `v1.4.9` 后）；
- DeepSeek 整段回答：mock SSE 生成过程中只显示「正在生成…」，完成后一次显示分层配色的词条详解；
- 设计令牌校验：`suite/design/gen.py --check` 全部 `[ok]`；
- 更新通知：安装 1.4.4 后构造临时 Release `v9.9.9`，App 启动成功弹出「发现新版本」通知，点击目标为下载页；测试后已删除临时 Release/tag。

**未验证**：真机 TTS、桌面小组件实际添加、真实 API Key 的成功回答与最终排版。

## 构建

环境：

- JDK 21
- Android SDK：`platforms/android-37.0`、`build-tools/36.0.0`
- Python 3.14 + Pillow（图标生成用）
- Windows PowerShell

原始词典数据不随仓库提供，需要先下载到 `data/raw/`：

- ECDICT：<https://raw.githubusercontent.com/skywind3000/ECDICT/master/ecdict.csv>
- ipa-dict `en_US`：<https://raw.githubusercontent.com/open-dict-data/ipa-dict/master/data/en_US.txt>
- CC-CEDICT（MDBG 导出 gz）：<https://www.mdbg.net/chinese/export/cedict/cedict_1_0_ts_utf-8_mdbg.txt.gz>

命令：

```powershell
py tools/build_dict.py
py tools/make_icons.py
powershell -NoProfile -ExecutionPolicy Bypass -File tools/build_apk.ps1
```

说明：

- `tools/make_icons.py` 需要 `tools/assets/background.jpg`（星空背景原图不随仓库分发，版权归原权利人；已生成的图标在 `app/res/mipmap-*` 中，构建 APK 不需要重新生成图标）。
- `tools/ciwen.keystore` 不随仓库分发；`build_apk.ps1` 在缺少签名文件时会自动生成一个新的。覆盖官方 APK 升级需要维护者自己的签名。
- 生成的 APK 在 `dist/`。

## 数据来源与许可

- **ECDICT** — MIT，Copyright (c) 2025 Linwei — 中文释义、考试/柯林斯/牛津标签、BNC/COCA 词频、词形变化。
- **ipa-dict（en_US）** — MIT，Copyright (c) 2016 dohliam；派生自 cmudict-ipa（MIT，Copyright (c) 2016 Lingliang Zhang）。
- **CC-CEDICT** — CC BY-SA 4.0，MDBG 发布；基于 CEDICT，Copyright (C) 1997–1998 Paul Andrew Denisowski。
- **图标** — 按你提供的星空照片，参考 ssyPromax/2048-n-m-game 的 make_icons.py 风格生成；照片版权归原权利人，公开分发前请确认授权。
- App 内已附带 `assets/NOTICES.txt`。

## 校验

`chinglish-1.4.9.apk` 的 SHA-256：

```
DC3B2F9811678AC6DF9D6F45892206475EF12B924606E86DAA68F7F636DC376D
```

## 后续可加

- 可下载的离线整句翻译包
- 词条格式的客户端二次排版
- 生词本复习/导出、DeepSeek 回答缓存
- API Key 加密（Android Keystore）
- 小组件样式/尺寸

---

## 许可证

本项目采用 [GNU General Public License v3.0](LICENSE)（GPL-3.0）。

Copyright (C) 2026 ssyPromax

你可以自由使用、修改和分发本项目的代码；如果你分发修改后的版本，
必须以同样的 GPL-3.0 协议公开源代码。

