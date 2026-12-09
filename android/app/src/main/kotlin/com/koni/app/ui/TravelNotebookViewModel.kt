package com.koni.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koni.core.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class NotebookUiState(val places: List<NotebookPlace> = emptyList(), val loading: Boolean = true, val error: Boolean = false)
class TravelNotebookViewModel(private val port: TravelNotebookPort, private val io: CoroutineDispatcher) : ViewModel() {
    private val savePlace = SaveNotebookPlace(port)
    private val mutable = MutableStateFlow(NotebookUiState())
    val state = mutable.asStateFlow()
    init { reload() }
    fun reload() = viewModelScope.launch { try { mutable.value = NotebookUiState(port.list(), false) } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { mutable.value = NotebookUiState(loading = false, error = true) } }
    fun toggle(sign: Sign) = viewModelScope.launch(io) {
        val sceneId = sign.imagePath
        try { if (port.list().any { it.placeId == sceneId }) port.remove(sceneId) else savePlace(sign); reload() }
        catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { mutable.value = mutable.value.copy(error = true) }
    }
    fun visit(id: String, visited: Boolean) = viewModelScope.launch(io) {
        try { port.setVisited(id, visited); reload() } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { mutable.value = mutable.value.copy(error = true) }
    }
    fun remove(id: String) = viewModelScope.launch(io) { try { port.remove(id); reload() } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { mutable.value = mutable.value.copy(error = true) } }
}
