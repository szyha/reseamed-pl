// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik.ads

import app.reseam.patch.*
import app.reseam.patch.dex.*
import app.reseam.patch.types.FieldRef

internal val advertService: ClassTarget =
    klass("Advert service") { strings("AdvertService") }

internal val startAppAdvertService: ClassTarget =
    klass("StartApp advert service") { strings("StartAppAdvertService") }

internal val advertServiceCheck: MethodTarget =
    method("Advert service entitlement check") {
        inClass(advertService)
        returns(Type.Object)
        param(1, Type.Boolean)
        flags(AccessFlags.STATIC)
    }

internal val advertBannerFragments: List<ClassTarget> =
    listOf(
        klass("pl.neptis.features.adsbanners.banners.dashboard.AdsDashboardMainFragment"),
        klass("pl.neptis.features.adsbanners.banners.small.AdsSmallMainFragment"),
    )

internal val advertBannerViews: List<MethodTarget> =
    advertBannerFragments.map { fragment ->
        method("Ad banner fragment view") {
            inClass(fragment)
            name("onCreateView")
            params(
                "Landroid/view/LayoutInflater;",
                "Landroid/view/ViewGroup;",
                "Landroid/os/Bundle;",
            )
            returns(Type.View)
        }
    }

internal val activeProEntitlementState: ClassTarget =
    klass("Active PRO entitlement state") { strings("Pro(type=") }

internal val entitlementInterface: ClassTarget =
    classTarget("Premium entitlement interface") {
        val state = activeProEntitlementState.classDef
        val descriptor =
            state.interfaces.singleOrNull()
                ?: error("Ads: expected one entitlement interface on ${state.descriptor}, got ${state.interfaces}")
        bytecode.findClass(descriptor) ?: error("Ads: entitlement interface $descriptor not found")
    }

internal val launcherActivity: ClassTarget =
    klass("pl.neptis.user.ui.launcher.LauncherActivity")

internal val gridServicesFragment: ClassTarget =
    klass("pl.neptis.features.servicesgrid.presentation.GridServicesFragment")

internal val appPreferenceActivity: ClassTarget =
    klass("pl.neptis.features.settings.AppPreferenceActivity")

internal val proUpsellHost: ClassTarget =
    klass("PRO upsell host") { strings("app.yanosik.pro.menu") }

internal val proBannerBuilder: MethodTarget =
    method("PRO banner builder") {
        inClass(proUpsellHost)
        strings("app.yanosik.pro.menu")
    }

internal val mapStyleEnum: ClassTarget =
    klass("Map style enum") { enumConstants("DEFAULT", "PRO") }

internal val mapStyleSelector: MethodTarget =
    method("Map style selector") {
        returns(Type.String)
        stringsContaining("/v2/pro/")
    }

internal val mapStylePro: FieldTarget = mapStyleEnum.enumConstant("PRO")

internal val appPreferenceSetupProAlert: MethodTarget =
    method("Settings PRO alert") {
        inClass(appPreferenceActivity)
        name("setupProAlert")
        params()
        returns(Type.Void)
    }

internal val appPreferenceNoAdObserver: MethodTarget =
    method("Settings advert observer") {
        inClass(appPreferenceActivity)
        name("setupNoAdvSection\$lambda\$0\$2")
        custom { returnType != Type.Void }
    }

internal val gridInitAdapter: MethodTarget =
    method("Grid adapter setup") {
        inClass(gridServicesFragment)
        name("initGridAdapter")
        params(Type.List)
        returns(Type.Void)
    }

internal val gridNewData: MethodTarget =
    method("Grid data update") {
        inClass(gridServicesFragment)
        name("onNewGridServicesData")
        params(Type.List)
        returns(Type.Void)
    }

private val premiumBooleanAdGates: MethodsTarget =
    methods("Premium boolean ad gates") {
        returns(Type.Boolean)
        custom {
            instructions.any {
                it.opcode == Opcode.INSTANCE_OF && it.typeRef == entitlementInterface.descriptor
            }
        }
    }

private val premiumAudioAlertGate: MethodTarget =
    method("Premium audio alert gate") {
        paramCount(2)
        param(0, Type.List)
        returns(Type.Object)
        custom {
            instructions.any {
                it.opcode == Opcode.INSTANCE_OF && it.typeRef == entitlementInterface.descriptor
            }
        }
    }

private val premiumAdClickGate: MethodTarget =
    method("Premium ad click gate") {
        params(Type.Object, Type.Object, Type.Object, Type.Object)
        returns(Type.Object)
        custom {
            instructions.any {
                it.opcode == Opcode.INSTANCE_OF && it.typeRef == entitlementInterface.descriptor
            }
        }
    }

