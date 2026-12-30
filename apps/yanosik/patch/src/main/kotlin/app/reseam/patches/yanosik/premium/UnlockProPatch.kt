// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik.premium

import app.reseam.patch.*
import app.reseam.patches.platform.bindings.Platform
import app.reseam.patches.yanosik.YanosikPatchStrings
import app.reseam.patches.yanosik.identityCrisisIntegrity

val unlockPro =
    patch(YanosikPatchStrings.unlockPro) {
        description(YanosikPatchStrings.unlockProDescription)
        compatibleWith("pl.neptis.yanosik.mobi.android"("26.11.1", 6012232))
        dependsOn(identityCrisisIntegrity)

        execute {
            proMapper.replace {
                returnValue(
                    newInstance(
                        activeProEntitlementState.descriptor,
                        activeProEntitlementConstructor.proto,
                        staticField(activeProEntitlement),
                        call(Platform.currentDate),
                        bool(true),
                    ),
                )
            }
            log.info("Premium: ${proMapper.descriptor} reports an active PRO state.")

            ybrMapper.replace {
                returnValue(
                    newInstance(
                        activeYbrEntitlementState.descriptor,
                        activeYbrEntitlementConstructor.proto,
                        staticField(activeYbrEntitlement),
                        call(Platform.currentDate),
                        bool(true),
                    ),
                )
            }
            log.info("Premium: ${ybrMapper.descriptor} reports an active YBR state.")

            premiumSeedState.before {
                capture("seed").assign(
                    newInstance(
                        activeProEntitlementState.descriptor,
                        activeProEntitlementConstructor.proto,
                        staticField(activeProEntitlement),
                        call(Platform.currentDate),
                        bool(true),
                    ),
                )
            }
            log.info(
                "Premium: ${premiumRepositoryConstructor.descriptor} seeds its subscription flow with an active PRO state.",
            )

            val proSettingsBooleans = proSettingsBooleanFields()
            proSettingsStateConstructor.after {
                proSettingsBooleans.forEach { fieldRef -> thisObject.set(fieldRef, bool(true)) }
            }
            log.info("Premium: ${proSettingsStateConstructor.descriptor} enables every PRO settings flag.")

            val overlayBooleans = premiumOverlayBooleanFields()
            premiumOverlayStateConstructor.after {
                overlayBooleans.forEach { fieldRef -> thisObject.set(fieldRef, bool(true)) }
            }
            log.info("Premium: ${premiumOverlayStateConstructor.descriptor} enables every PRO UI flag.")
        }
    }
