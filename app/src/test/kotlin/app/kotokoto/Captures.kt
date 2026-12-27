package app.kotokoto

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import java.io.File

/** L'écran tel qu'il est dessiné. */
fun Activity.screen(): Bitmap {
    val root = window.decorView
    return Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also { root.draw(Canvas(it)) }
}

/** Enregistre une image de l'écran dans `app/build/captures`, pour la comparer aux maquettes. */
fun Activity.capture(name: String) {
    val file = File("build/captures/$name.png").apply { parentFile?.mkdirs() }
    file.outputStream().use { screen().compress(Bitmap.CompressFormat.PNG, 100, it) }
}
