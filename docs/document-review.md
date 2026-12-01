# Review: "JAVA RICE parts 1 to 4 (1).docx" against the Grovia app

Reviewed on 2026-12-01 against the code in `src/`. Nothing in the document or the app has been changed.

**Verdict:** the app still delivers what Part 1 promises, and it implements every class and method in
Part 4. The drift is in four places: Parts 2–3 describe customers and suppliers using the system
themselves, the two diagrams (Figure 2 and Part 6) say suppliers place orders, the diagrams leave
out the service-area and fee classes the app depends on, and Part 5 still describes the first
version of the app.

## What still matches (checked in the code)

| Document says | In the app |
|---|---|
| Orders can't proceed with insufficient stock (1.3) | `OrderService` rejects the save with "Insufficient stock for …" |
| Non-member purchases are tagged (1.3) | Every order carries a `customerTag` of Member / Non-member |
| Wholesale price only from the minimum quantity (1.3) | `Product.calculateUnitPrice` switches to wholesale at `wholesaleMinQty` |
| Member discounts and delivery discounts only for members (1.3) | Approved members only; the delivery discount is 20 % by default |
| Distance-based delivery fee, beyond-limit destinations rejected (1.2, 1.3) | ₱50 base + ₱12/km, 20 km limit; 5.0 km = ₱110.00, member ₱88.00, exactly as Part 5 states |
| Only products from verified suppliers can be ordered (Part 5) | `OrderService` and `ProductService` both enforce it |
| Membership "Pending Verification", approve or deny (use case 1) | `MembershipStatus`: Non-member, Pending Verification, Member, Denied |
| Every method in Figure 2 / table 4.2 | `login`, `applyMembership`, `placeOrder`, `addProduct`, `updateStock`, `approveMembership`, `verifySupplier`, `setPricingTier`, `recordRestock`, `calculateUnitPrice`, `calculateTotal`, `getLineTotal`, `isWithinCebuCity`, `computeDeliveryFee` all exist |
| Part 5 labels and filters | Add Product, New Order, Advance Status, Cancel Order, Schedule Delivery, Out for Delivery, Mark Delivered, Record Restock, Register Customer, Approve Membership / Deny, Verify Supplier, Add Administrator, Edit Pricing Tier, and the "All …" filters all match |

## What no longer matches, most important first

| # | Where | Document says | App does | Suggested fix |
|---|---|---|---|---|
| 1 | 2.1 Users, 2.2 Features, 3.1 Figure 1, 3.2 use cases | Customers register, browse a marketplace, use a cart, track deliveries on their dashboard; suppliers manage listings and receive orders | Only administrators sign in; customers and suppliers are records the administrator manages. Part 5 itself says "the current prototype focuses on the Administrator module", so the document contradicts itself | Either rewrite Parts 2–3 around the Administrator, or add customer and supplier screens to the app, or keep the vision and add a scope note (your call) |
| 2 | Figure 2 and Part 6 | **Supplier "places" Order**; ORDER has FK `supplierId` and no link to CUSTOMER | `Order.customer`; table 4.3 also says Customer → Order | Customer places Order (1 to 0..*); ORDER gets FK `customerId` |
| 3 | Part 6 | PRODUCT has no `supplierId`, and there's no SUPPLIER–PRODUCT line | `Product.supplier`; table 4.3 says Supplier 1 to 0..* Product | Add FK `supplierId` to PRODUCT and the relationship line |
| 4 | Table 4.2 vs Figure 2 | The figure lists `minWholesaleQty`, `memberDiscountRate`, `restockDate`, `subtotal`, `discountAmount`, `deliveryFee`, `deliveryStatus`; the table doesn't | Code names are `wholesaleMinQty`, `memberDiscountPercent`; Order has no `discountAmount` (member discounts are applied in each item's price); statuses are enums | Make table and figure list the same attributes, using the code's names |
| 5 | Parts 4 and 6 | No class or table for barangays or fee settings | `ServiceArea` (barangay, district, distanceKm, active) and `DeliverySettings` (baseFee, ratePerKm, maxDistanceKm, memberDeliveryDiscountPercent) drive objective 3; `Customer` also has `membershipStatus`, `contactNumber`, `barangay` | Add both classes/tables, plus Customer → ServiceArea and Delivery → ServiceArea |
| 6 | Part 5 | "Launches directly into the Administrator Dashboard without requiring user authentication"; yellow sidebar; welcome banner, eight cards, two charts, Recent Orders table; 10 screenshots | Sign-in screen first (`admin` / `admin123`, locks for 30 s after 5 wrong passwords, Sign out); navy rail with a yellow active item; dashboard has sales, open orders, stock on hand, four stat cards, Top 3 products with photos, category chart, low stock, supplier logos; F11 full screen; inline form validation | Rewrite the general description and dashboard section, add a Sign-in section, replace all screenshots |
| 7 | Part 5 | Sidebar lists Service Areas, but no section describes it | Service Areas page manages barangays, districts, distance from the hub and coverage | Add a Service Areas section |
| 8 | Use case 3 | Distance from "the nearest fulfillment hub/supplier"; supplier marks Out for Delivery; customer checks a dashboard in real time | One Cebu City hub; each barangay's distance is set in Service Areas; the administrator updates statuses | Reword the steps to match |
| 9 | Use case 1 | System "alerts the Administrator" and "sends a notification to the Customer" | No notifications; pending applications show on the dashboard and under the Pending Verification filter | Reword, or drop the notification steps |
| 10 | Code | Figure 2 gives User a `login(): boolean` | `User.login()` exists but nothing calls it; sign-in uses its own demo check | Make the sign-in call `User.login()` (small code change) |
| 11 | Small | "=4.2" stray character; the file is called "parts 1 to 4" but has 6 parts; feature 4 lists Supplier as placing orders | | Fix while editing |

The corrected use case diagram for item 1 already exists: `docs/use-case-diagram.png`, with the reasoning in `docs/use-case-review.md`.
