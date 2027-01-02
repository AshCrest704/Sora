# Sora

Android 系统 WebView 浏览器，使用 Kotlin + Jetpack Compose + Miuix Glass 构建。

- applicationId：`com.ashcrest.sora`
- 最低系统：Android 13（API 33），targetSdk 37
- 单一 `:app` 模块，系统 WebView 渲染，不打包 Chromium，不使用 Rust/JNI/NDK

## 构建

版本号的唯一来源是根目录 `version.properties`，构建任务不会自动递增：

```properties
VERSION_NAME=1.0.0
VERSION_CODE=1
```

需要递增时手动执行：

```powershell
.\gradlew.bat bumpVersionCode
```

本地**只构建 Release**（`assembleDebug` 在本地会直接报错，Debug 仅由 CI 构建）：

```powershell
.\gradlew.bat assembleRelease
```

产物自动导出为：

```text
D:\Android\Apk\Sora Apk\Sora-<versionName>(<versionCode>)-release.apk
```

导出时会自动删除该目录下旧版本的 `Sora-*.apk`，本地始终只保留最新一份。

只打包 `arm64-v8a` ABI（通过 `ndk.abiFilters` 限制），APK 不再包含 armeabi-v7a / x86 / x86_64 原生库。


只想验证编译、不导出 APK：

```powershell
.\gradlew.bat assembleRelease -PsoraSkipApkExport=true
```

单元测试（`testReleaseUnitTest` 在本工具链上不存在，使用 Debug 变体）：

```powershell
.\gradlew.bat testDebugUnitTest
```

## 签名

Release 必须使用 `D:\Android\Key` 中已有的正式密钥，缺失时构建会直接失败，不会回退到 Debug 签名或生成临时密钥。

签名配置查找顺序：

1. 环境变量 `SORA_SIGNING_FILE` 指向的 properties 文件
2. 仓库根目录 `keystore.properties`（已 gitignore）
3. `D:/Android/Key/keystore.properties`

单项值可由 `SORA_KEYSTORE_PATH`、`SORA_STORE_PASSWORD`、`SORA_KEY_ALIAS`、`SORA_KEY_PASSWORD` 覆盖。

`keystore.properties` 字段：

```properties
storeFile=D:/Android/Key/<现有密钥文件名>
storePassword=<本机配置>
keyAlias=<现有 alias>
keyPassword=<本机配置>
```

密钥、密码不得提交到仓库，也不会出现在构建日志与产物中。

## CI

工作流 `Sora Build`（`.github/workflows/sora-build.yml`），触发条件为 push、pull_request、workflow_dispatch，同一分支的新任务会自动取消进行中的旧任务。运行列表外部显示提交首行作为简短更新介绍，完整提交说明（详细更新细节）写入每次运行的 Summary 页面。

构建 `assembleRelease assembleDebug`，只上传两份 APK：

```text
Sora-<versionName>(<versionCode>)-release.apk
Sora-<versionName>(<versionCode>)-debug.apk
```

不上传 AAB、mapping、测试报告、日志或密钥，不创建 GitHub Release。

需要配置的 Secrets：

```text
SORA_KEYSTORE_BASE64
SORA_STORE_PASSWORD
SORA_KEY_ALIAS
SORA_KEY_PASSWORD
```

CI Release 与本地 Release 使用同一把正式密钥；缺少 Secret 时任务失败，不回退。

## 功能

- 首页：白色背景、无底板图标、搜索框、书签网格、Bing 每日壁纸、Progressive Blur（Radius 25 / End 0.2）
- 导航：手机 `GlassNavigationBar`，≥600dp 宽屏 `GlassNavigationRail`
- 浏览：多标签、前进后退、刷新停止、进度、错误页、地址栏搜索与 URL 识别
- 隐私：隐私标签不写历史；SSL 错误直接拦截；`file/content/data/javascript/intent` 等协议阻止，`mailto/tel/sms` 需确认
- 数据：Room 存书签 / 历史 / 下载 / 脚本，DataStore 存偏好；`SoraMigrations.MIGRATION_1_2` 覆盖 1→2 升级
- 下载：接管 WebView 下载，交给系统 DownloadManager，保存到 `Download/Sora`，支持进度、取消、打开、分享、重名去重
- 用户脚本：`.user.js` 导入、metadata 解析、`@match/@include/@exclude/@run-at/@grant/@require/@connect` 识别、启停编辑删除、运行日志
- 关于页：照搬 Miuix 示例结构，OS3 动态前景模糊背景（Effect Variant OS3）与滚动淡出页头
- 交互：全部可滚动页面接入 Miuix 越界回弹与滚动终点触感

## 用户脚本兼容边界

Sora 是自建的 WebView 脚本兼容层，**不是** Tampermonkey / ScriptCat，也不完整支持 Chrome / Edge 扩展。

已支持：`GM_getValue`、`GM_setValue`、`GM_deleteValue`、`GM_listValues`、`GM_addStyle`、`GM_log`、`GM_xmlhttpRequest`、`GM_registerMenuCommand`。

未支持：`GM_notification`、`GM_openInTab`、`GM_setClipboard`、`unsafeWindow` 真实隔离。`@require` 资源不会自动下载加载，脚本管理页会明确提示。

`GM_xmlhttpRequest` 必须声明 `@connect`，仅允许 http/https，拒绝携带 Cookie 与 `Host/Origin/Referer` 等敏感请求头。

## 已知限制

- 网页打开新窗口（`window.open`）暂不创建新标签页
- 不同设备的系统 WebView 版本差异会影响网页表现
- 未在真机上验证的交互（摄像头/麦克风授权、文件上传、下载落盘）需实机回归
