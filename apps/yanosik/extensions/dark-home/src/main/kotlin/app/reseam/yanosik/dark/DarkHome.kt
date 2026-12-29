// SPDX-License-Identifier: GPL-3.0-only

@file:JvmName("DarkHome")

package app.reseam.yanosik.dark

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.ImageView
import android.widget.TextView
import app.reseam.runtime.Export

private const val SURFACE = 0xFF192026.toInt()
private const val SURFACE_ALTERNATIVE = 0xFF303A40.toInt()
private const val ON_SURFACE = 0xFFF1F5F7.toInt()
private const val FORCE_DARK_WINDOW = 0xFF121212.toInt()
private const val LOG_TAG = "YanosikDarkHome"

private val FORCE_DARK_ACTIVITIES = setOf("pl.neptis.feature.newgamification.NewGamificationActivity")
private var achievementsDark = false

@Export
fun apply(activity: Activity) {
    if (!isNight(activity.resources.configuration)) return
    val root = activity.findViewById<View>(android.R.id.content) ?: return
    recolour(root)
    root.viewTreeObserver.addOnGlobalLayoutListener(
        object : ViewTreeObserver.OnGlobalLayoutListener {
            override fun onGlobalLayout() {
                recolour(root)
            }
        },
    )
}

@Export
fun applyToView(view: View) {
    if (isNight(view.resources.configuration)) recolour(view)
}

@Export
fun followSystemTheme(activity: Activity) {
    setThemeAtNight(activity, "AppTheme")
}

@Export
fun forceDarkTheme(activity: Activity) {
    achievementsDark = isNight(activity.resources.configuration)
    if (!achievementsDark) return
    setThemeAtNight(activity, "AppTheme.Preferences")
    val window = activity.window
    window.setBackgroundDrawable(ColorDrawable(FORCE_DARK_WINDOW))
    window.statusBarColor = FORCE_DARK_WINDOW
    val decor = window.decorView
    decor.systemUiVisibility = decor.systemUiVisibility and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
}

@Export
fun achievementsHeaderBackground(): Long {
    val colour = if (achievementsDark) Color.TRANSPARENT else Color.WHITE
    return (colour.toLong() and 0xFFFFFFFFL) shl 32
}

@Export
fun allowComposeForceDark(view: View) {
    val activity = activityOf(view.context)
    val forced = activity != null && activity.javaClass.name in FORCE_DARK_ACTIVITIES
    view.isForceDarkAllowed = forced
}

@Export
fun setTextColor(view: TextView, colour: Int) {
    val darkOnNight =
        isNight(view.resources.configuration) &&
            Color.alpha(colour) > 0 &&
            luminance(colour) < 0.35
    view.setTextColor(if (darkOnNight) withAlphaOf(colour, ON_SURFACE) else colour)
}

private fun activityOf(context: Context): Activity? {
    var current = context
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun setThemeAtNight(activity: Activity, name: String) {
    if (!isNight(activity.resources.configuration)) return
    val theme = activity.resources.getIdentifier(name, "style", activity.packageName)
    if (theme != 0) activity.setTheme(theme)
    else Log.w(LOG_TAG, "$name not found, ${activity.javaClass.name} stays light")
}

private fun isNight(configuration: Configuration) =
    configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

private fun recolour(view: View) {
    if (view.javaClass.name.startsWith("androidx.compose.ui.platform.")) return
    recolourBackground(view)
    when (view) {
        is TextView -> recolourText(view)
        is ImageView -> recolourIcon(view)
    }
    if (view is ViewGroup) {
        for (index in 0 until view.childCount) recolour(view.getChildAt(index))
    }
}

private fun recolourCard(view: View) {
    try {
        val colours = view.javaClass.getMethod("getCardBackgroundColor").invoke(view) as? ColorStateList
        if (colours == null) return
        val colour = colours.defaultColor
        val replacement = darkSurfaceFor(colour) ?: return
        view.javaClass
            .getMethod("setCardBackgroundColor", Int::class.javaPrimitiveType)
            .invoke(view, withAlphaOf(colour, replacement))
    } catch (exception: ReflectiveOperationException) {
        Log.w(LOG_TAG, "Card colour accessors failed on ${view.javaClass.name}", exception)
        view.background?.setTint(SURFACE)
    } catch (exception: ClassCastException) {
        Log.w(LOG_TAG, "Card colour accessors failed on ${view.javaClass.name}", exception)
        view.background?.setTint(SURFACE)
    }
}

private fun recolourBackground(view: View) {
    if (view.javaClass.name.contains("CardView")) {
        recolourCard(view)
        return
    }
    val background = view.background
    if (background is ColorDrawable) {
        val colour = background.color
        val replacement = darkSurfaceFor(colour) ?: return
        view.setBackgroundColor(withAlphaOf(colour, replacement))
    } else if (background is GradientDrawable) {
        val colour = background.color?.defaultColor ?: return
        val replacement = darkSurfaceFor(colour) ?: return
        (background.mutate() as GradientDrawable).setColor(withAlphaOf(colour, replacement))
    }
}

private fun recolourText(view: TextView) {
    if (hasOwnLightBackground(view)) return
    val colour = view.currentTextColor
    if (Color.alpha(colour) > 0 && luminance(colour) < 0.35) {
        view.setTextColor(withAlphaOf(colour, ON_SURFACE))
    }
    val hint = view.currentHintTextColor
    if (Color.alpha(hint) > 0 && luminance(hint) < 0.35) {
        view.setHintTextColor(withAlphaOf(hint, ON_SURFACE))
    }
    val tint = view.compoundDrawableTintList
    if (tint != null) {
        val iconColour = tint.defaultColor
        if (Color.alpha(iconColour) > 0 && luminance(iconColour) < 0.35) {
            view.compoundDrawableTintList = ColorStateList.valueOf(withAlphaOf(iconColour, ON_SURFACE))
        }
    }
}

private fun recolourIcon(view: ImageView) {
    if (hasOwnLightBackground(view)) return
    val tint = view.imageTintList
    if (tint != null) {
        val colour = tint.defaultColor
        if (Color.alpha(colour) > 0 && luminance(colour) < 0.35) {
            view.imageTintList = ColorStateList.valueOf(withAlphaOf(colour, ON_SURFACE))
        }
    } else if (
        view.id != View.NO_ID &&
            view.id == view.resources.getIdentifier("userNameDropdown", "id", view.context.packageName)
    ) {
        view.imageTintList = ColorStateList.valueOf(ON_SURFACE)
    }
}

private fun hasOwnLightBackground(view: View): Boolean {
    val background: Drawable = view.background ?: return false
    val colour =
        when (background) {
            is ColorDrawable -> background.color
            is GradientDrawable -> background.color?.defaultColor ?: return false
            else -> return false
        }
    return Color.alpha(colour) > 0 && luminance(colour) >= 0.35
}

private fun darkSurfaceFor(colour: Int): Int? {
    if (Color.alpha(colour) == 0) return null
    val red = Color.red(colour)
    val green = Color.green(colour)
    val blue = Color.blue(colour)
    val neutral = maxOf(red, green, blue) - minOf(red, green, blue) <= 8
    if (!neutral || luminance(colour) < 0.85) return null
    return if (red == 255 && green == 255 && blue == 255) SURFACE else SURFACE_ALTERNATIVE
}

private fun withAlphaOf(source: Int, colour: Int) = (colour and 0x00FFFFFF) or (source and 0xFF000000.toInt())

private fun luminance(colour: Int): Double =
    (0.2126 * Color.red(colour) + 0.7152 * Color.green(colour) + 0.0722 * Color.blue(colour)) / 255.0
