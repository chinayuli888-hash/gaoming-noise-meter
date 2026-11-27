## 高明建筑 · 噪声测量仪 1.0.2

[下载安卓 APK](https://github.com/chinayuli888-hash/gaoming-noise-meter/releases/download/v1.0.2/Gaoming-Noise-Meter-1.0.2.apk) · [使用说明与源码](https://github.com/chinayuli888-hash/gaoming-noise-meter#readme)

- **触发即录**　达到设定声级就开始采集。一次敲击也至少录满 5 秒，始终安静时不创建录音。
- **连续收音**　只要持续达到阈值就继续录。停顿不足 5 秒后再次达到阈值，仍算同一段，安静时间重新计算。连续低于阈值满 5 秒时结束，并保留这 5 秒原声。
- **覆盖升级**　Android 8.0 及以上。保留已有录音、触发阈值和校准值，旧版的停止等待时间统一改为 5 秒。
- **长录音**　取消 10 分钟分段。仅在接近 WAV 文件容量上限（约 37 小时）时自动续写。
- **手动结束**　若主动停止或设备中断，已采集满 5 秒就保存，未满 5 秒的本次片段丢弃。旧版已保存的短录音可以照常播放。

<img src="https://github.com/chinayuli888-hash/gaoming-noise-meter/raw/v1.0.2/screenshots/settings.png" width="260" alt="设置显示最短录音 5 秒、连续低于阈值 5 秒后停止">

安装包沿用原签名。APK 的 SHA-256 见发行附件。
