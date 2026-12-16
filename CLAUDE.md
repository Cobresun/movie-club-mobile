# CLAUDE.md

Kotlin Multiplatform (Compose Multiplatform) movie club app for Android and iOS, backed by the web app's API at `https://movie-club.app/api` and TMDB.

## Setup and Commands

- `local.properties` needs `TMDB_API_KEY=...` or the build fails
- Always pass `-q` to Gradle
- Shared tests on the JVM (fastest): `./gradlew -q :composeApp:testAndroidHostTest`
- Android app: `./gradlew -q :androidApp:assembleDebug`
- iOS compile check: `./gradlew -q :composeApp:compileKotlinIosSimulatorArm64`; full app: `xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp`
- `KoinModulesTest` runs `verify()` over the whole DI graph, so a missing binding fails the tests

## Architecture Rules

Feature packages (`auth`, `club`, `reviews`, `lists`, ...) each have `domain/`, `data/` (`network/`, `repository/`, `dto/`, `mappers/`) and `presentation/`. Shared code lives in `core/`.

- Presentation → Domain ← Data. Domain imports neither; presentation never sees DTOs or data sources; composables talk to view models, not repositories
- Features don't import another feature's `data/` or `presentation/`; anything shared goes in `core/`. (`ClubDestination`/`ClubScreen` compose other features' screens as the nav host; that's expected)
- View models expose `StateFlow` state with `AsyncResult<T>` fields; screens use `collectAsStateWithLifecycle()`

## Dependency Injection (Koin)

- `di/Modules.kt`: one module per feature, gathered by `appModule`; `platformModule` (`Modules.android.kt` / `Modules.ios.kt`) adds platform implementations
- Prefer the constructor DSL: `singleOf(::Impl) { bind<Interface>() }`, `viewModelOf(::X)`. Use a `single { }` lambda only when a parameter isn't a plain `get()`. A defaulted parameter counts: `singleOf` still asks Koin for it and crashes at launch, and `KoinModulesTest` can't catch that
- View models with several route arguments (or a nullable one) destructure them: `viewModel { (slug: String, workId: String) -> X(slug, workId, get()) }`
- `initKoin()` runs once per process (Android `MainApplication`, iOS `setUpKoin()`); Compose uses that instance, so no `KoinApplication`/`KoinContext`

## Networking and Errors

