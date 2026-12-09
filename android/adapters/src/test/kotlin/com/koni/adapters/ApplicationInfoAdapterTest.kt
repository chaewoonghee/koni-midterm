package com.koni.adapters

import org.junit.Assert.assertEquals
import org.junit.Test

class ApplicationInfoAdapterTest {
    @Test fun phaseIsReadFromVersionAndLegacyVersionHasSafeDefault() {
        assertEquals(24, ApplicationInfoAdapter("0.24.0-phase24", "debug").read().phase)
        assertEquals(1, ApplicationInfoAdapter("1.0.0", "release").read().phase)
    }
}
