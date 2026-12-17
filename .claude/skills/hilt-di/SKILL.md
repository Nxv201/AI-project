---
name: hilt-di
description: Dependency injection on Android with Hilt covering setup, modules, scopes, qualifiers, ViewModel injection and test replacement. Use when adding a dependency, a module, or making a class injectable.
---

# Hilt

## Setup
- Apply the Hilt Gradle plugin and KSP (prefer KSP over kapt); dependencies come from `libs.versions.toml`.
- `@HiltAndroidApp class App : Application()`; `@AndroidEntryPoint` on Activities; `@HiltViewModel` + `@Inject constructor` on ViewModels; `hiltViewModel()` in Compose (hilt-navigation-compose).

## Bindings
```kotlin
@Module @InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds abstract fun bindNotesRepository(impl: OfflineFirstNotesRepository): NotesRepository
}

@Module @InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun db(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "app.db").build()
    @Provides fun noteDao(db: AppDatabase): NoteDao = db.noteDao()
}
```
- `@Binds` for interface → implementation; `@Provides` for third-party or builder objects.
- Scope only what must be shared (`@Singleton` for database, HTTP client). Unscoped is the default for a reason.
- Qualifiers for multiple bindings of one type (`@IoDispatcher`, `@AuthClient`).

## Tests
- Unit tests: construct classes directly with fakes; no Hilt needed.
- Instrumented tests: `@HiltAndroidTest`, `HiltAndroidRule`, and `@TestInstallIn(replaces = [DataModule::class])` to swap in fakes. Use a custom `HiltTestApplication` runner.

## Anti-patterns
- Injecting `Activity` context into singletons (leaks).
- Field injection in classes you control; prefer constructor injection.
