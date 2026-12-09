package com.koni.adapters

import com.koni.core.ApplicationInfo
import com.koni.core.ApplicationInfoPort

class ApplicationInfoAdapter(version: String, environment: String) : ApplicationInfoPort {
    private val info = ApplicationInfo(version, environment,
        phase = version.substringAfterLast("-phase", missingDelimiterValue = "").toIntOrNull() ?: 1)
    override fun read(): ApplicationInfo = info
}
