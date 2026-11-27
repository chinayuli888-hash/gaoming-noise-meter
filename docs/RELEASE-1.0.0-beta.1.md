## 高明建筑 · 噪声测量仪 1.0 测试版

高明建筑安卓系列工具的噪声测量测试版。适合现场查看声级变化、自动捕捉异响、回听并导出片段。

**下载。** 展开本页下方 **Assets**，下载 **Gaoming-Noise-Meter-1.0.0-beta.1.apk**，在安卓手机上打开安装。首次试用请允许麦克风权限；要从通知栏结束监测，可一并允许通知权限。

**系统。** Android 8.0 及以上，配备麦克风并启用系统 WebView。APK 同时包含 ARM 与 x86 架构，支持安卓手机和平板。

**本版功能**

- 查看当前声级估值、本次平均值、最高值和近 60 秒曲线。
- 默认达到 65 dB 时自动记录，连续 3 秒低于阈值后结束。可自行调整触发值及安静时长。
- 点曲线标记查看对应录音，支持播放、拖动、删除和导出 WAV。
- 在手机上离线推测声源和环境，支持锁屏监测与读数修正。

### 软件截图

| 监测 | 录音片段 | 设置 |
| --- | --- | --- |
| <img src="https://github.com/chinayuli888-hash/gaoming-noise-meter-android/blob/v1.0.0-beta.1/docs/screenshots/monitor.png?raw=true" alt="实时监测" width="230"> | <img src="https://github.com/chinayuli888-hash/gaoming-noise-meter-android/blob/v1.0.0-beta.1/docs/screenshots/clips.png?raw=true" alt="录音片段" width="230"> | <img src="https://github.com/chinayuli888-hash/gaoming-noise-meter-android/blob/v1.0.0-beta.1/docs/screenshots/settings.png?raw=true" alt="监测设置" width="230"> |

截图数据取自测试音频。安装包的 SHA-256 校验值见发行附件。

**测试边界。** 读数为未加权估值；不同手机请分别对照校准。声源与环境标签供回听参考。厂商省电策略对锁屏监测的影响需在实际机型上验证。

[查看完整使用说明与三屏截图](https://github.com/chinayuli888-hash/gaoming-noise-meter-android/tree/v1.0.0-beta.1#readme)
