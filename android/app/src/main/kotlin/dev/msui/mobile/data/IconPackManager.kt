package dev.msui.mobile.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import dev.msui.mobile.core.IconShape
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream

data class IconPackInfo(
    val packageName: String,
    val label: String,
)

/**
 * Clean-room third-party icon pack loader supporting the standard `appfilter.xml`
 * convention (`org.adw.launcher.THEMES`, `com.novalauncher.THEME`, `com.anddoes.launcher.THEME`)
 * plus adaptive icon shaping (circle, rounded square, squircle).
 */
class IconPackManager(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager

    private var loadedPackage: String = ""
    private var packResources: Resources? = null
    private val componentMap = HashMap<String, String>()
    private val iconBacks = ArrayList<String>()
    private var iconMaskName: String? = null
    private var iconUponName: String? = null
    private var iconScale: Float = 1.0f

    fun discoverIconPacks(): List<IconPackInfo> {
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.anddoes.launcher.THEME",
        )
        val seen = LinkedHashMap<String, IconPackInfo>()
        for (action in actions) {
            val intent = Intent(action)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                packageManager.queryIntentActivities(intent, 0)
            }
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || seen.containsKey(pkg)) continue
                val label = info.loadLabel(packageManager)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                seen[pkg] = IconPackInfo(pkg, label)
            }
        }
        return seen.values.sortedBy { it.label.lowercase() }
    }

    @Synchronized
    fun ensureLoaded(iconPackPackage: String) {
        if (iconPackPackage == loadedPackage) return
        clear()
        if (iconPackPackage.isBlank()) return

        val res = runCatching { packageManager.getResourcesForApplication(iconPackPackage) }
            .getOrNull() ?: return

        loadedPackage = iconPackPackage
        packResources = res

        // Prefer res/xml/appfilter.xml, fall back to assets/appfilter.xml
        val xmlResId = res.getIdentifier("appfilter", "xml", iconPackPackage)
        if (xmlResId != 0) {
            runCatching {
                res.getXml(xmlResId).use { parser ->
                    parseAppFilter(parser)
                }
            }
        } else {
            runCatching {
                res.assets.open("appfilter.xml").use { stream ->
                    parseAppFilterStream(stream)
                }
            }
        }
    }

    @Synchronized
    fun clear() {
        loadedPackage = ""
        packResources = null
        componentMap.clear()
        iconBacks.clear()
        iconMaskName = null
        iconUponName = null
        iconScale = 1.0f
    }

    private fun parseAppFilterStream(stream: InputStream) {
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(stream, "UTF-8")
        parseAppFilter(parser)
    }

    private fun parseAppFilter(parser: XmlPullParser) {
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "item" -> {
                        val component = parser.getAttributeValue(null, "component")
                        val drawable = parser.getAttributeValue(null, "drawable")
                        if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                            componentMap[normalizeComponentKey(component)] = drawable
                        }
                    }
                    "iconback" -> {
                        for (i in 0 until parser.attributeCount) {
                            val value = parser.getAttributeValue(i)
                            if (!value.isNullOrBlank()) iconBacks.add(value)
                        }
                    }
                    "iconmask" -> {
                        iconMaskName = parser.getAttributeValue(null, "img1")
                            ?: parser.getAttributeValue(null, "img")
                    }
                    "iconupon" -> {
                        iconUponName = parser.getAttributeValue(null, "img1")
                            ?: parser.getAttributeValue(null, "img")
                    }
                    "scale" -> {
                        parser.getAttributeValue(null, "factor")?.toFloatOrNull()?.let {
                            iconScale = it.coerceIn(0.4f, 1.4f)
                        }
                    }
                }
            }
            event = parser.next()
        }
    }

    private fun normalizeComponentKey(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("ComponentInfo{") && trimmed.endsWith("}")) {
            trimmed.substring("ComponentInfo{".length, trimmed.length - 1)
        } else {
            trimmed
        }
    }

    fun loadPackDrawable(component: ComponentName): Drawable? {
        val pkg = loadedPackage.ifBlank { return null }
        val res = packResources ?: return null
        val fullKey = "${component.packageName}/${component.className}"
        val shortKey = "${component.packageName}/.${component.className.substringAfterLast('.')}"
        val drawableName = componentMap[fullKey] ?: componentMap[shortKey] ?: return null
        return loadNamedDrawable(res, pkg, drawableName)
    }

    fun renderIconBitmap(
        originalDrawable: Drawable,
        component: ComponentName,
        iconPackPackage: String,
        shape: IconShape,
        sizePx: Int,
    ): Bitmap {
        ensureLoaded(iconPackPackage)

        if (iconPackPackage.isNotBlank()) {
            loadPackDrawable(component)?.let { packDrawable ->
                return packDrawable.toBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            }
            val masked = applyIconPackFallback(originalDrawable, sizePx)
            if (masked != null) return masked
        }

        return shapeDrawable(originalDrawable, shape, sizePx)
    }

    private fun applyIconPackFallback(original: Drawable, sizePx: Int): Bitmap? {
        val res = packResources ?: return null
        val pkg = loadedPackage.ifBlank { return null }
        if (iconBacks.isEmpty() && iconMaskName == null && iconUponName == null) return null

        val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val backBitmap = iconBacks.firstOrNull()?.let { loadNamedDrawable(res, pkg, it) }
            ?.toBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)

        if (backBitmap != null) {
            canvas.drawBitmap(backBitmap, 0f, 0f, null)
        }

        val scaledSize = (sizePx * iconScale).toInt().coerceAtLeast(1)
        val origBitmap = original.toBitmap(scaledSize, scaledSize, Bitmap.Config.ARGB_8888)
        val left = (sizePx - scaledSize) / 2f
        val top = (sizePx - scaledSize) / 2f

        val maskDrawable = iconMaskName?.let { loadNamedDrawable(res, pkg, it) }
        if (maskDrawable != null) {
            val layer = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val layerCanvas = Canvas(layer)
            layerCanvas.drawBitmap(origBitmap, left, top, null)
            val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            }
            val maskBmp = maskDrawable.toBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            layerCanvas.drawBitmap(maskBmp, 0f, 0f, maskPaint)
            canvas.drawBitmap(layer, 0f, 0f, null)
            layer.recycle()
            maskBmp.recycle()
        } else {
            canvas.drawBitmap(origBitmap, left, top, null)
        }

        iconUponName?.let { loadNamedDrawable(res, pkg, it) }
            ?.toBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            ?.let { uponBmp ->
                canvas.drawBitmap(uponBmp, 0f, 0f, null)
                uponBmp.recycle()
            }

        origBitmap.recycle()
        backBitmap?.recycle()
        return output
    }

    private fun loadNamedDrawable(res: Resources, pkg: String, name: String): Drawable? {
        val id = res.getIdentifier(name, "drawable", pkg)
        if (id == 0) return null
        return runCatching { ResourcesCompat.getDrawable(res, id, null) }.getOrNull()
    }

    private fun shapeDrawable(drawable: Drawable, shape: IconShape, sizePx: Int): Bitmap {
        if (shape == IconShape.ORIGINAL) {
            return drawable.toBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        }

        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val clipPath = buildShapePath(shape, sizePx.toFloat())
        canvas.save()
        canvas.clipPath(clipPath)

        if (drawable is AdaptiveIconDrawable) {
            val inset = (sizePx * 0.25f).toInt()
            drawable.background?.let { bg ->
                bg.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
                bg.draw(canvas)
            }
            drawable.foreground?.let { fg ->
                fg.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
                fg.draw(canvas)
            }
        } else {
            val drawn = drawable.toBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val matrix = Matrix().apply { setScale(1f, 1f) }
            canvas.drawBitmap(drawn, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            drawn.recycle()
        }

        canvas.restore()
        return bitmap
    }

    private fun buildShapePath(shape: IconShape, size: Float): Path = Path().apply {
        val rect = RectF(0f, 0f, size, size)
        when (shape) {
            IconShape.CIRCLE -> addOval(rect, Path.Direction.CW)
            IconShape.ROUNDED -> {
                val r = size * 0.22f
                addRoundRect(rect, r, r, Path.Direction.CW)
            }
            IconShape.SQUIRCLE -> {
                val r = size * 0.34f
                addRoundRect(rect, r, r, Path.Direction.CW)
            }
            IconShape.ORIGINAL -> addRect(rect, Path.Direction.CW)
        }
    }
}
