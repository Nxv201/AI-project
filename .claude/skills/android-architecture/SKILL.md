---
name: android-architecture
description: Android app architecture patterns covering MVVM/UDF, UiState, repositories, use cases and feature modules. Use when structuring a feature, adding a ViewModel or repository, or splitting modules.
---

# Android architecture (MVVM + unidirectional data flow)

## Layers
- **UI**: Composable screens + `ViewModel`. The ViewModel exposes one `StateFlow<UiState>` and accepts events as functions (or a sealed `Action`).
- **Domain (optional)**: use cases for logic reused across ViewModels. Pure Kotlin, no Android imports.
- **Data**: repositories are the single source of truth; they combine local (Room/DataStore) and remote (Retrofit/Ktor) sources and expose `Flow`.

## UiState pattern
```kotlin
data class NotesUiState(
    val isLoading: Boolean = true,
    val notes: List<NoteUi> = emptyList(),
    val errorMessage: String? = null,
)

@HiltViewModel
class NotesViewModel @Inject constructor(
    private val repository: NotesRepository,
) : ViewModel() {
    val uiState: StateFlow<NotesUiState> = repository.observeNotes()
        .map { notes -> NotesUiState(isLoading = false, notes = notes.map { it.toUi() }) }
        .catch { emit(NotesUiState(isLoading = false, errorMessage = it.message)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesUiState())

    fun onDelete(id: Long) = viewModelScope.launch { repository.delete(id) }
}
```

## Repository pattern (offline-first)
```kotlin
interface NotesRepository {
    fun observeNotes(): Flow<List<Note>>
    suspend fun refresh()
    suspend fun delete(id: Long)
}

class OfflineFirstNotesRepository @Inject constructor(
    private val dao: NoteDao,
    private val api: NotesApi,
    @IoDispatcher private val io: CoroutineDispatcher,
) : NotesRepository {
    override fun observeNotes() = dao.observeAll().map { list -> list.map { it.toModel() } }
    override suspend fun refresh() = withContext(io) { dao.upsertAll(api.getNotes().map { it.toEntity() }) }
    override suspend fun delete(id: Long) = withContext(io) { dao.deleteById(id) }
}
```
The UI reads only from the database; the network only writes into it.

## Modules
`:app` → `:feature:*` → `:core:data` → `:core:database`, `:core:network`, `:core:model`; `:core:designsystem` for theme and shared components. Feature modules never depend on each other; navigation is wired in `:app`.

## Anti-patterns
- Business logic in composables or Activities.
- Exposing `MutableStateFlow` or `LiveData` setters from a ViewModel.
- Passing `Context` into ViewModels (use `@ApplicationContext` in data layer if needed).
- One giant `:app` module once the team or feature count grows.
