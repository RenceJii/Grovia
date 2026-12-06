package com.javarice.gwds.service;

import com.javarice.gwds.data.DataStore;
import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.OrderItem;
import com.javarice.gwds.model.Product;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.User;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

/**
 * C.R.U.D. for product listings, stock availability and wholesale pricing tiers.
 * Product creation, registration, deregistration, and inventory belong exclusively to Suppliers.
 */
public class ProductService implements CrudService<Product, Product> {

    private final DataStore store;
    private final RoleGuard guard = new RoleGuard();

    public ProductService(DataStore store) {
        this.store = store;
    }

    void configureGuard(java.util.function.Supplier<User> user, java.util.function.BooleanSupplier strict) {
        guard.configure(user, strict);
    }

    private void requireSupplierAccess(Supplier owner) throws ValidationException {
        if (guard.current() instanceof Administrator) {
            throw new ValidationException("Administrators cannot create, register, or manage products. Only Suppliers manage their catalog.");
        }
        guard.requireSupplier(owner,
                "Only Suppliers can create, update, or delete products.",
                owner == null ? "You can only manage your own products." : "This product does not belong to your supplier account.");
    }

    @Override
    public Product create(Product draft) throws ValidationException {
        return Tx.run(store, () -> {
            requireSupplierAccess(draft == null ? null : draft.getSupplier());
            validate(draft, -1);
            draft.getSupplier().addProduct(draft);
            return store.products().insert(draft);
        });
    }

    /** Supplier role: creates and registers a new product listing owned by this supplier. */
    public Product supplierCreate(Supplier supplier, Product draft) throws ValidationException {
        return Tx.run(store, () -> {
            requireSupplierAccess(supplier);
            Validators.require(supplier != null && store.suppliers().exists(supplier.getId()),
                    "Sign in as a supplier to add products.");
            Validators.require(draft != null, "No product data was provided.");
            draft.setSupplier(supplier);
            return create(draft);
        });
    }

    @Override
    public List<Product> findAll() {
        return store.products().findAll();
    }

    @Override
    public Optional<Product> findById(int id) {
        return store.products().findById(id);
    }

    /** Products that may be added to an order: registered items from a verified supplier. */
    public List<Product> findOrderable() {
        List<Product> list = findAll();
        list.removeIf(p -> !p.isRegistered() || p.getSupplier() == null || !p.getSupplier().isVerified());
        return list;
    }

    public boolean existsInOrderable(Product p) {
        return p != null && store.products().exists(p.getId()) && p.isRegistered()
                && p.getSupplier() != null && p.getSupplier().isVerified();
    }

