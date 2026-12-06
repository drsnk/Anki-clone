package com.example.data.anki

import android.graphics.BitmapFactory
import android.media.ExifInterface
import java.io.File
import java.util.Locale
import kotlin.math.abs

/**
 * Normalized image occlusion mask rectangle (coordinates in 0f..1f relative to image width/height).
 */
data class ImageOcclusionRect(
    val id: Int = 1,
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val isTarget: Boolean = true
) {
    fun clamped(): ImageOcclusionRect {
        val w = width.coerceIn(0.04f, 0.95f)
        val h = height.coerceIn(0.03f, 0.95f)
        val l = left.coerceIn(0f, (1f - w).coerceAtLeast(0f))
        val t = top.coerceIn(0f, (1f - h).coerceAtLeast(0f))
        return copy(left = l, top = t, width = w, height = h)
    }

    fun toAnkiToken(): String = String.format(
        Locale.US,
        "{{c%d::image-occlusion:rect:left=%.4f:top=%.4f:width=%.4f:height=%.4f:oi=%d}}",
        id,
        left,
        top,
        width,
        height,
        id
    )
}

data class ParsedImageOcclusionData(
    val headerPrompt: String,
    val targetOrd: Int,
    val rects: List<ImageOcclusionRect>
)

object ImageOcclusionHelper {

    private val ANKI_IO_RECT_REGEX = Regex(
        """\{\{c(\d+)::image-occlusion:rect:left=([0-9.]+):top=([0-9.]+):width=([0-9.]+):height=([0-9.]+)(?::[^}]*)?\}\}""",
        RegexOption.IGNORE_CASE
    )

    private val TARGET_TAG_REGEX = Regex("""\[io-target:(\d+)\]""", RegexOption.IGNORE_CASE)

