package app.kompas.ui.material

import org.junit.Assert.assertEquals
import org.junit.Test

class MaterialPolicyTest {
    @Test
    fun glassIsTheDefaultOnApi31() {
        assertEquals(KompasMaterial.Glass, resolveMaterial(MaterialSignals(sdkInt = 31)))
    }

    @Test
    fun olderApisStaySolid() {
        assertEquals(KompasMaterial.Solid, resolveMaterial(MaterialSignals(sdkInt = 30)))
    }

    @Test
    fun increasedContrastForcesSolidEvenWhenGlassIsChosen() {
        val signals = MaterialSignals(
            sdkInt = 34,
            choice = MaterialChoice.Glass,
            contrast = 0.5f,
        )
        assertEquals(KompasMaterial.Solid, resolveMaterial(signals))
    }

    @Test
    fun defaultContrastDoesNotForceSolid() {
        assertEquals(
            KompasMaterial.Glass,
            resolveMaterial(MaterialSignals(sdkInt = 34, contrast = 0f)),
        )
    }

    @Test
    fun powerSaveAndDisabledBlurForceSolid() {
        assertEquals(
            KompasMaterial.Solid,
            resolveMaterial(MaterialSignals(sdkInt = 34, powerSave = true, choice = MaterialChoice.Glass)),
        )
        assertEquals(
            KompasMaterial.Solid,
            resolveMaterial(MaterialSignals(sdkInt = 34, blurEffectsEnabled = false, choice = MaterialChoice.Glass)),
        )
    }

    @Test
    fun lowRamDefaultsToSolidButTheUserCanChooseGlass() {
        assertEquals(
            KompasMaterial.Solid,
            resolveMaterial(MaterialSignals(sdkInt = 34, lowRam = true)),
        )
        assertEquals(
            KompasMaterial.Glass,
            resolveMaterial(MaterialSignals(sdkInt = 34, lowRam = true, choice = MaterialChoice.Glass)),
        )
    }

    @Test
    fun aFailedFrameTimingCheckDefaultsToSolid() {
        assertEquals(
            KompasMaterial.Solid,
            resolveMaterial(MaterialSignals(sdkInt = 34, frameTimingAllowsGlass = false)),
        )
    }
}
