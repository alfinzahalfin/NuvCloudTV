package com.nuvio.tv.core.plugin.cloudstream

import android.content.Context
import android.content.SharedPreferences
import com.nuvio.tv.core.plugin.TestDiagnostics
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.*
import org.junit.Test

class PluginSafeModeTest {
    @Test fun pauseSurvivesLoaderRecreationAndBlocksAllDexEntryPointsUntilResumed() {
        val context = mockk<Context>()
        val prefs = mockk<SharedPreferences>()
        val editor = mockk<SharedPreferences.Editor>(relaxUnitFun = true)
        var saved = false
        every { context.getSharedPreferences("cs_recovery", Context.MODE_PRIVATE) } returns prefs
        every { prefs.getBoolean("safe_mode", false) } answers { saved }
        every { prefs.edit() } returns editor
        every { editor.putBoolean("safe_mode", any()) } answers { saved = secondArg<Boolean>(); editor }
        fun loader() = ExternalExtensionLoader(context, mockk())

        val initial = loader()
        assertFalse(initial.safeMode.value)
        initial.setSafeMode(true)
        assertTrue(initial.safeMode.value)
        val restarted = loader()
        assertTrue(restarted.safeMode.value)
        val diagnostics = mockk<TestDiagnostics>(relaxUnitFun = true)
        assertTrue(restarted.loadExtension("demo").isEmpty())
        assertNull(restarted.getApi("demo"))
        assertTrue(restarted.loadExtensionWithDiagnostics("demo", diagnostics).isEmpty())
        restarted.ensureExtractorsLoaded(listOf("demo"), diagnostics)
        verify(exactly = 2) { diagnostics.addStep(match { it.contains("Safe Mode") }) }
        verify(exactly = 0) { context.filesDir }

        restarted.setSafeMode(false)
        assertFalse(restarted.safeMode.value)
        assertFalse(loader().safeMode.value)
        verify(exactly = 2) { editor.apply() }
    }
}
