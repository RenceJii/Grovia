// Rewrites Parts 2-4 of the JAVA RICE document to match the Grovia app (four roles).
// Usage: node patch-document.js <in document.xml> <out document.xml> <useCase.png> <class.png> <erd.png>
// Only table cell text, the "=4.2" typo and the three figures' sizes change; all formatting is reused.
const fs = require('fs');
const [, , inPath, outPath, ucPng, classPng, erdPng] = process.argv;
let x = fs.readFileSync(inPath, 'utf8');

const esc = s => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
const text = s => s.replace(/<[^>]+>/g, '').replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"')
  .replace(/&apos;/g, "'").replace(/&amp;/g, '&');
const noIds = s => s.replace(/ w14:paraId="[^"]*"/g, '').replace(/ w(?:p)?14:textId="[^"]*"/g, '');
function check(cond, msg) {
  if (!cond) throw new Error(msg);
}

// ---------------------------------------------------------------- table helpers
function tables() {
  const out = [];
  const re = /<w:tbl>[\s\S]*?<\/w:tbl>/g;
  let m;
  while ((m = re.exec(x))) out.push({ start: m.index, end: m.index + m[0].length, xml: m[0] });
  return out;
}
function findTable(...mustContain) {
  const hits = tables().filter(t => mustContain.every(s => text(t.xml).includes(s)));
  check(hits.length === 1, 'expected one table containing ' + mustContain.join(' + ') + ', found ' + hits.length);
  return hits[0];
}
function splitRows(tbl) {
  const rows = tbl.match(/<w:tr[ >][\s\S]*?<\/w:tr>/g);
  const first = tbl.indexOf(rows[0]);
  const last = tbl.lastIndexOf(rows[rows.length - 1]) + rows[rows.length - 1].length;
  return { head: tbl.slice(0, first), rows, tail: tbl.slice(last) };
}
function splitCells(row) {
  const cells = row.match(/<w:tc>[\s\S]*?<\/w:tc>/g);
  return { head: row.slice(0, row.indexOf(cells[0])), cells, tail: '</w:tr>' };
}
/** Replaces a cell's paragraphs with one paragraph per string, styled like the cell's first paragraph and run. */
function setCell(cell, paras) {
  const tcPrEnd = cell.indexOf('</w:tcPr>') + '</w:tcPr>'.length;
  const p = cell.match(/<w:p[ >][\s\S]*?<\/w:p>/)[0];
  const pPr = (p.match(/<w:pPr>[\s\S]*?<\/w:pPr>/) || [''])[0];
  const r = p.match(/<w:r[ >][\s\S]*?<\/w:r>/);
  const rPr = r ? (r[0].match(/<w:rPr>[\s\S]*?<\/w:rPr>|<w:rPr\s*\/>/) || [''])[0] : '';
  const body = paras.map(t => `<w:p>${pPr}<w:r>${rPr}<w:t xml:space="preserve">${esc(t)}</w:t></w:r></w:p>`).join('');
  return cell.slice(0, tcPrEnd) + body + '</w:tc>';
}
/** Rebuilds a table's body: keeps the header row, makes one row per entry from the first body row. */
function rebuildBody(tbl, entries) {
  const { head, rows, tail } = splitRows(tbl.xml);
  const template = splitCells(rows[1]);
  const body = entries.map(cellsText => {
    check(cellsText.length === template.cells.length, 'cell count mismatch for ' + cellsText[0]);
    const cells = template.cells.map((c, i) => setCell(c, [].concat(cellsText[i])));
    return noIds(template.head) + cells.join('') + template.tail;
  });
  replace(tbl, head + rows[0] + body.join('') + tail);
}
/** Sets the second cell of each row of a two-column table (the use case tables). */
function setSecondColumn(tbl, values) {
  const { head, rows, tail } = splitRows(tbl.xml);
  check(rows.length === values.length, 'row count mismatch in use case table');
  const out = rows.map((row, i) => {
    const c = splitCells(row);
    c.cells[1] = setCell(c.cells[1], [].concat(values[i]));
    return c.head + c.cells.join('') + c.tail;
  });
  replace(tbl, head + out.join('') + tail);
}
function replace(tbl, xml) {
  x = x.slice(0, tbl.start) + xml + x.slice(tbl.end);
}