private val premiumAdvertModelGate: MethodTarget =
    method("Premium advert model gate") {
        paramCount(1)
        custom {
            returnType != Type.Boolean &&
                returnType != Type.Object &&
                returnType != Type.Void &&
                instructions.any {
                    it.opcode == Opcode.INSTANCE_OF && it.typeRef == entitlementInterface.descriptor
                }
        }
    }

private val launcherAdGate: MethodTarget =
    method("Launcher ad gate") {
        inClass(launcherActivity)
        custom {
            instructions.any {
                it.opcode == Opcode.INSTANCE_OF && it.typeRef == entitlementInterface.descriptor
            }
        }
    }

private val startAppAdGate: MethodTarget =
    method("StartApp ad gate") {
        inClass(startAppAdvertService)
        custom {
            instructions.any {
                it.opcode == Opcode.INSTANCE_OF && it.typeRef == entitlementInterface.descriptor
            }
        }
    }

internal fun premiumEntitlementGates(): List<MethodTarget> =
    premiumBooleanAdGates.all +
        listOf(
            premiumAudioAlertGate,
            premiumAdClickGate,
            premiumAdvertModelGate,
            launcherAdGate,
            startAppAdGate,
        )

// Each ad gate tests the entitlement inline with instance-of; no parameter or field exposes it.
internal fun entitlementCheckPoints(gate: MethodTarget): List<PointTarget> {
    val entitlement = entitlementInterface.descriptor
    val points =
        gate.points("Premium entitlement check") {
            where { opcode == Opcode.INSTANCE_OF && typeRef == entitlement }
        }.all
    if (points.isEmpty()) error("Ads: no instance-of $entitlement in ${gate.descriptor}")
    return points
}

// AdvertPoi models only share their Serializable marker and diagnostic toString label, so the
// enclosing response classes are located from those markers.
internal fun PatchRuntime.advertPoiGetters(): List<MethodTarget> {
    val wrappers =
        bytecode.classes.filter { candidate ->
            candidate.interfaces.contains("Ljava/io/Serializable;") &&
                candidate.methods.any { method ->
                    method.name == "toString" &&
                        method.instructions.any {
                            it.opcode == Opcode.CONST_STRING && it.toString().contains("AdvertPoi{")
                        }
                }
        }
    if (wrappers.isEmpty()) error("Ads: advert POI wrapper classes not found")

    val responseClasses =
        bytecode.classes.filter { candidate ->
            candidate.methods.any { method ->
                method.instructions.any { instruction ->
                    instruction.opcode == Opcode.NEW_INSTANCE &&
                        wrappers.any { it.descriptor == instruction.typeRef }
                }
            }
        }
    if (responseClasses.isEmpty()) error("Ads: advert POI response classes not found")

    return responseClasses.mapNotNull { response ->
        val parser =
            response.methods.firstOrNull { method ->
                method.instructions.any { instruction ->
                    instruction.opcode == Opcode.NEW_INSTANCE &&
                        wrappers.any { it.descriptor == instruction.typeRef }
                }
            } ?: return@mapNotNull null
        val parserInstructions = parser.instructions
        val firstWrapperIndex =
            parserInstructions.indexOfFirst { instruction ->
                instruction.opcode == Opcode.NEW_INSTANCE &&
                    wrappers.any { it.descriptor == instruction.typeRef }
            }
        val listField =
            parserInstructions
                .take(firstWrapperIndex)
                .asReversed()
                .firstNotNullOfOrNull { instruction ->
                    if (
                        instruction.opcode == Opcode.IGET_OBJECT &&
                            instruction.fieldRef?.definingClass == response.descriptor &&
                            instruction.fieldRef?.fieldType == "Ljava/util/ArrayList;"
                    ) {
                        instruction.fieldRef
                    } else {
                        null
                    }
                } ?: error("Ads: no advert POI list field in ${response.descriptor}")

        method("Advert POI list getter") {
            inClass(klass(response.descriptor))
            params()
            returns(Type.List)
            custom {
                instructions.any { instruction ->
                    instruction.opcode == Opcode.IGET_OBJECT &&
                        instruction.fieldRef?.definingClass == listField.definingClass &&
                        instruction.fieldRef?.name == listField.name
                }
            }
        }
    }
}

internal data class ProBannerAlertEdit(
    val builder: MethodTarget,
    val insertIndex: Int,
    val modelRegister: Int,
)