- Session auth is a cookie (BetterAuth) handled by Ktor `HttpCookies`, persisted in DataStore. Cookie rules are in `core/data/CookieJar.kt`; see `auth/CLAUDE.md`
- Data sources wrap requests in `safeCall` (→ `Result<T, DataError.Remote>`) or `apiCall` (→ `Result<T, ApiError>`, which keeps the server's message and HTTP status). Use `apiCall` when the server explains failures (slug taken, invite expired)
- Both wrappers decode off the main thread. Ktor decodes on the caller's dispatcher, which is Main from `viewModelScope`
- User-facing error text always comes from `toUserMessage(action)`, e.g. `"Couldn't save your score. Check your connection and try again."`: snackbars via `error.toUiMessage(action, retry)` (Retry only when retryable), error screens via `asyncError.userMessage(action)`. Convert a `Result` for state with `toAsyncResult()`
- Repository and data source interfaces are `@MustUseReturnValues` (as are `Result.kt`/`AsyncResult.kt`, except the chainable `onSuccess`/`onError`), so the compiler warns when a result is dropped. Ignore one on purpose with `val _ = ...` and a reason. In suspend code use `runSuspendCatching`, not `runCatching`, which would swallow the caller's cancellation
- Log with `AppLog` (`core/platform`), never `println`. Debug lines only print in debug builds; warnings and errors also reach `AppLog.addSink` sinks
- iOS: never call `NSLog` with varargs from Kotlin (`NSLog("%@", s)` segfaults); pass one escaped string

## Offline

- `OfflineStore` keeps the last good answer of each club read on disk (re-encoded DTOs, keys in `OfflineKeys` as `club/<slug>/...`). Bump `OfflineStore.DIRECTORY_NAME` when a stored DTO shape changes incompatibly
- Repositories wrap reads in `offline.readThrough(key, serializer) { network }`: network first, stored answer on NO_INTERNET/timeout/429/5xx. It sits beneath the in-memory `SessionCaches`; `forgetClub`/`clear` (sign-in, sign-out) drop disk entries too
- `saved*()` repository methods return the kept answer without a request, so view models paint it first and then revalidate
- `NetworkMonitor` gates requests: offline ones fail at once with no retries. On reconnect `AppConnectivity` invalidates caches, then emits `reconnected`; screens reload via `OnReconnect { }`
- Writes offline fail fast; view models roll back optimistic changes. Only scores are queued (`reviews/data/ScoreOutbox`, sent on reconnect/launch after checking the current score). Never queue deletes, moves, reorders or other order-dependent writes

## Theming

- Dark scheme by default (matches the web app); a light scheme is user-selectable in Profile → Appearance (`AppearanceSettings`)
- Use `MaterialTheme.colorScheme.*` roles only, with no `Color.White` or `Color(0x...)` in composables. New colors go in `theme/Color.kt` and into both `MovieClubDarkColorScheme` and `MovieClubLightColorScheme`, keeping 4.5:1 text contrast in light
- Fixed-color exceptions: `WrappedColors` (shared story cards), `chartSeriesColor` and `ReelatedColors` (the daily game's hot/warm/cold)
- iOS appearance is set on the window (`SystemChromeAppearance`); native views (tab bar, sheets) inherit it, so don't force a style on them. "Match system" must clear the override, because iOS `isSystemInDarkTheme()` reads the window's traits

## Navigation (Navigation 3)

- Back stacks are lists of the `@Serializable` routes in `app/Route.kt`, saved across process death. New routes must implement the sealed `Route` (it is registered for polymorphic serialization with `subclassesOfSealed`, since iOS has no reflection)
- `App.kt` holds the top-level stack (`LandingPage` → `AuthGraph` → `ClubGraph`); `ClubNavHost` in `ClubDestination.kt` holds the signed-in one
- Use `push` (single-top), `pop` (never empties the stack) and `resetTo` from `app/Navigation.kt`
- Route arguments reach view models as constructor parameters via `koinViewModel { parametersOf(...) }`. `SavedStateHandle` is only for UI state that must survive process death (selected tab, search text, open sheet)
- Results between entries are plain state hoisted into the nav host (e.g. Wrapped's "Go to Reviews" sets `tabRequest`)

## Platform Gotchas

- Bottom tabs use `PlatformTabBar`. On iOS it's a native `UITabBar` in `UIKitView(placedAsOverlay = true)` (for Liquid Glass), which draws above all Compose content: it hides while `LocalNativeChromeVisible` is false. Compose dialogs are a separate layer and cover it fine
- Content scrolls under the iOS tab bar: tab screens add `LocalTabBarInset` to list `contentPadding` and FAB offsets (0.dp on Android)
- Bottom sheets: always `AppBottomSheet` + `rememberAppSheetState()`. On iOS each one is a real `UISheetPresentationController` hosting its own `ComposeUIViewController`, sized to the content's measured height, composed with the opener's locals. UIKit ignores touches while a sheet animates in or out: a tap on a sheet still sliding in reaches the dimming view instead, and `SheetHost` passes it on as `LocalSheetEarlyTap`, so give a sheet's text fields `Modifier.focusOnEarlyTap(focusRequester)`
- Sheet height stays our own measurement (`measureNaturalHeight` → custom detent). CMP 1.13's preferred-size reporting (`sizeThatFits` on the Compose view) doesn't replace it: UIKit never asks a presented controller's view for its size, the strategy flag is `@ExperimentalComposeUiApi`, and the keyboard-up sizing is ours anyway. Revisit at CMP 1.13.1 (full support), e.g. resolving the detent from `controller.view.sizeThatFits`
- iOS accessibility comes from Compose itself (CMP 1.13+): Dynamic Type sets `LocalDensity.fontScale` and follows live changes in every Compose view controller, sheets included, so never override `fontScale`; Bold Text adds 200 to every font weight (read once per launch); Reduce Motion finishes every Compose animation at once. Use `rememberReducedMotion()` (live) to swap in a calmer alternative rather than to stop animations
- Deep links (`app/DeepLinks.kt`): `/join-club/<token>`, `/club/<slug>[/<section>]`, `/share/club/<slug>/review/<workId>`, Reelated's `/reelated[/tv][/<date>|/archive]` and `/play[/<type>]`, and `movieclub://` equivalents. `ClubNavHost` consumes invites and Reelated links (signed out, `App.kt` does), `ClubScreenRoot` consumes club links. Verified App Links / universal links would need `assetlinks.json` and `apple-app-site-association` on the web host
- Material 3 Expressive is public since CMP material3 1.13.0 (Jetpack 1.5.0): `MaterialExpressiveTheme`, `MotionScheme.expressive()`, `ButtonGroup`, `ToggleButton`, floating toolbars and wavy progress need no opt-in; `LoadingIndicator` and `MaterialShapes` still need `@ExperimentalMaterial3ExpressiveApi`. Android draws Expressive, iOS doesn't: branch on `usesMaterialExpressive` (`theme/`), which also picks the motion (`MotionScheme.expressive()` on Android, `standard()` on iOS beside UIKit's springs). `AppTheme` passes our colors, shapes and type to `MaterialExpressiveTheme`, so only motion changes
- Single-choice rows (views, modes, years) use `SegmentedChoice` (`core/presentation/components`): connected `ToggleButton`s on Android, a pill segmented control on iOS. Never `SegmentedButton`, chips or hand-made pills for this. Settings-style choices may stay an iOS checkmark list on iOS (Profile → Appearance)
- Page, sheet and upload spinners use `PageLoadingIndicator` (wavy on Android); progress toward a goal uses `GoalProgressBar`. Small inline spinners in buttons and rows stay a plain `CircularProgressIndicator`
- Text fields: new ones use the state-based API (`TextField`/`OutlinedTextField`/`BasicTextField(state = TextFieldState)`, `InputTransformation` for filtering, `TextFieldLineLimits`, `onKeyboardAction`). Password fields are `OutlinedSecureTextField` (show/hide via `textObfuscationMode`) with `Modifier.semantics { contentType = ContentType.Password / NewPassword }`, and email fields carry `EmailAddress + Username/NewUsername`, for autofill. When a view model owns the text, copy model changes in only when they aren't echoes of typing (see `ScoreFieldEchoes`). State-based fields only scroll their cursor line into view on focus: give outlined fields in a scrolling form `Modifier.bringWholeIntoView()` (`core/presentation`) so the border, supporting text and (on a wrapping `Column`) controls below clear the keyboard. On Android the activity is `adjustResize` (set on `<activity>`, not `<application>`, where it's ignored), so screens with fields need `imePadding()` on their scroll container. `autoCorrectEnabled = false` also turns off iOS spell check: use it for email, search, slug and code fields; iOS `PlatformImeOptions` (spell check, `textContentType`, native text input) still needs `@ExperimentalComposeUiApi`
- Long scrolling poster grids/lists pass `cacheWindow = PosterCacheWindow` (`core/presentation/components/Layouts.kt`) rather than picking their own numbers; others keep the default. Set it on the `Lazy*` composable: the `LazyGridState`/`LazyListState` cache-window constructors are experimental and deprecated
- Fixed non-lazy grids (tiles, facts, calendars) use foundation `Grid` with `equalColumns(n)` instead of `chunked(n)` Rows of `weight(1f)`; children that should match their row's height take `fillMaxSize()`. Grid sizes `Auto` rows from intrinsics, so no `SubcomposeLayout`/`BoxWithConstraints`/lazy lists inside one
- Sliders take a `SliderState`/`RangeSliderState`; the value-based overloads with custom thumbs or track are gone. When the value is also changed elsewhere, set the state from it on each composition (see `RangeFilterSection`)

Open work is tracked in GitHub issues (`gh issue list`).
