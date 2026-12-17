---
name: android-testing
description: Android testing strategy and recipes covering JUnit, coroutine tests, Turbine, fakes vs mocks, Room tests, Compose UI tests, Espresso, Robolectric and screenshot tests. Use when writing or fixing any Android test.
---

# Android testing

## Pyramid
1. **Local unit tests** (`src/test`): ViewModels, use cases, repositories with fakes. Fast; most tests live here.
2. **Robolectric** (`src/test`): code that needs Android framework classes, and Compose tests that do not need a device.
3. **Instrumented** (`src/androidTest`): Room migrations, real device behavior, end-to-end flows. Run with `./gradlew connectedDebugAndroidTest` or Gradle Managed Devices.

## Coroutine rule
```kotlin
class MainDispatcherRule(val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}
```

## ViewModel test with Turbine
```kotlin
class NotesViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()
    private val repo = FakeNotesRepository()

    @Test fun `shows notes from repository`() = runTest {
        val vm = NotesViewModel(repo)
        vm.uiState.test {
            assertThat(awaitItem().isLoading).isTrue()
            repo.emit(listOf(Note(1, "A", "")))
            assertThat(awaitItem().notes.map { it.id }).containsExactly(1L)
        }
    }
}
```
Prefer fakes (in-memory implementations of your interfaces) over mocks; use MockK for third-party types you cannot fake.

## Compose UI test
```kotlin
@get:Rule val compose = createComposeRule()

@Test fun deleteCallsCallback() {
    var deleted: Long? = null
    compose.setContent { NotesScreen(state = loadedState, onOpen = {}, onDelete = { deleted = it }) }
    compose.onNodeWithContentDescription("Delete A").performClick()
    assertEquals(1L, deleted)
}
```

## Gradle commands
- `./gradlew testDebugUnitTest` (all modules) or `./gradlew :feature:notes:testDebugUnitTest --tests "*NotesViewModelTest"`
- `./gradlew connectedDebugAndroidTest`
- `./gradlew lint detekt`

## Rules
- No `Thread.sleep`; use test dispatchers, `advanceUntilIdle()`, `compose.waitUntil { }`.
- Name tests by behavior. One reason to fail per test.
- Never skip or `@Ignore` a test to make CI green.