internal fun PatchRuntime.proBannerAlertEdit(): ProBannerAlertEdit {
    val builder = proBannerBuilder
    val instructions = builder.method.instructions
    val emitIndex =
        instructions.indexOfFirst {
            it.methodRef?.name == "emit" && (it.invokeRegisters?.size ?: 0) >= 2
        }
    if (emitIndex < 0) error("Ads: no emit call in ${builder.descriptor}")
    val valueRegister =
        instructions[emitIndex].invokeRegisters!![1]
    val creationIndex =
        (emitIndex - 1 downTo 0).firstOrNull { index ->
            val instruction = instructions[index]
            instruction.opcode == Opcode.NEW_INSTANCE && instruction.regA == valueRegister
        } ?: error("Ads: no PRO alert model creation in ${builder.descriptor}")
    val constructorIndex =
        (creationIndex + 1 until emitIndex).firstOrNull { index ->
            val instruction = instructions[index]
            instruction.methodRef?.name == "<init>" &&
                instruction.invokeRegisters?.contains(valueRegister) == true
        } ?: error("Ads: no PRO alert model constructor in ${builder.descriptor}")
    return ProBannerAlertEdit(builder, constructorIndex + 1, valueRegister)
}

internal data class MenuUpsellTargets(
    val menuCard: MethodTarget,
    val titleField: FieldRef,
    val titleResourceField: FieldRef,
    val titleId: Int,
)

internal fun PatchRuntime.menuUpsellTargets(): MenuUpsellTargets {
    val menuTitleId =
        resources.id("string", "menu_without_ybr_title")?.toInt()
            ?: error("Ads: @string/menu_without_ybr_title not found")
    val menuBuilder =
        method("Menu card model builder") {
            literals(menuTitleId.toLong())
            custom {
                instructions.any {
                    it.opcode == Opcode.INSTANCE_OF &&
                        it.typeRef == entitlementInterface.descriptor
                }
            }
        }
    val instructions = menuBuilder.method.instructions
    val titleLiteralIndex = instructions.indexOfFirst { it.literal == menuTitleId.toLong() }
    if (titleLiteralIndex < 0) {
        error("Ads: menu title resource literal not found in ${menuBuilder.descriptor}")
    }
    val titleModelDescriptor =
        instructions.drop(titleLiteralIndex).firstNotNullOfOrNull { instruction ->
            val ref = instruction.methodRef
            if (ref?.name == "<init>" && ref.parameterTypes.contains(Type.Int)) {
                ref.definingClass
            } else {
                null
            }
        } ?: error("Ads: menu title model not found in ${menuBuilder.descriptor}")
    val modelDescriptor = menuBuilder.returnType
    val modelClass =
        bytecode.findClass(modelDescriptor)
            ?: error("Ads: menu card model $modelDescriptor not found")
    val titleField =
        modelClass.instanceFields.singleOrNull { it.fieldType == titleModelDescriptor }?.ref
            ?: error("Ads: menu card title field not found on $modelDescriptor")
    val titleModelClass =
        bytecode.findClass(titleModelDescriptor)
            ?: error("Ads: menu title model $titleModelDescriptor not found")
    val titleResourceField =
        titleModelClass.instanceFields.singleOrNull { it.fieldType == Type.Int }?.ref
            ?: error("Ads: menu title resource field not found on $titleModelDescriptor")
    val menuCard =
        method("Menu card composable") {
            returns(Type.Void)
            param(0, modelDescriptor)
            param(2, Type.Int)
            custom { parameterTypes.size == 3 }
        }
    return MenuUpsellTargets(menuCard, titleField, titleResourceField, menuTitleId)
}

internal data class HistoryPaywallEdit(
    val method: MethodTarget,
    val insertIndex: Int,
    val popupRegister: Int,
)

internal fun PatchRuntime.historyPaywallEdit(): HistoryPaywallEdit {
    val historyCtaId =
        resources.id("string", "travel_history_pro_banner_cta")?.toInt()
            ?: error("Ads: @string/travel_history_pro_banner_cta not found")
    val historyPaywallMethods =
        methods("Travel history paywall") { literals(historyCtaId.toLong()) }.all
    val historyPaywall =
        historyPaywallMethods.singleOrNull()
            ?: error(
                "Ads: expected one travel history paywall method, got ${historyPaywallMethods.map { it.descriptor }}",
            )
    val instructions = historyPaywall.method.instructions
    val buttonIndex = instructions.indexOfFirst { it.literal == historyCtaId.toLong() }
    if (buttonIndex < 0) error("Ads: travel history paywall button not found")
    val popupConstructor =
        (buttonIndex until instructions.size).firstOrNull { index ->
            val ref = instructions[index].methodRef
            ref?.name == "<init>" && ref.parameterTypes.size == 6
        } ?: error("Ads: travel history paywall popup constructor not found")
    val move = instructions.getOrNull(popupConstructor + 1)
    if (move?.opcode != Opcode.MOVE_OBJECT) error("Ads: unexpected travel history popup code")
    val popupRegister = move.regA ?: error("Ads: travel history popup move has no register")
    return HistoryPaywallEdit(historyPaywall, popupConstructor + 2, popupRegister)
}
