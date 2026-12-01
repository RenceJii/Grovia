# Grovia database (MySQL / MariaDB on XAMPP)

Grovia saves everything in a MySQL database named `grovia`. On this PC that is XAMPP's MySQL
(MariaDB 10.4.32) at `localhost:3306`.

- ERD: [grovia-erd.png](grovia-erd.png). It is drawn from the live database by `docs/tools/ErdFromSchema.java`,
  so it shows the tables exactly as they exist.
- DDL: [schema.sql](schema.sql), a copy of `src/main/resources/com/javarice/gwds/db/V1__create_schema.sql`,
  the migration the app runs.

## Running it

1. **XAMPP.** Nothing to start by hand. If MySQL is off when Grovia opens, Grovia starts XAMPP's
   MySQL itself (hidden; it keeps running after Grovia closes, and the XAMPP Control Panel shows
   it and can stop it). Start **Apache** in the Control Panel only when you want phpMyAdmin.
2. **NetBeans.** Run *Clean and Build* once, so Maven puts the MySQL driver
   (`mysql-connector-j` 8.4.0) on the classpath. It is already in `~/.m2` on this PC. Then *Run Project*.
3. **First run.** Grovia creates the `grovia` database and its tables, then loads the sample data
   once (31 users, 24 products, 7 orders and so on). Every later start loads what is saved.
4. **Look inside.** http://localhost/phpmyadmin, then the `grovia` database.

If MySQL cannot be reached, Grovia asks: **Retry**, **Use demo mode** (sample data in memory, not
saved; the console shows a "Demo mode: not saved" chip), or **Quit**.

### Settings

