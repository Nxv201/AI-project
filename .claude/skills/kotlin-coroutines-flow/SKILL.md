---
name: kotlin-coroutines-flow
description: Kotlin coroutines and Flow on Android covering scopes, dispatchers, structured concurrency, StateFlow/SharedFlow, cancellation and error handling. Use when writing async code, flows or background work.
---

# Coroutines and Flow on Android

## Scopes
- UI work: `viewModelScope` in ViewModels, `lifecycleScope` + `repeatOnLifecycle(STARTED)` in Views/Activities.
- Work that must outlive a screen: an injected application `CoroutineScope` (`@ApplicationScope`), or WorkManager for deferrable/guaranteed work.
- Never `GlobalScope`. Never `runBlocking` on the main thread.

## Dispatchers
Inject dispatchers so tests can replace them:
```kotlin
@Qualifier @Retention(AnnotationRetention.RUNTIME) annotation class IoDispatcher

@Module @InstallIn(SingletonComponent::class)
object DispatchersModule {
    @Provides @IoDispatcher fun io(): CoroutineDispatcher = Dispatchers.IO
}
```
Suspend functions should be main-safe: the function that does blocking work switches with `withContext(io)`.

## Flow
- Cold `Flow` from repositories; convert to hot `StateFlow` in the ViewModel with `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)`.
- Combine sources with `combine`, transform with `map`/`flatMapLatest`, handle errors with `catch` (upstream only) and `retry`.
- `SharedFlow` for events broadcast to several collectors; `StateFlow` for state.
- Use `distinctUntilChanged()` only where equality checks are cheap; `StateFlow` already does it.

## Cancellation and errors
- Do not catch `CancellationException` (or rethrow it). `runCatching` swallows it; avoid it around suspend calls.
- Use `supervisorScope` when one child failure must not cancel siblings.
- Long loops check `ensureActive()` or call suspending functions.

## Testing
`runTest` + `StandardTestDispatcher`, `Dispatchers.setMain` via a JUnit rule, Turbine (`flow.test { awaitItem() }`) for flows. See the `android-testing` skill.
