package com.koni.app.navigation

import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object LearnRoute
@Serializable data object CaptureRoute
@Serializable data object NotebookRoute
@Serializable data object JournalRoute
@Serializable data object RestaurantGuideRoute
@Serializable data object NearbyPlacesRoute
@Serializable data object MoreRoute

enum class TopLevelTab { HOME, LEARN, CAPTURE, NOTEBOOK, MORE }
