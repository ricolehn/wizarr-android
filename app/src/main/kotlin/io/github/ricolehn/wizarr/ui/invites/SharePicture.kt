package io.github.ricolehn.wizarr.ui.invites

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val Context.sharedPictures: File
    get() = File(cacheDir, "shared")

internal suspend fun Context.sharePicture(ticket: ImageBitmap, background: Color, name: String, text: String) {
    val uri =
        withContext(Dispatchers.IO) {

            val drawing = ticket.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
            val margin = drawing.width / 12
            val picture = createBitmap(drawing.width + 2 * margin, drawing.height + 2 * margin)
            android.graphics.Canvas(picture).apply {
                drawColor(background.toArgb())
                drawBitmap(drawing, margin.toFloat(), margin.toFloat(), null)
            }
            val folder = sharedPictures.apply { mkdirs() }

            folder.listFiles()?.forEach { it.delete() }
            val file = File(folder, "$name.png")
            file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
            FileProvider.getUriForFile(this@sharePicture, "$packageName.files", file)
        }
    val send =
        Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, text)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uri)
    startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
}
