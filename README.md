# 冷链物流 WiFi 监控应用

这是一个基于 Android 原生开发的冷链物流监控应用，用于通过 WiFi Socket 连接设备，实时接收并展示冷链运输环境数据。应用支持温度、湿度、二氧化碳、pH、震动、经纬度等数据展示，并提供阈值配置与实时折线图查看能力。

## 项目截图

![冷链物流监控页面](./ScreenShot_2026-06-27_175556_737.png)

![数据图表页面](./ScreenShot_2026-06-27_175608_910.png)

## 功能特性

- WiFi Socket 设备连接：默认连接 `192.168.4.1:8080`。
- 实时数据显示：温度、湿度、CO2、pH、震动、经度、纬度。
- 阈值监控展示：显示温湿度、CO2、pH 的上限和下限。
- 阈值下发配置：支持设置温度、湿度、CO2、pH 的上下限并发送到设备。
- 折线图趋势分析：使用 MPAndroidChart 展示温度、湿度、CO2、pH 曲线。
- 时间范围筛选：支持最近一小时、最近一天、最近一周。
- 设备控制指令：代码中预留自动、手动、TF、LED、风扇、水泵、除湿等指令发送方法。

## 技术栈

- 开发语言：Java
- 平台：Android
- 构建工具：Gradle 7.5
- Android Gradle Plugin：7.4.2
- 最低 SDK：26
- 目标 SDK：30
- UI 组件：AndroidX AppCompat、CardView、ConstraintLayout
- 图表库：MPAndroidChart v3.1.0

## 目录结构

```text
.
├── app/
│   ├── release/                 # 已生成的 release APK
│   └── src/main/
│       ├── java/                # Java 源码
│       │   └── com/example/wifiapplication_833_1/
│       │       ├── MainActivity.java
│       │       └── NetUtils.java
│       ├── res/                 # 布局、图标、字符串等资源
│       └── AndroidManifest.xml
├── gradle/wrapper/              # Gradle Wrapper 配置
├── ScreenShot_2026-06-27_175556_737.png
├── ScreenShot_2026-06-27_175608_910.png
├── build.gradle
├── settings.gradle
└── README.md
```

## 快速开始

### 环境要求

- Android Studio
- JDK 11 或兼容 Android Gradle Plugin 7.4.2 的 JDK 版本
- Android SDK Platform 30
- Android 8.0（API 26）及以上设备

### 打开项目

1. 使用 Android Studio 打开项目根目录。
2. 等待 Gradle Sync 完成。
3. 连接 Android 真机或启动模拟器。
4. 点击 Run 运行 `app` 模块。

### 命令行构建

Windows 环境可在项目根目录执行：

```powershell
.\gradlew.bat assembleDebug
```

生成 debug APK：

```text
app/build/outputs/apk/debug/app-debug.apk
```

构建 release 包：

```powershell
.\gradlew.bat assembleRelease
```

项目中已存在 release APK：

```text
app/release/app-release.apk
```

## 设备连接说明

应用点击“连接”后，会通过 Socket 连接设备：

```text
IP: 192.168.4.1
Port: 8080
```

请确保：

- 手机已连接到设备提供的 WiFi 热点或与设备处于同一网络。
- 设备端已开启 TCP Socket 服务。
- 设备端监听地址与端口和应用配置一致。

如需修改连接地址，可编辑：

```text
app/src/main/java/com/example/wifiapplication_833_1/MainActivity.java
```

搜索以下代码并替换：

```java
clientSocket = new Socket("192.168.4.1", 8080);
```

## 数据协议

应用通过字符串标记解析设备上报的数据，字段以 `$字段名:` 开始，以 `#` 结束。

示例：

```text
$temp:25# $humi:60# $coo:400# $ph:7.2# $vib:0# $lon:113.123# $lati:23.456#
```

当前支持解析的字段：

| 字段 | 含义 |
| --- | --- |
| `$temp:` | 温度 |
| `$humi:` | 湿度 |
| `$coo:` | CO2 浓度 |
| `$ph:` | pH 值 |
| `$temp_max:` | 温度上限 |
| `$temp_min:` | 温度下限 |
| `$humi_max:` | 湿度上限 |
| `$humi_min:` | 湿度下限 |
| `$coo_max:` | CO2 上限 |
| `$coo_min:` | CO2 下限 |
| `$ph_max:` | pH 上限 |
| `$ph_min:` | pH 下限 |
| `$vib:` | 震动值 |
| `$lon:` | 经度 |
| `$lati:` | 纬度 |

## 控制指令

应用会通过 Socket 向设备发送文本指令：

| 操作 | 指令 |
| --- | --- |
| 自动模式 | `auto` |
| 手动模式 | `manual` |
| TF 控制 | `tf` |
| LED 控制 | `led` |
| 风扇控制 | `fs` |
| 水泵控制 | `sw` |
| 除湿控制 | `ch` |
| 阈值下发 | `temp_max:...,temp_min:...,humi_max:...,humi_min:...,coo_max:...,coo_min:...,ph_max:...,ph_min:...` |

## 权限说明

应用声明了以下主要权限：

- 网络访问：`INTERNET`、`ACCESS_NETWORK_STATE`
- WiFi 状态：`ACCESS_WIFI_STATE`、`CHANGE_WIFI_STATE`
- 定位：`ACCESS_FINE_LOCATION`、`ACCESS_COARSE_LOCATION`
- 蓝牙：`BLUETOOTH`、`BLUETOOTH_ADMIN`
- 存储：`WRITE_EXTERNAL_STORAGE`
- 唤醒锁：`WAKE_LOCK`

## 注意事项

- 当前设备 IP 和端口在代码中硬编码，如需适配不同设备建议改为可配置项。
- Android 10 及以上对 WiFi、定位、存储权限有额外限制，真机调试时需关注运行时权限和系统设置。
- 图表数据来自设备上报内容，只有解析到温度字段后才会尝试同步添加温湿度、CO2、pH 数据点。
- 如果连接失败，请检查手机网络、设备热点、端口监听状态和防火墙配置。

## 项目信息

- 应用名称：冷链物流
- 包名：`com.example.wifiapplication_833_1`
- 版本号：`1.0`
- Version Code：`1`
