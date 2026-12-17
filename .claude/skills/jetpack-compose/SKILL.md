---
name: jetpack-compose
description: Jetpack Compose + Material 3 patterns covering state hoisting, lifecycle-aware collection, lazy lists, side effects, theming, previews and accessibility. Use when writing or reviewing any Compose UI.
---

# Jetpack Compose

## Route / Screen split
```kotlin
@Composable
fun NotesRoute(viewModel: NotesViewModel = hiltViewModel(), onOpen: (Long) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    NotesScreen(state = state, onOpen = onOpen, onDelete = viewModel::onDelete)
}

@Composable
fun NotesScreen(state: NotesUiState, onOpen: (Long) -> Unit, onDelete: (Long) -> Unit, modifier: Modifier = Modifier) {
    when {
        state.isLoading -> LoadingIndicator(modifier)
        state.errorMessage != null -> ErrorMessage(state.errorMessage, modifier)
        else -> LazyColumn(modifier) {
            items(state.notes, key = { it.id }) { note ->
                NoteRow(note, onClick = { onOpen(note.id) }, onDelete = { onDelete(note.id) })
            }
        }
    }
}
```

## Rules of thumb
- Every composable that emits UI takes `modifier: Modifier = Modifier` as its first optional parameter.
- `collectAsStateWithLifecycle()` (lifecycle-runtime-compose), not `collectAsState()`, for flows from ViewModels.
- Side effects: `LaunchedEffect(key)` for suspend work tied to a key, `DisposableEffect` for register/unregister, `rememberUpdatedState` for callbacks used inside long-lived effects.
- One-off events (snackbar, navigation): prefer modelling them as state the UI consumes and clears, instead of a `Channel`.
- Performance: stable keys in lazy lists, `derivedStateOf` for values computed from scroll state, read fast-changing state in lambdas (`Modifier.offset { }`) to skip recomposition, check with Layout Inspector recomposition counts.
- Theming: colors and type from `MaterialTheme`; support dynamic color on Android 12+ and dark theme.
- Accessibility: `contentDescription` on meaningful icons (null for decorative), 48dp touch targets, `Modifier.semantics { }` for custom controls, test with large font scale and TalkBack.

## Previews
```kotlin
@PreviewLightDark
@PreviewFontScale
@Composable
private fun NotesScreenPreview() = AppTheme {
    NotesScreen(state = NotesUiState(isLoading = false, notes = sampleNotes), onOpen = {}, onDelete = {})
}
```

## Anti-patterns
- Passing a ViewModel into child composables.
- Doing I/O or heavy sorting inside composition.
- `mutableStateOf` in a ViewModel when the rest of the state is a `StateFlow` (pick one).
