// Rebuilds Part 6 (Database Design) of the corrected JAVA RICE document around the physical ERD.
// Usage: node part6.js <in document.xml> <out document.xml> <erd.png>
// Everything before the Part 6 heading is left byte-for-byte as it is; all styling is copied
// from the document's own paragraphs and tables (4.1 heading, body text, Figure 2, 4.2 / 4.3 tables).
const fs = require('fs');
const [, , inPath, outPath, erdPng] = process.argv;
let x = fs.readFileSync(inPath, 'utf8');

const esc = s => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
const text = s => s.replace(/<[^>]+>/g, '').replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"')
  .replace(/&apos;/g, "'").replace(/&amp;/g, '&');
const noIds = s => s.replace(/ w14:paraId="[^"]*"/g, '').replace(/ w(?:p)?14:textId="[^"]*"/g, '')
  .replace(/ wp14:anchorId="[^"]*"/g, '').replace(/ wp14:editId="[^"]*"/g, '');
function check(cond, msg) { if (!cond) throw new Error(msg); }
function paragraphAt(k) {
  const a = x.lastIndexOf('<w:p ', k), b = x.indexOf('</w:p>', k) + 6;
  return x.slice(a, b);
}
function unique(s, what) {
  const i = x.indexOf(s);
  check(i >= 0 && x.indexOf(s, i + 1) < 0, 'expected exactly one ' + what);
  return i;
}

// ---------------------------------------------------------------- templates from the document
const h41 = paragraphAt(unique('<w:t>4.1  The</w:t>', '4.1 heading'));
const headingPPr = h41.match(/<w:pPr>[\s\S]*?<\/w:pPr>/)[0];
const heading = t => `<w:p>${headingPPr}<w:r><w:t xml:space="preserve">${esc(t)}</w:t></w:r></w:p>`;

const bodyP = paragraphAt(unique('Local retailers, restaurants', 'Part 1 body paragraph'));
const bodyPPr = bodyP.match(/<w:pPr>[\s\S]*?<\/w:pPr>/)[0];
const spaced = t => body(t).replace('<w:spacing ', '<w:spacing w:before="200" ');
const body = t => `<w:p>${bodyPPr}<w:r><w:t xml:space="preserve">${esc(t)}</w:t></w:r></w:p>`;

const capP = paragraphAt(unique('Figure 2. Class diagram of', 'Figure 2 caption'));
const capPPr = capP.match(/<w:pPr>[\s\S]*?<\/w:pPr>/)[0];
const capRPr = capP.match(/<w:rPr>[\s\S]*?<\/w:rPr>/)[0];
const caption = t => `<w:p>${capPPr}<w:r>${capRPr}<w:t xml:space="preserve">${esc(t)}</w:t></w:r></w:p>`;

// Figure 2's inline picture, pointed at the Part 6 image relationship
const fig2 = paragraphAt(x.lastIndexOf('<w:drawing>', x.indexOf('Figure 2. Class diagram of')));
check(fig2.includes('<wp:inline'), 'Figure 2 is expected to be an inline picture');
const fig2Embed = fig2.match(/r:embed="([^"]+)"/)[1];
const p6start = unique('<w:t>Part 6: Database Design</w:t>', 'Part 6 heading');
const p6heading = paragraphAt(p6start);
const p6headingEnd = x.indexOf(p6heading) + p6heading.length;
const sect = x.lastIndexOf('<w:sectPr');
const oldPart6 = x.slice(p6headingEnd, sect);
check((oldPart6.match(/<w:drawing>/g) || []).length === 1, 'Part 6 should hold one picture');
check(!/<w:tbl>/.test(oldPart6), 'Part 6 should hold no table');
const erdEmbed = oldPart6.match(/r:embed="([^"]+)"/)[1];
const erdDocPrId = oldPart6.match(/<wp:docPr id="(\d+)"/)[1];
const png = fs.readFileSync(erdPng);
const [w, h] = [png.readUInt32BE(16), png.readUInt32BE(20)];
const cx = 5943600, cy = Math.round(cx * h / w);
let picture = noIds(fig2)
  .replace(`r:embed="${fig2Embed}"`, `r:embed="${erdEmbed}"`)
  .replace(/<wp:extent cx="\d+" cy="\d+"\/>/, `<wp:extent cx="${cx}" cy="${cy}"/>`)
  .replace(/<a:ext cx="\d+" cy="\d+"\/>/, `<a:ext cx="${cx}" cy="${cy}"/>`)
  .replace(/<wp:docPr id="\d+" name="[^"]*"\/>/, `<wp:docPr id="${erdDocPrId}" name="Entity relationship diagram"/>`)
  .replace(/<pic:cNvPr id="\d+" name="[^"]*"\/>/, `<pic:cNvPr id="${erdDocPrId}" name="grovia-erd.png"/>`);
