# 高明噪声测量仪

减少噪音，健康生活。

用手机查看现场声级和最近一分钟的曲线，自动保留超过阈值的声音。适合记录风机启停、施工敲击或办公室里的间歇异响。

**安卓 1.0.7（新签名）**　[下载 APK](https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/download/v1.0.7/Gaoming-Noise-Meter-1.0.7_2026-12-02.apk) · [软件介绍与使用说明](https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/download/v1.0.7/Gaoming-Noise-Meter-Guide-1.0.7_2026-12-02.md) · [发行核查](https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/download/v1.0.7/Gaoming-Noise-Meter-Validation-1.0.7_2026-12-02.md) · [宣传海报](https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/download/v1.0.7/Gaoming-Noise-Meter-Poster-1.0.7_2026-12-02.png) · [SHA-256 校验](https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/download/v1.0.7/SHA256SUMS_1.0.7_2026-12-02.txt) · [发行页](https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/tag/v1.0.7)

已安装新签名 1.0.5 或 1.0.6 可直接覆盖。原签名 1.0.4 可保留，并另行安装新版。

**安卓 1.0.6（新签名）**　[下载 APK](https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/download/v1.0.6/Gaoming-Noise-Meter-1.0.6_2026-12-01.apk) · [发行说明](https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/tag/v1.0.6) · [SHA-256 校验](https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/download/v1.0.6/SHA256SUMS_1.0.6_2026-12-01.txt)

新增两个录音时长滑条。最短录音可设为 5–60 秒，连续低于阈值的停止等待可设为 5–30 秒。已安装新签名 1.0.5 可直接覆盖。

**安卓 1.0.5 图标修正版（新签名）**　[下载 APK](https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/download/v1.0.5/Gaoming-Noise-Meter-1.0.5-IconFix_2026-12-01.apk) · [发行说明](https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/tag/v1.0.5) · [SHA-256 校验](https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/download/v1.0.5/SHA256SUMS_1.0.5_IconFix_2026-12-01.txt)

已安装新签名 1.0.3、1.0.4 或早期 1.0.5 可直接覆盖。原签名应用可与新版本并存，旧录音和设置仍可在原应用中使用。

**安卓正式版 1.0.4（原签名）**　[下载 APK](https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/download/v1.0.4/Gaoming-Noise-Meter-1.0.4.apk) · [查看发行说明](https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/tag/v1.0.4) · [1.0 首发海报](https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/download/v1.0.0/Gaoming-Noise-Meter-Poster-1.0.0.png) · [1.0.3 APK](https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/download/v1.0.3/Gaoming-Noise-Meter-1.0.3.apk)

## 安装与系统要求

适用于 Android 8.0（API 26）及以上的手机和平板。设备需要麦克风，并启用系统 WebView。一个 APK 同时包含 ARM 32/64 位及 x86 32/64 位架构。

下载 APK 后在手机上打开安装。首次点「开始监测」时允许麦克风访问。Android 13 及以上若需要通知栏操作，可一并允许通知。已安装正式 1.0.3 的设备可直接覆盖安装。已在 Android 8 模拟器检查覆盖安装与样本录音保留。

## 软件截图

| 实时监测 | 录音片段 | 监测设置 |
| --- | --- | --- |
| <img src="https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/download/v1.0.7/Gaoming-Noise-Meter-1.0.7-01-Monitor_2026-12-02.png" width="230" alt="声级数值和一分钟声音曲线"> | <img src="https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/download/v1.0.7/Gaoming-Noise-Meter-1.0.7-02-Recordings_2026-12-02.png" width="230" alt="录音片段、波形回放与导出"> | <img src="https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/download/v1.0.7/Gaoming-Noise-Meter-1.0.7-03-Settings_2026-12-02.png" width="230" alt="录音阈值、声级校准和锁屏设置"> |

截图使用测试音频展示读数与录音列表。

## 第一次试用

**监测。** 把手机放在要测量的位置，保持麦克风无遮挡。点「开始监测」，先观察几秒背景读数。首页大字显示当前估值，下方列出本次监测的能量平均值和最高值。白线显示近 60 秒的变化，金色虚线是当前录音触发值。

**抓一段声音。** 出厂触发值是 65 dB。假设办公室背景约 48 dB，想捕捉偶发敲击，可以先把触发值调到 55 dB，再轻敲桌面试一次。阈值应高于当时的背景读数。达到阈值立即开始。一次很短的敲击也会录满设定的最短时长。自动保存时，录音已录满最短时长，并且声音已连续低于阈值达到设定的等待时间。以默认的 5 秒等待为例，停顿 4 秒后又敲一次，两次敲击会在同一个文件里，安静时间从第二次敲击重新计算。

**回听与导出。** 点曲线上已结束片段的金色标记，或进入底部「片段」页。点左侧圆形按钮播放或暂停。行内显示波形和播放进度，拖动波形可跳转。点右侧「•••」后选「导出音频」，在系统文件选择器中选择保存位置。导出格式为单声道 PCM WAV，可用于电脑回听。回听期间暂缓现场测量，以免再次录到手机扬声器。

