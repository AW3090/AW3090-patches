package app.voidhack.patches.applemusic

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import org.w3c.dom.Element

private val songRowLayouts = listOf("layout", "layout-w600dp").flatMap { folder ->
    listOf("collection_page_list_item", "collection_page_list_item_with_artwork").map { "res/$folder/$it.xml" }
}

// Applies the same limit while the app runs, for rows it resets to one line.
private val wrapSongTitlesAtRuntime = bytecodePatch {
    extendWith("extensions/extension.mpe")

    execute {
        val constructors = mutableClassDefBy("Lcom/apple/android/music/common/views/CustomTextView;")
            .methods.filter { it.name == "<init>" && it.parameterTypes.size >= 2 }
        check(constructors.isNotEmpty()) { "No CustomTextView constructor" }
        constructors.forEach { constructor ->
            constructor.instructions.withIndex()
                .filter { it.value.opcode == Opcode.RETURN_VOID }
                .map { it.index }
                .reversed()
                .forEach { index ->
                    constructor.addInstruction(
                        index,
                        "invoke-static/range {p0 .. p0}, Lapp/voidhack/extension/applemusic/appearance/SongTitleWrap;->watch(Landroid/widget/TextView;)V",
                    )
                }
        }
    }
}

private const val TITLE_TAG = "com.apple.android.music:id/title"

// The Compose track cell of the newer album page; it labels its title with the old view id.
private object ComposeTrackTitle : Fingerprint(
    name = "invoke",
    returnType = "Ljava/lang/Object;",
    strings = listOf(TITLE_TAG),
)

// That cell ignores the XML rows: its title line limit comes from the row style.
private val wrapComposeSongTitles = bytecodePatch {
    execute {
        val cell = ComposeTrackTitle.method.instructions.toList()
        val tag = cell.indexOfFirst {
            ((it as? ReferenceInstruction)?.reference as? StringReference)?.string == TITLE_TAG
        }
        check(tag >= 0) { "No title tag in the track cell" }
        // The cell asks its row style for two numbers: the title's line limit, then the artist's.
        val limits = cell.drop(tag)
            .filter { it.opcode == Opcode.INVOKE_INTERFACE }
            .map { (it as ReferenceInstruction).reference as MethodReference }
            .filter { it.returnType == "I" && it.parameterTypes.isEmpty() }
            .take(2)
        check(limits.size == 2) { "Expected title and artist line limits" }
        val style = limits.first().definingClass
        // The regular and the compact row style are nested in the interface.
        listOf("a", "c").forEach { suffix ->
            val type = mutableClassDefBy("${style.removeSuffix(";")}\$$suffix;")
            check(style in type.interfaces) { "${type.type} is not a row style" }
            limits.forEach { limit ->
                type.methods.single {
                    it.name == limit.name && it.returnType == "I" && it.parameterTypes.isEmpty()
                }.addInstructions(
                    0,
                    """
                        const/4 v0, 0x3
                        return v0
                    """,
                )
            }
        }
    }
}

@Suppress("unused")
val wrapSongTitlesPatch = resourcePatch(
    name = "Wrap long song titles",
    description = "Lets song titles and artist names in album and playlist track lists use up to three lines instead of being cut off.",
    default = true,
) {
    dependsOn(recordApplied("Wrap long song titles"), wrapSongTitlesAtRuntime, wrapComposeSongTitles)
    category("Appearance")

    compatibleWith(appleMusicCompatibility)

    execute {
        songRowLayouts.forEach { path ->
            document(path).use { layout ->
                val row = layout.documentElement
                // The row keeps its old height as a minimum and grows only for a longer title.
                val height = row.getAttribute("android:layout_height")
                if (height != "wrap_content") {
                    row.setAttribute("android:minHeight", height)
                    row.setAttribute("android:layout_height", "wrap_content")
                }

                val views = row.getElementsByTagName("*")
                var titles = 0
                for (index in 0 until views.length) {
                    val view = views.item(index) as Element
                    if (view.getAttribute("android:id").substringAfter('/') == "title") {
                        titles++
                        view.removeAttribute("android:singleLine")
                        view.setAttribute("android:maxLines", "3")
                        view.setAttribute("android:ellipsize", "end")
                        view.setAttribute("android:layout_marginTop", "6dp")
                        // Only a lone title keeps space below it; with an artist the two stay close.
                        view.setAttribute("android:layout_marginBottom", "0dp")
                        view.setAttribute("app:layout_goneMarginBottom", "6dp")
                    }
                    if (view.getAttribute("android:id").substringAfter('/') == "subtitle") {
                        view.setAttribute("android:layout_marginTop", "4dp")
                        view.setAttribute("android:layout_marginBottom", "6dp")
                        view.removeAttribute("android:singleLine")
                        view.setAttribute("android:maxLines", "3")
                        view.setAttribute("android:ellipsize", "end")
                    }
                    // match_parent inside a wrap_content ConstraintLayout would not follow the row.
                    if (view.parentNode === row && view.getAttribute("android:layout_height") == "match_parent") {
                        view.setAttribute("android:layout_height", "0dp")
                        view.setAttribute("app:layout_constraintTop_toTopOf", "parent")
                        view.setAttribute("app:layout_constraintBottom_toBottomOf", "parent")
                    }
                }
                check(titles == 1) { "Expected one song title in $path, found $titles" }
            }
        }
    }
}
