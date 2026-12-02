package app.kompas.ui.material

enum class MaterialChoice { Auto, Glass, Solid }

enum class KompasMaterial { Glass, Solid }

/**
 * Inputs for [resolveMaterial]. [contrast] is `UiModeManager.getContrast()` on API 34+,
 * otherwise 0. Values above 0 are increased contrast. [blurEffectsEnabled] is
 * `WindowManager.isCrossWindowBlurEnabled()` on API 31+.
 */
data class MaterialSignals(
    val sdkInt: Int,
    val choice: MaterialChoice = MaterialChoice.Auto,
    val contrast: Float = 0f,
    val powerSave: Boolean = false,
    val lowRam: Boolean = false,
    val blurEffectsEnabled: Boolean = true,
    val frameTimingAllowsGlass: Boolean = true,
)

fun resolveMaterial(signals: MaterialSignals): KompasMaterial {
    if (signals.sdkInt < 31) return KompasMaterial.Solid
    if (signals.contrast > 0f) return KompasMaterial.Solid
    if (signals.powerSave) return KompasMaterial.Solid
    if (!signals.blurEffectsEnabled) return KompasMaterial.Solid
    if (signals.choice == MaterialChoice.Solid) return KompasMaterial.Solid
    if (signals.choice == MaterialChoice.Glass) return KompasMaterial.Glass
    if (signals.lowRam || !signals.frameTimingAllowsGlass) return KompasMaterial.Solid
    return KompasMaterial.Glass
}
