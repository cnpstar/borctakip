package com.example.ui

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.AppIconStyle
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

object AppIconManager {

    const val CUSTOM_ICON_FILE_NAME = "custom_app_icon.png"
    private const val TARGET_ICON_SIZE_PX = 512
    private const val MAX_DECODE_DIMENSION = 2048

    private val ALL_BUILTIN_ALIASES: List<String> = AppIconStyle.entries
        .mapNotNull { it.aliasClassName }

    fun getDrawableResForStyle(style: AppIconStyle): Int = when (style) {
        AppIconStyle.DEFAULT -> R.mipmap.ic_launcher
        AppIconStyle.OBSIDIAN_GOLD -> R.drawable.ic_app_icon_obsidian
        AppIconStyle.EMERALD_VAULT -> R.drawable.ic_app_icon_emerald
        AppIconStyle.BOSPHORUS_NAVY -> R.drawable.ic_app_icon_navy
        AppIconStyle.STEALTH_CALC -> R.drawable.ic_app_icon_calc
        AppIconStyle.STEALTH_NOTES -> R.drawable.ic_app_icon_notes
        AppIconStyle.CUSTOM_GALLERY -> R.mipmap.ic_launcher
    }

    /**
     * Pure `<vector>` (background, foreground) drawable resource pairs safe for Jetpack Compose
     * `painterResource(...)` on all Android API levels (avoids adaptive-icon/layer-list crashes).
     */
    fun getPreviewVectorLayers(style: AppIconStyle): Pair<Int, Int> = when (style) {
        AppIconStyle.DEFAULT, AppIconStyle.CUSTOM_GALLERY ->
            R.drawable.ic_launcher_background to R.drawable.ic_launcher_foreground
        AppIconStyle.OBSIDIAN_GOLD ->
            R.drawable.ic_app_icon_obsidian_bg to R.drawable.ic_app_icon_obsidian_fg
        AppIconStyle.EMERALD_VAULT ->
            R.drawable.ic_app_icon_emerald_bg to R.drawable.ic_app_icon_emerald_fg
        AppIconStyle.BOSPHORUS_NAVY ->
            R.drawable.ic_app_icon_navy_bg to R.drawable.ic_app_icon_navy_fg
        AppIconStyle.STEALTH_CALC ->
            R.drawable.ic_app_icon_calc_bg to R.drawable.ic_app_icon_calc_fg
        AppIconStyle.STEALTH_NOTES ->
            R.drawable.ic_app_icon_notes_bg to R.drawable.ic_app_icon_notes_fg
    }

