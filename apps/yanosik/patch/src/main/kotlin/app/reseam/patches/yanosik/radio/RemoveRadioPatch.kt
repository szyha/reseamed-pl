// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik.radio

import app.reseam.patch.*
import app.reseam.patches.platform.bindings.Platform
import app.reseam.patches.yanosik.YanosikPatchStrings
import app.reseam.patches.yanosik.identityCrisisIntegrity
import app.reseam.patches.yanosik.kotlinUnitInstance

val removeRadio =
    patch(YanosikPatchStrings.removeRadio) {
        description(YanosikPatchStrings.removeRadioDescription)
        compatibleWith("pl.neptis.yanosik.mobi.android"("26.11.1", 6012232))
        dependsOn(identityCrisisIntegrity)

        execute {
            val radioButton = radioButton()

            radioFeatureClasses.replace { returnValue(call(Platform.emptyList)) }
            log.info("Radio: ${radioFeatureClasses.descriptor} returns no feature classes.")

            val checks = radioNavigationChecks.all
            if (checks.isEmpty()) {
                error("Radio: no ${radioNavigationState.descriptor} check in ${navigationModels.descriptor}")
            }
            for (check in checks) {
                check.captureAs("shown", Type.Boolean).after {
                    capture("shown").assign(bool(false))
                }
            }
            log.info("Radio: ${navigationModels.descriptor} no longer builds the radio navigation model.")

            radioButton.alwaysReturn()
            log.info("Radio: ${radioButton.descriptor} renders nothing.")

            radioServiceStart.replace { returnValue(staticField(kotlinUnitInstance)) }
            log.info("Radio: ${radioServiceStart.descriptor} starts no player.")
        }
    }
