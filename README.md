# InvoiceSnap

AI-powered invoice and expense manager for Android (Java + XML + Firebase).
Scan a receipt, the AI reads vendor / date / tax / total, you review and save, then see reports.

## 1. Open and run (Android Studio)

1. Android Studio (latest stable) > Open > select this `InvoiceSnap` folder. Let Gradle sync.
2. Create a Firebase project at console.firebase.google.com and add an Android app with package name `com.talha.invoicesnap`.
3. Download `google-services.json` and put it in `app/` (next to `app/build.gradle`).
4. In the Firebase console:
   - Authentication > Sign-in method > enable **Email/Password**
   - Firestore Database > create database, then paste `firestore.rules` from this folder into Rules and publish
   - Build > **Firebase AI Logic** > Get started > choose the Gemini Developer API (this keeps the API key out of the app)
5. Run on a phone or emulator (Android 8.0 / API 26 or newer).

If Gemini returns "model not found", change `MODEL_NAME` in `ai/GeminiExtractor.java` to a current model name from the Firebase docs. Without internet or with the Gemini switch off, the app falls back to on-device OCR automatically.

## 2. Course topics and where they are used

| Topic | Where |
|---|---|
| **Fragments** | `ui/main/`: HomeFragment, InvoicesFragment, ReportsFragment, SettingsFragment, switched by the bottom navigation in MainActivity |
| **Adapter views** | `VendorsActivity` uses a **ListView** with a custom `ArrayAdapter` (ViewHolder pattern). `InvoiceAdapter` and the category list use **RecyclerView** adapters (ListAdapter + DiffUtil). Dropdowns use ArrayAdapter. Onboarding uses ViewPager2 with an adapter |
| **Broadcast receivers** | `receivers/NetworkChangeReceiver` is registered in code in MainActivity (onStart / onStop): shows the offline banner and syncs when internet returns. `receivers/BootReceiver` is declared in the manifest and reschedules background sync after reboot or app update |
| **SharedPreferences** | `util/PrefsManager`: onboarding done, theme (light / dark / system), default currency, Gemini on/off |

Other things the project demonstrates: MVVM (ViewModel + LiveData + Repository), Room database, Firebase Auth, Firestore sync, WorkManager, ML Kit OCR, Gemini through Firebase AI Logic, FileProvider sharing, CSV / PDF export, Material 3 with dark mode.

## 3. Screens (activities / fragments)

Splash, Onboarding (3 pages), Login, Sign up, Forgot password, Main (Home, Invoices, Reports, Settings), Scan, Review / Edit, Invoice detail, Categories (with add / edit dialog), Vendors, AI accuracy.

## 4. How the AI part works

1. ML Kit OCR reads text on the device (works offline).
2. A rule-based parser (`ai/InvoiceParser`) turns the text into fields. This is the offline result.
3. If online, Gemini reads the photo and returns JSON; gaps are filled from the OCR result.
4. The review screen highlights fields that were not detected. When you save, every field is compared with what the AI said, and the result is stored in the `corrections` table.
5. Settings > AI accuracy shows measured accuracy per field, Gemini vs OCR only. Use these numbers in your report after scanning 30 to 50 real receipts.

## 5. Tests

`app/src/test/.../InvoiceParserTest.java` has JUnit tests for the parser (run from Android Studio or `./gradlew test`).

## 6. Known limits (write these in your report)

- Totals add up amounts as entered; there is no currency conversion.
- OCR uses the Latin script model, so Urdu-script receipts depend on Gemini.
- Receipt photos stay on the phone; only invoice data is synced to Firestore.
- Handwritten or blurry receipts lower accuracy.


## Next-level features (v2)

| Feature | Where | How it works |
|---|---|---|
| AI assistant (hybrid RAG) | `assistant/`, `ui/chat/`, `assets/help_kb.txt` | Retrieves matching invoices (SQL search) and app-help chunks (TF-IDF style ranking), adds pre-computed totals, then Gemini answers from that context. Offline it answers from the same retrieved data without a model. |
| Voice input | `ChatActivity` | Android speech recogniser (Urdu / English toggle). |
| Budgets | `ui/budgets/`, `data/Budget*` | Monthly limit per category, stored in Room on the phone only (Room v1 to v2 migration keeps old data). |
| Smart alerts | `insights/` | Daily WorkManager job runs rule-based checks (budget 80/100 percent, spending pace, price rise) and posts notifications. Alert text is English. Android 13+ asks for notification permission. |
| AI monthly summary | `SummaryService`, Reports tab | Numbers computed in code, Gemini writes the paragraph. |

Honest note: only OCR and Gemini are real ML. Retrieval is keyword/TF-IDF ranking (no embeddings, to stay on the free Firebase plan), and alerts are rules.

Topics: Fragments (4 tabs), Adapter views (ListView + RecyclerView), Broadcast receivers (network, boot), SharedPreferences (`PrefsManager`).

## Business management (v3)

InvoiceSnap now covers sales as well as expenses. Everything below sits on the same login, the same Firestore rules and the same offline-first sync.

