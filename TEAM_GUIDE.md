# Vitrine — Team Guide

Read this before writing any code. It explains how the project is structured, which shared code already exists (use it, don't rewrite it), and the rules every screen must follow.

**Course:** SWE 483 Mobile Application Development (KSU), Dr. Achraf Gazdar
**App:** customers browse our group's vitrine (store), its categories and products, then search/filter, use favorites and the cart, submit an order and track its status.
**Package:** `com.ksu.swe483.vitrine` · Kotlin · XML Views · minSdk 24 · targetSdk 37

---

## 1. Who builds what

| Part | Owner | Status |
|---|---|---|
| Shared foundation (networking, models, session, errors, shared layouts, main shell) | A | Done |
| Login, Register, Logout, Vitrine tab, Profile | A | Done |
| Catalog tab: categories, products, search/filters, product details (FR3, FR4, FR5) | B | `ui/catalog/CatalogFragment.kt` placeholder |
| Favorites tab (FR6) | B | `ui/favorites/FavoritesFragment.kt` placeholder |
| Cart tab + submit order (FR7, FR8) | C | `ui/cart/CartFragment.kt` placeholder |
| Order history + status tracking (FR9) | C | empty `ui/orders/` package; menu entry in `MainActivity` |

Suggested order: Catalog → Product details → Favorites → Cart → Submit order → Orders.

**Replace the placeholder file contents. Keep the class names and packages.** `MainActivity` already opens them from the bottom navigation, so you shouldn't need to edit `MainActivity`. The only exception is the "My Orders" menu item (search for `teammate C`).

---

## 2. Hard constraints (graded)

**Allowed:** Kotlin, XML layouts, Activities, Fragments, RecyclerView, Intents, Menus, Retrofit 2 + Gson, coroutines (`viewModelScope`, `lifecycleScope`), ViewModel + LiveData, SharedPreferences, Material Components, Glide (images only).

**Forbidden:**
- Jetpack Compose
- Hilt, Dagger or Koin
- StateFlow or Flow in the UI layer
- The Supabase SDK
- The Navigation Component
- Any other architecture library

**Level:** simple, readable, commented code at a 3rd-year student level. Don't use sealed-class state machines, repository interfaces or generic abstractions.

**Always:**
- Use View Binding. Never use `findViewById`.
- Put every user-visible text in `res/values/strings.xml`.
- Write comments for teammates who read the code without context.

---

## 3. Project structure

```
app/src/main/java/com/ksu/swe483/vitrine/
├── VitrineApplication.kt      init TokenManager + RetrofitClient (once, at app start)
├── MainActivity.kt            logged-in shell: toolbar, bottom nav (4 tabs), overflow menu
├── data/
│   ├── model/                 Gson data classes (Auth, Profile, Vitrine, Catalog, Favorite, Cart, Order)
│   ├── remote/ApiService.kt   EVERY endpoint, already written
│   ├── remote/RetrofitClient.kt  RetrofitClient.api, adds the auth headers for you
│   └── local/TokenManager.kt  saved session (token, user id, email, expiry)
├── ui/
│   ├── auth/                  LoginActivity (launcher), RegisterActivity + ViewModels
│   ├── vitrine/               VitrineFragment + ViewModel  ← COPY THIS PATTERN
│   ├── profile/               ProfileActivity + ViewModel
│   ├── catalog/               teammate B
│   ├── favorites/             teammate B
│   ├── cart/                  teammate C
│   └── orders/                teammate C
└── util/
    ├── Constants.kt           BASE_URL, ANON_KEY, GROUP_CODE
    ├── ErrorHandler.kt        user-facing error messages + forceLogout()
    ├── NetworkUtils.kt        isOnline(context)
    ├── Validators.kt          email / password / phone rules
    └── ViewExtensions.kt      show(), hide(), toast(), loadImage(url), applySystemBarsPadding()

app/src/main/res/
├── layout/view_loading.xml    shared loading state  (include it)
├── layout/view_error.xml      shared error state + Retry button
├── layout/view_empty.xml      shared empty state (icon + message)
├── menu/menu_main.xml         overflow: Profile, My Orders, Logout
└── menu/menu_bottom_nav.xml   Vitrine, Catalog, Favorites, Cart
```

---

## 4. Shared code: use it, don't duplicate it

### Calling the API
```kotlin
val response = RetrofitClient.api.getCategories()
```
- Every endpoint is already in `ApiService.kt`. Read the comment block at the top of that file.
- `RetrofitClient` adds `apikey`, `Authorization: Bearer <token>` and `Content-Type` automatically.
- Never send a group id. Row Level Security on the server limits every query to the user's group.
- Each group has **one** vitrine.

**Filters are PostgREST query strings, written as `<operator>.<value>`:**

| Goal | Call |
|---|---|
| Keyword search | `getProducts(name = "ilike.*$keyword*")` |
| By category | `getProducts(categoryId = "eq.$categoryId")` |
| Price range | `getProducts(minPrice = "gte.$min", maxPrice = "lte.$max")` |
| Available only | `getProducts(isAvailable = "eq.true")` |
| One product | `getProducts(id = "eq.$productId").firstOrNull()` |
| Remove a favorite | `removeFavorite("eq.$productId")` |
| Change quantity | `updateCartItemQuantity("eq.${item.itemId}", UpdateQuantityRequest(q))` |

Pass `null` for "no filter" and the parameter is left out of the URL.

**Search input rules:**
- `trim()` the keyword and send `null` when it's blank.
- Parse prices with `toDoubleOrNull()` and never pass raw text.
- Never build URLs by string concatenation, and never use `@Query(encoded = true)` or `@Url` with user input.

### Models: important gotchas
- Every field has a default value. That's how Gson handles missing keys. Keep this rule in any model you add.
- An explicit JSON `null` overrides the default. Fields the server may send as null are nullable, and each has a safe getter:
  - Cart items: use **`cart.lineItems`**, never `cart.items`. An empty cart may arrive as `"items": null`.
  - Orders: use **`order.orderId`** and **`order.lineItems`**. `submit_order` returns `order_id` + `items`, while `GET orders` returns `id` + `order_items`. Both shapes come from the API guide and still need checking against the live API.
- `CartItem.itemId` is the cart row id. Use it for PATCH and DELETE.
- `Cart.cartId` is needed to add items and to clear the cart.
- A cart can only hold products from one vitrine. Our group only has one vitrine.

### Errors and the session
```kotlin
if (ErrorHandler.isAuthError(response.code())) _sessionExpired.value = true
_error.value = ErrorHandler.getMessage(context, response)   // failed response
_error.value = ErrorHandler.getMessage(context, e)          // caught exception
ErrorHandler.forceLogout(context)                           // on 401: clears session, opens Login
```
- `getMessage` already maps `CART_EMPTY`, `PRODUCT_UNAVAILABLE`, 401, 403, offline and generic errors to messages. Don't write your own.
- **Empty results are `[]` with HTTP 200, not a 404.** Show the empty state, not an error.
- `TokenManager.getUserId()` gives the logged-in user's id. Tokens expire after about 1 hour, and the app then sends the user back to Login.

### Shared layouts
```xml
<include android:id="@+id/loadingView" layout="@layout/view_loading"
    android:layout_width="match_parent" android:layout_height="match_parent" android:visibility="gone" />
<include android:id="@+id/errorView" layout="@layout/view_error" ... android:visibility="gone" />
<include android:id="@+id/emptyView" layout="@layout/view_empty" ... android:visibility="gone" />
```
In code:
- `binding.errorView.tvErrorMessage`
- `binding.errorView.btnRetry`
- `binding.emptyView.tvEmptyMessage`
- `binding.emptyView.ivEmptyIcon`

### Helpers
- `view.show()` / `view.hide()`
- `context.toast(msg)`
- `imageView.loadImage(url)`: Glide with placeholder and error images. Use it for every product image.
- `Validators.isValidEmail` / `isValidPassword` / `isValidPhone`

---

## 5. The screen pattern (required for every screen)

Copy `ui/vitrine/VitrineViewModel.kt` + `VitrineFragment.kt`. This is how we meet FR10 (loading indicators, error handling, network failures, feedback) consistently.

**ViewModel** (`AndroidViewModel`, so it has a context):
- LiveData fields:
  - the data
  - `isLoading`
  - `error`: full-screen error, only when there's nothing on screen
  - `message`: one-off Snackbar, reset with `onMessageShown()`
  - `sessionExpired`
- Load in `init {}` so rotation doesn't reload.
- Guard against duplicate loads with `if (_isLoading.value == true) return`.
- Check `NetworkUtils.isOnline(context)` before every request.
- Wrap every request like this:
  ```kotlin
  viewModelScope.launch {
      try { ... }
      catch (e: CancellationException) { throw e }   // screen closed: not an error
      catch (e: Exception) { ... ErrorHandler.getMessage(context, e) }
      finally { _isLoading.value = false }
  }
  ```
- If data is already showing and a refresh fails, set `message` instead of `error`, so the old data stays visible.
- Boolean LiveData is re-delivered after rotation. For one-off events (navigate, toast, "order placed"), use a nullable value and reset it after handling.

**Fragment:**
- Use the binding pattern: `_binding` / `binding get() = _binding!!`, and set `_binding = null` in `onDestroyView`.
- Observe with `viewLifecycleOwner`.
- Every state observer calls one `render()` that sets all visibilities from the current values. Don't let each observer show and hide views on its own.
- The Retry button and pull-to-refresh both call the same load function.
- `sessionExpired == true` → `ErrorHandler.forceLogout(requireContext())`.

**Forms:** validate before sending. Show errors inline on the `TextInputLayout` (`til.error = ...`), not as toasts. Disable the submit button while a request is running.

---

## 6. Professor's style (from the lecture slides — follow it)

| Topic | His way (lecture, page) |
|---|---|
| View IDs | type prefix + camelCase: `tvTitle`, `btnSubmit`, `etName`, `ivLogo`, `cbAgree`, `rvTasks` (L2 p.6–7, L5 p.9) |
| View Binding | `private lateinit var binding: XBinding` → `XBinding.inflate(layoutInflater)` → `setContentView(binding.root)` (L2 p.12, L6 p.7) |
| Layouts | `LinearLayout` (orientation, `layout_weight` with `0dp`) and `ConstraintLayout`; `dp` for sizes, `sp` for text (L2) |
| Menu files | `res/menu/menu_*.xml`, item ids `action_*`; `onCreateOptionsMenu` + `onOptionsItemSelected` with `when` and `else -> super...` (L2 p.13–14) |
| Per-item actions | `PopupMenu` anchored to a "more" icon, or a long-press context menu (L2 p.15–16, 18) |
| Explicit intents | `Intent(this, X::class.java)`; from a fragment `Intent(requireContext(), X::class.java)` (L3 p.6, L6 p.12) |
| Extras | `putExtra("EXTRA_NAME", value)`; read with a default: `getStringExtra("EXTRA_NAME") ?: ""` (L3 p.7). We keep keys as `const val` in a `companion object`. |
| Results | `registerForActivityResult(ActivityResultContracts.StartActivityForResult())`. Never `startActivityForResult` (L3 p.8–9) |
| Implicit intents | check `intent.resolveActivity(packageManager) != null` first, otherwise show a Toast (L3 p.13). On Android 11+, also add the action to the `<queries>` block in the manifest. |
| Fragments | `supportFragmentManager.beginTransaction().replace(R.id.container, XFragment()).commit()`, guarded by `if (savedInstanceState == null)`; `addToBackStack(null)` for list → detail (L4 p.10, 13). Bottom-nav tabs don't use the back stack. |
| Fragment → Activity | interface callback, or a shared `ViewModel` via `by activityViewModels()` (L4 p.11–12) |
| RecyclerView | `RecyclerView.Adapter` + nested `ViewHolder`; click lambda passed into the adapter constructor (L5 p.8, 10). Prefer `ListAdapter` + `DiffUtil` for lists that change often, like the cart (L5 p.11). |
| List → detail | adapter click lambda → explicit Intent with an extra → `DetailActivity` (L6 p.11–13) |
| Events | `setOnClickListener { }`, `setOnLongClickListener { ...; true }`; `addTextChangedListener(object : TextWatcher {...})` for live search (L6 p.5–6) |
| Feedback | Toast for brief confirmations; `Snackbar.make(binding.root, ...)` with `setAction("UNDO")`; `AlertDialog.Builder(this)` with `dialog.dismiss()` to confirm destructive actions (L6 p.8–10) |

**Adapter skeleton in his style (with View Binding):**
```kotlin
class ProductAdapter(
    private val products: List<Product>,
    private val onItemClick: (Product) -> Unit
) : RecyclerView.Adapter<ProductAdapter.ProductViewHolder>() {

    class ProductViewHolder(val binding: ItemProductBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val binding = ItemProductBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ProductViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        val product = products[position]
        holder.binding.tvName.text = product.name
        holder.binding.ivProduct.loadImage(product.imageUrl)
        holder.itemView.setOnClickListener { onItemClick(product) }
    }

    override fun getItemCount(): Int = products.size
}

// In the Fragment:
binding.rvProducts.layoutManager = GridLayoutManager(requireContext(), 2)
binding.rvProducts.adapter = ProductAdapter(products) { product ->
    val intent = Intent(requireContext(), ProductDetailActivity::class.java)
    intent.putExtra(ProductDetailActivity.EXTRA_PRODUCT_ID, product.id)
    startActivity(intent)
}
```
Name row layouts `item_*.xml` (e.g. `item_product.xml`, `item_cart.xml`). Declare every new Activity in `AndroidManifest.xml` with `android:exported="false"`.

---

## 7. Known gotchas

- **`GROUP_CODE` in `Constants.kt` is `GRP01`.** Accounts registered without the right code see empty screens and no errors. The test account is `customer01@ksu.edu.sa` (group GRP01).
- **Keyboard inside tabs:** `MainActivity` doesn't apply the keyboard inset to the tabs. A search field plus a list may need to handle the IME inset itself. See the comment in `ViewExtensions.applySystemBarsPadding`.
- **Tab switching** creates a new Fragment and ViewModel, so tabs reload when reopened. That's expected.
- **RPC calls** (`getOrCreateCart`, `submitOrder`) send `{}`. That's already the default argument.
- **Order statuses:** `Pending → Accepted → Ready → Completed`. Customers can't change them.
- **Debug logs:** debug builds log requests and responses in Logcat (tag `OkHttp`). Auth bodies are hidden. Use the logs to check real JSON shapes.
- **API status:** at the time of writing the instructor's Supabase URL didn't resolve (the project looked paused or deleted). If every request says "No connection", check that first.

---

## 8. Build, test, git

```bash
# Windows Git Bash; use Android Studio's JDK
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
./gradlew assembleDebug lintDebug testDebugUnitTest
```
- **Unit tests** are in `app/src/test/`:
  - model parsing
  - request building with MockWebServer
  - validators
  - ErrorHandler and TokenManager with Robolectric
- Add tests for your own parsing and request logic, and keep the whole suite green.
- **Before you push:** build, lint and tests must pass.
- **Branches:** one per feature (`feat/catalog`, `feat/cart`, ...), merged through a pull request. Never push directly to `main`.
- **Commit messages:** Conventional Commits in English (`feat: ...`, `fix: ...`, `refactor: ...`, `docs: ...`).
- **Secrets:** never commit any. The anon key is public by design. Nothing else secret belongs in the repo.
