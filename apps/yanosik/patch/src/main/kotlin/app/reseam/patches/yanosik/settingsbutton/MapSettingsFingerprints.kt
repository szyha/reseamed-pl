// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik.settingsbutton

import app.reseam.patch.*

internal val mapSettingsIcon: MethodTarget =
    method("Map settings icon") {
        params()
        strings("gear")
        custom { returnType.startsWith("L") }
    }

internal val mapSettingsButton: MethodTarget =
    method("Map settings button") {
        returns(Type.Void)
        calls(mapSettingsIcon)
    }
