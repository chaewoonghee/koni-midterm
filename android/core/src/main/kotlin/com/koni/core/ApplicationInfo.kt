package com.koni.core

data class ApplicationInfo(val version: String, val environment: String, val phase: Int) {
    init {
        require(version.isNotBlank()) { "Version must not be blank" }
        require(environment.isNotBlank()) { "Environment must not be blank" }
        require(phase > 0) { "Phase must be positive" }
    }
}

fun interface ApplicationInfoPort {
    fun read(): ApplicationInfo
}

class GetApplicationInfo(private val source: ApplicationInfoPort) {
    operator fun invoke(): ApplicationInfo = source.read()
}