    public TreeSet<String> categories() {
        TreeSet<String> set = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Product p : findAll()) {
            set.add(p.getCategory());
        }
        return set;
    }

    @Override
    public Product update(int id, Product draft) throws ValidationException {
        return Tx.run(store, () -> {
            Product p = require(id);
            requireSupplierAccess(p.getSupplier());
            validate(draft, id);
            Validators.require(guard.current() == null || draft.getSupplier() == p.getSupplier(),
                    "A product cannot be reassigned to another supplier.");
            p.setName(draft.getName());
            p.setCategory(draft.getCategory());
            p.setUnit(draft.getUnit());
            p.setDescription(draft.getDescription());
            p.setRetailPrice(draft.getRetailPrice());
            p.setWholesalePrice(draft.getWholesalePrice());
            p.setWholesaleMinQty(draft.getWholesaleMinQty());
            p.setReorderLevel(draft.getReorderLevel());
            p.setMemberDiscountPercent(draft.getMemberDiscountPercent());
            p.setRegistered(draft.isRegistered());
            draft.getSupplier().addProduct(p);
            p.getSupplier().updateStock(p, draft.getStockQuantity());
            return p;
        });
    }

    /**
     * Supplier role: a supplier updates one of its own listings (all editable catalog fields).
     */
    public Product supplierUpdate(Supplier supplier, int id, Product draft) throws ValidationException {
        return Tx.run(store, () -> {
            requireSupplierAccess(supplier);
            Product p = require(id);
            Validators.require(supplier != null && p.getSupplier() == supplier, p.getName() + " is not one of your products.");
            Validators.require(draft != null, "No product data was provided.");
            draft.setSupplier(supplier);
            return update(id, draft);
        });
    }

    /**
     * Supplier role: a supplier updates stock, prices, and description of one of its own listings.
     */
    public Product supplierUpdate(Supplier supplier, int id, int stock, double retail, double wholesale,
                                  String description) throws ValidationException {
        return Tx.run(store, () -> {
            requireSupplierAccess(supplier);
            Product p = require(id);
            Validators.require(supplier != null && p.getSupplier() == supplier, p.getName() + " is not one of your products.");
            Product draft = new Product();
            draft.setName(p.getName());
            draft.setCategory(p.getCategory());
            draft.setUnit(p.getUnit());
            draft.setDescription(description == null ? "" : description);
            draft.setRetailPrice(retail);
            draft.setWholesalePrice(wholesale);
            draft.setWholesaleMinQty(p.getWholesaleMinQty());
            draft.setStockQuantity(stock);
            draft.setReorderLevel(p.getReorderLevel());
            draft.setMemberDiscountPercent(p.getMemberDiscountPercent());
            draft.setRegistered(p.isRegistered());
            draft.setSupplier(p.getSupplier());
            return update(id, draft);
        });
    }

    /** Supplier role: registers or deregisters one of this supplier's items. */
    public Product supplierSetRegistered(Supplier supplier, int id, boolean registered) throws ValidationException {
        return Tx.run(store, () -> {
            requireSupplierAccess(supplier);
            Product p = require(id);
            Validators.require(supplier != null && p.getSupplier() == supplier, p.getName() + " is not one of your products.");
            p.setRegistered(registered);
            return p;
        });
    }

    /** Supplier role: deletes one of this supplier's items when it has no sales/restock history. */
    public void supplierDelete(Supplier supplier, int id) throws ValidationException {
        Tx.run(store, () -> {
            requireSupplierAccess(supplier);
            Product p = require(id);
            Validators.require(supplier != null && p.getSupplier() == supplier, p.getName() + " is not one of your products.");
            delete(id);
            return null;
        });
    }

    /** Supplier role: the products this supplier lists. */
    public List<Product> productsOf(Supplier supplier) {
        List<Product> list = findAll();
        list.removeIf(p -> p.getSupplier() != supplier);
        return list;
    }

    /** Pricing-only update for a supplier's product. */
    public Product updatePricing(int id, double retail, double wholesale, int minQty, double memberDiscount,
                                 Supplier supplier) throws ValidationException {
        return Tx.run(store, () -> {
            requireSupplierAccess(supplier);
            Product p = require(id);
            Validators.require(supplier != null && p.getSupplier() == supplier, p.getName() + " is not one of your products.");
            double r = Validators.cents(retail);
            double w = Validators.cents(wholesale);
            double d = Validators.cents(memberDiscount);
            validatePricing(r, w, minQty, d);
            p.setRetailPrice(r);
            p.setWholesalePrice(w);
            p.setWholesaleMinQty(minQty);
            p.setMemberDiscountPercent(d);
            return p;
        });
    }

    @Override
    public void delete(int id) throws ValidationException {
        Tx.run(store, () -> {
            Product p = require(id);
            requireSupplierAccess(p.getSupplier());
            long orderUses = 0;
            for (Order o : store.orders().findAll()) {
                for (OrderItem i : o.getItems()) {
                    if (i.getProduct() == p) {
                        orderUses++;
                        break;
                    }
                }
            }
            Validators.require(orderUses == 0, p.getName() + " appears in " + orderUses
                    + " order(s). Products with sales history cannot be deleted.");
            long restocks = store.restocks().findAll().stream().filter(r -> r.getProduct() == p).count();
            Validators.require(restocks == 0, p.getName() + " has " + restocks
                    + " restock transaction(s). Delete those restock records first.");
            store.products().delete(id);
            return null;
        });
    }

    private Product require(int id) throws ValidationException {
        return findById(id).orElseThrow(() -> new ValidationException("Product #" + id + " no longer exists."));
    }

    private void validate(Product p, int selfId) throws ValidationException {
        Validators.require(p != null, "No product data was provided.");
        p.setName(Validators.requireText(p.getName(), "Product name", 80));
        p.setCategory(Validators.requireText(p.getCategory(), "Category", 40));
        p.setUnit(Validators.requireText(p.getUnit(), "Unit", 30));
        p.setDescription(Validators.optionalText(p.getDescription(), "Description", 250));
        Validators.requireSelected(p.getSupplier(), "the supplier of this product");
        Validators.require(store.suppliers().exists(p.getSupplier().getId()), "The selected supplier no longer exists.");
        for (Product other : findAll()) {
            Validators.require(other.getId() == selfId || other.getSupplier() != p.getSupplier()
                    || !other.getName().equalsIgnoreCase(p.getName()),
                    p.getSupplier().getCompanyName() + " already lists a product named \"" + p.getName() + "\".");
        }
        p.setRetailPrice(Validators.cents(p.getRetailPrice()));
        p.setWholesalePrice(Validators.cents(p.getWholesalePrice()));
        p.setMemberDiscountPercent(Validators.cents(p.getMemberDiscountPercent()));
        validatePricing(p.getRetailPrice(), p.getWholesalePrice(), p.getWholesaleMinQty(), p.getMemberDiscountPercent());
        Validators.requireRange(p.getStockQuantity(), 0, 1_000_000, "Stock quantity");
        Validators.requireRange(p.getReorderLevel(), 0, 100_000, "Reorder level");
    }

    private void validatePricing(double retail, double wholesale, int minQty, double discount) throws ValidationException {
        Validators.requireRange(retail, 0.01, 1_000_000, "Retail price");
        Validators.requireRange(wholesale, 0.01, 1_000_000, "Wholesale price");
        Validators.require(wholesale < retail, "Wholesale price must be lower than the retail price.");
        Validators.requireRange(minQty, 2, 100_000, "Minimum quantity for wholesale");
        Validators.requireRange(discount, 0, 50, "Member discount (%)");
    }
}
