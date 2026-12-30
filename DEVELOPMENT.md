# PicoPower 开发交接

继续开发时，先读 [AGENTS.md](AGENTS.md) 和 [README.md](README.md)，再检查当前分支、工作区和 Release 标签。以仓库源码为准，开发版和已发布的 APK 可能处于不同版本。

## 项目基线

- PicoPower 是 PICO Space Pro 上的原生 Android 电池监控小窗。包名为 `local.pico.power`，入口为 `.Power`。最低 API 31，目标 API 35。应用无需 Root，未声明联网权限。
- 已公开的 Release 是 [v1.0.0](https://github.com/tailnode/PicoPower/releases/tag/v1.0.0)，对应 APK 的 `versionCode` 为 4。包含历史功能和空间图标的开发版仍显示 `1.0.0`，内部 `versionCode` 为 6。
- 主面板为浅色。点击卡片展开，向下滚动可在同一面板查看历史，曲线下方可开关后台记录。开关用明确的「已开启」「已关闭」文字，颜色和滑块位置同时反馈状态。应用图标使用无外框的绿色电池 PNG。
- 电池净功率为电池电压乘以电流，正值代表净充电，负值代表净放电。供电上限来自系统上报的最大供电电压和电流。未接电时可按电池输出估算整机耗电。手动录入输入功率及长按入口已移除。

## 代码入口

| 文件 | 用途 |
| --- | --- |
| `Power.java`、`Appearance.java` | 窗口与主题。实时卡片和 `HistoryView` 共用一个滚动容器。应用通知打开同一窗口的历史区。 |
| `Feed.java`、`Meter.java` | 窗口可见时约每秒采样，保存最近 5 分钟的功率与电流用于即时显示。历史写入与此轮询独立。 |
| `HistoryService.java` | 默认开启的前台服务，每分钟读取一次电量和温度。关闭应用窗口后服务可继续运行。开关状态跨重启保存，下次打开应用时按设置启动服务。 |
| `BatteryHistory.java` | 本机 SQLite 数据库 `battery-history.db`。以 Unix 分钟为主键，同一分钟只留一条。电量用整数百分比，温度用 0.1 °C 的整数单位。读写时清理过期数据，查询最多返回最近 7 天的 10,080 个分钟点。 |
| `HistoryView.java` | 两张历史曲线、最近读数、记录开关。缺测时分段绘制，保留空档。状态文本字号为 16sp，标题为 18sp。 |
| `AndroidManifest.xml`、`res/values/drawables_3d.xml` | 版本、服务权限与启动图标。PICO 空间桌面通过 `icon.3d.list` 和 `icon.sdf.list` 读取图层及距离场。普通 Android 启动器使用 `res/mipmap-xxxhdpi/ic_spatial_launcher.png`。图标资源由 PICO CLI 的 `project icon create` 在本地生成。 |

## 构建、安装与验证

1. 使用 JDK 17、Android SDK Platform 35、Build Tools 35.0.0、Bash 和 zip。设置 `ANDROID_HOME` 后运行 `bash build.sh`。脚本编译 Java，运行 `MeterTest`，打包资源和 DEX，再对齐 APK。可通过 `D8_JAR` 指定已验证过的 D8 8.8.34。
2. Windows 可用相同版本的 `javac`、`aapt2`、D8、`zipalign`、`apksigner` 和 ADB 执行同样的流程。保持同一发行签名才能在现有测试设备上覆盖安装并保留历史。使用仓库外的密钥库，通过 `PICO_KEYSTORE` 调用构建脚本或用 `apksigner` 签署构建产物。
3. 在头显启用无线调试并配对。用 `adb devices` 确认目标，再执行 `adb install -r build/PicoPower.apk`。可用 `adb shell am start -n local.pico.power/.Power` 打开实时卡片，或带 `-a local.pico.power.OPEN_HISTORY` 进入同一面板中的历史区。遇到签名冲突时先确认现有安装与签名来源，卸载前须得到用户同意。
4. 改 UI 后在 PICO 上实际打开窗口，检查收起、展开、滚动和开关两种状态。改采集后检查关闭窗口一段时间再打开时是否收到新样本，并验证记录去重、七天清理及断点显示。

## 已验证与待验证

- 已通过 JVM 测试、APK 构建验签，以及 SQLite 文件重新打开、每分钟去重和七天清理检查。
- 已在 PICO 真机通过无线 ADB 安装开发版。真机验证了内嵌历史布局、关闭和开启记录时的文字与滑块，以及长按入口的移除。修复版的绿色电池图标已由用户在 PICO 空间桌面确认显示。
- 后续修改图标时，应在 PICO 空间桌面的应用列表复查显示效果。Android 启动器接口只验证普通图标。设备休眠、应用被系统停止或强制停止后可能出现采样空档。关闭窗口后的连续采样和休眠恢复可按上面的真机步骤补测。

APK 作为 GitHub Release 附件发布。对外提交源码、标签和发布附件前，按 [AGENTS.md](AGENTS.md) 检查实际内容。密钥库、签名密码、头显地址、采样数据和原始日志都留在本机。