Defaults are in `src/main/resources/com/javarice/gwds/database.properties`: host `localhost`, port
`3306`, database `grovia`, user `root` with no password (XAMPP's default), and XAMPP in `C:/xampp`.
To change one without rebuilding, put a `database.properties` file holding only the keys to change
in the folder Grovia runs from (the project folder in NetBeans), for example:

```
db.password=yourPassword
xampp.home=D:/xampp
```

Keys: `db.host`, `db.port`, `db.name`, `db.user`, `db.password`, `db.ssl.mode`, `xampp.home`,
`mysql.autostart`, `mysql.start.timeout.seconds`. `-Dgrovia.db.password=...` on the command line
overrides both.

## Tables

12 tables plus `schema_version`. All are InnoDB with `utf8mb4_unicode_ci`. Money is `DECIMAL`, never
floating point. Every rule the app checks is also a database constraint, so data typed into
phpMyAdmin is held to the same rules.

| Table | Holds | Key rules |
|---|---|---|
| `users` | What every account shares: role, name, e-mail, sign-in | e-mail and username unique; username and password hash both set or both NULL; name required except for suppliers |
| `customers` | Client role: business, contact, barangay, membership | `(user_id, role)` references `users`, so only a CUSTOMER user can have a row; barangay must exist |
| `suppliers` | Supplier role: company, category, contacts, verified flag | company name unique; category is one of the five app categories |
| `administrators` | Administrator role: admin level | level is Super Admin, Operations Manager, Customer Service or Staff |
| `riders` | Rider role: contact, vehicle, active flag | |
| `service_areas` | Cebu City barangays and their distance from the hub | barangay unique; 0.10 to 100 km |
| `products` | Listings with retail, wholesale and member pricing, stock | name unique per supplier; wholesale price below retail; wholesale minimum 2 to 100,000; member discount 0 to 50% |
| `orders` | Orders placed by or for a customer | status and fulfilment are ENUMs; pickup orders can never be Out for Delivery or Delivered |
| `order_items` | Order lines | one line per product per order; quantity 1 to 100,000; removed with their order |
| `deliveries` | Delivery of an order: barangay, rider, recorded fee, status | at most one per order; rider optional; fee before discount at least the fee charged |
| `restock_transactions` | Stock received from suppliers | quantity 1 to 100,000; unit cost at least 0.01 |
| `delivery_settings` | The fee rules | exactly one row (`settings_id = 1`); limits as on the Pricing page |

Status values, stored as the Java enum names:

- `orders.status`: PENDING, PREPARING, OUT_FOR_DELIVERY, DELIVERED, COMPLETED, CANCELLED
- `orders.fulfillment`: DELIVERY, PICKUP
- `deliveries.status`: PENDING (Pending Dispatch), OUT_FOR_DELIVERY, DELIVERED, FAILED (Failed / Returned)
- `customers.membership_status`: NONE, PENDING, APPROVED, DENIED
- `users.role`: ADMINISTRATOR, CUSTOMER, SUPPLIER, RIDER

Every column's size is at least the length the app allows (for example, product name 80, address 150),
so the database never refuses something the app accepted.

## Design decisions

- **Users and roles (table-per-subtype).** One `users` table for what all accounts share, and one table
  per role keyed by the same `user_id`. Each role table carries `role` (fixed by a CHECK) and
  references `users (user_id, role)`. A user is therefore exactly one role, enforced by the database.
  E-mail and username are unique across all roles.
- **Deletes.** `ON DELETE RESTRICT` everywhere, so records with history are never removed by accident.
  The two compositions cascade: an order owns its items, and a `users` row owns its role row.
- **Money and rounding.** Unit prices are `DECIMAL(12,2)`; totals and restock costs are
  `DECIMAL(15,2)` (the app allows 100,000 units at up to ₱1,000,000). The app rounds every decimal
  input to cents before checking it, so what it checks is exactly what is stored.
- **Recorded amounts.** Order totals and delivery fees are stored as charged. Changing the fee
  settings later does not rewrite old orders.
- **Strict mode.** XAMPP's `my.ini` does not turn on strict mode, so Grovia's connections do
  (`STRICT_ALL_TABLES` and related flags). Too-long text or an out-of-range number is an error,
  never silently cut. CHECK constraints need MariaDB 10.2.1+ or MySQL 8.0.16+; Grovia checks the
  version on start.
- **Passwords.** Salted PBKDF2-HMAC-SHA256, 600,000 iterations (OWASP), stored as
  `pbkdf2_sha256$iterations$salt$hash`. The password itself is never stored. Signing in with an
  unknown username takes as long as a wrong password, so timing does not reveal which usernames exist.
- **Auditing.** `created_at` and `updated_at` are kept by MySQL itself.
- **Migrations.** `schema_version` records which scripts have run. To change the schema, add
  `V2__what_it_does.sql` and list it in `Database.MIGRATIONS`. Never edit V1: databases that already
  ran it would not pick up the change.

## How the app saves (data/db package)

| Class | Job |
|---|---|
| `DatabaseConfig` | reads `database.properties` |
| `Database` | opens connections in strict mode, creates the database, runs migrations |
| `MySqlServer` | starts XAMPP's MySQL (`mysqld --defaults-file=mysql\bin\my.ini --standalone`, as XAMPP does) |
| `Mapping` / `Table` | converts records to rows and rows back to records |
| `Persistence` | the unit of work: loads at start-up and saves each change |
| `Messages` | turns MySQL errors into readable messages |

The services and the 274 existing tests are unchanged. The records in memory are the working copy.
Every service method that changes data runs inside `Tx.run` (service package). When it returns,
`Persistence` compares the records with what is saved and writes only the difference, in one
transaction:
- deletes first, children before parents;
- then inserts and updates, parents before children.

If anything fails (MySQL stopped, a constraint, a row deleted in phpMyAdmin meanwhile), the
transaction is rolled back. The records in memory are put back as they were, on the same objects, and
the message ends with "Nothing was saved". If a row added in phpMyAdmin took the id the app was about
to use, Grovia moves past it and asks you to save again.

## Verification

`src/test/java/com/javarice/gwds/verify/DatabaseVerification.java`: 55 checks against the real server,
in its own database `grovia_test` (created and then dropped, never `grovia`). It covers the schema,
constraints refusing bad SQL, seeding, reloading field for field, every kind of change being saved,
rollbacks and passwords. Run it as a file in NetBeans (MySQL running, or it starts MySQL first):

```
java -cp "target/classes;target/test-classes;%USERPROFILE%/.m2/repository/com/mysql/mysql-connector-j/8.4.0/mysql-connector-j-8.4.0.jar" com.javarice.gwds.verify.DatabaseVerification
```

## Limits and next steps

- **One Grovia at a time.** Grovia is a single-workstation app. Two copies on two PCs against the same
  database would overwrite each other's edits; only a row deleted meanwhile is detected. For several
  users, add a `version` column to each table and check it on update (optimistic locking).
- **root with no password.** This is XAMPP's default and fine on a school PC. For real use, create a
  user with only `SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES` on `grovia.*`,
  give it a password, and put both in `database.properties`.
- **Start again.** Drop the `grovia` database in phpMyAdmin; the next start recreates it with the sample data.
- **Backup.** phpMyAdmin, then Export, or `C:\xampp\mysql\bin\mysqldump -u root grovia > grovia-backup.sql`.
