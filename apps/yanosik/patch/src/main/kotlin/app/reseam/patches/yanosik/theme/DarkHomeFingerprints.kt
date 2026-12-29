// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik.theme

import app.reseam.patch.*
import app.reseam.patch.dex.*
import app.reseam.patch.types.FieldRef
import app.reseam.patch.types.Instruction

internal val dashboardPackActivity: ClassTarget =
    klass("pl.neptis.yanosik.mobi.android.dashboard.dashboardpack.activity.DashboardPackActivity")

internal val profileEditActivity: ClassTarget =
    klass("pl.neptis.features.profile.edit.activities.ProfileEditActivity")

internal val newGamificationActivity: ClassTarget =
    klass("pl.neptis.feature.newgamification.NewGamificationActivity")

internal val gridServicesFragment: ClassTarget =
    klass("pl.neptis.features.servicesgrid.presentation.GridServicesFragment")

internal val userProfileFragment: ClassTarget =
    klass("pl.neptis.features.dashboard_userprofile.MainFragment")

internal val startingScreenFragment: ClassTarget =
    klass("Starting screen fragment") {
        strings("starting_screen")
        custom {
            methods.any { method ->
                method.name == "onCreateView" &&
                    method.instructions.any {
                        it.typeRef == "Landroidx/compose/ui/platform/ComposeView;"
                    }
            }
        }
    }

internal val dashboardCreate: MethodTarget =
    method("Dashboard activity create") {
        inClass(dashboardPackActivity)
        name("onCreate")
        params("Landroid/os/Bundle;")
        returns(Type.Void)
    }

internal val profileCreate: MethodTarget =
    method("Profile editor create") {
        inClass(profileEditActivity)
        name("onCreate")
        params("Landroid/os/Bundle;")
        returns(Type.Void)
    }

internal val gamificationCreate: MethodTarget =
    method("Achievements activity create") {
        inClass(newGamificationActivity)
        name("onCreate")
        params("Landroid/os/Bundle;")
        returns(Type.Void)
    }

internal val gridOnViewCreated: MethodTarget =
    method("Grid services view created") {
        inClass(gridServicesFragment)
        name("onViewCreated")
        params(Type.View, "Landroid/os/Bundle;")
        returns(Type.Void)
    }

internal val profileOnViewCreated: MethodTarget =
    method("User profile view created") {
        inClass(userProfileFragment)
        name("onViewCreated")
        params(Type.View, "Landroid/os/Bundle;")
        returns(Type.Void)
    }

internal val composeForceDarkOptOut: MethodTarget =
    method("Compose force dark opt-out") {
        params(Type.View)
        returns(Type.Void)
        custom {
            instructions.any { it.methodRef?.name == "setForceDarkAllowed" }
        }
    }

// The layout is installed inside onCreate; no callback or declaration exposes that point.
internal val profileContentView: PointTarget =
    profileCreate.point("Profile content view") {
        invokeVirtual { name("setContentView") }
    }

internal data class ForcedLightCall(val target: MethodTarget, val start: Int)

internal fun PatchRuntime.startingScreenThemeOverride(): ForcedLightCall {
    val startDescriptor = startingScreenFragment.descriptor
    val target =
        method("Starting screen theme override") {
            name("invoke")
            params(Type.Object, Type.Object)
            returns(Type.Object)
            custom {
                classDef.instanceFields.any { it.fieldType == startDescriptor } &&
                    forcedLightStore(this) >= 0
            }
        }
    val store = forcedLightStore(target.method)
    if (store < 0) error("Theme: starting screen forced light pattern not found")
    return ForcedLightCall(target, store - 3)
}

internal fun PatchRuntime.dashboardReportBarThemeOverride(): ForcedLightCall {
    val dashboardDescriptor = dashboardPackActivity.descriptor
    val reportBarLambda =
        method("Dashboard report bar lambda") {
            name("invoke")
            params(Type.Object, Type.Object)
            returns(Type.Object)
            strings("onReportClicked")
            custom { classDef.instanceFields.any { it.fieldType == dashboardDescriptor } }
        }
    val override =
        reportBarLambda.method.instructions.firstNotNullOfOrNull { instruction ->
            val ref = instruction.methodRef ?: return@firstNotNullOfOrNull null
            if (ref.returnType != Type.Void) return@firstNotNullOfOrNull null
            val candidate =
                bytecode.findClass(ref.definingClass)?.methods?.singleOrNull {
                    it.name == ref.name && it.proto == ref.proto
                } ?: return@firstNotNullOfOrNull null
            candidate.takeIf { forcedLightStore(it) >= 0 }
        } ?: error("Theme: report bar composable with forced light mode not found")
    val store = forcedLightStore(override)
    return ForcedLightCall(
        methodTarget("Dashboard report bar theme override") { override },
        store - 3,
    )
}

