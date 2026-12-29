// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik.radio

import app.reseam.patch.*
import app.reseam.patch.dex.*

internal val radioFeature: ClassTarget =
    klass("Radio feature") {
        custom {
            methods.any { method ->
                method.returnType == "Landroidx/fragment/app/o;" &&
                    method.instructions.any {
                        it.typeRef == "Lpl/neptis/features/dashboard_radio/MainFragment;"
                    }
            }
        }
    }

internal val radioFeatureClasses: MethodTarget =
    method("Radio feature classes") {
        inClass(radioFeature)
        params()
        returns("Ljava/util/List;")
    }

internal val radioNavigationState: ClassTarget =
    klass("Radio navigation state") { strings("ShowRadioHub(isPlaying=") }

internal val navigationModels: MethodTarget =
    method("Navigation models") {
        returns(Type.Object)
        opcode(Opcode.INSTANCE_OF)
        custom {
            instructions.any {
                it.typeRef == radioNavigationState.descriptor &&
                    it.opcode == Opcode.INSTANCE_OF
            }
        }
    }

// The navigation model builder is the only method checking for the radio state.
internal val radioNavigationChecks: PointsTarget =
    navigationModels.points("Radio navigation checks") {
        opcode(Opcode.INSTANCE_OF)
        type(radioNavigationState.descriptor)
    }

internal val radioService: ClassTarget =
    klass("Radio service") { strings("RadioService") }

internal val radioServiceStart: MethodTarget =
    method("Radio service start") {
        inClass(radioService)
        custom {
            !info.isStatic &&
                parameterTypes.size == 1 &&
                returnType == "Ljava/lang/Object;"
        }
    }

internal fun PatchRuntime.radioButton(): MethodTarget {
    val label = resources.id("string", "radio") ?: error("Radio: @string/radio not found")
    return method("Radio map button") {
        literals(label.toLong())
        paramCount(4)
        returns(Type.Void)
    }
}
