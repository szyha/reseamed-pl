// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik.androidauto

import app.reseam.patch.*
import app.reseam.patch.dex.*

internal val androidAutoService: ClassTarget =
    klass("Android Auto service") { extends("androidx.car.app.CarAppService") }

internal val hostValidator: ClassTarget =
    classTarget("Android Auto host validator") {
        val service = androidAutoService.classDef
        service.methods
            .map { it.returnType }
            .distinct()
            .mapNotNull { bytecode.findClass(it) }
            .singleOrNull { candidate ->
                candidate.staticFields.any { it.fieldType == candidate.descriptor } &&
                    candidate.methods.any { method ->
                        method.name == "<init>" &&
                            method.parameterTypes.any { it == "Landroid/content/pm/PackageManager;" }
                    }
            } ?: error("Android Auto: HostValidator class not found")
    }

internal val hostValidatorGetter: MethodTarget =
    method("Android Auto host validator getter") {
        inClass(androidAutoService)
        params()
        custom { returnType == hostValidator.descriptor }
    }

internal val disabledHostValidator: FieldTarget =
    fieldTarget("Disabled HostValidator") {
        val validator = hostValidator.classDef
        validator.staticFields
            .singleOrNull { it.fieldType == validator.descriptor }
            ?.ref ?: error("Android Auto: disabled HostValidator field not found")
    }
