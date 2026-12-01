## 注意：以下命令在linux需要用sudo权限运行，Android使用`System`权限运行    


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
sdkmanager --install "ndk;27.0.12077973"
sdkmanager --install "cmake;3.22.1"
```

## Android 打包

在 Windows 执行 `.\gradlew.bat :androidApp:assembleRelease`，在 Linux 执行
`./gradlew :androidApp:assembleRelease`。一次构建生成两个使用项目签名配置的 APK：

| Flavor | applicationId | 产物目录 |
| --- | --- | --- |
| `original` | `com.example.socketcan` | `androidApp/build/outputs/apk/original/release/` |
| `androidSettings` | `android.test.settings` | `androidApp/build/outputs/apk/androidSettings/release/` |

两个 Release APK 也会自动汇总到项目根目录的 `build/v<版本号>/`，例如 `build/v3.1.0/`。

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
- 这个工程已经固定为 NDK 27.0.12077973，并通过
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
