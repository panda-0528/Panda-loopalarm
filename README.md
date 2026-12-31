# 熊猫循环钟 · Panda-loopalarm

一款离线运行的 Android 循环闹钟。默认专注 20 分钟、休息 5 分钟。两个阶段结束时都会提醒，下一段自动开始，直到你手动停止。

**[下载 Android 安装包 v1.1](https://github.com/panda-0528/Panda-loopalarm/releases/download/v1.1/PandaLoop-1.1.apk)** · [版本说明和源码](https://github.com/panda-0528/Panda-loopalarm/releases/tag/v1.1) · [反馈问题](https://github.com/panda-0528/Panda-loopalarm/issues)

![熊猫循环钟的倒计时首页、上拉设置面板和铃声选择界面](PandaLoop-1.1-preview.png)

## 第一次使用

1. 在 Android 13 或更高版本的手机上下载并打开 APK，按系统提示安装。已安装本项目签名的 v1.0 时，可直接覆盖升级。
2. 从首页底部的短横条向上滑，或轻点横条。设置专注和休息时长，向下滑收起。每段可设为 5 秒至 180 分 59 秒，修改当前阶段会重新计时。
3. 在「提醒方式」中轻点试听清脆风铃、木质敲击或可爱提示音。铃声和振动可独立开关，铃声每次可播放 1 至 10 遍。调整后点「保存」。
4. 点击圆环中的播放按钮，按提示允许通知。点「知道了」只关闭当次提醒。暂停后可继续，点「重置」停止整个循环并保留设置。

## 检查锁屏和后台提醒

点右上角齿轮，选择「10 秒后测试锁屏提醒」，然后锁屏或切到其他应用。测试沿用已保存的提醒设置，不改变循环进度。

| 遇到的问题 | 建议检查 |
| --- | --- |
| 有振动但没声音 | 调高系统**闹钟音量**，确认应用内铃声已开启，检查勿扰模式是否允许闹钟。 |
| 又响了一声系统提示音 | 在系统通知设置中，将「循环与锁屏提醒」的通知音设为无。内置铃声由应用播放。 |
| 收到通知但没有亮屏 | 检查全屏提醒和锁屏通知权限。使用其他应用时，请允许悬浮通知。 |
| 后台提醒延迟或缺失 | 检查闹钟权限。小米手机还可检查自启动、后台弹出界面和省电策略。强行停止后需要重新打开应用。 |

不同厂商的锁屏和省电策略会影响提醒效果。应用使用手机本地时间计算截止时刻，手动调整系统时间也会影响剩余时间。应用未申请联网权限。

## 开发与测试

用 Android Studio 打开包含 `settings.gradle` 的项目目录。项目使用 Java、Android SDK 37 和 Android Gradle 插件 9.2.1，最低支持 API 33。仓库未附带 Gradle Wrapper，请配置兼容的 Gradle 版本。自行签名的 APK 无法直接覆盖原签名版本，若要并存，请修改 `applicationId`。

| 文件 | 用途 |
| --- | --- |
| `Cycle.java` | 计算阶段切换、暂停和恢复时间 |
| `Alarm.java`、`RingService.java` | 安排系统闹钟、保存状态、发送通知并播放提示音 |
| `MainActivity.java`、`Reminder.java`、`Screen.java` | 首页、设置和提醒页面 |
| `Artwork.java`、`app/src/main/res/raw/` | 熊猫与竹环绘制、三种本地音效 |

在项目根目录执行以下命令即可用 JDK 单独测试循环逻辑，无需连接手机。

```sh
javac -encoding UTF-8 -d build/test app/src/main/java/cn/pandatime/loop/Cycle.java tests/CycleTest.java
java -ea -cp build/test cn.pandatime.loop.CycleTest
```

欢迎提交 Issue 或 Pull Request。反馈提醒问题时，请注明手机型号、系统版本、当时是否锁屏及可复现的操作步骤。

## 许可证

采用 [MIT 许可证](LICENSE)。允许使用、修改、分发和商用。分发本软件的副本或实质性部分时，请保留版权声明和许可声明。
