# Grovia handoff (2026-12-01)

Read this first when picking the project up in a new session.

## Where things stand
- **App:** four roles (Admin, Client, Supplier, Rider), each with its own console; permissions enforced in
  the services. All tests pass: `CrudVerification` 147, `UiCrudVerification` 129 (both in memory),
  `DatabaseVerification` 55 (real MySQL, own `grovia_test` database).
- **Database:** data is saved in MySQL (XAMPP's MariaDB 10.4, database `grovia`, 12 tables). Grovia
  starts XAMPP's MySQL itself when it is off; if MySQL can't be reached it offers Retry / demo mode /
  Quit. Full design, data dictionary and ERD: `docs/database/README.md`, `docs/database/grovia-erd.png`.
- **Product photos:** Pork Liempo, Dinorado Rice and Fresh Eggs (Large) installed under
  `src/main/resources/com/javarice/gwds/products/`, named by `ProductImages.fileName(productName)`.
  Images pasted in chat reach disk only when sent as their own message (not while a turn is running); a
  WebP converts with `ffmpeg -i in.webp out.png` (ffmpeg is installed via WinGet).
- **Document:** done. Corrected copy `D:\New folder\JAVA RICE parts 1 to 4 (corrected).docx` (original
  untouched). Opened and checked page by page in Word. See "The user's document".

## Constraints (keep)
- Pure Java 17 Swing / AWT desktop app, Maven project for NetBeans (`com.javarice.gwds.App`). No web
  tech (no HTML/CSS/JS/WebView). One library: the MySQL JDBC driver `mysql-connector-j` 8.4.0 (pom.xml,
  protobuf excluded). Data lives in MySQL; demo mode and the two older test suites run in memory.
- Layered OOP: `model` -> `data` (Repository, DataStore, SeedData; `data/db` = MySQL persistence) -> `service` (validation via
  `ValidationException`, role rules as ownership-checking methods) -> `controller` (one ModuleController
  per page) -> `ui`. The UI never holds business rules; hiding a button is never the only protection.
- All colours from `ui/theme/ThemePalette` via `Theme`; fonts from `ThemeTypography`. Harvest Yellow
  `#F59E0B` always with navy `#0F172A` text; Deep Slate Navy and cobalt for rail, headers and data; gold
  marks the leading value in every chart; 1px borders, no shadows; Consolas for IDs, counts and ₱.
- Icons: Icons8, one pack only (Fluent Systems Regular), PNGs tinted by `Glyphs`, ids in `icons8.json`.
  Needs an icons8.com link or a licence before shipping.
- Not in git: no history to roll back to. Ask the user before changing their document; never overwrite
  the original `.docx`.
- Machine: javac/java 25 (compile with `--release 17`), ffmpeg; no python, pandoc or LibreOffice.

## Build and test
```
J="C:/Users/USER/.m2/repository/com/mysql/mysql-connector-j/8.4.0/mysql-connector-j-8.4.0.jar"  # Windows path!
javac --release 17 -encoding UTF-8 -cp "$J" -d build $(find src/main/java src/test/java -name "*.java")
cp -r src/main/resources/* build/
java -cp "build;$J" com.javarice.gwds.verify.CrudVerification       # services, in memory, ~10 s
java -cp "build;$J" com.javarice.gwds.verify.UiCrudVerification     # opens windows, ~3 min, writes ui-screenshots/
java -cp "build;$J" com.javarice.gwds.verify.DatabaseVerification   # real MySQL (starts it if off), ~15 s
```
In NetBeans: Clean and Build once (puts the driver on the classpath), then Run Project (F6); tests are
"Run File" on the three classes above. In Git Bash, give java the jar as a Windows path (C:/...), not /c/...
The ERD is regenerated from the live schema with `docs/tools/ErdFromSchema.java` (see its header).

## Roles and demo sign-ins
| Role | Sign-in | Console pages | Allowed |
|---|---|---|---|
| Admin | `admin` / `admin123` (Super Admin RenceJii) | Dashboard, Products, Orders, Deliveries, Restocks, Customers, Suppliers, Riders, Admins, Areas, Pricing | everything; assigns riders; approves memberships |
| Client | `client` / `client123` (member Philippe Polancos) | Shop, My Orders, Membership | browse with own prices; place own orders (always Pending); cancel own while Pending; apply for membership |
| Supplier | `supplier` / `supplier123` (Ong Kin King Baking and Kitchen Depot) | My Products, Orders to Prepare | edit stock, retail/wholesale price, description of own products; Pending -> Preparing for orders with its products |
| Rider | `rider` / `rider123` (Ben Tumulak) | My Deliveries | own assigned deliveries only: Out for Delivery (only once the order is Preparing), Delivered, Failed |

Statuses: order Pending -> Preparing -> Out for Delivery -> Delivered -> Completed (Cancelled before
delivery); delivery Pending Dispatch -> Out for Delivery -> Delivered / Failed. Out for Delivery needs a
rider or dispatch details. A Failed delivery sends the order back to Preparing.

## Workflow decisions (QA pass, 2026-12-01)
- Order entry (`ui/forms/OrderForm`): "Find product" filters the picker by name, category or supplier;
  each entry shows unit, this customer's price, where wholesale starts and stock; a line under the
  picker prices the typed quantity. Selecting a cart line loads it back; the button becomes
  "Update Quantity" (0 removes); Delete removes. `OrderForm.reorder` powers the client's Order Again.
- Never add up quantities across products: units differ (kg, sack, tray). Lists show "Lines"; the
  supplier list shows "To prepare" as "6 kg Bread Flour, ..."; the dashboard has no unit total.
- Order lines render with `ui/components/OrderLinesView` (name, qty + unit x price, pricing, total);
  the supplier sees only its own lines, without prices.
- Dashboard leads with "Needs attention" (pending not started, deliveries without rider, low stock,
  membership reviews) and "Low stock: reorder these" (with unit and supplier phone).
- All order lists are newest first.

## Architecture map
- Start-up: `App.openData` runs `Startup.openDatabase` on a SwingWorker (splash shows the status):
  driver check -> probe MySQL -> `MySqlServer.startAndWait` when off -> `Database.prepare` (create DB,
  migrations via `schema_version`) -> `Persistence.load` -> seed once when the database is empty.
- Persistence: services wrap every write in `Tx.run`; the outermost call commits through
  `DataStore.commit` -> `Persistence.commit` (diff against the saved snapshot, one JDBC transaction,
  deletes children-first then upserts parents-first). Failure: DB rollback + `Persistence.rollback`
  restores memory in place; the message (`data/db/Messages`) ends "Nothing was saved". Users share one
  id sequence (`users.user_id`). Order totals, delivery fees and restock costs are restored as recorded
  (`restoreTotal/restoreFee/restoreCost`), never recomputed on load.
- Sign-in: `AuthService.signIn` finds the user by username, then `User.login(username, password)` checks
  a salted PBKDF2 hash (`model/PasswordHash`, 600,000 iterations; unknown usernames run a dummy hash),
  30 s lock after 5 wrong passwords, errors name the field. `App.consoleFor(services, user)` opens the role's
  console. `AdministratorService.currentAdministrator()` is the signed-in admin (Super Admin when none).
- Consoles: abstract `ui/ConsoleFrame` (rail, top bar, Sign out, F11) with subclasses `MainFrame`
  (admin), `ClientConsole`, `SupplierConsole`, `RiderConsole`; each lists its `Page`s in `createPages()`.
- Pages: generic `ui/common/CrudPanel` driven by a `ModuleController`; `canAdd/canEdit/canDelete` hide
  what a role may not do. Role controllers subclass the admin ones: `ClientShopController`,
  `ClientOrderController`, `SupplierProductController`, `SupplierOrderController`,
  `RiderDeliveryController`; admin-only `RiderController`. Custom pages: `pages/DashboardPanel`,
  `pages/PricingPanel`, `pages/MembershipPanel`.
- Role service methods: `OrderService.placeForClient / cancelOwn / ordersOf / ordersForSupplier /
  startPreparing`; `ProductService.supplierUpdate / productsOf`; `CustomerService.applyForMembership`;
  `DeliveryService.assignedTo / riderUpdate`; `RiderService` CRUD (blocks deleting a rider with deliveries).
- Sign-in screen: `ui/LoginFrame` + `ui/login/ShowcasePanel` + `SignInForm` (demo bar: Admin, Client,
  Supplier, Rider buttons).
- Components: `RoundedPanel`, `Card`, `AppButton`, `PrimaryButton`, `ModernTextField`,
  `ModernPasswordField`, `StatusBadge`, `Sparkline`, `BarChart`, `FlatProgressBar`, `WrapText`, `Toast`,
  `FullScreen`, `ProductImages` (photo per product name), `Brand`, `Logos`, `Glyphs`.

## The user's document
- Original (never overwrite): `D:\New folder\JAVA RICE parts 1 to 4 (1).docx`. Six parts; Part 6 is the
  ERD image, Figure 2 the class diagram image.
- Review of it: `docs/document-review.md`. Decisions since then:
  - Describe all **four** roles (Administrator, Client, Supplier, Rider) in Parts 2-4: 2.1 Users, 2.2
    Features, the three use case descriptions, Figure 1, Figure 2, 4.2 / 4.3 tables, Part 6.
  - **Part 5 stays as it is** (user's choice), though it still describes the first version of the app.
  - Deliver a **corrected copy next to the original** (the user chose a copy, not tracked changes).
  - Use case relationships: Place Order «include» Check Stock Availability; Request Delivery «extend»
    Place Order {client chooses delivery}; Request Delivery «include» Calculate Delivery Fee; Approve
    Membership is the Administrator's own use case; Rider: Update Delivery Status; Supplier: Prepare
    Order, Update Listings & Stock. Associations are plain lines.
  - Delivery fee explanation: each barangay's distance from the Cebu City hub is entered by the
    administrator in Service Areas (no mapping service); fee = base fee + rate per km x distance; members
    get the delivery discount; destinations beyond the maximum distance are rejected. Defaults: ₱50 base,
    ₱12/km, 20 km limit, 20% member discount.
  - Class diagram fixes: Customer (not Supplier) places Order; add Rider (User subclass) with Rider 1 to
    0..* Delivery; add ServiceArea and DeliverySettings; attributes as in the code (`wholesaleMinQty`,
    `memberDiscountPercent`, status enums).
  - ERD fixes: ORDER.customerId (not supplierId); PRODUCT.supplierId; add RIDER, SERVICE_AREA,
    DELIVERY_SETTINGS; DELIVERY.riderId and serviceAreaId.
- What the corrected copy changes: 2.1 Users (Client, Supplier, Rider, Administrator), 2.2 Features
  (11 rows with "Used by"), use cases 1-3 (Apply for and Approve Membership; Place and Prepare an Order;
  Calculate Delivery Fee and Deliver the Order), Figure 1, Figure 2, 4.2 classes (13 rows incl.
  enumerations), 4.3 relationships (15 rows), the "=4.2" typo, and the Part 6 ERD. Parts 1 and 5 are
  byte-for-byte unchanged; Part 6 differs only in the image and its height.
- Part 6 (added 2026-12-01 at the user's request): intro, 6.1 the physical ERD (Figure 3, inline),
  6.2 tables, 6.3 relationships, built by `docs/tools/part6.js` from the user's Word-saved copy (they had
  edited Part 5 there; everything before Part 6 was kept byte-for-byte). Word re-saved the file, so its
  images now live in `word/media/` (Part 6 ERD = image14.png, relationship rId23).
- Figures: `docs/use-case-diagram.png`, `docs/class-diagram.png`, `docs/database-design.png` (2x PNGs),
  with PlantUML sources for the first two. Use case rationale and the instructor-feedback mapping:
  `docs/use-case-review.md`.
- Tools in `docs/tools/` (outside `src`, so Maven ignores them): `UseCaseDiagram.java`,
  `ClassDiagram.java`, `ErdDiagram.java` draw the figures (`java X.java out.png`);
  `patch-document.js` rewrites `word/document.xml` (node); `DocxPatch.java` rebuilds the .docx with
  replaced entries and refuses to overwrite its input; `DocxText.java` dumps a .docx as text. The archive
  keeps images at top-level `media/`, not `word/media/`. Word is installed: PowerShell COM can open the
  copy read-only, export a PDF, and render pages to PNG via `Pages.Item(n).EnhMetaFileBits`.

## Next tasks
None open. Candidates from "Known issues and limits" below.

Decided: the figures stay on portrait pages (user's choice), though the class diagram and ERD print at
about 4 pt text.

## Known issues and limits
- Only seeded accounts have sign-ins; the admin can't yet set a username/password for a new client,
  supplier or rider.
- One Grovia per database: two copies editing the same database would overwrite each other's updates
  (only a row deleted meanwhile is detected). Optimistic locking (a `version` column) would fix it.
- MySQL runs as XAMPP's `root` with no password (XAMPP default); see docs/database/README.md for a
  least-privilege user.
- An order with products from several suppliers moves to Preparing when the first of them starts it.
- On start, keyboard focus lands on the rail's first item and draws its focus ring.
- Lint (`-Xlint:all`) prints the usual Swing serialization and this-escape notices; nothing else.
