// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik.telemetry

import app.reseam.patch.*
import app.reseam.patch.dex.*
import app.reseam.patch.types.FieldRef

internal val advertStatisticsManager: ClassTarget =
    klass("Advert statistics manager") { strings("AdvertStatisticsManager") }

internal val collectorInterface: ClassTarget =
    classTarget("Telemetry collector interface") {
        val manager = advertStatisticsManager.classDef
        val descriptor =
            manager.interfaces.singleOrNull { candidate ->
                bytecode.findClass(candidate)?.methods?.any {
                    it.returnType == "Ljava/lang/Object;" && it.parameterTypes.size == 1
                } == true
            } ?: error("Telemetry: collector interface not found on ${manager.descriptor}")
        bytecode.findClass(descriptor) ?: error("Telemetry: collector interface $descriptor not found")
    }

internal val statisticScanService: ClassTarget =
    klass("Statistic scan service") {
        hasInstanceField("Lpl/neptis/platform/data/statisticscan/database/ScannedWifiNetworksDatabase;")
    }

internal val kioskAnalyticsService: ClassTarget =
    klass("Kiosk analytics service") {
        implements(collectorInterface.classDef.descriptor)
        custom {
            methods.any { method ->
                method.instructions.any {
                    it.typeRef == "Lpl/neptis/libraries/kioskanalytics/KioskAnalyticsDatabase;"
                }
            }
        }
    }

internal val btsDatabase: ClassTarget =
    klass("BTS database") { strings("yanosik_db_btsservice") }

internal val btsService: ClassTarget =
    klass("BTS service") {
        implements(collectorInterface.classDef.descriptor)
        custom { methods.any { it.returnType == btsDatabase.classDef.descriptor } }
    }

internal val bigDataAnalyticsManager: ClassTarget =
    klass("Big data analytics manager") { strings("BigDataAnalyticsManager") }

internal val analyticsService: ClassTarget =
    klass("Analytics service") {
        implements(collectorInterface.classDef.descriptor)
        hasInstanceField(bigDataAnalyticsManager.classDef.descriptor)
    }

internal val usageAnalyticsPackage: ClassTarget =
    klass("Usage analytics package") { strings("UsageAnalyticsPackage(map=") }

internal val usageAnalyticsService: ClassTarget =
    klass("Usage analytics service") {
        implements(collectorInterface.classDef.descriptor)
        custom {
            methods.any { method ->
                method.parameterTypes.any { it == usageAnalyticsPackage.classDef.descriptor }
            }
        }
    }

internal val serviceLoggerFactory: ClassTarget =
    klass("Service logger factory") {
        strings("AnalyticsManager", "UsageAnalyticsService", "StatisticScanService")
    }

internal val analyticsManager: ClassTarget =
    klass("Analytics manager") {
        implements(collectorInterface.classDef.descriptor)
        custom {
            val loggerFactory = serviceLoggerFactory.classDef.descriptor
            methods.any { method ->
                if (method.name != "<init>") return@any false
                val instructions = method.instructions
                val factory = instructions.indexOfFirst { it.typeRef == loggerFactory }
                if (factory < 0) return@any false
                instructions
                    .subList(factory, minOf(instructions.size, factory + 4))
                    .any { it.opcode == Opcode.CONST_4 && it.literal == 0L }
            }
        }
    }

internal val analyticsClient: ClassTarget =
    klass("Firebase Analytics client") {
        hasInstanceField("Ljava/util/ArrayList;")
        custom {
            methods.any { method ->
                method.name == "<init>" &&
                    method.parameterTypes ==
                        listOf("Landroid/content/Context;", "Landroid/os/Bundle;")
            } && instanceFields.any { it.fieldType == "Z" }
        }
    }

internal val analyticsClientConstructor: MethodTarget =
    method("Firebase Analytics client constructor") {
        inClass(analyticsClient)
        name("<init>")
        params("Landroid/content/Context;", "Landroid/os/Bundle;")
    }

internal val analyticsClientQueue: FieldTarget =
    fieldTarget("Firebase Analytics pending queue") {
        analyticsClient.classDef.instanceFields.singleOrNull {
            it.fieldType == "Ljava/util/ArrayList;"
        }?.ref ?: error("Telemetry: Analytics pending queue field not found")
    }

internal val analyticsClientDisabledFlag: FieldTarget =
    fieldTarget("Firebase Analytics disabled flag") {
        analyticsClient.classDef.instanceFields.singleOrNull { it.fieldType == "Z" }?.ref
            ?: error("Telemetry: Analytics disabled flag not found")
    }

internal val analyticsDeactivatedFlag: MethodTarget =
    method("Firebase Analytics deactivated flag") {
        strings("firebase_analytics_collection_deactivated")
        returns("Z")
    }

