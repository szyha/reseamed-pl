// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik

import app.reseam.patch.*
import app.reseam.patch.dex.*

internal val kotlinUnit: ClassTarget =
    klass("Kotlin Unit") {
        strings("kotlin.Unit")
        custom { fields.size == 1 && staticFields.size == 1 }
    }

internal val kotlinUnitInstance: FieldTarget =
    fieldTarget("Kotlin Unit singleton") {
        val unit = kotlinUnit.classDef
        unit.staticFields.singleOrNull { it.fieldType == unit.descriptor }?.ref
            ?: error("Kotlin Unit singleton not found")
    }