// ---------------------------------------------------------------- 2.1 Users
rebuildBody(findTable('What they do in the system'), [
  ['Client (Customer)', 'Signs in to the Client console. Browses products with the price that applies to them (retail, '
    + 'wholesale, or member price), places orders for delivery or store pickup with the Cebu City delivery fee '
    + 'calculated automatically, tracks the status of their own orders, cancels an order while it is still Pending, '
    + 'and applies for membership by submitting supporting documents.'],
  ['Supplier', 'Signs in to the Supplier console. Updates the stock quantity, retail and wholesale prices, and '
    + 'description of its own products only, and starts preparing the orders that contain its products (Pending to '
    + 'Preparing). It cannot change other suppliers\' products, the pricing rules, or deliveries.'],
  ['Rider', 'Signs in to the Rider console. Sees only the deliveries assigned to them and updates their status: Out '
    + 'for Delivery (once the supplier has started preparing the order), then Delivered, or Failed / Returned when '
    + 'the delivery cannot be completed.'],
  ['Administrator', 'Signs in to the Administrator console. Manages products, orders, deliveries, restocks, customers, '
    + 'suppliers, riders, Cebu City service areas, pricing and discounts, and administrator accounts; approves or '
    + 'denies memberships; verifies suppliers; assigns riders to deliveries; and monitors sales, stock, and '
    + 'deliveries on the dashboard.'],
]);

// ---------------------------------------------------------------- 2.2 Features
rebuildBody(findTable('Feature', 'Used by'), [
  ['1', 'Sign In to a Role-Based Console', 'Client, Supplier, Rider, Administrator'],
  ['2', 'Browse Retail and Wholesale Products', 'Client, Administrator'],
  ['3', 'Place, Track, and Cancel Orders', 'Client, Administrator'],
  ['4', 'Manage Product Listings and Stock Availability', 'Supplier (own products), Administrator'],
  ['5', 'Prepare Orders for Dispatch', 'Supplier'],
  ['6', 'Record Sales and Restock Transactions', 'Client (sales through orders), Administrator'],
  ['7', 'Manage Customer, Supplier, Rider, and Administrator Accounts', 'Administrator'],
  ['8', 'Apply for and Approve Memberships', 'Client (applies), Administrator (approves or denies)'],
  ['9', 'Calculate Cebu City Delivery Fees and Track Deliveries', 'Client, Rider, Administrator'],
  ['10', 'Manage Wholesale Pricing and Membership Discounts', 'Administrator'],
  ['11', 'Monitor Sales, Stock, and Deliveries on the Dashboard', 'Administrator'],
]);

// ---------------------------------------------------------------- 3.2 Use case descriptions
setSecondColumn(findTable('Register & Manage Account / Membership'), [
  'Apply for and Approve Membership',
  'Client, Administrator',
  'The Client has signed in to the Client console and is not yet a member. The Client has supporting documents '
    + 'ready (such as a barangay clearance, DTI permit, or proof of retail/commercial operation).',
  [
    'The Client opens the Membership page, which shows their current membership status.',
    'The Client lists the supporting documents and selects "Apply for Membership".',
    'The system saves the application with the status "Pending Verification". It refuses a second application '
      + 'while one is still pending.',
    'The Administrator opens Customers, reviews the pending application, and selects "Approve Membership" or "Deny".',
    'The system records the reviewing administrator and changes the status to "Member" or "Denied". The Client '
      + 'sees the new status on the Membership page.',
  ],
  'Approved members automatically get the member price on discounted products and the member delivery discount on '
    + 'their orders; a denied Client keeps non-member prices and may apply again.',
]);

setSecondColumn(findTable('Place and manage orders'), [
  'Place and Prepare an Order',
  'Client, Supplier',
  'The Client has signed in to the Client console, and the products they want are listed in the Shop.',
  [
    'The Client browses the Shop, which shows each product\'s availability and the price that applies to them.',
    'The Client selects "Place Order", adds products and quantities to the cart, and chooses Delivery (with the '
      + 'Cebu City barangay and address) or Store Pickup.',
    'The system checks stock availability for every item and refuses quantities above the stock on hand. It applies '
      + 'the wholesale price when the quantity reaches the product\'s minimum, and the member discount for members.',
    'For Delivery, the system calculates the delivery fee (Use case 3) and shows the order total. The Client '
      + 'confirms, and the system saves the order as "Pending" and deducts the stock.',
    'The Supplier opens "Orders to Prepare", which lists only the orders that contain its products, and selects '
      + '"Start Preparing"; the order status becomes "Preparing". Until then, the Client may cancel the order from '
      + '"My Orders", which returns the stock.',
  ],
  'The order is recorded with its items, applied prices, delivery fee, and total; inventory is updated; and the '
    + 'order moves to Preparing for delivery or pickup.',
]);