check(picture.includes(erdEmbed) && picture.includes(`cy="${cy}"`), 'picture rewrite failed');

// ---------------------------------------------------------------- tables cloned from 4.2 and 4.3
function tables() {
  const out = [];
  const re = /<w:tbl>[\s\S]*?<\/w:tbl>/g;
  let m;
  while ((m = re.exec(x))) out.push(m[0]);
  return out;
}
function findTable(...mustContain) {
  const hits = tables().filter(t => mustContain.every(s => text(t).includes(s)));
  check(hits.length === 1, 'expected one table with ' + mustContain.join(' + ') + ', found ' + hits.length);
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
  return { head: row.slice(0, row.indexOf(cells[0])), cells };
}
function setCell(cell, paras) {
  const tcPrEnd = cell.indexOf('</w:tcPr>') + '</w:tcPr>'.length;
  const p = cell.match(/<w:p[ >][\s\S]*?<\/w:p>/)[0];
  const pPr = (p.match(/<w:pPr>[\s\S]*?<\/w:pPr>/) || [''])[0];
  const r = p.match(/<w:r[ >][\s\S]*?<\/w:r>/);
  const rPr = r ? (r[0].match(/<w:rPr>[\s\S]*?<\/w:rPr>|<w:rPr\s*\/>/) || [''])[0] : '';
  return cell.slice(0, tcPrEnd) + paras.map(t => `<w:p>${pPr}<w:r>${rPr}<w:t xml:space="preserve">${esc(t)}</w:t></w:r></w:p>`).join('') + '</w:tc>';
}
function build(template, header, entries) {
  const { head, rows, tail } = splitRows(noIds(template));
  const fill = (row, values) => {
    const c = splitCells(row);
    check(c.cells.length === values.length, 'cell count mismatch: ' + values[0]);
    return c.head + c.cells.map((cell, i) => setCell(cell, [].concat(values[i]))).join('') + '</w:tr>';
  };
  return head + fill(rows[0], header) + entries.map(e => fill(rows[1], e)).join('') + tail;
}

const tablesTable = build(findTable('Attributes', 'Methods', '+ login'),
  ['Table (primary key)', 'What it holds', 'Rules the database enforces'], [
  ['users (user_id)', 'Every account: role, full name, e-mail, username and password hash.',
    'E-mail and username are unique; a username always has a password hash; the name is required except for suppliers. Passwords are stored only as salted PBKDF2 hashes.'],
  ['customers (user_id)', 'Client role: business name, contact number, delivery address, barangay, membership status and documents.',
    'Only a CUSTOMER account can have a row (key: user_id and role); the barangay must exist.'],
  ['suppliers (user_id)', 'Supplier role: company name, category, products offered, contact numbers, address, verified flag.',
    'Company name is unique; the category is one of the five supplier categories.'],
  ['administrators (user_id)', 'Administrator role: admin level.',
    'The level is Super Admin, Operations Manager, Customer Service or Staff.'],
  ['riders (user_id)', 'Rider role: contact number, vehicle, active flag.',
    'Only a RIDER account can have a row.'],
  ['service_areas (area_id)', 'Cebu City barangays and their distance from the hub.',
    'The barangay name is unique; the distance is 0.10 to 100 km.'],
  ['products (product_id)', 'Listings: retail, wholesale and member pricing, stock and reorder level.',
    'The name is unique per supplier; the wholesale price is below the retail price; the wholesale minimum is 2 to 100,000; the member discount is 0 to 50%.'],
  ['orders (order_id)', 'Orders placed by or for a customer: date, member tag, status, fulfillment and total.',
    'Status is Pending, Preparing, Out for Delivery, Delivered, Completed or Cancelled; a pickup order is never Out for Delivery or Delivered.'],
  ['order_items (order_item_id)', 'The lines of an order, with the unit price charged.',
    'One line per product per order; quantity 1 to 100,000; removed together with their order.'],
  ['deliveries (delivery_id)', 'The delivery of an order: barangay, address, rider, recorded fee and status.',
    'At most one delivery per order; the rider is optional until assigned; status is Pending Dispatch, Out for Delivery, Delivered or Failed.'],
  ['restock_transactions (restock_id)', 'Stock received from a supplier: quantity, unit cost, total cost and date.',
    'Quantity 1 to 100,000; unit cost at least 0.01.'],
  ['delivery_settings (settings_id)', 'The delivery fee rules: base fee, rate per km, maximum distance and member discount.',
    'Exactly one row; every value stays within the limits of the Pricing page.'],
]);

