package com.mynasmah.mykamus.ui.details

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.Kamus
import java.io.File

/** One word as a picture, to send to friends or a class group. */
object ShareCard {

    private const val WIDTH = 1080
    private const val HEIGHT = 1350
    private const val MARGIN = 80f
    private const val TEXT_WIDTH = WIDTH - 2 * 140

    fun share(context: Context, word: Kamus) {

        val folder = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(folder, "mykamus-${word.id}.png")
        val picture = draw(context, word)
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        picture.recycle()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", file)
        val send = Intent(Intent.ACTION_SEND)
                .setType("image/png")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // The preview in the share sheet reads the picture through the clip data.
        send.clipData = ClipData.newRawUri(null, uri)
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_picture)))
    }

    private fun draw(context: Context, word: Kamus): Bitmap {

        val picture = createBitmap(WIDTH, HEIGHT)
        val canvas = Canvas(picture)
        canvas.drawColor(Color.rgb(9, 34, 72))
        canvas.drawRoundRect(RectF(MARGIN, MARGIN, WIDTH - MARGIN, HEIGHT - 190f), 56f, 56f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        fun paint(font: Int, size: Float, colour: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = ResourcesCompat.getFont(context, font)
            textSize = size
            color = colour
        }

        fun layout(text: String, paint: TextPaint, lines: Int) = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, TEXT_WIDTH)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(lines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()

        fun present(text: String?) = text?.trim()?.takeUnless { it.isEmpty() || it == "--" }

        val blocks = listOfNotNull(
                present(word.arab_1)?.let { layout(it, paint(R.font.amiri_bold, 96f, Color.rgb(9, 34, 72)), 3) },
                present(word.arab_2)?.let { layout(it, paint(R.font.amiri_regular, 56f, Color.rgb(90, 100, 120)), 3) },
                present(word.melayu)?.let { layout(it, paint(R.font.poppins_semibold, 54f, Color.rgb(30, 30, 40)), 4) },
                present(word.english)?.let { layout(it, paint(R.font.poppins_medium, 46f, Color.rgb(37, 99, 180)), 4) },
        )
        val gap = 48f
        val total = blocks.sumOf { it.height } + gap * (blocks.size - 1).coerceAtLeast(0)
        var top = MARGIN + ((HEIGHT - 190f - MARGIN) - total) / 2
        for (block in blocks) {
            canvas.withTranslation(140f, top) { block.draw(this) }
            top += block.height + gap
        }

        val name = paint(R.font.poppins_bold, 52f, Color.WHITE).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText("MyKamus", WIDTH / 2f, HEIGHT - 105f, name)
        val address = paint(R.font.poppins_medium, 32f, Color.rgb(180, 200, 235)).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText("mykamus.mynasmah.com", WIDTH / 2f, HEIGHT - 55f, address)

        return picture
    }
}
