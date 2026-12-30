// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik.shelf

import app.reseam.patch.*
import app.reseam.patch.dex.*
import app.reseam.patch.types.FieldRef

private const val SCRIM_OPACITY_BITS = 0x3f19999aL

internal data class ShelfTargets(
    val searchMenu: String,
    val sheetHost: MethodTarget,
    val sheetLambda: MethodTarget,
    val searchState: String,
    val sheetContent: FieldRef,
    val shortcutTilesCall: PointTarget,
    val footerRowsCall: PointTarget,
    val scrimOpacity: PointTarget,
    val dragHandleVisible: PointTarget,
    val shadowElevation: PointTarget,
    val backgroundColour: PointTarget,
)

internal fun PatchRuntime.shelfTargets(): ShelfTargets {
    val mainScreenId =
        resources.id("string", "main_screen")?.toLong()
            ?: error("Shelf: @string/main_screen not found")
    val roadAssistanceId =
        resources.id("string", "map_poi_road_assistance")?.toLong()
            ?: error("Shelf: @string/map_poi_road_assistance not found")

    val footerRows =
        method("Map shelf footer rows") {
            literals(mainScreenId)
            custom { instructions.any { it.literal == roadAssistanceId } }
        }
    val footerRef = footerRows.ref
    val footerModel =
        footerRows.parameterTypes.firstOrNull { type ->
            val candidate = bytecode.findClass(type) ?: return@firstOrNull false
            !candidate.isInterface && candidate.instanceFields.isNotEmpty()
        } ?: error("Shelf: map shelf footer model not found in ${footerRows.descriptor}")

    val listFieldOwners =
        bytecode.classes
            .filter { candidate -> candidate.instanceFields.any { it.fieldType == Type.List } }
            .map { it.descriptor }
            .toSet()
    val menuState =
        klass("Map shelf menu state") {
            hasInstanceField(footerModel)
            custom { instanceFields.size == 4 && instanceFields.any { it.fieldType in listFieldOwners } }
        }
    val shortcutModel =
        menuState.classDef.instanceFields
            .map { it.fieldType }
            .firstOrNull { descriptor ->
                val candidate = bytecode.findClass(descriptor) ?: return@firstOrNull false
                candidate.instanceFields.any { it.fieldType == Type.List }
            } ?: error("Shelf: map shelf shortcut model not found")

    val searchMenu =
        method("Map shelf search menu") {
            returns(Type.Void)
            calls(footerRows)
            custom { parameterTypes.any { it == menuState.descriptor } }
        }
    val shortcutTilesCall =
        searchMenu
            .points("Map shelf shortcut tiles") {
                where {
                    val ref = methodRef ?: return@where false
                    ref.definingClass != Type.Object &&
                        ref.returnType == Type.Void &&
                        ref.parameterTypes.firstOrNull() == shortcutModel
                }
            }.single()
    val footerRowsCall =
        searchMenu.point("Map shelf footer rows call") { calls(footerRows) }

    val searchState =
        klass("Search menu content state") {
            hasInstanceField(menuState.descriptor)
            custom {
                instanceFields.singleOrNull()?.fieldType == menuState.descriptor &&
                    methods.any { method ->
                        method.name == "<init>" &&
                            method.parameterTypes.singleOrNull() == menuState.descriptor
                    }
            }
        }

    val sheetHost =
        method("Map sheet host") {
            literals(SCRIM_OPACITY_BITS)
            returns(Type.Void)
            custom {
                parameterTypes.size > 10 && parameterTypes.firstOrNull() == Type.Object
            }
        }
    // The scrim opacity is computed as a float in the sheet host body; no declaration exposes it.
    val scrimOpacity =
        sheetHost
            .point("Sheet scrim opacity") {
                literal(SCRIM_OPACITY_BITS)
                then { opcode(Opcode.MUL_FLOAT_2ADDR) }
            }.captureAs("opacity", Type.Float)

    val sheetStateDescriptor =
        sheetHost.parameterTypes.singleOrNull { type ->
            val candidate = bytecode.findClass(type) ?: return@singleOrNull false
            !candidate.isInterface &&
                candidate.methods.any { method ->
                    !method.info.isStatic &&
                        method.parameterTypes.isEmpty() &&
                        method.returnType == Type.Boolean
                }
        } ?: error("Shelf: map sheet state not found in ${sheetHost.descriptor}")
    val sheetLambda =
        klass("Map sheet lambda") {
            hasInstanceField(sheetStateDescriptor)
            custom {
                instanceFields.count { it.fieldType == Type.Object } == 1 &&
                    methods.any { method ->
                        method.name == "invoke" &&
                            method.parameterTypes == listOf(Type.Object, Type.Object) &&
                            method.returnType == Type.Object &&
                            method.instructions.any {
                                it.methodRef?.definingClass == sheetStateDescriptor
                            }
                    }
            }
        }
    val sheetContent = sheetLambda.classDef.instanceFields.single { it.fieldType == Type.Object }.ref
    val sheetInvoke =
        methodTarget("Map sheet lambda") {
            sheetLambda.classDef.methods.single {
                it.name == "invoke" && it.parameterTypes == listOf(Type.Object, Type.Object)
            }
        }

    // The sheet lambda renders its drag handle as a two-argument static composable call.
    val dragHandle =
        sheetInvoke
            .points("Sheet drag handle") {
                where {
                    val ref = methodRef ?: return@where false
                    opcode == Opcode.INVOKE_STATIC &&
                        ref.returnType == Type.Void &&
                        ref.parameterTypes.size == 2 &&
                        ref.parameterTypes[1] == Type.Int
                }
            }.single()
    val dragHandleVisible =
        dragHandle
            .previous {
                invokeVirtual {
                    owner(sheetStateDescriptor)
                    params()
                    returns(Type.Boolean)
                }
            }
            .next { resultOf(Type.Boolean) }
            .captureAs("visible", Type.Boolean)

    // The shadow modifier takes the elevation as its third argument, after the modifier and float.
    val shadowElevation =
        sheetInvoke
            .points("Sheet shadow") {
                where {
                    val ref = methodRef ?: return@where false
                    opcode == Opcode.INVOKE_STATIC &&
                        ref.parameterTypes.size == 4 &&
                        ref.parameterTypes[0] == ref.returnType &&
                        ref.parameterTypes[1] == Type.Float
                }
            }.single()
            .captureArgumentAs("elevation", 1, Type.Float)

    // The background modifier takes the colour as its second argument, after the modifier.
    val backgroundColour =
        sheetInvoke
            .points("Sheet background") {
                where {
                    val ref = methodRef ?: return@where false
                    opcode == Opcode.INVOKE_STATIC &&
                        ref.parameterTypes.size == 3 &&
                        ref.parameterTypes[0] == ref.returnType &&
                        ref.parameterTypes[1] == Type.Long
                }
            }.single()
            .captureArgumentAs("color", 1, Type.Long)

    return ShelfTargets(
        searchMenu = searchMenu.descriptor,
        sheetHost = sheetHost,
        sheetLambda = sheetInvoke,
        searchState = searchState.descriptor,
        sheetContent = sheetContent,
        shortcutTilesCall = shortcutTilesCall,
        footerRowsCall = footerRowsCall,
        scrimOpacity = scrimOpacity,
        dragHandleVisible = dragHandleVisible,
        shadowElevation = shadowElevation,
        backgroundColour = backgroundColour,
    )
}
