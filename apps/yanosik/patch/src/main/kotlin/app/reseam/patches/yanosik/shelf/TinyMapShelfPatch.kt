// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik.shelf

import app.reseam.patch.*
import app.reseam.patches.yanosik.YanosikPatchStrings
import app.reseam.patches.yanosik.identityCrisisIntegrity

private const val NEGLIGIBLE_ELEVATION = 0.0001f

val tinyMapShelf =
    patch(YanosikPatchStrings.tinyMapShelf) {
        description(YanosikPatchStrings.tinyMapShelfDescription)
        compatibleWith("pl.neptis.yanosik.mobi.android"("26.11.1", 6012232))
        dependsOn(identityCrisisIntegrity)

        execute {
            val targets = shelfTargets()

            targets.shortcutTilesCall.skipWhen { bool(true) }
            targets.footerRowsCall.skipWhen { bool(true) }
            log.info(
                "Shelf: ${targets.searchMenu} composes no shortcut tiles or footer rows.",
            )

            // The scrim opacity is computed among live low registers, so test the content state at
            // method entry and reuse the flag at the computation.
            val searchShelfInHost = targets.sheetHost.reserveLocal("searchShelf", Type.Boolean)
            targets.sheetHost.before {
                whenInstanceOf(param(0), targets.searchState) {
                    local(searchShelfInHost).assign(bool(true))
                }
            }
            targets.scrimOpacity.after {
                whenTrue(local(searchShelfInHost)) {
                    capture("opacity").assign(float(0f))
                }
            }
            log.info(
                "Shelf: ${targets.sheetHost.descriptor} leaves the map undimmed behind the search shelf.",
            )

            val searchShelfInSheet = targets.sheetLambda.reserveLocal("searchShelf", Type.Boolean)
            targets.sheetLambda.before {
                whenInstanceOf(thisObject.field(targets.sheetContent), targets.searchState) {
                    local(searchShelfInSheet).assign(bool(true))
                }
            }
            targets.dragHandleVisible.after {
                whenTrue(local(searchShelfInSheet)) {
                    capture("visible").assign(bool(false))
                }
            }
            log.info(
                "Shelf: ${targets.sheetLambda.descriptor} hides the drag handle for the search shelf.",
            )

            targets.shadowElevation.before {
                whenTrue(local(searchShelfInSheet)) {
                    capture("elevation").assign(float(NEGLIGIBLE_ELEVATION))
                }
            }
            log.info(
                "Shelf: ${targets.sheetLambda.descriptor} keeps only negligible shadow elevation for the search shelf.",
            )

            targets.backgroundColour.before {
                whenTrue(local(searchShelfInSheet)) {
                    capture("color").assign(long(0))
                }
            }
            log.info(
                "Shelf: ${targets.sheetLambda.descriptor} makes the sheet background transparent for the search shelf.",
            )
        }
    }
