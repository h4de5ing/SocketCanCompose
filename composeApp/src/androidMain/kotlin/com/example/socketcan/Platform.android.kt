package com.example.socketcan

import android.can.CanManager
import android.content.Context
import android.os.Build
import android.os.Process
import android.os.INetworkManagementService
import android.os.ServiceManager
import java.net.NetworkInterface

class AndroidPlatform : Platform {
    override val canError get() = controlError
    override val os: String = System.getProperty("os.name") ?: ""
    override val arch: String = System.getProperty("os.arch") ?: ""
}

actual fun getPlatform(): Platform = AndroidPlatform()
private lateinit var appContext: Context
private val systemUid get() = Process.myUid() % 100000 == Process.SYSTEM_UID
@Volatile private var controlError: String? = null

fun initializeCan(context: Context) {
    appContext = context.applicationContext
}

// 将隐藏 API 和厂商类隔离，旧固件加载系统分支时无需解析 CanManager。
private object LegacyCan {
    fun service() = INetworkManagementService.Stub.asInterface(
        ServiceManager.getService("network_management")
    )
    fun bitrateMethod() = service().javaClass.getMethod(
        "setCanInterfaceBitrate", String::class.java, Int::class.javaPrimitiveType
    )
}

private object FirmwareCan {
    fun service(): CanManager {
        check(Build.VERSION.SDK_INT >= 36) { "普通应用需要 Android 16 及以上固件" }
        return appContext.getSystemService(CanManager.SERVICE_KEY) as? CanManager
            ?: error("固件未集成 CanManager 服务")
    }
}

private fun <T> control(fallback: T, action: () -> T): T {
    controlError = try {
        val result = action()
        controlError = null
        return result
    } catch (e: SecurityException) {
        "系统拒绝 CAN 访问权限：${e.message}"
    } catch (e: LinkageError) {
        "固件缺少 CAN 接口：${e.message}"
    } catch (e: Exception) {
        e.message ?: "CAN 服务调用失败"
    }
    return fallback
}

actual fun isCanUp(name: String): Boolean = control(false) {
    if (systemUid) NetworkInterface.getByName(name)?.isUp == true
    else FirmwareCan.service().isUp(name)
}

actual fun setCanUp(name: String, onCanUp: (Boolean) -> Unit) {
    onCanUp(control(false) {
        if (systemUid) LegacyCan.service().setInterfaceUp(name) else FirmwareCan.service().up(name)
        true
    })
}

actual fun setCanDown(name: String, onCanDown: (Boolean) -> Unit) {
    onCanDown(control(false) {
        if (systemUid) LegacyCan.service().setInterfaceDown(name) else FirmwareCan.service().down(name)
        true
    })
}

actual fun needUpdateSystem(): Boolean = control(true) {
    // 厂商接口没有单独的 SDK 权限，以只读调用检查服务访问权限。
    if (systemUid) LegacyCan.bitrateMethod() else FirmwareCan.service().listInterfaces()
    false
}

actual fun setCanBaudRate(name: String, baudRate: Int, onCanBaudRate: (Boolean) -> Unit) {
    onCanBaudRate(control(false) {
        if (systemUid) {
            LegacyCan.bitrateMethod().invoke(LegacyCan.service(), name, baudRate)
        } else {
            val manager = FirmwareCan.service()
            check(!manager.isUp(name)) { "请先关闭 $name 再设置波特率" }
            manager.setBitrate(name, baudRate)
        }
        true
    })
}

actual fun getCanList(): List<String> = control(emptyList()) {
    if (systemUid) LegacyCan.service().listInterfaces().filter { it.contains("can") }.sorted()
    else FirmwareCan.service().listInterfaces().sorted()
}

actual fun canOpen(canName: String): Int {
    return SocketCAN.socketcanOpen(canName)
}

actual fun canClose(socketFd: Int): Int {
    return SocketCAN.socketcanClose(socketFd)
}

actual fun canRead(socketFd: Int): LongArray? = SocketCAN.socketcanRead(socketFd)

actual fun canWrite(
    socketFd: Int,
    canId: Long,
    isExtended: Boolean,
    isRemote: Boolean,
    dateLength: Int,
    data: ByteArray
): Int {
    return SocketCAN.socketcanWrite(socketFd, canId, isExtended, isRemote, dateLength, data)
}
