package top.msfxp.schedule.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.jetbrains.skia.Image
import platform.CoreGraphics.CGImageCreateWithImageInRect
import platform.CoreGraphics.CGImageGetHeight
import platform.CoreGraphics.CGImageGetWidth
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIAdaptivePresentationControllerDelegateProtocol
import platform.UIKit.UIApplication
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIPresentationController
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.presentationController
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.posix.memcpy
import top.msfxp.schedule.ui.settings.subscreens.WallpaperCropRegion
import top.msfxp.schedule.util.iosCoroutineExceptionHandler

private const val MAX_IOS_WALLPAPER_DIMENSION = 2560.0

// 后台图像处理协程作用域
private val iosImageProcessingScope = CoroutineScope(SupervisorJob() + iosCoroutineExceptionHandler + Dispatchers.Default)

// 保持选图代理存活，避免 UIKit 弱引用导致回调丢失
private var activePickerDelegate: NSObject? = null

// 调起 iOS 相册选图并返回降采样后的 JPEG 字节
fun launchIosImagePicker(onResult: (ByteArray?) -> Unit) {
    // UIKit 展示必须在主线程执行
    dispatch_async(dispatch_get_main_queue()) {
        runCatching { presentImagePicker(onResult) }
            .onFailure {
                activePickerDelegate = null
                runCatching { onResult(null) }
            }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun presentImagePicker(onResult: (ByteArray?) -> Unit) {
    val presenter = resolveTopViewController()
    if (presenter == null) {
        onResult(null)
        return
    }
    // 以 UIKit 实际展示状态判断，避免历史代理残留导致后续无法再次选图
    if (presenter.presentedViewController is UIImagePickerController) return
    activePickerDelegate = null
    val pickerDelegate = ImagePickerDelegate { bytes ->
        activePickerDelegate = null
        runCatching { onResult(bytes) }
    }
    activePickerDelegate = pickerDelegate
    val picker = UIImagePickerController()
    picker.delegate = pickerDelegate
    picker.presentationController?.delegate = pickerDelegate
    presenter.presentViewController(picker, animated = true, completion = null)
}

// 定位当前窗口上的最上层视图控制器
private fun resolveTopViewController(): UIViewController? {
    val windows = UIApplication.sharedApplication.connectedScenes
        .filterIsInstance<UIWindowScene>()
        .flatMap { scene -> scene.windows.filterIsInstance<UIWindow>() }
    var current = (windows.firstOrNull { it.keyWindow } ?: windows.firstOrNull())
        ?.rootViewController ?: return null
    while (current.presentedViewController != null) {
        current = current.presentedViewController ?: return current
    }
    return current
}

// 相册选图回调代理
@OptIn(ExperimentalForeignApi::class)
private class ImagePickerDelegate(
    private val onResult: (ByteArray?) -> Unit
) : NSObject(),
    UIImagePickerControllerDelegateProtocol,
    UINavigationControllerDelegateProtocol,
    UIAdaptivePresentationControllerDelegateProtocol {

    private var completed = false

    private fun finishOnce(bytes: ByteArray?) {
        if (completed) return
        completed = true
        onResult(bytes)
    }

    override fun imagePickerController(
        picker: UIImagePickerController,
        didFinishPickingMediaWithInfo: Map<Any?, *>
    ) {
        runCatching {
            val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
            picker.dismissViewControllerAnimated(true, null)
            if (image == null) {
                finishOnce(null)
                return
            }
            iosImageProcessingScope.launch {
                val bytes = runCatching {
                    val normalized = normalizeAndDownscaleImage(image, MAX_IOS_WALLPAPER_DIMENSION)
                    UIImageJPEGRepresentation(normalized, 0.9)?.toByteArray()
                }.getOrNull()
                dispatch_async(dispatch_get_main_queue()) {
                    runCatching { finishOnce(bytes) }
                }
            }
        }.onFailure {
            runCatching { picker.dismissViewControllerAnimated(true, null) }
            runCatching { finishOnce(null) }
        }
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        runCatching {
            picker.dismissViewControllerAnimated(true, null)
            finishOnce(null)
        }
    }

    override fun presentationControllerDidDismiss(presentationController: UIPresentationController) {
        runCatching { finishOnce(null) }
    }
}

// 按 EXIF 方向重绘并限制最大像素边长
@OptIn(ExperimentalForeignApi::class)
private fun normalizeAndDownscaleImage(image: UIImage, maxDimension: Double): UIImage {
    val (logicalWidth, logicalHeight) = image.size.useContents { width to height }
    val scale = image.scale.takeIf { it > 0.0 } ?: 1.0
    val pixelWidth = logicalWidth * scale
    val pixelHeight = logicalHeight * scale
    if (pixelWidth <= 0.0 || pixelHeight <= 0.0) return image

    val ratio = minOf(1.0, maxDimension / maxOf(pixelWidth, pixelHeight))
    val targetWidth = (pixelWidth * ratio).coerceAtLeast(1.0)
    val targetHeight = (pixelHeight * ratio).coerceAtLeast(1.0)

    UIGraphicsBeginImageContextWithOptions(CGSizeMake(targetWidth, targetHeight), false, 1.0)
    return try {
        image.drawInRect(CGRectMake(0.0, 0.0, targetWidth, targetHeight))
        UIGraphicsGetImageFromCurrentImageContext() ?: image
    } finally {
        UIGraphicsEndImageContext()
    }
}

// NSData 转 Kotlin 字节数组
@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    val srcBytes = bytes ?: return ByteArray(0)
    if (size <= 0) return ByteArray(0)
    return ByteArray(size).also { out ->
        out.usePinned { pinned -> memcpy(pinned.addressOf(0), srcBytes, length) }
    }
}

// 解码图片字节为 Compose 位图（用于裁剪预览）
fun decodeIosImageBitmap(bytes: ByteArray): ImageBitmap? {
    if (bytes.isEmpty()) return null
    return runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()
}

// 按归一化区域裁剪图片字节并编码为 JPEG
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
fun cropIosImageToJpegBytes(sourceBytes: ByteArray, region: WallpaperCropRegion): ByteArray? {
    if (sourceBytes.isEmpty()) return null
    val source = sourceBytes.usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = sourceBytes.size.toULong())
    }
    val uiImage = UIImage(data = source) ?: return null
    val cgImage = uiImage.CGImage ?: return null
    val fullWidth = CGImageGetWidth(cgImage).toDouble()
    val fullHeight = CGImageGetHeight(cgImage).toDouble()
    if (fullWidth <= 0.0 || fullHeight <= 0.0) return null

    val left = (region.left * fullWidth).coerceIn(0.0, fullWidth - 1.0)
    val top = (region.top * fullHeight).coerceIn(0.0, fullHeight - 1.0)
    val width = (region.width * fullWidth).coerceIn(1.0, fullWidth - left)
    val height = (region.height * fullHeight).coerceIn(1.0, fullHeight - top)

    val cropRect = CGRectMake(left, top, width, height)
    val croppedRef = CGImageCreateWithImageInRect(cgImage, cropRect) ?: return null
    return try {
        val croppedImage = UIImage.imageWithCGImage(croppedRef)
        UIImageJPEGRepresentation(croppedImage, 0.92)?.toByteArray()
    } finally {
        CGImageRelease(croppedRef)
    }
}
