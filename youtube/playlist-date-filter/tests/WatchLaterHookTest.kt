package fr.nesquik.patch.playlistdate

import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import com.android.tools.smali.dexlib2.DexFileFactory
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction3rc
import java.io.File

fun main(args: Array<String>) {
    require(args.size == 2)
    for ((index, path) in args.withIndex()) {
        val dex = DexFileFactory.loadDexFile(File(path), Opcodes.forApi(35))
        val cls = MutableClass(dex.classes.single { it.type.endsWith("/EditPlaylistRequest;") })
        val target = if (index == 0) "sendRequest" else "fetch"
        val move = cls.methods.single { it.name == "moveVideo" }
        val originalMove = move.implementation!!.instructions.map { it.opcode }
        patchMorpheWatchLaterRequest(cls, "EditPlaylistRequest", "test")
        val edited = cls.methods.single { it.name == target && it.parameterTypes.firstOrNull() == "Ljava/lang/String;" }
        val instructions = edited.implementation!!.instructions
        fun hook(name: String) = instructions.indices.single {
            (instructions[it] as? ReferenceInstruction)?.reference.toString().contains("WatchLaterEvents;->$name(")
        }
        val body = hook("morpheAddBody")
        val response = hook("morpheResponse")
        check(body < response)
        check(instructions[body+1].opcode == Opcode.MOVE_RESULT_OBJECT)
        val inserted = instructions[response] as Instruction3rc
        check(inserted.registerCount == 1)
        if (index == 0) {
            check(instructions[response+1].opcode == Opcode.RETURN_OBJECT)
            check((instructions[response+1] as OneRegisterInstruction).registerA == inserted.startRegister)
        } else {
            check(instructions[response-1].opcode == Opcode.MOVE_RESULT_OBJECT)
            check((instructions[response-1] as OneRegisterInstruction).registerA == inserted.startRegister)
            check((instructions[response-2] as ReferenceInstruction).reference.toString().contains("PlaylistRoutes;->send("))
            check(instructions[response+1].opcode == Opcode.IF_EQZ)
        }
        check(move.implementation!!.instructions.map { it.opcode } == originalMove)
        println("PASS: official ${if(index==0) "2.7.0-dev.9" else "2.8.0-dev.3"}: edit body and JSON response; move untouched")
    }
}