| Area | Where in the app | Main code |
|---|---|---|
| Sales invoices (customer, items, tax, Paid / Unpaid / Partial, due date) | Home > New sale | `ui/sales/SalesInvoiceActivity` |
| Payments, balances, mark unpaid, invoice PDF | Open any invoice | `ui/detail`, `ui/parties/PartyDialogs`, `util/InvoicePdf` |
| Customers and suppliers with ledger | Home or Settings | `ui/parties/*`, `data/Party*` |
| Inventory, stock in/out, low-stock level, barcode scan | Inventory tab | `ui/inventory/*`, `util/BarcodeHelper`, `data/Product*`, `data/StockMovement` |
| Dashboard: sales, expenses, profit, receivables, payables, 6-month graph | Home | `data/BizStats`, `ui/views/BarChartView` |
| Reports (sales, purchases, profit and loss, inventory, customers, suppliers) as CSV or PDF | Home / Settings > Reports | `data/ReportBuilder`, `util/ExportUtil` |
| Business profile (name, logo, tax) | Settings | `ui/business/BusinessProfileActivity` |
| Recurring expenses (WorkManager, daily) | Settings | `data/RecurringWorker`, `ui/business/RecurringActivity` |
| Activity log | Settings | `ui/business/ActivityLogActivity` |
| Business alerts (low stock, overdue and soon-due payments) | Notifications and Home | `insights/BizInsights` |
| AI assistant knows sales, profit, receivables, customers, stock | Ask AI | `assistant/ContextBuilder`, `assets/help_kb.txt` |
| Cloud sync of all of the above | automatic | `data/CloudSync`, `data/AppRepository` |

### How the numbers are defined (explain these in your viva)
- Outstanding of an invoice = 0 if status is PAID, else total - paidAmount.
- Stock of a product is not stored: it is the sum of its stock movements (purchases +, sales -, manual adjustments).
- Profit = sales - purchases and expenses, as recorded in the period. It is a simple cash-style view, not full accounting.
- Old invoices are treated as PURCHASE and PAID, so earlier data and totals do not change.

### Honest limits
- Not compiled or run in the build environment (no Android SDK or network there). Open it in Android Studio, let Gradle sync, and fix any small compile message that appears.
- Database moved from version 2 to 3 with a migration that keeps existing data. If a migration error appears during development, uninstall the app once and run again.
- Barcode scanning uses the Google code scanner and needs Google Play services.
- Reports export CSV (opens in Excel) and PDF, not a real .xlsx file.
- Not included in this round: Google sign-in, multiple businesses, roles / multi-user, Urdu interface (the assistant itself understands Urdu and Roman Urdu).
- Alerts are rules, the assistant retrieval is keyword/TF-IDF over your own data; only OCR and Gemini are real ML models.
- Budgets are stored on the phone only (not synced).

## UI design system (v3.1)

All screens share one design system, so spacing, type and colors are the same everywhere. Change it in one place:

- **Colors** `res/values/colors.xml` (and `values-night`): soft gray page `#F6F6F7`, white cards, one blue accent `#3B82F6`, dark pill for the selected item, green / amber / red only for status.
- **Typography** Inter (Regular, Medium, SemiBold, Bold in `res/font`). Roles in `values/styles.xml`: `Text.Title` 24, `Text.Amount` 32-36, `Text.Section` 16, `Text.Value` 17, `Text.Body` 14, `Text.Caption` 12. Inter is licensed under the SIL Open Font License, see `licenses/Inter-OFL.txt`.
- **Shape and spacing**: 20dp screen gutter, 20dp card padding, 16dp between cards, 24dp card radius, pill buttons (52dp) and chips (40dp), 16dp field radius.
- **Components**: `Widget.InvoiceSnap.Card / Button / Button.Tonal / Chip / TextField / Toolbar / BottomNav / Tile`. They are also set as theme defaults, so a plain `MaterialButton` or `Chip` already looks right.
- **Numbers**: `UiText.amount()` greys out the decimals of big amounts.
- Invoice Detail follows the reference: invoice number + status pill, big amount, issued / due date, dashed divider, Billed to, Item details table, Download PDF and Share.

## AI features (v3.3)
Home > **AI Insights** screen: cash-flow forecast (30/60 days), customers to chase with a risk score and
reminder drafts (Roman Urdu / Urdu / English), unusual activity (duplicates, oversized expenses), reorder
suggestions, margin check, "Why did it change?" and a monthly AI business report (PDF).
Chat can act: "Ali ko 5 soap 200 mein bech do" opens a draft sales invoice; "Ali ko reminder bhejo" writes a reminder.
Scan: tick "This photo has several bills" to read many bills at once. Category guess now also learns from item names
and asks Gemini when nothing else matches. All numbers come from rules in `smart/Analytics.java` (unit tested);
Gemini only words the results.

## v3.4 fixes
- Product screen: Category, Unit and Reorder level are dropdowns you can also type a new value into; categories you already used come first.
- New sale: Customer is a dropdown (Walk-in, your customers, "+ New customer"). Each item row is a product dropdown showing price and stock; picking one fills the selling price and shows "In stock", with a warning when the quantity is more than stock. Quantity has - and + buttons. "Other item" lets you type a one-off item.
- AI assistant: when Gemini is blocked by Firebase App Check the chat now says exactly that and how to fix it (Firebase Console > App Check > APIs > Firebase AI Logic > Unenforced).
- Monthly report PDF: designed template with KPI cards, sales vs expenses chart, expense donut, cash forecast bars, customers-to-chase table, and a second page with the written summary.