    private val SVG_VIEWBOX_REGEX = Regex("""viewBox\s*=\s*["']\s*[0-9.-]+\s+[0-9.-]+\s+([0-9.]+)\s+([0-9.]+)\s*["']""", RegexOption.IGNORE_CASE)
    private val SVG_WIDTH_REGEX = Regex("""<svg[^>]*\bwidth\s*=\s*["']([0-9.]+)""", RegexOption.IGNORE_CASE)
    private val SVG_HEIGHT_REGEX = Regex("""<svg[^>]*\bheight\s*=\s*["']([0-9.]+)""", RegexOption.IGNORE_CASE)
    private val SVG_RECT_TAG_REGEX = Regex("""<rect\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val SVG_ELLIPSE_TAG_REGEX = Regex("""<ellipse\b[^>]*>""", RegexOption.IGNORE_CASE)

    fun containsAnkiOcclusionSyntax(text: String): Boolean =
        ANKI_IO_RECT_REGEX.containsMatchIn(text)

    fun isImageOcclusionSyntax(text: String): Boolean =
        containsAnkiOcclusionSyntax(text)

    /**
     * Computes the true width-to-height aspect ratio of an image file (raster or SVG),
     * accounting for EXIF rotation so card images fit the full card width while preserving
     * their exact native proportions.
     */
    fun resolveImageAspectRatio(file: File?): Float? {
        if (file == null || !file.exists()) return null
        return try {
            if (file.name.endsWith(".svg", ignoreCase = true)) {
                val content = file.readText(Charsets.UTF_8)
                val vb = SVG_VIEWBOX_REGEX.find(content)
                val w = vb?.groupValues?.getOrNull(1)?.toFloatOrNull()
                    ?: SVG_WIDTH_REGEX.find(content)?.groupValues?.getOrNull(1)?.toFloatOrNull()
                val h = vb?.groupValues?.getOrNull(2)?.toFloatOrNull()
                    ?: SVG_HEIGHT_REGEX.find(content)?.groupValues?.getOrNull(1)?.toFloatOrNull()
                if (w != null && h != null && w > 0f && h > 0f) {
                    (w / h).coerceIn(0.1f, 10f)
                } else {
                    null
                }
            } else {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, opts)
                var w = opts.outWidth
                var h = opts.outHeight
                if (w > 0 && h > 0) {
                    try {
                        val exif = ExifInterface(file.absolutePath)
                        val orientation = exif.getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                        if (orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
                            orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
                            orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
                            orientation == ExifInterface.ORIENTATION_TRANSVERSE
                        ) {
                            val tmp = w
                            w = h
                            h = tmp
                        }
                    } catch (_: Exception) {
                        // Ignore EXIF read failures on non-JPEG formats
                    }
                    (w.toFloat() / h.toFloat()).coerceIn(0.1f, 10f)
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Parses `front` text of an `image_occlusion` card into its clean human-readable prompt header,
     * active target ordinal, and normalized list of `ImageOcclusionRect`s.
     */
    fun parseFrontPayload(front: String): ParsedImageOcclusionData {
        val targetOrd = TARGET_TAG_REGEX.find(front)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?: 1

        val parsedRects = ANKI_IO_RECT_REGEX.findAll(front).mapNotNull { match ->
            val id = match.groupValues[1].toIntOrNull() ?: 1
            val left = match.groupValues[2].toFloatOrNull() ?: return@mapNotNull null
            val top = match.groupValues[3].toFloatOrNull() ?: return@mapNotNull null
            val width = match.groupValues[4].toFloatOrNull() ?: return@mapNotNull null
            val height = match.groupValues[5].toFloatOrNull() ?: return@mapNotNull null
            ImageOcclusionRect(
                id = id,
                left = left,
                top = top,
                width = width,
                height = height,
                isTarget = (id == targetOrd)
            ).clamped()
        }.toList()

        val cleanHeader = front
            .replace(ANKI_IO_RECT_REGEX, "")
            .replace(TARGET_TAG_REGEX, "")
            .trim()
            .ifBlank { "Identify the occluded region" }

        return ParsedImageOcclusionData(
            headerPrompt = cleanHeader,
            targetOrd = targetOrd,
            rects = parsedRects
        )
    }

    /**
     * Encodes the human-readable header prompt, target mask ordinal, and occlusion rectangles
     * into a single Anki 23.10+ compatible `front` string.
     */
    fun encodeFrontPayload(
        headerPrompt: String,
        targetOrd: Int,
        rects: List<ImageOcclusionRect>
    ): String {
        val cleanHeader = headerPrompt
            .replace(ANKI_IO_RECT_REGEX, "")
            .replace(TARGET_TAG_REGEX, "")
            .trim()
            .ifBlank { "Identify the occluded region" }

        if (rects.isEmpty()) return cleanHeader

        val tokens = rects.joinToString(" ") { it.clamped().toAnkiToken() }
        return "$cleanHeader\n[io-target:$targetOrd]\n$tokens"
    }

    /**
     * Parses an Anki "Image Occlusion Enhanced" SVG mask file (`-Q.svg` and optional `-A.svg`)
     * into normalized `ImageOcclusionRect` items so SVG masks render natively on Android Canvas.
     */
    fun parseSvgMaskFile(questionSvgFile: File?, answerSvgFile: File? = null): List<ImageOcclusionRect> {
        if (questionSvgFile == null || !questionSvgFile.exists() || !questionSvgFile.name.lowercase().endsWith(".svg")) {
            return emptyList()
        }
        return try {
            val qContent = questionSvgFile.readText(Charsets.UTF_8)
            val aContent = if (answerSvgFile != null && answerSvgFile.exists() && answerSvgFile.name.lowercase().endsWith(".svg")) {
                answerSvgFile.readText(Charsets.UTF_8)
            } else {
                ""
            }

            val viewBoxMatch = SVG_VIEWBOX_REGEX.find(qContent)
            val svgWidth = viewBoxMatch?.groupValues?.getOrNull(1)?.toFloatOrNull()
                ?: SVG_WIDTH_REGEX.find(qContent)?.groupValues?.getOrNull(1)?.toFloatOrNull()
                ?: 1000f
            val svgHeight = viewBoxMatch?.groupValues?.getOrNull(2)?.toFloatOrNull()
                ?: SVG_HEIGHT_REGEX.find(qContent)?.groupValues?.getOrNull(1)?.toFloatOrNull()
                ?: 1000f

            if (svgWidth <= 0f || svgHeight <= 0f) return emptyList()

            val answerRects = if (aContent.isNotBlank()) extractRawSvgShapes(aContent, svgWidth, svgHeight) else emptyList()
            val questionShapes = extractRawSvgShapes(qContent, svgWidth, svgHeight)

            questionShapes.mapIndexed { index, raw ->
                // A shape in Question Mask is the target mask if:
                // 1) It has class="qshape" or red fill (#ff7e7e / #f00), OR
                // 2) Answer Mask exists and this shape is missing from the Answer Mask
                val missingInAnswer = answerRects.isNotEmpty() && answerRects.none { a ->
                    abs(a.left - raw.left) < 0.015f &&
                        abs(a.top - raw.top) < 0.015f &&
                        abs(a.width - raw.width) < 0.015f &&
                        abs(a.height - raw.height) < 0.015f
                }
                val isTarget = raw.isQuestionStyled || missingInAnswer || questionShapes.size == 1
                ImageOcclusionRect(
                    id = if (isTarget) 1 else (index + 2),
                    left = raw.left,
                    top = raw.top,
                    width = raw.width,
                    height = raw.height,
                    isTarget = isTarget
                ).clamped()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private data class RawSvgShape(
        val left: Float,
        val top: Float,
        val width: Float,
        val height: Float,
        val isQuestionStyled: Boolean
    )

    private fun extractRawSvgShapes(svgXml: String, svgW: Float, svgH: Float): List<RawSvgShape> {
        val shapes = mutableListOf<RawSvgShape>()

        fun attrFloat(tag: String, attr: String): Float? {
            val regex = Regex("""\b$attr\s*=\s*["']([0-9.-]+)""", RegexOption.IGNORE_CASE)
            return regex.find(tag)?.groupValues?.getOrNull(1)?.toFloatOrNull()
        }

