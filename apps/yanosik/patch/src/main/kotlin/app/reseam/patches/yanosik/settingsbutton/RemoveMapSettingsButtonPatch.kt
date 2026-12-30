// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik.settingsbutton

import app.reseam.patch.*
import app.reseam.patches.yanosik.YanosikPatchStrings
import app.reseam.patches.yanosik.identityCrisisIntegrity

val removeMapSettingsButton =
    patch(YanosikPatchStrings.removeSettingsButton) {
        description(YanosikPatchStrings.removeSettingsButtonDescription)
        compatibleWith("pl.neptis.yanosik.mobi.android"("26.11.1", 6012232))
        dependsOn(identityCrisisIntegrity)

        execute {
            mapSettingsButton.alwaysReturn()
            log.info("Map settings: ${mapSettingsButton.descriptor} renders no button.")
        }
    }