internal val crashlyticsLoggingMethod: MethodTarget =
    method("Crashlytics collection logger") {
        strings("Crashlytics automatic data collection ")
        returns("V")
    }

internal val crashlyticsArbiter: MethodTarget =
    method("Crashlytics collection arbiter") {
        params()
        returns("Z")
        custom {
            instructions.any {
                it.methodRef?.definingClass == crashlyticsLoggingMethod.owner &&
                    it.methodRef?.name == crashlyticsLoggingMethod.name
            }
        }
    }

internal val firebaseCrashlytics: ClassTarget =
    klass("com.google.firebase.crashlytics.FirebaseCrashlytics")

internal val sessionsConfig: MethodTarget =
    method("Firebase Sessions config") {
        strings("firebase_sessions_enabled")
        returns("Ljava/lang/Boolean;")
    }

internal val syncWorker: ClassTarget =
    klass("me.notinote.sdk.service.synchronize.workers.SynchronizeWorker")

internal val dozeWorker: ClassTarget =
    klass("me.notinote.sdk.service.synchronize.workers.BeaconSampleDozeSendingWorker")

internal val revenueCatEvents: ClassTarget =
    klass("com.revenuecat.purchases.common.events.EventsManager")

internal val crashlyticsMethods: List<MethodTarget> =
    listOf(
        method("Crashlytics log") {
            inClass(firebaseCrashlytics)
            name("log")
            params("Ljava/lang/String;")
        },
        method("Crashlytics recordException") {
            inClass(firebaseCrashlytics)
            name("recordException")
            params("Ljava/lang/Throwable;")
        },
        method("Crashlytics setCustomKey") {
            inClass(firebaseCrashlytics)
            name("setCustomKey")
            params("Ljava/lang/String;", "Ljava/lang/String;")
        },
        method("Crashlytics setUserId") {
            inClass(firebaseCrashlytics)
            name("setUserId")
            params("Ljava/lang/String;")
        },
    )

internal val proxiCloud: ClassTarget =
    klass("pl.neptis.features.proxicloud.ProxiCloudController")

internal val proxiCloudEnabled: MethodTarget =
    method("ProxiCloud availability") {
        inClass(proxiCloud)
        name("canProxiCloudEnabled")
        params()
        returns("Z")
    }

internal val notinoteStarter: ClassTarget =
    klass("me.notinote.sdk.NotinoteStarter")

internal val notinoteMethods: List<MethodTarget> =
    listOf(
        method("Notinote init") {
            inClass(notinoteStarter)
            name("init")
            params()
            returns("V")
        },
        method("Notinote start") {
            inClass(notinoteStarter)
            name("start")
            params("Landroid/content/Intent;")
            returns("V")
        },
    )

internal val notinoteRestartReceiver: ClassTarget =
    klass("me.notinote.sdk.receivers.RestartServiceReceiver")

internal val notinoteOnReceive: MethodTarget =
    method("Notinote restart receiver") {
        inClass(notinoteRestartReceiver)
        name("onReceive")
        params("Landroid/content/Context;", "Landroid/content/Intent;")
        returns("V")
    }

internal val revenueCatEventMethods: List<MethodTarget> =
    listOf(
        method("RevenueCat track events") {
            inClass(revenueCatEvents)
            name("track")
            params("Lcom/revenuecat/purchases/common/events/FeatureEvent;")
            returns("V")
        },
        method("RevenueCat flush events") {
            inClass(revenueCatEvents)
            name("flushEvents")
            params("Lcom/revenuecat/purchases/common/Delay;")
            returns("V")
        },
    )

// The queue is stored before the constructor can continue into its event sending path.
internal val analyticsQueuePoint: PointTarget =
    analyticsClientConstructor.point("Analytics pending queue") {
        opcode(Opcode.IPUT_OBJECT)
        field {
            owner(analyticsClient.descriptor)
            name(analyticsClientQueue.name)
            type("Ljava/util/ArrayList;")
        }
    }

internal fun PatchRuntime.collectorStartMethods(): List<MethodTarget> {
    val serviceMethod =
        collectorInterface.classDef.methods.singleOrNull {
            it.parameterTypes.size == 1 && it.returnType == "Ljava/lang/Object;"
        } ?: error("Telemetry: no collector start method on ${collectorInterface.descriptor}")
    val continuation = serviceMethod.parameterTypes.single()
    val collectors =
        listOf(
            analyticsManager,
            analyticsService,
            usageAnalyticsService,
            kioskAnalyticsService,
            advertStatisticsManager,
            statisticScanService,
            btsService,
        )
    return collectors.map { collector ->
        method("Telemetry collector start") {
            inClass(collector)
            name(serviceMethod.name)
            params(continuation)
            returns("Ljava/lang/Object;")
        }
    }
}

