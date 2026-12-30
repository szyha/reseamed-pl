// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik.theme

import app.reseam.patch.*
import app.reseam.patches.yanosik.YanosikPatchStrings
import app.reseam.patches.yanosik.identityCrisisIntegrity
import app.reseam.yanosik.dark.bindings.DarkHome

val homeDarkMode =
    patch(YanosikPatchStrings.homeDarkMode) {
        description(YanosikPatchStrings.homeDarkModeDescription)
        compatibleWith("pl.neptis.yanosik.mobi.android"("26.11.1", 6012232))
        dependsOn(identityCrisisIntegrity)

        execute {
            val startingOverride = startingScreenThemeOverride()
            startingOverride.target.method.removeInstructions(startingOverride.start, 4)
            log.info(
                "Theme: ${startingOverride.target.descriptor} no longer forces the starting screen light.",
            )

            val reportBarOverride = dashboardReportBarThemeOverride()
            reportBarOverride.target.method.removeInstructions(reportBarOverride.start, 4)
            log.info(
                "Theme: ${reportBarOverride.target.descriptor} no longer forces the report bar light.",
            )

            profileCreate.before { call(DarkHome.followSystemTheme, thisObject) }
            profileContentView.after { call(DarkHome.apply, thisObject) }
            log.info("Theme: profile settings follow the system theme.")

            gamificationNightModeCall().skipWhen { bool(true) }
            gamificationCreate.before { call(DarkHome.forceDarkTheme, thisObject) }
            log.info("Theme: achievements uses force dark.")

            composeForceDarkOptOut.replace {
                call(DarkHome.allowComposeForceDark, param(0))
                returnVoid()
            }
            log.info("Theme: ${composeForceDarkOptOut.descriptor} keeps Compose force dark allowed.")

            for (header in achievementsHeaderPoints()) {
                for (point in header.points) {
                    point.after {
                        capture("white").assign(call(DarkHome.achievementsHeaderBackground))
                    }
                }
                log.info("Theme: ${header.descriptor} uses the transparent achievements header at night.")
            }

            dashboardCreate.after { call(DarkHome.apply, thisObject) }
            log.info("Theme: ${dashboardCreate.descriptor} recolours the home screen after create.")

            gridOnViewCreated.before { call(DarkHome.applyToView, param(0)) }
            profileOnViewCreated.before { call(DarkHome.applyToView, param(0)) }
            log.info("Theme: grid and profile sections recolour their XML views.")

            val tiles = gridTileTargets()
            tiles.bindingPoint.after {
                call(DarkHome.applyToView, capture("binding").field(tiles.rootField))
            }
            log.info("Theme: ${tiles.createTile.descriptor} recolours each new grid tile.")

            for (point in tiles.colorPoints) {
                point.redirectTo(DarkHome.setTextColor)
            }
            log.info("Theme: ${tiles.bindTile.descriptor} recolours tile labels.")
        }
    }
