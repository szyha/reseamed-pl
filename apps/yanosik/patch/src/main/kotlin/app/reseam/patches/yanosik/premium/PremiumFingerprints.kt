// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik.premium

import app.reseam.patch.*
import app.reseam.patch.dex.*
import app.reseam.patch.types.FieldRef

internal val premiumRepository: ClassTarget =
    klass("Premium repository") { strings("pro_web_subscription", "ybr_combined") }

internal val proMapper: MethodTarget =
    method("PRO entitlement mapper") {
        inClass(premiumRepository)
        strings("pro_web_subscription")
    }

internal val ybrMapper: MethodTarget =
    method("YBR entitlement mapper") {
        inClass(premiumRepository)
        strings("ybr_combined")
    }

internal val activeProEntitlementState: ClassTarget =
    klass("Active PRO entitlement state") { strings("Pro(type=") }

internal val activeYbrEntitlementState: ClassTarget =
    klass("Active YBR entitlement state") { strings("Ybr(type=") }

internal val activeProEntitlementConstructor: MethodTarget =
    method("Active PRO entitlement constructor") {
        inClass(activeProEntitlementState)
        name("<init>")
    }

internal val activeYbrEntitlementConstructor: MethodTarget =
    method("Active YBR entitlement constructor") {
        inClass(activeYbrEntitlementState)
        name("<init>")
    }

private fun entitlementTypeOf(state: ClassTarget): ClassTarget =
    classTarget("entitlement type") {
        val stateClass = state.classDef
        val constructor = stateClass.methods.single { it.name == "<init>" }
        bytecode.findClass(constructor.parameterTypes.first())
            ?: error("Premium: entitlement enum ${constructor.parameterTypes.first()} not found")
    }

internal val proEntitlementType: ClassTarget = entitlementTypeOf(activeProEntitlementState)
internal val ybrEntitlementType: ClassTarget = entitlementTypeOf(activeYbrEntitlementState)

internal val activeProEntitlement: FieldTarget = proEntitlementType.enumConstant("ACTIVE")
internal val activeYbrEntitlement: FieldTarget = ybrEntitlementType.enumConstant("ACTIVE")

internal val proSettingsState: ClassTarget =
    klass("PRO settings state") { strings("ProState(isProEnabled=") }

internal val proSettingsStateConstructor: MethodTarget =
    method("PRO settings state constructor") {
        inClass(proSettingsState)
        name("<init>")
    }

internal val premiumOverlayState: ClassTarget =
    klass("Premium overlay state") { strings("PremiumState(status=") }

internal val premiumOverlayStateConstructor: MethodTarget =
    method("Premium overlay state constructor") {
        inClass(premiumOverlayState)
        name("<init>")
    }

internal val premiumRepositoryConstructor: MethodTarget =
    method("Premium repository constructor") {
        inClass(premiumRepository)
        name("<init>")
        hasParam("Landroid/content/Context;")
    }

// The constructor passes the seed to a static factory inline; no declaration exposes it.
internal val premiumSeedState: PointTarget =
    premiumRepositoryConstructor
        .point("Seed premium state") {
            opcode(Opcode.SGET_OBJECT)
            then { invokeStatic { params(Type.Object) } }
        }
        .captureArgumentAs("seed", 0, Type.Object)

internal fun proSettingsBooleanFields(): List<FieldRef> {
    val fields =
        proSettingsState.classDef.instanceFields
            .filter { it.fieldType == "Z" }
            .map { it.ref }
    if (fields.isEmpty()) error("Premium: no boolean setting fields on ${proSettingsState.descriptor}")
    return fields
}

internal fun premiumOverlayBooleanFields(): List<FieldRef> {
    val fields =
        premiumOverlayState.classDef.instanceFields
            .filter { it.fieldType == "Z" }
            .map { it.ref }
    if (fields.isEmpty()) error("Premium: no boolean overlay fields on ${premiumOverlayState.descriptor}")
    return fields
}
