# 念念（安卓聊天 App）

怡宝的私人聊天小猫 App：微信式聊天列表、念念置顶、边缘滑动返回、黑白波点小猫风。

- 不填 API Key 也能聊：本地小猫回复。
- API 入口：「我 → API 设置」或聊天列表右上角 ＋。
- 支持 OpenAI 兼容接口（OpenAI / Gemini / DeepSeek 预设，或自定义 Base URL）。
- Key 只保存在手机本地 SharedPreferences，不要发给任何人。
- 聊天记录保存在手机本地，可在「我」里清空。
- 注意：App 里的念念是独立小猫，不是 Muse 本人，没有 Muse 的记忆。

构建：`bash build.sh`（需要 ~/workspace/android-toolchain 里的 JDK + Android SDK）。
产物：~/workspace/your_files/niannian.apk

## 应用内更新（v1.1 起）
- 设置页底部「软件更新」：填一次 update.json 的固定地址，之后点「检查更新」即可下载并覆盖安装。
- update.json 格式见项目根目录 update.json；apkUrl 指向新版 APK 的直链。
- 覆盖安装保留聊天记录与 API 设置，前提是包名和签名不变：务必保留 debug.keystore，不要卸载重装。
- 还差一个固定托管处（GitHub Releases / 自己的域名服务器等）放 update.json + APK；Muse 内置文件链接 48 小时过期，不适合当更新源。

## v2.0 架构预留（2026-12-21）
- 多角色：每只小猫独立头像/人设/聊天记录/长期记忆（memory_note_<id>），API 可逐角色独立或用全部默认。
- 模型：OpenAI 兼容接口，预设 OpenAI/Gemini/DeepSeek，自定义 Base URL / Key / 模型名。
- 实验室页预留：DSH 角色迁移（人设/历史记忆/塔罗/主动消息开关）、语音通话、图片识别、学习监督。
- 数据：本地 SharedPreferences；导出/导入 JSON 经剪贴板，导出明确排除 api_key*。
- 分层：UI 在 MainActivity，模型调用在 ApiClient.java，不保存密钥。
- 安全：API Key 只存手机本地，禁止硬编码、禁止提交 GitHub（.gitignore 已排除 keystore 与本地配置）。
