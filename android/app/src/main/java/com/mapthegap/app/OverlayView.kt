package com.mapthegap.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.max
import kotlin.math.min

/** Maske, kutu ve levha çizimi. Ekranda da kaydedilen PNG'de de aynı kod çalışır. [u]: 1dp karşılığı piksel. */
class OverlayRenderer(context: Context, private val hidden: Set<String>) {
    private fun token(id: Int) = context.getColor(id)
    private val context = context.applicationContext
    private val good = token(R.color.good)
    private val fair = token(R.color.fair)
    private val critical = token(R.color.destructive)
    private val primary = token(R.color.primary)
    private val asphalt = token(R.color.asphalt)
    private val light = token(R.color.asphalt_foreground)

    private val maskPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = context.resources.getFont(R.font.archivo_bold)
        fontFeatureSettings = "tnum"
    }
    private val matrix = Matrix()
    private val box = RectF()
    private val placed = ArrayList<RectF>()
    private var maskOf: FrameResult? = null
    private var mask: Bitmap? = null

    fun draw(c: Canvas, dst: RectF, r: FrameResult, u: Float) {
        c.save()
        c.clipRect(dst)
        placed.clear()
        // Etiketler levhaların üstüne gelmesin: önce bütün levha kutuları dolu sayılır
        for (s in r.signs) if (shown(s)) placed.add(RectF(place(dst, r, s.box)))
        drawMask(c, dst, r)
        for (d in r.damages) {
            place(dst, r, d.box)
            val color = when (d.cls) { "pothole" -> critical; "manhole" -> light; else -> fair }
            val strong = d.inEgoLane || r.allBoxesStrong
            if (strong) {
                fill.color = alpha(color, 46)
                c.drawRect(box, fill)
            }
            stroke.color = if (strong) color else alpha(color, 150)
            stroke.strokeWidth = u * if (strong) 3f else 1.5f
            c.drawRect(box, stroke)
            label(c, dst, u, "${Labels.of(d.cls)} ${Labels.num(d.conf)}" + if (d.inEgoLane) " · şeridinde" else "", color, if (d.cls == "pothole") Color.WHITE else asphalt, null)
        }
        for (s in r.signs) {
            if (!shown(s)) continue
            place(dst, r, s.box)
            stroke.color = primary
            stroke.strokeWidth = 2f * u
            c.drawRoundRect(box, 3 * u, 3 * u, stroke)
            label(c, dst, u, "${Labels.of(s.cls)} ${Labels.num(s.prob)}", alpha(asphalt, 230), light, primary)
        }
        c.restore()
    }

    private fun shown(s: Sign) = s.stable && s.cls !in hidden

    private fun place(dst: RectF, r: FrameResult, b: FloatArray): RectF {
        val sx = dst.width() / r.width
        val sy = dst.height() / r.height
        return box.apply { set(dst.left + b[0] * sx, dst.top + b[1] * sy, dst.left + b[2] * sx, dst.top + b[3] * sy) }
    }

    private fun drawMask(c: Canvas, dst: RectF, r: FrameResult) {
        val m = r.masks
        if (maskOf !== r) {
            val lane = alpha(good, 72)
            val crackIn = alpha(critical, 235)
            val crackOut = alpha(fair, 210)
            val px = IntArray(m.w * m.h) {
                when (r.crackAt(it)) {
                    FrameResult.Crack.IN_LANE -> crackIn
                    FrameResult.Crack.OUTSIDE -> crackOut
                    FrameResult.Crack.NONE -> if (m.ego[it]) lane else 0
                }
            }
            val b = mask?.takeIf { it.width == m.w && it.height == m.h } ?: Bitmap.createBitmap(m.w, m.h, Bitmap.Config.ARGB_8888).also { mask = it }
            b.setPixels(px, 0, m.w, 0, 0, m.w, m.h)
            maskOf = r
        }
        val sx = dst.width() / r.width
        val sy = dst.height() / r.height
        matrix.setScale((m.srcRect[2] - m.srcRect[0]) * sx / m.w, (m.srcRect[3] - m.srcRect[1]) * sy / m.h)
        matrix.postTranslate(dst.left + m.srcRect[0] * sx, dst.top + m.srcRect[1] * sy)
        c.drawBitmap(mask!!, matrix, maskPaint)
    }

    private fun label(c: Canvas, dst: RectF, u: Float, s: String, background: Int, foreground: Int, border: Int?) {
        text.textSize = 11f * u
        text.color = foreground
        val w = text.measureText(s) + 10 * u
        val h = 18 * u
        fun at(x: Float, y: Float): RectF {
            val l = x.coerceIn(dst.left, max(dst.left, dst.right - w))
            val t = y.coerceIn(dst.top, max(dst.top, dst.bottom - h))
            return RectF(l, t, l + w, t + h)
        }
        val mid = box.centerY() - h / 2
        val spots = listOf(at(box.left, box.top - h - u), at(box.right + u, mid), at(box.left - w - u, mid), at(box.left, box.bottom + u))
        val chip = spots.firstOrNull { s -> placed.none { RectF.intersects(it, s) } } ?: spots[0]
        placed.add(chip)
        fill.color = background
        c.drawRoundRect(chip, 4.8f * u, 4.8f * u, fill)
        if (border != null) {
            stroke.color = border
            stroke.strokeWidth = u
            c.drawRoundRect(chip, 4.8f * u, 4.8f * u, stroke)
        }
        c.drawText(s, chip.left + 5 * u, chip.top + h / 2 - (text.ascent() + text.descent()) / 2, text)
    }

    private fun alpha(color: Int, a: Int) = color and 0xFFFFFF or (a shl 24)
}

/** İsteğe bağlı kare + üstüne sonuç; ikisi de fitCenter yerleşir (PreviewView FIT_CENTER ile aynı dikdörtgen). */
class OverlayView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dst = RectF()
    private var renderer: OverlayRenderer? = null
    private var bitmap: Bitmap? = null
    private var result: FrameResult? = null

    fun show(renderer: OverlayRenderer?, result: FrameResult?, bitmap: Bitmap? = null) {
        this.renderer = renderer
        this.result = result
        this.bitmap = bitmap
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = bitmap?.width ?: result?.width ?: return
        val h = bitmap?.height ?: result?.height ?: return
        val s = min(width.toFloat() / w, height.toFloat() / h)
        val left = (width - w * s) / 2
        val top = (height - h * s) / 2
        dst.set(left, top, left + w * s, top + h * s)
        bitmap?.let { canvas.drawBitmap(it, null, dst, bitmapPaint) }
        result?.let { renderer?.draw(canvas, dst, it, resources.displayMetrics.density) }
    }
}