    /**
     * Switches the active launcher `<activity-alias>`.
     * Always enables the target alias FIRST so the launcher never loses all entry points.
     */
    fun applyLauncherIconStyle(context: Context, style: AppIconStyle) {
        val pm = context.packageManager
        val pkg = context.packageName
        if (style == AppIconStyle.CUSTOM_GALLERY) {
            // Keep whichever built-in alias is already enabled; ensure default is enabled if none.
            val anyEnabled = ALL_BUILTIN_ALIASES.any { alias ->
                val state = pm.getComponentEnabledSetting(ComponentName(pkg, alias))
                state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                    (alias == AppIconStyle.DEFAULT.aliasClassName &&
                        state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            }
            if (!anyEnabled) {
                applyLauncherIconStyle(context, AppIconStyle.DEFAULT)
            }
            return
        }

        val targetAlias = style.aliasClassName ?: return
        runCatching {
            pm.setComponentEnabledSetting(
                ComponentName(pkg, targetAlias),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            ALL_BUILTIN_ALIASES.filter { it != targetAlias }.forEach { alias ->
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, alias),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }

    /**
     * Safely decodes an image URI with bounded sampling, center-crops into a 512x512 square PNG,
     * and stores it privately under `filesDir/custom_app_icon.png`.
     */
    fun saveCustomIconFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: error("Görsel okunamadı.")

        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        require(srcW > 0 && srcH > 0) { "Geçersiz görsel dosyası." }

        var sampleSize = 1
        while (srcW / sampleSize > MAX_DECODE_DIMENSION || srcH / sampleSize > MAX_DECODE_DIMENSION) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: error("Görsel çözümlenemedi.")

        val square = centerCropAndScale(decoded, TARGET_ICON_SIZE_PX)
        if (square !== decoded) decoded.recycle()

        val outFile = File(context.filesDir, CUSTOM_ICON_FILE_NAME)
        FileOutputStream(outFile).use { fos ->
            if (!square.compress(Bitmap.CompressFormat.PNG, 95, fos)) {
                error("Görsel kaydedilemedi.")
            }
        }
        square.recycle()
        outFile.absolutePath
    }

    fun clearCustomIconFile(context: Context) {
        runCatching { File(context.filesDir, CUSTOM_ICON_FILE_NAME).delete() }
    }

    fun loadCustomIconBitmap(path: String): Bitmap? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    fun renderIconBitmapForShortcut(
        context: Context,
        style: AppIconStyle,
        customIconPath: String,
    ): Bitmap {
        if (style == AppIconStyle.CUSTOM_GALLERY) {
            loadCustomIconBitmap(customIconPath)?.let { return it }
        }
        val resId = getDrawableResForStyle(style)
        val drawable = ContextCompat.getDrawable(context, resId)
        if (drawable != null) {
            val size = 256
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            return bmp
        }
        return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
    }

    /**
     * Updates the Recent Apps (Recents) card label and icon immediately.
     */
    @Suppress("DEPRECATION")
    fun updateTaskDescription(
        activity: Activity,
        appName: String,
        style: AppIconStyle,
        customIconPath: String,
    ) {
        runCatching {
            val label = appName.trim().ifBlank { "VadePlan" }
            val customBmp = if (style == AppIconStyle.CUSTOM_GALLERY) {
                loadCustomIconBitmap(customIconPath)
            } else {
                null
            }
            if (customBmp != null) {
                activity.setTaskDescription(ActivityManager.TaskDescription(label, customBmp))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val desc = ActivityManager.TaskDescription.Builder()
                    .setLabel(label)
                    .setIcon(getDrawableResForStyle(style))
                    .build()
                activity.setTaskDescription(desc)
            } else {
                val iconBmp = renderIconBitmapForShortcut(activity, style, customIconPath)
                activity.setTaskDescription(ActivityManager.TaskDescription(label, iconBmp))
            }
        }
    }

    /**
     * Resolves the currently enabled exported launcher `<activity-alias>` class name.
     */
    fun resolveActiveLauncherAlias(context: Context): String {
        val pm = context.packageManager
        val pkg = context.packageName
        val defaultAlias = AppIconStyle.DEFAULT.aliasClassName ?: "com.example.LauncherDefault"
        return ALL_BUILTIN_ALIASES.firstOrNull { alias ->
            val state = runCatching { pm.getComponentEnabledSetting(ComponentName(pkg, alias)) }
                .getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (alias == defaultAlias && state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        } ?: defaultAlias
    }

    /**
     * Pins a custom shortcut with the user's chosen gallery icon (or built-in style) and custom app name.
     * Targets the active exported launcher alias so MainActivity remains safely non-exported.
     */
    fun pinCustomHomeShortcut(
        context: Context,
        appName: String,
        style: AppIconStyle,
        customIconPath: String,
    ): Result<Boolean> = runCatching {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            error("Cihaz başlatıcınız ana ekrana özel kısayol sabitlemeyi desteklemiyor.")
        }
        val cleanName = appName.trim().ifBlank { "VadePlan" }.take(24)
        val bmp = renderIconBitmapForShortcut(context, style, customIconPath)
        val activeAlias = resolveActiveLauncherAlias(context)
        val launchIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(context.packageName, activeAlias)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val shortcutId = "vadeplan_custom_${style.key}_${cleanName.hashCode()}"
        val shortcut = ShortcutInfoCompat.Builder(context, shortcutId)
            .setShortLabel(cleanName)
            .setLongLabel(cleanName)
            .setIcon(IconCompat.createWithBitmap(bmp))
            .setIntent(launchIntent)
            .build()
        ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    }

    private fun centerCropAndScale(src: Bitmap, targetSize: Int): Bitmap {
        val side = min(src.width, src.height)
        val x = (src.width - side) / 2
        val y = (src.height - side) / 2
        val cropped = Bitmap.createBitmap(src, x, y, side, side)
        val scaled = if (side == targetSize) cropped else Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
        if (cropped !== src && cropped !== scaled) cropped.recycle()
        return scaled
    }
}

@Composable
fun AppIconPreview(
    style: AppIconStyle,
    customBitmap: ImageBitmap?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    if (style == AppIconStyle.CUSTOM_GALLERY && customBitmap != null) {
        Image(
            bitmap = customBitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        val (bgRes, fgRes) = AppIconManager.getPreviewVectorLayers(style)
        Box(modifier = modifier) {
            Image(
                painter = painterResource(bgRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Image(
                painter = painterResource(fgRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