**给录音做标记（1.0.4）。** 在「片段」页点录音卡片右上角的三个点，选「自我标记（重命名）」。输入容易辨认的名称，例如「茶水间排风扇异响」，点「保存」。以前录下的片段也可以改名。清空名称再保存，可恢复该片段原来的自动识别文字。

**合并多段录音。** 在「片段」点右上角「多选」，勾选至少两段，点底部「合并导出 WAV」并选保存位置。也可以「全选」或「取消全选」。软件按录制时间从早到晚直接拼接，只生成一个 WAV 文件。各段之间不插入额外静音，原始录音保留。

<img src="screenshots/selection.png" width="250" alt="多选录音并合并导出 WAV">

**清空录音。** 在「片段」普通列表点「清空全部」。确认框会列出待删数量，点「取消」可返回。确认后删除当时已保存的录音，正在录制的片段可继续录制。单段删除在该行右侧「•••」菜单中。

**锁屏使用。** 在「设置」开启「锁屏继续监测」，先在首页点「开始监测」，再熄屏。通知栏提供结束按钮。设备的省电策略、强制停止应用、重启或其他程序占用麦克风均可能中断测量。长时间使用前可锁屏试录一次。

**声源与环境。** 可在设置中开启或关闭离线判断。结果包括疑似人声、机械风机、空调、敲击、电钻、车流等。环境文字来自模型的室内外类别或相关声源线索。声音混杂、分数较低时显示「暂无法判断」。建议结合录音确认现场原因。

## 软件版本与更新

图标修正版沿用 1.0.5 版本号。已安装早期 1.0.5 时，可用本页的图标修正版链接手动下载并覆盖。

打开「设置」，在页面下方可查看已安装的软件版本。点「检查更新」会查询官方 GitHub 正式发行版。发现新版时点「打开发行页」即可下载 APK，连接失败时可重试。监测、录音、回听和声源判断都在本机运行，检查更新只读取公开版本信息。

桌面图标在 1.0.5 图标修正版中采用金色耳朵、两道折线和「高明建筑」字样。

<img src="screenshots/Gaoming-Noise-Meter-1.0.5-Launcher-Icon_2026-12-01.png" width="96" height="96" alt="高明噪声测量仪 1.0.5 黑底金色耳朵图标">

原签名 1.0.4 的图标以声波仪表和「高明建筑」为标识。

<img src="screenshots/icon.png" width="96" height="96" alt="上为声波仪表，下为高明建筑的安卓桌面图标">

## 设置与数据

| 设置 | 默认值 | 可调整内容 |
| --- | --- | --- |
| 自动录音 | 开启 | 关闭后仍显示读数和曲线 |
| 触发阈值 | 65 dB | 20–115 dB，以当前修正后的读数触发 |
| 最短录音时长 | 5 秒 | 可在 5–60 秒间以 1 秒为步长调整，从触发时计算 |
| 连续低于阈值后停止 | 5 秒 | 可在 5–30 秒间以 1 秒为步长调整，再次达到阈值会重新计时 |
| 读数修正 | 0.0 dB | −30.0 至 +30.0 dB，步长 0.1 dB |
| 锁屏继续监测 | 开启 | 关闭时，下一次熄屏会结束本次监测 |
| 声源与环境判断 | 开启 | 本机 YAMNet 模型，不需要联网 |

麦克风在监测期间持续分析声音，安静期间不会新建录音文件。触发时最多补入前 0.1 秒起音。最短时长和停止等待从下一段新录音起生效。持续事件可跨过 10 分钟保持为同一段。单个 WAV 接近 4 GiB（约 37 小时）时会自动续写到下一文件。手动停止监测、回听或麦克风中断时，已录满该段最短时长的片段按实际时长保存，未录满时丢弃本次片段。旧版已保存的短片段继续保留。原始片段在应用私有目录，删除或卸载前应先导出所需音频。

**读数口径。** 以 16 kHz、16 位单声道 PCM 计算去直流均方根值，换算为相对满幅分贝，再加参考偏移和用户修正值。手机型号、麦克风增益和系统处理会影响估算。若需比对，可将手机与参考声级计并排放在同一声场，稳定后用「参考读数减手机读数」作为本次修正增量。本版未实现 A 计权或设备级计量校准。工程验收请采用项目要求的计量设备。


## Android 源码与构建

本仓库同时提供 Android 源码、签名 APK、使用说明与宣传海报。旧版 1.0.0、1.0.1 的下载地址继续有效，对应源码分别保存在 Git 标签 `source/v1.0.0` 和 `source/v1.0.1`，1.0.2 起发行标签直接对应源码。

用 Android Studio 打开仓库根目录，选择 JDK 17 和 Android SDK 35。运行 `./gradlew :app:testDebugUnitTest :app:assembleDebug` 可执行录音边界测试并生成调试 APK。Windows 使用 `gradlew.bat`。

高明建筑宿主可通过包名 `cn.gaoming.noisemeter` 或显式指定包名的 `gaoming://tools/noise` 打开测量首页。YAMNet 与 LiteRT 的第三方声明和授权文件位于 `app/src/main/assets/`。
