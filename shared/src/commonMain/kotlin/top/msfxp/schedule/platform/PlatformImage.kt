package top.msfxp.schedule.platform

import androidx.compose.ui.graphics.ImageBitmap

// 将编码后的图片字节数组解码为 Compose ImageBitmap
expect fun decodeImageBitmap(bytes: ByteArray): ImageBitmap?
