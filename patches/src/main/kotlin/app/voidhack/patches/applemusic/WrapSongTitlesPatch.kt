package app.voidhack.patches.applemusic

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import com.android.tools.smali.dexlib2.Opcode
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

@Suppress("unused")
val wrapSongTitlesPatch = resourcePatch(
    name = "Wrap long song titles",
    description = "Lets song titles in album and playlist track lists use up to three lines instead of being cut off.",
    default = true,
) {
    dependsOn(recordApplied("Wrap long song titles"), wrapSongTitlesAtRuntime)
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
                        view.setAttribute("android:layout_marginTop", "0dp")
                        view.setAttribute("android:layout_marginBottom", "6dp")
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