private fun forcedLightStore(method: Method): Int {
    val instructions = method.instructions
    val storeIndex =
        instructions.indexOfFirst {
            it.opcode == Opcode.IPUT &&
                it.fieldRef?.definingClass == "Landroid/content/res/Configuration;" &&
                it.fieldRef?.name == "uiMode"
        }
    if (storeIndex < 3) return -1
    val read = instructions[storeIndex - 3]
    val mask = instructions[storeIndex - 2]
    val or = instructions[storeIndex - 1]
    val matches =
        read.opcode == Opcode.IGET &&
            read.fieldRef?.name == "uiMode" &&
            mask.opcode == Opcode.AND_INT_LIT8 &&
            or.opcode in setOf(Opcode.OR_INT_LIT8, Opcode.OR_INT_2ADDR)
    return if (matches) storeIndex else -1
}

internal fun PatchRuntime.gamificationNightModeCall(): PointTarget {
    val method = gamificationCreate.method
    val delegateType =
        method.instructions.firstNotNullOfOrNull { instruction ->
            val ref = instruction.methodRef
            if (ref?.name == "getDelegate") ref.returnType else null
        } ?: error("Theme: no getDelegate call in ${method.descriptor}")
    return gamificationCreate.point("Achievements local night mode") {
        invokeVirtual {
            owner(delegateType)
            params(Type.Int)
            returns(Type.Void)
        }
    }
}

internal data class AchievementsHeaderPoints(
    val descriptor: String,
    val points: List<PointTarget>,
)

internal fun PatchRuntime.achievementsHeaderPoints(): List<AchievementsHeaderPoints> {
    // Compose Color has no retained name; its static initializer declares the black, white and
    // transparent constants together.
    val colorClass =
        bytecode.classes.singleOrNull { candidate ->
            val clinit = candidate.methods.firstOrNull { it.name == "<clinit>" } ?: return@singleOrNull false
            val literals = clinit.instructions.mapNotNull { it.literal }.toSet()
            literals.containsAll(setOf(4278190080L, 4294967295L, 4294902015L))
        } ?: error("Theme: Compose Color class not found")
    val clinit = colorClass.methods.first { it.name == "<clinit>" }
    val whiteIndex = clinit.instructions.indexOfFirst { it.literal == 4294967295L }
    if (whiteIndex < 0) error("Theme: Compose Color.White literal not found")
    val whiteField: FieldRef =
        clinit.instructions.drop(whiteIndex).firstNotNullOfOrNull { instruction ->
            if (instruction.opcode == Opcode.SPUT_WIDE) instruction.fieldRef else null
        } ?: error("Theme: Compose Color.White field not found")
    log.info("Theme: Compose Color.White is ${whiteField.definingClass}->${whiteField.name}.")

    val tabEnums =
        bytecode.classes
            .filter { candidate ->
                candidate.staticFields.map { it.name }.toSet()
                    .containsAll(listOf("ACHIEVEMENT", "STATISTICS", "TARIFF"))
            }
            .map { it.descriptor }
            .toSet()
    if (tabEnums.isEmpty()) error("Theme: achievements tab enum not found")
    val headerPrefix = listOf(Type.String, Type.String, Type.String, Type.Int, Type.Int)
    val headers =
        methods("Achievements header methods") {
            opcode(Opcode.SGET_WIDE)
            custom {
                instructionReadsWhite(instructions, whiteField) &&
                    instructions.any { instruction ->
                        if (
                            instruction.opcode != Opcode.INVOKE_STATIC &&
                                instruction.opcode != Opcode.INVOKE_STATIC_RANGE
                        ) {
                            return@any false
                        }
                        val ref = instruction.methodRef ?: return@any false
                        val params = ref.parameterTypes
                        params.firstOrNull() in tabEnums ||
                            (params.size >= headerPrefix.size && params.take(headerPrefix.size) == headerPrefix)
                    }
            }
        }.all
    if (headers.isEmpty()) error("Theme: achievements header methods not found")

    return headers.map { target ->
        // The header selects Color.White inline with sget-wide; no parameter holds the colour.
        val points =
            target
                .points("Achievements header background") {
                    opcode(Opcode.SGET_WIDE)
                    field {
                        owner(whiteField.definingClass)
                        name(whiteField.name)
                        type(whiteField.fieldType)
                    }
                }.all
                .map { it.captureAs("white", Type.Long) }
        AchievementsHeaderPoints(target.descriptor, points)
    }
}

