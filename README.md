## 运行环境

Linux 需要相应的网络管理权限。Android 提供普通签名和系统签名两种模式。


- 配置jdk环境变量
```
export JAVA_HOME=/home/jdk-21
export PATH=$JAVA_HOME/bin:$PATH
```


-  linux下面安装android sdk
```agsl

apt install sdkmanager
local.properties配置sdk.dir=/opt/android-sdk
sdkmanager --install "build-tools;36.0.0"
sdkmanager --install "platforms;android-37.0"
sdkmanager --install "ndk;30.0.16248370"
sdkmanager --install "cmake;3.22.1"
```

## Android 打包

在 Windows 执行 `.\gradlew.bat :androidApp:assembleRelease`，在 Linux 执行
`./gradlew :androidApp:assembleRelease`。一次构建生成三个 APK。

| Flavor | applicationId | 产物目录 |
| --- | --- | --- |
| `normal` | `com.example.socketcan.normal` | `androidApp/build/outputs/apk/normal/release/` |
| `original` | `com.example.socketcan` | `androidApp/build/outputs/apk/original/release/` |
| `androidSettings` | `android.test.settings` | `androidApp/build/outputs/apk/androidSettings/release/` |

普通版可单独运行 `:androidApp:assembleNormalRelease`，使用 `app.jks`。该版本需要 Android 16 及以上系统集成 `android.can.CanManager` 并允许普通应用访问 CAN 服务和 AF_CAN 套接字。`composeApp/libs/can-api.jar` 仅用于编译。应用以接口枚举检查服务访问权限，操作时分别处理权限拒绝和接口缺失。

`original` 和 `androidSettings` 使用 `platform.jks` 及系统共享 UID。系统 UID 通过 `INetworkManagementService` 控制接口，设置波特率需固件提供 `setCanInterfaceBitrate`。普通 UID 只走 CanManager。

三个 Release APK 也会自动汇总到项目根目录的 `build/v<版本号>/`，例如 `build/v4.0.0/`。

Windows 上执行 `assembleRelease` 时，三个 APK 还会自动复制到 `CAN_APP\Socket_CAN\v<版本号>\` 共享目录，文件名与本地归档一致。执行 `assembleNormalRelease` 等单个变体任务只复制对应的 APK。Debug 不上传。仅需本地归档时可运行 `:androidApp:exportNormalReleaseApk` 等导出任务。

可在 Gradle 属性中设置 `socketCanServerDir` 指定共享根目录，构建时自动追加版本目录。Linux 默认仅本地归档，可将该属性设为已挂载的共享目录。

## Desktop 打包

在 Windows 执行 `.\gradlew.bat :composeApp:createDistributable`，在 Linux 执行
`./gradlew :composeApp:createDistributable`。桌面应用输出到
`composeApp/build/compose/binaries/main/app/`。用 `:composeApp:packageDistributionForCurrentOS`
可打包当前系统的安装包。

- linux debian需要安装以下才能正常打包deb包
```agsl
apt install fakeroot
```

- linux打包可执行文件的常用命令
```agsl

sh gradlew run 执行运行GUI代码
sh gradlew createDistributable 打包可以执行文件
sh gradlew createReleaseDistributable
sh gradlew packageDeb  打包可分发的deb包
sh gradlew packageDistributionForCurrentOS
```


- 如果需要编译jni目录下的socketcan.cpp
请注意Makefile中的JAVA_HOME路径是否正确
在jni目录下运行make all即可编译对应平台的so包

- 16KB页大小兼容说明
```agsl
Android:
- 这个工程已经固定为 NDK 30.0.16248370，并通过
  -DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON
  生成兼容 16KB page size 的 .so。
- Android APK 内的 JNI 库由 externalNativeBuild 产出，不是
  composeResources/files/native/arm64-v8a 下面那份资源库。

Linux:
- x86_64 默认使用 16KB 对齐链接:
  make all
- 如果目标是 arm64 Linux，默认保持 64KB 对齐；如果你的目标系统是 16KB 页，
  可以显式指定:
  make MAX_PAGE_SIZE=16384 all

验证:
- Android/Linux 都可以用 readelf 或 llvm-readelf 检查:
  readelf -l libsocketcan.so
- 重点看 Program Headers 里的 LOAD Align，16KB 应该是 0x4000，
  64KB 应该是 0x10000。
```

- linux debian安装好deb包可以用sudo命令运行
sudo /opt/socketcan/bin/SocketCan


TODO android版本 需要改造成普通app，系统增加权限
