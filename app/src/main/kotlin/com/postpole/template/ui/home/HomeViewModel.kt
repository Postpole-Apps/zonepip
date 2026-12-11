package com.postpole.template.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.postpole.template.data.Item
import com.postpole.template.data.ItemDao
import com.postpole.template.review.ReviewPrompter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One-shot events for the Home screen. */
sealed interface HomeEvent {
    data class Deleted(val item: Item) : HomeEvent
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val dao: ItemDao,
    private val review: ReviewPrompter,
) : ViewModel() {

    val items: StateFlow<List<Item>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _reviewRequests = Channel<Unit>(Channel.CONFLATED)

    /** Emits when the UI should show the Play In-App Review sheet. */
    val reviewRequests: Flow<Unit> = _reviewRequests.receiveAsFlow()

    private val _events = Channel<HomeEvent>(Channel.BUFFERED)

    /** One-shot UI events such as [HomeEvent.Deleted]. */
    val events: Flow<HomeEvent> = _events.receiveAsFlow()

    fun addItem(title: String, now: Long = System.currentTimeMillis()) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            dao.insert(Item(title = trimmed, createdAt = now))
            // Adding an item is the template's "positive action"; apps should call this from their own.
            if (review.recordPositiveAction()) _reviewRequests.trySend(Unit)
        }
    }

    /** Deletes the row and emits [HomeEvent.Deleted]. Not a positive action for the review policy. */
    fun deleteItem(item: Item) {
        viewModelScope.launch {
            dao.delete(item)
            _events.trySend(HomeEvent.Deleted(item))
        }
    }

    /** Restores a deleted item with its original id and createdAt; no-op if the id already exists. */
    fun undoDelete(item: Item) {
        viewModelScope.launch { dao.insertIfAbsent(item) }
    }
}
