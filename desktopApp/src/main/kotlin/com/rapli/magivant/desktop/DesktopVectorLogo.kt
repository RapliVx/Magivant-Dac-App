package com.rapli.magivant.desktop

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.unit.dp
import org.w3c.dom.Element
import java.io.InputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.min

private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
private const val DEFAULT_LOGO_XML_RESOURCE = "ic_launcher_foreground.xml"

internal data class ParsedVectorPath(
    val pathData: String,
    val fillColor: Color
)

internal data class ParsedVectorDrawable(
    val viewportWidth: Float,
    val viewportHeight: Float,
    val paths: List<ParsedVectorPath>
)

internal fun parseAndroidVectorXml(input: InputStream): ParsedVectorDrawable? {
    val factory = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        isExpandEntityReferences = false
    }
    val document = factory.newDocumentBuilder().parse(input)
    val root = document.documentElement ?: return null
    val viewportWidth = root.androidAttr("viewportWidth")?.toFloatOrNull() ?: return null
    val viewportHeight = root.androidAttr("viewportHeight")?.toFloatOrNull() ?: return null
    if (viewportWidth <= 0f || viewportHeight <= 0f) return null

    val nodes = root.getElementsByTagName("path")
    val paths = ArrayList<ParsedVectorPath>(nodes.length)
    for (i in 0 until nodes.length) {
        val element = nodes.item(i) as? Element ?: continue
        val pathData = element.androidAttr("pathData")?.takeIf(String::isNotBlank) ?: continue
        val fillColor = element.androidAttr("fillColor")?.let(::parseAndroidColor) ?: Color.Black
        paths.add(ParsedVectorPath(pathData = pathData, fillColor = fillColor))
    }
    if (paths.isEmpty()) return null
    return ParsedVectorDrawable(
        viewportWidth = viewportWidth,
        viewportHeight = viewportHeight,
        paths = paths
    )
}

fun loadMagivantLogoVector(resourceName: String = DEFAULT_LOGO_XML_RESOURCE): ImageVector? = runCatching {
    val classLoader = Thread.currentThread().contextClassLoader
        ?: ParsedVectorDrawable::class.java.classLoader
        ?: ClassLoader.getSystemClassLoader()
    val stream = classLoader.getResourceAsStream(resourceName)
        ?: return null
    val parsed = stream.use(::parseAndroidVectorXml) ?: return null
    val builder = ImageVector.Builder(
        name = "MagivantLogo",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = parsed.viewportWidth,
        viewportHeight = parsed.viewportHeight
    )
    for (path in parsed.paths) {
        val nodes = PathParser().parsePathString(path.pathData).toNodes()
        builder.addPath(
            pathData = nodes,
            fill = SolidColor(path.fillColor)
        )
    }
    builder.build()
}.getOrNull()

fun loadMagivantWindowIconPainter(resourceName: String = DEFAULT_LOGO_XML_RESOURCE): Painter? = runCatching {
    val classLoader = Thread.currentThread().contextClassLoader
        ?: ParsedVectorDrawable::class.java.classLoader
        ?: ClassLoader.getSystemClassLoader()
    val stream = classLoader.getResourceAsStream(resourceName)
        ?: return null
    val parsed = stream.use(::parseAndroidVectorXml) ?: return null
    val nodePaths = parsed.paths.map { path ->
        PathParser().parsePathString(path.pathData).toNodes() to path.fillColor
    }
    VectorLogoWindowPainter(
        viewportWidth = parsed.viewportWidth,
        viewportHeight = parsed.viewportHeight,
        nodePaths = nodePaths
    )
}.getOrNull()

private class VectorLogoWindowPainter(
    private val viewportWidth: Float,
    private val viewportHeight: Float,
    private val nodePaths: List<Pair<List<PathNode>, Color>>,
    private val logoScale: Float = 1.35f
) : Painter() {
    override val intrinsicSize: Size = Size(viewportWidth, viewportHeight)
    private val compiledPaths: List<Pair<Path, Color>> by lazy {
        nodePaths.map { (nodes, color) -> nodes.toPath() to color }
    }

    override fun DrawScope.onDraw() {
        val corner = min(size.width, size.height) * 0.22f
        drawRoundRect(
            color = Color.White,
            cornerRadius = CornerRadius(corner, corner)
        )
        val baseScale = min(size.width / viewportWidth, size.height / viewportHeight) * logoScale
        val offsetX = (size.width - viewportWidth * baseScale) / 2f
        val offsetY = (size.height - viewportHeight * baseScale) / 2f
        translate(left = offsetX, top = offsetY) {
            scale(scaleX = baseScale, scaleY = baseScale, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                for ((path, color) in compiledPaths) {
                    drawPath(path = path, color = color)
                }
            }
        }
    }
}

private fun Element.androidAttr(name: String): String? {
    val byNs = getAttributeNS(ANDROID_NS, name)
    if (byNs.isNotEmpty()) return byNs
    val byPrefix = getAttribute("android:$name")
    if (byPrefix.isNotEmpty()) return byPrefix
    return getAttribute(name).takeIf(String::isNotEmpty)
}

private fun parseAndroidColor(raw: String): Color? {
    val hex = raw.trim().removePrefix("#")
    return when (hex.length) {
        6 -> hex.toIntOrNull(16)?.let { Color(0xFF000000.toInt() or it) }
        8 -> hex.toLongOrNull(16)?.let { Color(it.toInt()) }
        else -> null
    }
}