setSecondColumn(findTable('Calculate Cebu City delivery fees and track deliveries'), [
  'Calculate Delivery Fee and Deliver the Order',
  'Administrator, Rider, Client',
  'A Delivery order has been placed for a Cebu City barangay listed in Service Areas.',
  [
    'The system looks up the barangay in Service Areas, where the Administrator has entered its distance in '
      + 'kilometres from the Cebu City hub. It refuses barangays that are inactive or farther than the maximum '
      + 'delivery distance.',
    'The system computes the fee as base fee + rate per km × distance, then subtracts the member delivery discount '
      + 'for members. With the default settings (₱50 base fee, ₱12 per km, 20 km limit, 20% member discount), a '
      + '5 km delivery costs ₱110, or ₱88 for a member.',
    'The Administrator opens Deliveries and assigns an active Rider to the delivery (or enters the dispatch details).',
    'After the Supplier starts preparing the order, the Rider opens "My Deliveries" and marks the delivery "Out for '
      + 'Delivery", then "Delivered". If it cannot be delivered, the Rider marks it "Failed / Returned" and the order '
      + 'goes back to "Preparing".',
    'The Client follows the order and delivery status in "My Orders", and the Administrator marks the delivered '
      + 'order "Completed".',
  ],
  'Every delivery fee is computed by the same distance-based rule, and the delivery can be followed until the '
    + 'order is completed.',
]);

// ---------------------------------------------------------------- 4.2 The classes
rebuildBody(findTable('Attributes', 'Methods', '+ login'), [
  ['User (abstract)',
    ['- userId: int', '- fullName: String', '- email: String', '- username: String', '- passwordHash: String'],
    ['+ login(username: String, password: String): boolean', '+ getRole(): String (abstract)']],
  ['Customer',
    ['- businessName: String', '- contactNumber: String', '- deliveryAddress: String', '- barangay: ServiceArea',
      '- membershipStatus: MembershipStatus', '- membershipDocuments: String', '- registeredOn: LocalDate'],
    ['+ applyMembership(documents: String): void', '+ placeOrder(order: Order): boolean', '+ isMember(): boolean']],
  ['Supplier',
    ['- companyName: String', '- category: String', '- contactNumber: String', '- address: String',
      '- verified: boolean'],
    ['+ addProduct(product: Product): void', '+ updateStock(product: Product, newQuantity: int): void']],
  ['Administrator',
    ['- adminLevel: String'],
    ['+ approveMembership(customer: Customer): void', '+ denyMembership(customer: Customer): void',
      '+ verifySupplier(supplier: Supplier): void']],
  ['Rider',
    ['- contactNumber: String', '- vehicle: String', '- active: boolean'],
    ['+ dispatchLabel(): String']],
  ['RestockTransaction',
    ['- restockId: int', '- product: Product', '- supplier: Supplier', '- quantityAdded: int', '- unitCost: double',
      '- restockCost: double', '- restockDate: LocalDate'],
    ['+ recordRestock(): void', '+ computeRestockCost(): double']],
  ['Product',
    ['- productId: int', '- name: String', '- category: String', '- unit: String', '- retailPrice: double',
      '- wholesalePrice: double', '- wholesaleMinQty: int', '- memberDiscountPercent: double',
      '- stockQuantity: int', '- reorderLevel: int', '- supplier: Supplier'],
    ['+ calculateUnitPrice(quantity: int, member: boolean): double', '+ isWholesaleApplicable(quantity: int): boolean',
      '+ isLowStock(): boolean']],
  ['Order',
    ['- orderId: int', '- orderDate: LocalDateTime', '- customer: Customer', '- items: List<OrderItem>',
      '- status: OrderStatus', '- fulfillment: FulfillmentType', '- delivery: Delivery', '- totalAmount: double'],
    ['+ calculateTotal(): double']],
  ['OrderItem',
    ['- orderItemId: int', '- product: Product', '- quantity: int', '- appliedUnitPrice: double',
      '- pricingLabel: String'],
    ['+ getLineTotal(): double']],
  ['Delivery',
    ['- deliveryId: int', '- order: Order', '- serviceArea: ServiceArea', '- rider: Rider', '- address: String',
      '- distanceKm: double', '- feeBeforeDiscount: double', '- memberDiscountAmount: double',
      '- deliveryFee: double', '- status: DeliveryStatus', '- dispatchDetails: String'],
    ['+ isWithinCebuCity(maxDistanceKm: double): boolean',
      '+ computeDeliveryFee(settings: DeliverySettings, member: boolean): double', '+ hasDispatch(): boolean']],
  ['ServiceArea',
    ['- areaId: int', '- barangay: String', '- district: String', '- distanceKm: double', '- active: boolean'],
    ['(getters and setters only)']],
  ['DeliverySettings',
    ['- baseFee: double', '- ratePerKm: double', '- maxDistanceKm: double', '- memberDeliveryDiscountPercent: double'],
    ['+ copy(): DeliverySettings']],
  ['Enumerations',
    ['OrderStatus: Pending, Preparing, Out for Delivery, Delivered, Completed, Cancelled',
      'DeliveryStatus: Pending Dispatch, Out for Delivery, Delivered, Failed / Returned',
      'MembershipStatus: Non-member, Pending Verification, Member, Denied',
      'FulfillmentType: Delivery, Store Pickup'],
    ['+ toString(): String (the label shown on screen)']],
]);

