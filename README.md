# PicoPower

在 PICO Space Pro 的空间桌面上查看电池还在充电，还是插着电也在掉电。无需 Root，不申请联网权限。

[下载 v1.0.0 APK](https://github.com/tailnode/PicoPower/releases/download/v1.0.0/PicoPower-1.0.0.apk) · [全部版本](https://github.com/tailnode/PicoPower/releases) · [MIT 许可](LICENSE)

![PicoPower 卡片示意图](docs/panel.svg)

图中为示例数据。左侧 **20.0 W 是供电上限**，不是 USB 实时输入。中间 **−6.1 W 表示电池正在净放电**，不能据此断定整机耗电为 26.1 W。

## 安装与操作

已在 PICO Space Pro 上验证。最低 Android 12（API 31），其他设备的窗口表现与电池数据支持可能不同。下载 APK 后使用设备支持的本地安装方式，或在已授权的 ADB 连接下执行：

```sh
adb install -r PicoPower-1.0.0.apk
adb shell am start -n local.pico.power/.Power
```

- **单击**卡片展开或收起近 5 分钟的曲线、平均值、峰值和电池电流。电流方向稳定后，按当前平均电流估算剩余时间。
- 这是可移动的应用窗口，不是跟随视线的 HUD。窗口可见时，实时卡片约每秒刷新一次，系统上报的电压可能更新得更慢。
- 展开卡片后向下滚动，在同一面板查看最近 7 天的电量与温度曲线。后台记录默认开启，关闭窗口后仍会每分钟将电量和温度保存在设备本地。可以在曲线下方关闭记录。设备休眠或系统停止应用时可能出现空档，曲线会将这些时段留空。

## 读数含义

| 指标 | 数据来源 |
| --- | --- |
| 供电上限 | 电池广播的最大供电电压 × 最大供电电流。设备缺少字段时显示「未上报」。 |
| 电池净功率 | 电池组端电压 × 电池瞬时电流。绿色正值为净充电，橙色负值为净放电。 |
| 整机耗电估算 | 未接电时，以电池输出估算。 |

## 从源码构建

在 macOS 或 Linux 上安装 JDK 17、Bash、zip、Android SDK Platform 35 和 Build Tools 35.0.0。设置 `ANDROID_HOME` 指向 SDK 根目录，并将 JDK 放入 `PATH`。脚本自动运行 JVM 测试。

```sh
bash build.sh
# Optional: sign with your own keystore and enter the password at the prompt.
PICO_KEYSTORE="$HOME/.android/picopower.jks" bash build.sh
```

默认输出 `build/PicoPower-unsigned.apk`，签名后输出 `build/PicoPower.apk`。自签名构建无法直接覆盖不同签名的发行版。用 `BUILD_TOOLS_VERSION` 指定其他工具版本；本次发布使用 D8 8.8.34，可通过 `D8_JAR` 指定对应的 R8 文件。请把签名材料保存在仓库外。

## English

PicoPower is a small battery monitor for PICO Space Pro. Tap to expand the five-minute chart and seven-day battery history. The supply limit is **not** live USB input. A negative battery reading means the headset is draining even if plugged in. No root or network permission required.