private fun instructionReadsWhite(
    instructions: List<Instruction>,
    whiteField: FieldRef,
): Boolean =
    instructions.any { instruction ->
        instruction.opcode == Opcode.SGET_WIDE &&
            instruction.fieldRef?.definingClass == whiteField.definingClass &&
            instruction.fieldRef?.name == whiteField.name
    }

internal data class GridTileTargets(
    val createTile: MethodTarget,
    val bindingPoint: PointTarget,
    val rootField: FieldRef,
    val bindTile: MethodTarget,
    val colorPoints: List<PointTarget>,
)

internal fun PatchRuntime.gridTileTargets(): GridTileTargets {
    val fragment = gridServicesFragment.classDef
    val adapterDescriptor =
        fragment.instanceFields
            .map { it.fieldType }
            .distinct()
            .firstNotNullOfOrNull { descriptor ->
                val candidate = bytecode.findClass(descriptor) ?: return@firstNotNullOfOrNull null
                val hasCreate =
                    candidate.methods.any {
                        it.parameterTypes == listOf("Landroid/view/ViewGroup;", Type.Int) &&
                            it.returnType.startsWith("L")
                    }
                val hasBind =
                    candidate.methods.any {
                        it.parameterTypes.size == 2 &&
                            it.parameterTypes[1] == Type.Int &&
                            it.returnType == Type.Void
                    }
                if (hasCreate && hasBind) descriptor else null
            } ?: error("Theme: grid tile adapter not found")
    val adapterClass = bytecode.findClass(adapterDescriptor) ?: error("Theme: adapter $adapterDescriptor not found")
    val createMethod =
        adapterClass.methods.singleOrNull {
            it.parameterTypes == listOf("Landroid/view/ViewGroup;", Type.Int) &&
                it.returnType.startsWith("L")
        } ?: error("Theme: grid tile create method not found on $adapterDescriptor")
    val createTile = methodTarget("Grid tile create") { createMethod }
    val viewHolderType = createMethod.returnType
    val viewHolderClass =
        createMethod.instructions.firstNotNullOfOrNull { instruction ->
            if (instruction.opcode != Opcode.NEW_INSTANCE) return@firstNotNullOfOrNull null
            val candidate = bytecode.findClass(instruction.typeRef ?: return@firstNotNullOfOrNull null)
                ?: return@firstNotNullOfOrNull null
            candidate.takeIf { holder ->
                holder.methods.any {
                    it.name == "<init>" &&
                        it.parameterTypes.size == 2 &&
                        it.parameterTypes[0] == adapterDescriptor
                }
            }
        } ?: error("Theme: tile view holder class not found in ${createMethod.descriptor}")
    val bindingConstructor =
        viewHolderClass.methods.singleOrNull {
            it.name == "<init>" &&
                it.parameterTypes.size == 2 &&
                it.parameterTypes[0] == adapterDescriptor
        } ?: error("Theme: tile view holder constructor not found on ${viewHolderClass.descriptor}")
    val bindingDescriptor = bindingConstructor.parameterTypes[1]
    val rootField =
        bindingConstructor.instructions.firstNotNullOfOrNull { instruction ->
            instruction.fieldRef?.takeIf {
                instruction.opcode == Opcode.IGET_OBJECT &&
                    it.definingClass == bindingDescriptor &&
                    it.fieldType == Type.View
            }
        } ?: error("Theme: tile binding root view field not found on $bindingDescriptor")

    // The created tile is only held in the factory call result; no field holds it yet.
    val bindingPoint =
        createTile
            .point("Grid tile binding") {
                invokeStatic { returns(bindingDescriptor) }
            }.next { resultOf(bindingDescriptor) }
            .captureAs("binding", bindingDescriptor)

    val bindMethod =
        adapterClass.methods.singleOrNull {
            it.parameterTypes == listOf(viewHolderType, Type.Int) &&
                it.returnType == Type.Void
        } ?: error("Theme: grid tile bind method not found on $adapterDescriptor")
    val bindTile = methodTarget("Grid tile bind") { bindMethod }
    // Label colours are set through platform TextView calls in the bind method.
    val colorPoints =
        bindTile
            .points("Grid tile label colours") {
                invokeVirtual {
                    owner("android.widget.TextView")
                    name("setTextColor")
                    params(Type.Int)
                }
            }.all
    if (colorPoints.isEmpty()) error("Theme: no tile label colour call in ${bindMethod.descriptor}")

    return GridTileTargets(
        createTile = createTile,
        bindingPoint = bindingPoint,
        rootField = rootField,
        bindTile = bindTile,
        colorPoints = colorPoints,
    )
}