// ---------------------------------------------------------------- 4.3 The relationships
const inherit = 'N/A (Inheritance)';
rebuildBody(findTable('From', 'Type', 'Multiplicity'), [
  ['Customer', 'Generalization', 'User', inherit],
  ['Supplier', 'Generalization', 'User', inherit],
  ['Administrator', 'Generalization', 'User', inherit],
  ['Rider', 'Generalization', 'User', inherit],
  ['Customer', 'Association', 'Order', '1 to 0..*'],
  ['Order', 'Composition', 'OrderItem', '1 to 1..*'],
  ['Product', 'Association', 'OrderItem', '1 to 0..*'],
  ['Order', 'Association', 'Delivery', '1 to 0..1'],
  ['Rider', 'Association', 'Delivery', '0..1 to 0..*'],
  ['ServiceArea', 'Association', 'Delivery', '1 to 0..*'],
  ['ServiceArea', 'Association', 'Customer', '1 to 0..*'],
  ['Supplier', 'Association', 'Product', '1 to 0..*'],
  ['Supplier', 'Association', 'RestockTransaction', '1 to 0..*'],
  ['Product', 'Association', 'RestockTransaction', '1 to 0..*'],
  ['Delivery', 'Dependency («use»)', 'DeliverySettings', 'N/A (reads the fee settings)'],
]);

// ---------------------------------------------------------------- "=4.2  The classes" typo
check(x.split('<w:t>=</w:t>').length === 2, 'expected exactly one "=" run');
x = x.replace('<w:t>=</w:t>', '<w:t></w:t>');

// ---------------------------------------------------------------- figure sizes (keep 6.5 in width, new aspect)
function pngSize(f) {
  const b = fs.readFileSync(f);
  return [b.readUInt32BE(16), b.readUInt32BE(20)];
}
function resize(rid, png) {
  const [w, h] = pngSize(png);
  const at = x.indexOf('r:embed="' + rid + '"');
  check(at > 0, 'image ' + rid + ' not found');
  const ds = x.lastIndexOf('<w:drawing>', at), de = x.indexOf('</w:drawing>', at);
  const cx = 5943600, cy = Math.round(cx * h / w);
  let d = x.slice(ds, de);
  d = d.replace(/<wp:extent cx="\d+" cy="\d+"/, `<wp:extent cx="${cx}" cy="${cy}"`)
    .replace(/<a:ext cx="\d+" cy="\d+"/, `<a:ext cx="${cx}" cy="${cy}"`);
  x = x.slice(0, ds) + d + x.slice(de);
  console.log(rid, png, w + 'x' + h, '->', cx, cy);
}
resize('rId1955886839', ucPng);
resize('rId2119496459', classPng);
resize('rId1660830045', erdPng);

fs.writeFileSync(outPath, x, 'utf8');
console.log('wrote', outPath, x.length, 'chars');
