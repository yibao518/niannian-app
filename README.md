# 念念 niannian-app

怡宝的私人安卓聊天 App（微信式布局，黑白波点小猫）。
- `update.json` + `niannian.apk.b64`：App 内检查更新用的发布包（base64 文本）。
- `app/`：源码（Java，无 AndroidX/Gradle）。图片资源为二进制，未随源码文本快照上传，完整资源在本地工程。
- API Key 只存手机本地，永不入库；签名 keystore 不入库。
