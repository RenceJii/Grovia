# Use case diagram: Figure 1

The corrected diagram is [use-case-diagram.png](use-case-diagram.png), with editable PlantUML source
in [use-case-diagram.puml](use-case-diagram.puml). It matches the app as it is now: four roles, each
signing in to its own console.

## Actors

| Actor | Signs in as (demo) | Use cases |
|---|---|---|
| User {abstract} | n/a | Sign In. Every role below is a User (generalization), so each one signs in the same way. |
| Client | `client` / `client123` | Browse Products, Place Order, Request Delivery, Track Order, Cancel Order, Apply for Membership |
| Supplier | `supplier` / `supplier123` | Update Listings & Stock, Prepare Order |
| Rider | `rider` / `rider123` | Update Delivery Status |
| Administrator | `admin` / `admin123` | View Dashboard, Manage Products, Manage Orders, Manage Deliveries, Manage Pricing & Discounts, Record Restock, Manage Customers, Approve Membership, Manage Suppliers, Manage Riders, Manage Service Areas, Manage Administrators |

## Relationships

| Relationship | Meaning in Grovia |
|---|---|
| Place Order «include» Check Stock Availability | Every order is checked against stock on hand before it saves. |
| Manage Orders «include» Check Stock Availability | An order the administrator enters is checked the same way. |
| Request Delivery «extend» Place Order {client chooses delivery} | On the order form the client picks Delivery or Store Pickup; only Delivery adds a delivery. |
| Request Delivery «include» Calculate Delivery Fee | A delivery always gets its fee computed and the distance limit checked. |
| Manage Deliveries «include» Calculate Delivery Fee | Same when the administrator schedules or edits a delivery. |

Associations (actor to use case) are plain lines. Dashed arrows are used only for «include» and
«extend»: an «include» arrow points from the base use case to the one it always runs; an «extend»
arrow points from the optional use case to the base it extends, with the condition in braces.

## How this answers the instructor's feedback

| Feedback | Where it is fixed |
|---|---|
| 1. Unclear ordering process | The Client places, tracks and cancels its own orders; the Supplier prepares them; the Rider delivers; the status note shows the order of statuses and who moves each one. |
| 2. Confusing Supplier and Administrator responsibilities | The Supplier only edits its own listings and stock and starts preparing orders that contain its products. Managing suppliers, products for everyone, pricing and orders stays with the Administrator. |
| 3. Incorrect or unclear use case relationships | «include» is used only where the step always happens (stock check, fee). «extend» is used only for the optional delivery request, with its condition. |
| 4. Missing membership approval and stock validation | Approve Membership (Administrator) and Check Stock Availability (included by both ordering use cases) are drawn. |
| 5. Delivery fee calculation needs clarification | A note on Calculate Delivery Fee gives the formula: base fee + rate per km x the barangay's distance from the Cebu City hub, entered by the Administrator in Service Areas; member discount; maximum distance. Defaults: base 50, 12 per km, 20 km limit, 20% member discount (so 5 km costs 110, or 88 for a member). |

## Suggested caption

*Figure 1. Use case diagram of Grovia. Clients, suppliers, riders and administrators are all users of
the system; each signs in to a console that offers only that role's use cases.*
