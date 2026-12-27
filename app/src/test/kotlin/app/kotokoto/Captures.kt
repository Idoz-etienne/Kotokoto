package app.kotokoto

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import java.io.File
import org.robolectric.shadows.ShadowDialog

/** L'écran tel qu'il est dessiné. */
fun Activity.screen(): Bitmap = window.decorView.toBitmap()

private fun View.toBitmap(): Bitmap {
    val root = this
    return Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also { root.draw(Canvas(it)) }
}

/** Enregistre une image de l'écran dans `app/build/captures`, pour la comparer aux maquettes. */
fun Activity.capture(name: String) = write(name, screen())

/** Même chose pour la question affichée par-dessus l'écran. */
fun captureDialog(name: String) = write(name, ShadowDialog.getLatestDialog().window!!.decorView.toBitmap())

/** Même chose pour une liste ouverte. */
fun captureView(name: String, view: View) = write(name, view.toBitmap())

private fun write(name: String, image: Bitmap) {
    val file = File("build/captures/$name.png").apply { parentFile?.mkdirs() }
    file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
