package com.postpole.zonepip.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.postpole.zonepip.analytics.Analytics
import com.postpole.zonepip.analytics.NoOpAnalytics
import com.postpole.zonepip.data.Item
import com.postpole.zonepip.data.ItemDao
import com.postpole.zonepip.data.StoredDataException
import com.postpole.zonepip.review.ReviewPrompter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One-shot events for the Home screen. */
sealed interface HomeEvent {
    data class Deleted(val item: Item) : HomeEvent

    /** The database could not be used (for example a failed migration). */
    data object DatabaseError : HomeEvent
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val dao: ItemDao,
    private val review: ReviewPrompter,
    private val analytics: Analytics = NoOpAnalytics,
) : ViewModel() {

    private val _events = Channel<HomeEvent>(Channel.BUFFERED)

    /** One-shot UI events such as [HomeEvent.Deleted]. */
    val events: Flow<HomeEvent> = _events.receiveAsFlow()

    private fun databaseFailed(e: Throwable) {
        analytics.recordNonFatal(StoredDataException("Database could not be used", e))
        _events.trySend(HomeEvent.DatabaseError)
    }

    val items: StateFlow<List<Item>> = dao.observeAll()
        .catch {
            databaseFailed(it)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _reviewRequests = Channel<Unit>(Channel.CONFLATED)

    /** Emits when the UI should show the Play In-App Review sheet. */
    val reviewRequests: Flow<Unit> = _reviewRequests.receiveAsFlow()

    private suspend fun guarded(block: suspend () -> Unit): Boolean = try {
        block()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        databaseFailed(e)
        false
    }

    fun addItem(title: String, now: Long = System.currentTimeMillis()) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            if (!guarded { dao.insert(Item(title = trimmed, createdAt = now)) }) return@launch
            // Adding an item is the template's "positive action"; apps should call this from their own.
            if (review.recordPositiveAction()) _reviewRequests.trySend(Unit)
        }
    }

    /** Deletes the row and emits [HomeEvent.Deleted]. Not a positive action for the review policy. */
    fun deleteItem(item: Item) {
        viewModelScope.launch {
            if (guarded { dao.delete(item) }) _events.trySend(HomeEvent.Deleted(item))
        }
    }

    /** Restores a deleted item with its original id and createdAt; no-op if the id already exists. */
    fun undoDelete(item: Item) {
        viewModelScope.launch { guarded { dao.insertIfAbsent(item) } }
    }
}
