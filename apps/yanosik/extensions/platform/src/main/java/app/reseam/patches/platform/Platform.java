// SPDX-License-Identifier: GPL-3.0-only

package app.reseam.patches.platform;

import app.reseam.runtime.Export;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/** Platform values handed to app code from patches. */
@Export
public final class Platform {
    private Platform() {}

    @Export
    public static Date currentDate() {
        return new Date();
    }

    @Export
    public static List<Object> emptyList() {
        return Collections.emptyList();
    }

    @Export
    public static Boolean falseBoolean() {
        return Boolean.FALSE;
    }
}
