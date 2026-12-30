// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik.ads

import app.reseam.patch.*
import app.reseam.patch.dex.*
import app.reseam.patches.platform.bindings.Platform
import app.reseam.patches.yanosik.YanosikPatchStrings
import app.reseam.patches.yanosik.identityCrisisIntegrity
import app.reseam.yanosik.ads.bindings.ProTiles

val removeAds =
    patch(YanosikPatchStrings.removeAds) {
        description(YanosikPatchStrings.removeAdsDescription)
        compatibleWith("pl.neptis.yanosik.mobi.android"("26.11.1", 6012232))
        dependsOn(identityCrisisIntegrity)

        execute {
            advertServiceCheck.before { param(1).assign(bool(true)) }
            log.info("Ads: ${advertServiceCheck.descriptor} always treats premium as active.")

            for (view in advertBannerViews) {
                view.alwaysReturnNull()
                log.info("Ads: ${view.descriptor} renders no banner.")
            }

            val gates = premiumEntitlementGates()
            for (gate in gates) {
                for (check in entitlementCheckPoints(gate)) {
                    check.captureAs("premium", Type.Boolean).after {
                        capture("premium").assign(bool(true))
                    }
                }
            }
            log.info("Ads: ${gates.size} entitlement gates always pass.")

            mapStyleSelector.before {
                paramOfType(mapStyleEnum.descriptor).assign(staticField(mapStylePro))
            }
            log.info("Ads: ${mapStyleSelector.descriptor} always selects the PRO map style.")

            for (getter in advertPoiGetters()) {
                getter.replace { returnValue(call(Platform.emptyList)) }
                log.info("Ads: ${getter.descriptor} returns no sponsored POIs.")
            }

            val bannerAlert = proBannerAlertEdit()
            // The alert model is only held in the register passed to emit; null it after construction.
            bannerAlert.builder.method.insertInstructions(
                bannerAlert.insertIndex,
                buildInstructions { constInt(bannerAlert.modelRegister, 0) },
            )
            log.info("Ads: ${bannerAlert.builder.descriptor} builds no PRO alert banner.")

            val upsell = menuUpsellTargets()
            upsell.menuCard.before {
                whenEqual(
                    param(0).field(upsell.titleField).field(upsell.titleResourceField),
                    int(upsell.titleId),
                ) {
                    returnVoid()
                }
            }
            log.info("Ads: ${upsell.menuCard.descriptor} hides the premium upsell card.")

            val paywall = historyPaywallEdit()
            // The popup register is filled by a move-object after construction; null it before use.
            paywall.method.method.insertInstructions(
                paywall.insertIndex,
                buildInstructions { constInt(paywall.popupRegister, 0) },
            )
            log.info("Ads: ${paywall.method.descriptor} opens no travel history paywall.")

            appPreferenceSetupProAlert.alwaysReturn()
            log.info("Ads: ${appPreferenceSetupProAlert.descriptor} draws no PRO alert.")
            appPreferenceNoAdObserver.alwaysReturnNull()
            log.info("Ads: ${appPreferenceNoAdObserver.descriptor} keeps the ad row hidden.")

            for (method in listOf(gridInitAdapter, gridNewData)) {
                method.before { param(0).assign(call(ProTiles.remove, param(0))) }
                log.info("Ads: ${method.descriptor} removes PRO tiles from the grid.")
            }
        }
    }
