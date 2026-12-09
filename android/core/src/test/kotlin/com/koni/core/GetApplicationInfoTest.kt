package com.koni.core

import org.junit.Assert.assertEquals
import org.junit.Test

class GetApplicationInfoTest {
    @Test fun `uses injected application information without an Android runtime`() {
        val expected = ApplicationInfo("test-version", "test", 1)
        val useCase = GetApplicationInfo(ApplicationInfoPort { expected })
        assertEquals(expected, useCase())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `empty version is rejected`() {
        ApplicationInfo(" ", "debug", 1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `phase must be positive`() {
        ApplicationInfo("test", "debug", 0)
    }
}
