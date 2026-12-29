// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.yanosik

import app.reseam.patch.ExternalPatch

// Identity Crisis ships as its own bundle, which users load next to this one.
internal val identityCrisisIntegrity =
    ExternalPatch(
        "identity-crisis",
        "top.madkarma.patches.universal.pairip.pairipVmIntegrity",
    )
