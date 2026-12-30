// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik.androidauto

import app.reseam.patch.*
import app.reseam.patches.yanosik.YanosikPatchStrings
import app.reseam.patches.yanosik.identityCrisisIntegrity

val bypassAndroidAutoCertificateChecks =
    patch(YanosikPatchStrings.bypassAndroidAuto) {
        description(YanosikPatchStrings.bypassAndroidAutoDescription)
        compatibleWith("pl.neptis.yanosik.mobi.android"("26.11.1", 6012232))
        dependsOn(identityCrisisIntegrity)

        execute {
            hostValidatorGetter.replace { returnValue(staticField(disabledHostValidator)) }
            log.info(
                "Android Auto: ${hostValidatorGetter.descriptor} returns ${disabledHostValidator.owner}->${disabledHostValidator.name}.",
            )
        }
    }
