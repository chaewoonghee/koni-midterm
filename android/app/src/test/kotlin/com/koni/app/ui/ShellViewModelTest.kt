package com.koni.app.ui

import com.koni.core.ApplicationInfo
import com.koni.core.ApplicationInfoPort
import com.koni.core.GetApplicationInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class ShellViewModelTest {
    @Test fun `view model reads its injected use case rather than a service locator`() {
        val expected = ApplicationInfo("fixture", "test", 1)
        val viewModel = ShellViewModel(GetApplicationInfo(ApplicationInfoPort { expected }))
        assertEquals(expected, viewModel.state.value.applicationInfo)
    }
}
