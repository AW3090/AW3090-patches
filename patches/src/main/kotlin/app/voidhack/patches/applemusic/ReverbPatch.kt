package app.voidhack.patches.applemusic

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.SupportedAbi
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import app.morphe.patcher.util.smali.ExternalLabel
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter

private const val PROCESSOR = "Lapp/voidhack/extension/applemusic/effects/ReverbAudioProcessor;"
private const val BASE = "Lcom/google/android/exoplayer2/audio/BaseAudioProcessor;"
private const val FORMAT = "Lcom/google/android/exoplayer2/audio/AudioProcessor\$AudioFormat;"
private const val ARRAY = "[Lcom/google/android/exoplayer2/audio/AudioProcessor;"

private object ReverbSink : Fingerprint(
    definingClass = "Lcom/google/android/exoplayer2/audio/DefaultAudioSink;",
    name = "<init>",
    parameters = listOf("Lcom/google/android/exoplayer2/audio/AudioCapabilities;", ARRAY, "Z", "Z"),
    returnType = "V",
)

private fun MutableClass.addReverbMethod(
    name: String, parameters: List<String>, returnType: String, registers: Int, body: String,
    accessFlags: Int = AccessFlags.PUBLIC.value,
) {
    val method = ImmutableMethod(
        type, name, parameters.map { ImmutableMethodParameter(it, null, null) }, returnType,
        accessFlags, null, null, MutableMethodImplementation(registers),
    ).toMutable()
    method.addInstructionsWithLabels(0, body)
    methods.add(method)
}

@Suppress("unused")
val reverbPatch = bytecodePatch(
    name = "Reverb effect",
    description = "Adds a reverb button to the player. 16-bit stereo output only. Reverb from apple-music-rust.",
    default = false,
) {
    dependsOn(recordApplied("Reverb effect"))
    category("Audio & Playback")

    compatibleWith(
        Compatibility(
            name = checkNotNull(appleMusicCompatibility.name),
            packageName = checkNotNull(appleMusicCompatibility.packageName),
            apkFileType = appleMusicCompatibility.apkFileType,
            appIconColor = appleMusicCompatibility.appIconColor,
            targets = listOf(
                AppTarget(version = APPLE_MUSIC_710, versionCodes = mapOf(SupportedAbi.ARM64_V8A to 1635)),
            ),
        ),
    )
    dependsOn(thirdPartyLicensesPatch)

    extendWith("extensions/extension.mpe")

    execute {
        mutableClassDefBy(PROCESSOR).apply {
            setSuperClass(BASE)
            methods.single { it.name == "<init>" }.replaceInstruction(0, "invoke-direct {p0}, $BASE-><init>()V")
            addReverbMethod("onConfigure", listOf(FORMAT), FORMAT, 2, "return-object p1")
            addReverbMethod("onFlush", emptyList(), "V", 1, """
                invoke-static {p0}, Lapp/voidhack/extension/applemusic/effects/ReverbPlayback;->flush(Ljava/lang/Object;)V
                return-void
            """)
            addReverbMethod("queueInput", listOf("Ljava/nio/ByteBuffer;"), "V", 6, """
                iget-object v0, p0, $BASE->inputAudioFormat:$FORMAT
                iget v1, v0, $FORMAT->sampleRate:I
                iget v2, v0, $FORMAT->channelCount:I
                iget v3, v0, $FORMAT->encoding:I
                invoke-static {p0, p1, v1, v2, v3}, Lapp/voidhack/extension/applemusic/effects/ReverbPlayback;->process(Ljava/lang/Object;Ljava/nio/ByteBuffer;III)Ljava/nio/ByteBuffer;
                move-result-object v0
                invoke-virtual {v0}, Ljava/nio/Buffer;->remaining()I
                move-result v1
                if-eqz v1, :done
                invoke-virtual {p0, v1}, $BASE->replaceOutputBuffer(I)Ljava/nio/ByteBuffer;
                move-result-object v1
                invoke-virtual {v1, v0}, Ljava/nio/ByteBuffer;->put(Ljava/nio/ByteBuffer;)Ljava/nio/ByteBuffer;
                invoke-virtual {v1}, Ljava/nio/Buffer;->flip()Ljava/nio/Buffer;
                :done
                return-void
            """)
        }

        // Prepended, so the vocal separation processor stays last as its patch expects.
        ReverbSink.method.addInstructionsWithLabels(
            0,
            """
                if-eqz p2, :skip
                array-length v0, p2
                add-int/lit8 v0, v0, 0x1
                new-array v0, v0, $ARRAY
                new-instance v1, $PROCESSOR
                invoke-direct {v1}, $PROCESSOR-><init>()V
                const/4 v2, 0x0
                aput-object v1, v0, v2
                array-length v1, p2
                const/4 v3, 0x1
                invoke-static {p2, v2, v0, v3, v1}, Ljava/lang/System;->arraycopy(Ljava/lang/Object;ILjava/lang/Object;II)V
                move-object p2, v0
                :skip
                nop
            """,
        )

        val onCreate = mutableClassDefBy("Lcom/apple/android/music/AppleMusicApplication;")
            .methods.single { it.name == "onCreate" && it.parameterTypes.isEmpty() }
        onCreate.addInstruction(0, "invoke-static/range {p0 .. p0}, Lapp/voidhack/extension/applemusic/effects/ReverbUi;->install(Landroid/app/Application;)V")
    }
}