internal data class WorkerPieces(val resultType: String, val finish: MethodTarget)

internal data class WorkerTargets(
    val start: MethodTarget,
    val future: FieldRef,
    val complete: MethodTarget,
    val finish: MethodTarget,
    val resultType: String,
)

internal fun PatchRuntime.workerPieces(worker: ClassTarget): WorkerPieces {
    val workerClass = worker.classDef
    val superName = workerClass.superclass ?: error("Telemetry: ${workerClass.descriptor} has no superclass")
    val superClass = bytecode.findClass(superName) ?: error("Telemetry: $superName not found")
    val abstractStart =
        superClass.methods.singleOrNull {
            AccessFlags.ABSTRACT.isSet(it.info.accessFlags) &&
                it.parameterTypes.isEmpty() &&
                it.returnType != "V"
        } ?: error("Telemetry: abstract worker start not found on $superName")
    val startMethod =
        workerClass.methods.singleOrNull {
            it.name == abstractStart.name && it.proto == abstractStart.proto
        } ?: error("Telemetry: ${workerClass.descriptor} implements no ${abstractStart.name}")

    val futureField =
        workerClass.instanceFields.singleOrNull { field ->
            bytecode.findClass(field.fieldType)?.methods?.any {
                it.parameterTypes == listOf("Ljava/lang/Object;") && it.returnType == "Z"
            } == true
        } ?: error("Telemetry: future field not found on ${workerClass.descriptor}")
    val futureClass =
        bytecode.findClass(futureField.fieldType)
            ?: error("Telemetry: future type ${futureField.fieldType} not found")
    val completeMethod =
        futureClass.methods.singleOrNull {
            it.parameterTypes == listOf("Ljava/lang/Object;") && it.returnType == "Z"
        } ?: error("Telemetry: future completion method not found on ${futureClass.descriptor}")

    val completeIndex =
        startMethod.instructions.indexOfFirst {
            it.methodRef?.definingClass == futureClass.descriptor &&
                it.methodRef?.name == completeMethod.name
        }
    if (completeIndex < 0) {
        error("Telemetry: ${workerClass.descriptor} does not complete its worker future")
    }
    val resultRegister =
        startMethod.instructions[completeIndex].invokeRegisters?.get(1)
            ?: error("Telemetry: no result argument in ${workerClass.descriptor}")
    val resultType =
        startMethod.instructions.take(completeIndex).asReversed().firstNotNullOfOrNull { instruction ->
            if (instruction.regA == resultRegister && instruction.opcode == Opcode.NEW_INSTANCE) {
                instruction.typeRef
            } else {
                null
            }
        } ?: error("Telemetry: worker result type not found in ${workerClass.descriptor}")

    val finish =
        methodTarget("Worker finish") {
            superClass.methods.singleOrNull {
                it.parameterTypes == listOf("I") && it.returnType == "V"
            } ?: error("Telemetry: worker finish method not found on $superName")
        }
    return WorkerPieces(resultType, finish)
}

internal fun PatchRuntime.workerTargets(worker: ClassTarget, pieces: WorkerPieces): WorkerTargets {
    val workerClass = worker.classDef
    val superClass =
        bytecode.findClass(
            workerClass.superclass ?: error("Telemetry: ${workerClass.descriptor} has no superclass"),
        )
            ?: error("Telemetry: worker superclass not found")
    val abstractStart =
        superClass.methods.singleOrNull {
            AccessFlags.ABSTRACT.isSet(it.info.accessFlags) &&
                it.parameterTypes.isEmpty() &&
                it.returnType != "V"
        } ?: error("Telemetry: abstract worker start not found")
    val startMethod =
        workerClass.methods.singleOrNull {
            it.name == abstractStart.name && it.proto == abstractStart.proto
        } ?: error("Telemetry: ${workerClass.descriptor} has no worker start")
    val start = methodTarget("Worker start") { startMethod }
    val futureField =
        workerClass.instanceFields.singleOrNull { field ->
            bytecode.findClass(field.fieldType)?.methods?.any {
                it.parameterTypes == listOf("Ljava/lang/Object;") && it.returnType == "Z"
            } == true
        } ?: error("Telemetry: future field not found on ${workerClass.descriptor}")
    val futureClass =
        bytecode.findClass(futureField.fieldType) ?: error("Telemetry: future type not found")
    val completeMethod =
        futureClass.methods.singleOrNull {
            it.parameterTypes == listOf("Ljava/lang/Object;") && it.returnType == "Z"
        } ?: error("Telemetry: future completion method not found")
    val complete = methodTarget("Worker complete") { completeMethod }
    return WorkerTargets(
        start = start,
        future = futureField.ref,
        complete = complete,
        finish = pieces.finish,
        resultType = pieces.resultType,
    )
}
