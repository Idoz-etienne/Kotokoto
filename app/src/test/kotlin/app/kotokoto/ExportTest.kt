package app.kotokoto

import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.ProviderInfo
import android.graphics.Paint
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.core.content.res.ResourcesCompat
import app.kotokoto.NotebookRobot.Companion.others
import app.kotokoto.NotebookRobot.Companion.tartiflette
import app.kotokoto.core.RecipeFile
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.time.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

/** Tests système : exporter le carnet, envoyer une recette, et ce qu'Android sauvegarde. */
@RunWith(RobolectricTestRunner::class)
class ExportTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val person by lazy { NotebookRobot(compose) }
    private val target = Uri.parse("content://fichiers/kotokoto.json")

    /** Chaque test a son propre dossier temporaire, alors que FileProvider garde le premier en mémoire. */
    @Before
    fun forgetFolders() {
        val cache = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }.get(null) as HashMap<*, *>
        synchronized(cache) { cache.clear() }
    }

    private fun NotebookRobot.opensExport() {
        goesToSettings()
        taps("Exporter le carnet")
        sees("Sauvegarde automatique")
    }

    private fun startedIntent(): Intent {
        compose.waitUntil(NotebookRobot.WAIT) {
            shadowOf(Looper.getMainLooper()).idle()
            shadowOf(compose.activity).peekNextStartedActivityForResult() != null
        }
        return shadowOf(compose.activity).nextStartedActivityForResult.intent
    }

    /** La personne choisit où ranger le fichier, dans l'écran du téléphone. */
    private fun choosesPlace(stream: OutputStream) {
        shadowOf(compose.activity.contentResolver).registerOutputStream(target, stream)
        val asked = startedIntent()
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, asked.action)
        assertEquals("kotokoto-${LocalDate.now()}.json", asked.getStringExtra(Intent.EXTRA_TITLE))
        compose.runOnUiThread { shadowOf(compose.activity).receiveResult(asked, Activity.RESULT_OK, Intent().setData(target)) }
    }

    private fun titles(text: String) = Json.parseToJsonElement(text).jsonObject.getValue("recipes").jsonArray
        .map { it.jsonObject.getValue("title").jsonPrimitive.content }

    /** Le fichier joint à l'envoi, lu comme le ferait l'autre app. */
    private fun sentFile(): Pair<String, String> = fileOf(sent())

    private fun sent(): Intent {
        val chooser = startedIntent()
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        return IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java)!!
    }

    private fun fileOf(send: Intent): Pair<String, String> {
        assertEquals(RecipeFile.MIME_TYPE, send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        val uri = IntentCompat.getParcelableExtra(send, Intent.EXTRA_STREAM, Uri::class.java)!!
        val text = compose.activity.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
        return uri.lastPathSegment!! to text
    }

    @Test
    fun `US-10 tout le carnet va dans le fichier choisi`() = with(person) {
        has(tartiflette, *others)
        opensExport()
        sees("6 recettes")
        compose.activity.capture("export-clair")
        taps("Enregistrer le fichier")
        val file = ByteArrayOutputStream()
        choosesPlace(file)
        sees("Fichier enregistré")
        compose.activity.capture("export-fait-clair")
        assertEquals(recipes().map { it.title }, titles(file.toString(Charsets.UTF_8)))
    }

    @Test
    @Config(qualifiers = "+night")
    fun `US-10 un fichier impossible a ecrire est signale`() = with(person) {
        has(tartiflette)
        opensExport()
        sees("1 recette")
        taps("Enregistrer le fichier")
        choosesPlace(object : OutputStream() {
            override fun write(b: Int) = throw IOException("Stockage plein")
        })
        seesPart("n’a pas pu être créé")
        compose.activity.capture("export-echec-sombre")
        seesNot("Fichier enregistré")
    }

    @Test
    fun `US-10 renoncer au choix du fichier ne change rien`() = with(person) {
        has(tartiflette)
        opensExport()
        taps("Enregistrer le fichier")
        val asked = startedIntent()
        compose.runOnUiThread { shadowOf(compose.activity).receiveResult(asked, Activity.RESULT_CANCELED, null) }
        compose.waitForIdle()
        seesNot("Fichier enregistré")
        sees("Enregistrer le fichier")
    }

    @Test
    fun `US-10 tout le carnet s envoie a une autre app`() = with(person) {
        has(tartiflette, *others)
        opensExport()
        taps("Envoyer le fichier")
        val (name, text) = sentFile()
        assertEquals("kotokoto-${LocalDate.now()}.json", name)
        assertEquals(6, titles(text).size)
    }

    @Test
    fun `US-10 une seule recette s envoie`() = with(person) {
        has(tartiflette, *others)
        taps("Tartiflette")
        sees("Note")
        scrollsTo("Le texte se lit partout. Le fichier s’ajoute à un autre carnet Kotokoto.")
        compose.activity.capture("recette-envoyer-clair")
        scrollsAndTaps("Fichier")
        val send = sent()
        val (name, text) = fileOf(send)
        assertEquals("kotokoto-tartiflette.json", name)
        assertEquals(listOf("Tartiflette"), titles(text))
        assertEquals("Tartiflette", send.getStringExtra(Intent.EXTRA_SUBJECT))
        val expected = """
            Tartiflette
            Recette de Mamie Jeanne

            Personnes : 4
            Préparation : 30 min
            Cuisson : 25 min

            Ingrédients
            - 1 kg de pommes de terre
            - 200 g de lardons fumés
            - 2 oignons
            - 1 reblochon
            - 10 cl de vin blanc sec
            - Un peu de poivre

            Étapes
            1. Cuire les pommes de terre 20 min à l’eau, puis les couper en rondelles.
            2. Faire dorer les oignons et les lardons 10 min.
            3. Verser le vin blanc et laisser réduire.
            4. Tout mettre dans un plat, puis poser le reblochon coupé en deux, croûte vers le haut.
            5. Enfourner 25 min à 200 °C.

            Note
            À servir avec une salade verte.
        """.trimIndent()
        // Les espaces insécables de l'app restent : un nombre ne se sépare pas de son unité.
        assertEquals(expected, send.getStringExtra(Intent.EXTRA_TEXT)?.replace('\u00A0', ' '))
        val clip = send.clipData!!.getItemAt(0)
        assertEquals(send.getStringExtra(Intent.EXTRA_TEXT), clip.text)
        assertEquals(IntentCompat.getParcelableExtra(send, Intent.EXTRA_STREAM, Uri::class.java), clip.uri)
    }

    @Test
    fun `US-10 le texte part seul, sans fichier`() = with(person) {
        has(tartiflette)
        taps("Tartiflette")
        scrollsAndTaps("Texte")
        val send = sent()
        assertEquals("text/plain", send.type)
        assertEquals("Tartiflette", send.getStringExtra(Intent.EXTRA_SUBJECT))
        assertTrue(send.getStringExtra(Intent.EXTRA_TEXT)!!.contains("1. Cuire les pommes de terre"))
        assertNull(IntentCompat.getParcelableExtra(send, Intent.EXTRA_STREAM, Uri::class.java))
    }

    @Test
    fun `US-10 le message d une recette au titre seul n a pas de rubrique vide`() = with(person) {
        has(tartiflette.copy(from = "", servings = null, prepMinutes = null, cookMinutes = null, ingredients = emptyList(), steps = emptyList(), note = ""))
        taps("Tartiflette")
        scrollsAndTaps("Fichier")
        assertEquals("Tartiflette", sent().getStringExtra(Intent.EXTRA_TEXT))
    }

    @Test
    fun `US-10 un carnet vide explique pourquoi il ne s exporte pas`() = with(person) {
        sees("Votre carnet vous attend")
        opensExport()
        sees("Aucune recette")
        seesNot("Envoyer le fichier")
        compose.activity.capture("export-vide-clair")
        taps("Enregistrer le fichier")
        seesPart("Écrivez une première recette")
        assertNull(shadowOf(compose.activity).peekNextStartedActivityForResult())
        taps("D’accord")
        seesNot("D’accord")
    }

    @Test
    fun `US-10 les autres apps ne lisent que le fichier envoye`() {
        val app = compose.activity.application
        val provider: ProviderInfo = app.packageManager.resolveContentProvider("${app.packageName}.files", 0)!!
        assertFalse(provider.exported)
        assertTrue(provider.grantUriPermissions)
    }

    @Test
    fun `US-12 Android sauvegarde le carnet et les reglages, rien d autre`() {
        val app = compose.activity.application
        assertTrue(app.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0)
        val expected = setOf("database/kotokoto.db", "database/kotokoto.db-wal", "sharedpref/settings.xml")
        val rules = included(R.xml.data_extraction_rules)
        assertEquals(setOf("cloud-backup", "device-transfer"), rules.keys)
        rules.values.forEach { assertEquals(expected, it) }
        assertEquals(mapOf("full-backup-content" to expected), included(R.xml.backup_rules))
    }

    /** Ce que chaque partie des règles sauvegarde. Une liste vide voudrait dire « tout » : elle ferait échouer le test. */
    private fun included(rules: Int): Map<String, Set<String>> {
        val found = mutableMapOf<String, MutableSet<String>>()
        val stack = mutableListOf<String>()
        val xml = compose.activity.resources.getXml(rules)
        while (xml.next() != XmlPullParser.END_DOCUMENT) {
            if (xml.eventType == XmlPullParser.START_TAG) {
                if (xml.name == "include") {
                    val path = "${xml.getAttributeValue(null, "domain")}/${xml.getAttributeValue(null, "path")}"
                    found.getOrPut(stack.last()) { mutableSetOf() } += path
                }
                stack += xml.name
            } else if (xml.eventType == XmlPullParser.END_TAG) {
                stack.removeAt(stack.lastIndex)
            }
        }
        return found
    }

    @Test
    fun `la police du nom contient toutes ses lettres`() {
        val font = Paint().apply { textSize = 300f; typeface = ResourcesCompat.getFont(compose.activity, R.font.kotokoto_name) }
        // Une largeur différente de celle du téléphone montre que la lettre vient bien de cette police.
        val phone = Paint().apply { textSize = 300f }
        val name = compose.activity.getString(R.string.app_name)
        assertTrue(name.all { font.hasGlyph(it.toString()) })
        assertTrue(name.toSet().all { font.measureText(it.toString()) != phone.measureText(it.toString()) })
    }
}
