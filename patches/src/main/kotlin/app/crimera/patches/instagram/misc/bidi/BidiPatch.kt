/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.crimera.patches.instagram.misc.bidi

import app.crimera.patches.instagram.misc.extension.sharedExtensionPatch
import app.crimera.patches.instagram.utils.Constants.COMPATIBILITY_INSTAGRAM
import app.crimera.patches.instagram.utils.Constants.PATCHES_DESCRIPTOR
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.InstructionLocation.MatchAfterImmediately
import app.morphe.patcher.InstructionLocation.MatchAfterWithin
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.fieldAccess
import app.morphe.patcher.methodCall
import app.morphe.patcher.opcode
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.morphe.patcher.string
import app.morphe.patcher.util.getReference
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val HELPER = "$PATCHES_DESCRIPTOR/bidi/BidiStyle;"

/** Compose's AndroidParagraphIntrinsics constructor, which every Compose text goes through. */
private object ParagraphIntrinsicsFingerprint : Fingerprint(
    name = "<init>",
    returnType = "V",
    parameters = listOf("L", "L", "L", "Ljava/lang/String;", "Ljava/util/List;", "Ljava/util/List;"),
    filters = listOf(string("Invalid TextDirection.")),
)

/** Draws the hint and the text of the message box. Absent where the box is still a platform EditText. */
private object ComposeMessageBoxFingerprint : Fingerprint(
    returnType = "V",
    filters = listOf(
        // Modifier.padding(horizontal, vertical)
        methodCall(parameters = listOf("L", "F", "F"), returnType = "L"),
        methodCall(
            definingClass = "Landroidx/compose/foundation/layout/BoxKt;",
            parameters = listOf("Landroidx/compose/ui/Alignment;", "Z"),
        ),
        string("composer.editor.hint"),
    ),
)

/** The platform EditText that is the message box in some chats and versions, and the comment box. */
private object MessageBoxFingerprint : Fingerprint(
    definingClass = "Lcom/instagram/ui/widget/textview/ComposerAutoCompleteTextView;",
    name = "<init>",
    parameters = listOf("Landroid/content/Context;", "Landroid/util/AttributeSet;"),
    filters = listOf(opcode(Opcode.RETURN_VOID)),
)

/** Rows of the inbox. The preview may already end with the dot that separates it from its time. */
private object InboxPreviewFingerprint : Fingerprint(
    returnType = "V",
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET_OBJECT, type = "Ljava/lang/String;"),
        fieldAccess(opcode = Opcode.IGET, type = "I", location = MatchAfterImmediately()),
        opcode(Opcode.INT_TO_LONG, MatchAfterImmediately()),
        string("·", location = MatchAfterWithin(15)),
        string("__THREAD_ROW_DIGEST_BOUNDARY__"),
    ),
)

@Suppress("unused")
val bidiPatch = patch(
    name = "Fix bidirectional text",
    description = "Lays out right-to-left text in its own direction when the app language is left-to-right.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_INSTAGRAM)
    dependsOn(sharedExtensionPatch)

    execute {
        val textStyle = ParagraphIntrinsicsFingerprint.method.parameterTypes.first().toString()
        ParagraphIntrinsicsFingerprint.method.apply {
            // textStyle.paragraphStyle.textDirection
            val directionIndex = instructions.zipWithNext().indexOfFirst { (paragraphStyle, direction) ->
                paragraphStyle.opcode == Opcode.IGET_OBJECT && direction.opcode == Opcode.IGET &&
                    paragraphStyle.getReference<FieldReference>()?.definingClass == textStyle
            } + 1
            if (directionIndex !in 1 until ParagraphIntrinsicsFingerprint.instructionMatches.first().index) {
                throw PatchException("Paragraph direction not found")
            }
            val direction = getInstruction<TwoRegisterInstruction>(directionIndex).registerA
            val text = implementation!!.registerCount - 3

            addInstructions(
                directionIndex + 1,
                """
                    move/from16 t0, v$direction
                    move-object/from16 t1, v$text
                    invoke-static { t0, t1 }, $HELPER->textDirection(ILjava/lang/String;)I
                    move-result v$direction
                """,
            )
        }

        MessageBoxFingerprint.method.addInstructions(
            MessageBoxFingerprint.instructionMatches.last().index,
            "invoke-static/range { p0 .. p0 }, $HELPER->followText(Landroid/widget/TextView;)V",
        )

        InboxPreviewFingerprint.matchAllOrNull()?.forEach { match ->
            val index = match.instructionMatches.first().index
            val preview = match.method.getInstruction<TwoRegisterInstruction>(index).registerA
            match.method.addInstructions(
                index + 1,
                """
                    invoke-static/range { v$preview .. v$preview }, $HELPER->inboxPreview(Ljava/lang/String;)Ljava/lang/String;
                    move-result-object v$preview
                """,
            )
        }

        // The text is narrower than the message box, so RTL text would start in the middle of it.
        ComposeMessageBoxFingerprint.matchOrNull()?.let { box ->
            box.method.apply {
                val (padding, index) = box.instructionMatches.map { it.index }
                val alignment = getInstruction<FiveRegisterInstruction>(index).registerC
                val measurePolicy = getInstruction<OneRegisterInstruction>(index + 1).registerA
                addInstructions(
                    index + 2,
                    """
                        const/4 t0, 0x1    # propagateMinConstraints
                        invoke-static { v$alignment, t0 }, ${getInstruction(index).getReference<MethodReference>()}
                        move-result-object v$measurePolicy
                    """,
                )
                // Keeps the text off the send button.
                addInstructions(
                    padding,
                    "const/high16 v${getInstruction<FiveRegisterInstruction>(padding).registerD}, 0x41000000    # 8.0f",
                )
            }
        }
    }
}
