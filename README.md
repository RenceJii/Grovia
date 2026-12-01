# Grovia: Grocery Wholesale Distribution System

A Java desktop system for a grocery wholesale distributor serving Cebu City. Buyers order, suppliers
keep their listings and stock up to date, riders deliver, and the office runs the business from one
console. Built by **JAVA RICE** (G02) for CSIT228, Object-Oriented Programming 2.

## What it does

- **Catalog and pricing:** retail, wholesale (from a minimum quantity) and member prices, worked out per buyer and quantity.
- **Orders:** find products by name, category or supplier; stock is checked when adding and when saving; clients can repeat an earlier order.
- **Stock and restocks:** orders take stock, cancellations return it, restocks add it and record their cost.
- **Deliveries:** a fee from the barangay's distance to the Cebu City hub (base fee + rate per km, member discount, maximum distance); riders are assigned and update the status.
- **Memberships:** clients apply with documents; administrators approve or deny.
- **Dashboard:** the work waiting on someone, products to reorder, sales and inventory value.

Four roles sign in to their own console: **Administrator**, **Client**, **Supplier** and **Rider**.
Their rules are enforced in the service layer, not only by hiding buttons.

## Technology

| Part | Used |
|---|---|
| Language | Java 17 |
| User interface | Java Swing / AWT, custom components drawn with Java2D |
| Database | MySQL (XAMPP's MariaDB 10.4), database `grovia` |
| Database access | JDBC with MySQL Connector/J 8.4.0 (the only library) |
| Build | Maven, developed in Apache NetBeans |
| Passwords | PBKDF2-HMAC-SHA256, salted, 600,000 iterations |

No application framework (no Spring, no Hibernate): the layers and the persistence code are plain Java.

## Run it

You need Windows with [XAMPP](https://www.apachefriends.org/) in `C:\xampp`, JDK 17 or newer, and Apache NetBeans.

1. Clone the repository and open the folder in NetBeans (**File > Open Project**). It is a Maven project.
2. Run **Clean and Build** once, so Maven downloads the MySQL driver.
3. Run the project (**F6**). If MySQL is off, Grovia starts XAMPP's MySQL itself.
   The first run creates the `grovia` database and loads the sample data.
4. Sign in with a demo account:

| Role | Username | Password |
|---|---|---|
| Administrator | `admin` | `admin123` |
| Client | `client` | `client123` |
| Supplier | `supplier` | `supplier123` |
| Rider | `rider` | `rider123` |

If MySQL cannot be reached, Grovia offers **Retry**, **Use demo mode** (sample data in memory, not
saved) or **Quit**.

**Database settings.** The defaults suit a fresh XAMPP install (`localhost:3306`, user `root`, no
password). To change them, create a `database.properties` file in the project folder with only the
keys to change, for example `db.password=...`. That file is in `.gitignore`, so a password never
reaches the repository. To browse the data, start Apache in XAMPP and open http://localhost/phpmyadmin.

## Branches and pull requests

| Branch | Holds |
|---|---|
| `main` | the stable version: what is presented and graded |
| `develop` | the work in progress; every feature is merged here first |
| `feature/<short-name>` | one change, made from `develop` |

To make a change:

```
git checkout develop
git pull
git checkout -b feature/order-search
# ...edit, build, run the checks...
git add -A
git commit -m "Order form: search products by supplier"
git push -u origin feature/order-search
```

Then on GitHub open a pull request from `feature/order-search` into **`develop`**. When `develop` is
ready for a release, open a pull request from `develop` into **`main`**. Run the three check programs
(below) before asking for a review.

## Project structure

```
src/main/java/com/javarice/gwds/
  model/        User and its four roles, Product, Order, OrderItem, Delivery, ServiceArea, ...
  data/         DataStore, Repository, SeedData (sample data)
  data/db/      MySQL persistence: Database, Persistence, Mapping, MySqlServer (XAMPP auto-start)
  service/      business rules, validation, role checks, transactions (Tx)
  controller/   one controller per page, plus the role versions (Shop, My Orders, ...)
  ui/           Swing windows, consoles, forms, pages, components, theme
src/main/resources/com/javarice/gwds/
  db/V1__create_schema.sql   the database schema (run automatically)
  database.properties        default connection settings
docs/           diagrams, database design (ERD), user guide, tools that draw the diagrams
```

## Checks

Plain Java programs in `src/test/java/com/javarice/gwds/verify` (in NetBeans: right-click, **Run File**):

- `CrudVerification`: 147 service checks (rules, validation, roles, sign-in)
- `UiCrudVerification`: 129 checks that drive the real windows; windows open briefly while it runs
- `DatabaseVerification`: 56 checks against a real MySQL server, in its own `grovia_test` database

## Documentation

- [User guide (Word)](docs/Grovia%20-%20System%20Overview%20and%20User%20Guide.docx): purpose, roles, setup and how to use each screen
- [Database design](docs/database/README.md) with the [ERD](docs/database/grovia-erd.png) and [schema](docs/database/schema.sql)
- [Use case diagram](docs/use-case-diagram.png) and [class diagram](docs/class-diagram.png)

## Credits

- Icons by [Icons8](https://icons8.com) (Fluent Systems Regular); the icon ids are listed in `icons8.json`.
- Supplier names, phone numbers and logos come from the group's *Cebu Suppliers* list. The logos are
  trademarks of their owners, used here for a class project only.
- Product photos are used for a class project only and belong to their owners.
- The sample customers, staff and orders in `SeedData` are demonstration records, not real accounts or sales.
