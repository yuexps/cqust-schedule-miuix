package top.msfxp.schedule.platform

import androidx.compose.ui.graphics.ImageBitmap
import top.msfxp.schedule.ui.decodeIosImageBitmap

// iOS 端解码图片字节数组
actual fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? = decodeIosImageBitmap(bytes)
