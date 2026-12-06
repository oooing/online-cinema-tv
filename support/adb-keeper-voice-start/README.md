# 小米电视开机联动

基于 `ADB 开机恢复` 1.4.0-android6-local（versionCode 6）增量修改，保留原包名、ADB 开启与有限重试逻辑。新版本为 1.4.1-android6-local-voice（versionCode 7）。覆盖安装需要使用与设备上现有助手相同的签名密钥。

启动顺序：Projectivy 原有开机目标启动助手 → 助手恢复 ADB → 显式唤起 `com.oooing.cinematv/.VoiceStartupActivity` → 影视 App 根据已保存的语音开关和 READ_LOGS 授权决定是否启动监听。

`VoiceStartupActivity` 使用 NoDisplay、独立任务和隐藏最近任务属性，创建后立即结束，不打开影视首页。该入口用于解除这台固件开机给第三方包设置的 stopped 状态。仍需保留 Projectivy 原有开机目标与 ADB 助手；未修改系统自启动白名单。

只有助手的 MainActivity 增加语音唤起，ADB 重试和广播接收器保持原逻辑。影视 App 缺失或版本过旧时，助手继续恢复 ADB。关闭影视 App 的“全局语音搜片”后，开机唤起入口不会启动监听。

## 构建

在 Windows 上设置 `JAVA_HOME` 和 `ANDROID_HOME`，安装 JDK 17、Android SDK Platform 36 和 Build Tools 36.0.0。在此目录运行 `./Build.ps1 -SigningKeyPath <密钥路径>`，按提示输入签名密码。密钥别名默认为 `keeper`，可用 `-KeyAlias` 指定。min/target SDK 均为 23。

## 安装与恢复

先更新影视 App 至 0.1.4，再用 `adb install -r` 更新本助手。原 WRITE_SECURE_SETTINGS 与影视 App 的 READ_LOGS 授权保留，不增加权限。

更新前保存旧 APK。要停用语音，在影视 App 中关闭开关即可，原 ADB 恢复不受影响。需要撤回助手更新时，可尝试用同签名备份和 `adb install -r -d` 降级；此回退方式未在验收中执行。保留已装助手和数据。

完整重启及语音搜索的实机验收摘要见 [主项目说明](../../README.md#全局语音搜片)。