        fun isQuestionTag(tag: String): Boolean {
            val lower = tag.lowercase()
            return lower.contains("qshape") ||
                lower.contains("#ff7e7e") ||
                lower.contains("#ff5252") ||
                lower.contains("#e05a47") ||
                lower.contains("rgb(255")
        }

        SVG_RECT_TAG_REGEX.findAll(svgXml).forEach { match ->
            val tag = match.value
            val x = attrFloat(tag, "x") ?: 0f
            val y = attrFloat(tag, "y") ?: 0f
            val w = attrFloat(tag, "width") ?: return@forEach
            val h = attrFloat(tag, "height") ?: return@forEach
            if (w > 1f && h > 1f) {
                shapes.add(
                    RawSvgShape(
                        left = (x / svgW).coerceIn(0f, 1f),
                        top = (y / svgH).coerceIn(0f, 1f),
                        width = (w / svgW).coerceIn(0.02f, 1f),
                        height = (h / svgH).coerceIn(0.02f, 1f),
                        isQuestionStyled = isQuestionTag(tag)
                    )
                )
            }
        }

        SVG_ELLIPSE_TAG_REGEX.findAll(svgXml).forEach { match ->
            val tag = match.value
            val cx = attrFloat(tag, "cx") ?: return@forEach
            val cy = attrFloat(tag, "cy") ?: return@forEach
            val rx = attrFloat(tag, "rx") ?: return@forEach
            val ry = attrFloat(tag, "ry") ?: return@forEach
            if (rx > 1f && ry > 1f) {
                shapes.add(
                    RawSvgShape(
                        left = ((cx - rx) / svgW).coerceIn(0f, 1f),
                        top = ((cy - ry) / svgH).coerceIn(0f, 1f),
                        width = ((rx * 2f) / svgW).coerceIn(0.02f, 1f),
                        height = ((ry * 2f) / svgH).coerceIn(0.02f, 1f),
                        isQuestionStyled = isQuestionTag(tag)
                    )
                )
            }
        }

        return shapes
    }
}
