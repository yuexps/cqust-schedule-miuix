package top.msfxp.schedule.platform

import androidx.compose.ui.graphics.ImageBitmap

// 自定义壁纸库最大保留数量
const val MAX_CUSTOM_WALLPAPERS = 5

// 自定义壁纸条目
data class CustomWallpaperEntry(
    val id: String,
    val bitmap: ImageBitmap
)

// 跨平台壁纸本地持久化接口
interface PlatformWallpaperStorage {
    fun hasWallpaperFile(): Boolean
    suspend fun loadWallpaperImage(): ImageBitmap?
    suspend fun saveWallpaperBytes(bytes: ByteArray): ImageBitmap?
    suspend fun clearWallpaperFile(): Boolean
    suspend fun listCustomWallpapers(): List<CustomWallpaperEntry> = emptyList()
    suspend fun addCustomWallpaper(bytes: ByteArray): CustomWallpaperEntry? = null
    suspend fun deleteCustomWallpaper(id: String): Boolean = false
    suspend fun selectCustomWallpaper(id: String): ImageBitmap? = null
    suspend fun readCustomWallpaperBytes(id: String): ByteArray? = null
}
