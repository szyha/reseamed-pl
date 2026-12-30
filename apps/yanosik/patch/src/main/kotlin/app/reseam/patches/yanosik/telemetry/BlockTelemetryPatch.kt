// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik.telemetry

import app.reseam.patch.*
import app.reseam.patch.dex.*
import app.reseam.patches.platform.bindings.Platform
import app.reseam.patches.yanosik.YanosikPatchStrings
import app.reseam.patches.yanosik.identityCrisisIntegrity
import app.reseam.patches.yanosik.kotlinUnitInstance

val blockTelemetry =
    patch(YanosikPatchStrings.blockTelemetry) {
        description(YanosikPatchStrings.blockTelemetryDescription)
        compatibleWith("pl.neptis.yanosik.mobi.android"("26.11.1", 6012232))
        dependsOn(identityCrisisIntegrity)

        execute {
            for (start in collectorStartMethods()) {
                start.replace { returnValue(staticField(kotlinUnitInstance)) }
                log.info("Telemetry: ${start.descriptor} starts no collector.")
            }

            analyticsQueuePoint.after {
                thisObject.set(analyticsClientDisabledFlag, bool(true))
                returnVoid()
            }
            log.info("Telemetry: ${analyticsClientConstructor.descriptor} disables data collection.")

            analyticsDeactivatedFlag.alwaysReturn(true)
            log.info("Telemetry: ${analyticsDeactivatedFlag.descriptor} reports analytics as deactivated.")

            crashlyticsArbiter.alwaysReturn(false)
            log.info("Telemetry: ${crashlyticsArbiter.descriptor} reports automatic collection disabled.")

            for (method in crashlyticsMethods) {
                method.alwaysReturn()
                log.info("Telemetry: ${method.descriptor} does nothing.")
            }

            sessionsConfig.replace { returnValue(call(Platform.falseBoolean)) }
            log.info("Telemetry: ${sessionsConfig.descriptor} disables Firebase Sessions.")

            proxiCloudEnabled.alwaysReturn(false)
            log.info("Telemetry: ${proxiCloudEnabled.descriptor} disables proxi.cloud.")

            for (method in notinoteMethods) {
                method.alwaysReturn()
                log.info("Telemetry: ${method.descriptor} does nothing.")
            }
            notinoteOnReceive.alwaysReturn()
            log.info("Telemetry: ${notinoteOnReceive.descriptor} does nothing.")

            val pieces = workerPieces(syncWorker)
            for (worker in listOf(syncWorker, dozeWorker)) {
                val targets = workerTargets(worker, pieces)
                targets.start.before {
                    val future = thisObject.field(targets.future)
                    future.call(targets.complete, newInstance(targets.resultType))
                    thisObject.call(targets.finish, int(1))
                    returnValue(future)
                }
                log.info("Telemetry: ${targets.start.descriptor} finishes immediately without collecting.")
            }

            for (method in revenueCatEventMethods) {
                method.alwaysReturn()
                log.info("Telemetry: ${method.descriptor} does nothing.")
            }
        }
    }