const relationshipsTable = build(findTable('From', 'Type', 'Multiplicity'),
  ['Parent table', 'Child table (foreign key)', 'On delete', 'Multiplicity'], [
  ['users', 'customers (user_id, role)', 'Cascade', '1 to 0..1'],
  ['users', 'suppliers (user_id, role)', 'Cascade', '1 to 0..1'],
  ['users', 'administrators (user_id, role)', 'Cascade', '1 to 0..1'],
  ['users', 'riders (user_id, role)', 'Cascade', '1 to 0..1'],
  ['service_areas', 'customers (service_area_id)', 'Restrict', '1 to 0..*'],
  ['customers', 'orders (customer_id)', 'Restrict', '1 to 0..*'],
  ['orders', 'order_items (order_id)', 'Cascade', '1 to 1..*'],
  ['products', 'order_items (product_id)', 'Restrict', '1 to 0..*'],
  ['orders', 'deliveries (order_id, unique)', 'Restrict', '1 to 0..1'],
  ['service_areas', 'deliveries (service_area_id)', 'Restrict', '1 to 0..*'],
  ['riders', 'deliveries (rider_id, optional)', 'Restrict', '0..1 to 0..*'],
  ['suppliers', 'products (supplier_id)', 'Restrict', '1 to 0..*'],
  ['products', 'restock_transactions (product_id)', 'Restrict', '1 to 0..*'],
  ['suppliers', 'restock_transactions (supplier_id)', 'Restrict', '1 to 0..*'],
]);

// ---------------------------------------------------------------- the new Part 6
const part6 = [
  body('Grovia saves its data in a MySQL database named grovia (XAMPP\'s MariaDB). The diagram below is drawn '
    + 'directly from that database: 12 tables linked by 14 foreign keys. Every table uses the InnoDB engine, which '
    + 'supports transactions and foreign keys, and the utf8mb4 character set. Money is stored as DECIMAL, never as a '
    + 'floating-point number. Every rule the application checks is also a database constraint (NOT NULL, UNIQUE, '
    + 'CHECK or FOREIGN KEY), so the data stays valid however it is entered.'),
  heading('6.1  The diagram'),
  picture,
  caption('Figure 3. Entity relationship diagram of Grocery wholesale distribution system'),
  heading('6.2  The tables'),
  body('Accounts follow the class diagram: one users table holds what every account shares, and each role has its '
    + 'own table keyed by the same user_id. Each role table also stores the role in its key, so an account can '
    + 'belong to only one role.'),
  tablesTable,
  heading('6.3  The relationships'),
  relationshipsTable,
  spaced('Restrict means a record that other records still refer to cannot be deleted, so no history is lost. Cascade '
    + 'is used only where the child is part of its parent: the lines of an order, and the role row of an account.'),
].join('');

x = x.slice(0, p6headingEnd) + part6 + x.slice(sect);
fs.writeFileSync(outPath, x, 'utf8');
console.log('Part 6 rebuilt; picture', w + 'x' + h, '->', cx, cy, '; relationship', erdEmbed);
