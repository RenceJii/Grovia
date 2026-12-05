package com.javarice.gwds.data;

import com.javarice.gwds.model.Administrator;
import com.javarice.gwds.model.ChatMessage;
import com.javarice.gwds.model.Customer;
import com.javarice.gwds.model.Delivery;
import com.javarice.gwds.model.DeliverySettings;
import com.javarice.gwds.model.Order;
import com.javarice.gwds.model.Product;
import com.javarice.gwds.model.RestockTransaction;
import com.javarice.gwds.model.Rider;
import com.javarice.gwds.model.ServiceArea;
import com.javarice.gwds.model.Supplier;
import com.javarice.gwds.model.SupplierExpense;
import com.javarice.gwds.model.User;
import java.util.ArrayList;
import java.util.List;

/**
 * Holds every collection of the application. In demo mode this is all there is and it resets
 * when the app closes; in database mode it is the working copy of the MySQL tables, and the
 * attached {@link UnitOfWork} saves each service call's changes (see service.Tx).
 */
public class DataStore {

    /** One sequence for all four kinds of user: they share user_id in the users table. */
    private final IdSequence userIds = new IdSequence(1001);
    private final IdSequence orderItemIds = new IdSequence(1);
    private final Repository<Customer> customers = new Repository<>(userIds);
    private final Repository<Supplier> suppliers = new Repository<>(userIds);
    private final Repository<Administrator> administrators = new Repository<>(userIds);
    private final Repository<Rider> riders = new Repository<>(userIds);
    private final Repository<Product> products = new Repository<>(101);
    private final Repository<Order> orders = new Repository<>(50001);
    private final Repository<Delivery> deliveries = new Repository<>(70001);
    private final Repository<RestockTransaction> restocks = new Repository<>(90001);
    private final Repository<SupplierExpense> supplierExpenses = new Repository<>(95001);
    private final Repository<ServiceArea> serviceAreas = new Repository<>(1);
    private final Repository<ChatMessage> chatMessages = new Repository<>(1);
    private final DeliverySettings deliverySettings = new DeliverySettings(50, 12, 20, 20);
    private UnitOfWork unitOfWork = UnitOfWork.NONE;
    private int transactionDepth;

    public Repository<Customer> customers() {
        return customers;
    }

    public Repository<Supplier> suppliers() {
        return suppliers;
    }

    public Repository<Administrator> administrators() {
        return administrators;
    }

    public Repository<Product> products() {
        return products;
    }

    public Repository<Order> orders() {
        return orders;
    }

    public Repository<Delivery> deliveries() {
        return deliveries;
    }

    public Repository<RestockTransaction> restocks() {
        return restocks;
    }

    public Repository<SupplierExpense> supplierExpenses() {
        return supplierExpenses;
    }

    public Repository<ServiceArea> serviceAreas() {
        return serviceAreas;
    }

    public Repository<Rider> riders() {
        return riders;
    }

    public Repository<ChatMessage> chatMessages() {
        return chatMessages;
    }

    public DeliverySettings deliverySettings() {
        return deliverySettings;
    }

    public int nextOrderItemId() {
        return orderItemIds.next();
    }

    /** For the persistence layer: keeps new order item ids above the loaded ones. */
    public IdSequence orderItemIds() {
        return orderItemIds;
    }

    // ---------------------------------------------------------------- transactions (see service.Tx)

    /** Database mode: every service call's changes are saved through this unit of work. */
    public void attach(UnitOfWork unitOfWork) {
        this.unitOfWork = unitOfWork == null ? UnitOfWork.NONE : unitOfWork;
    }

    /** True when changes are saved to a database; false in demo mode. */
    public boolean isPersistent() {
        return unitOfWork != UnitOfWork.NONE;
    }

    public boolean inTransaction() {
        return transactionDepth > 0;
    }

    public void beginTransaction() {
        transactionDepth++;
    }

    public void endTransaction() {
        transactionDepth--;
    }

    /** @throws PersistenceException when the changes could not be saved */
    public void commit() {
        unitOfWork.commit(this);
    }

    public void rollback() {
        unitOfWork.rollback(this);
    }

    public List<User> allUsers() {
        List<User> users = new ArrayList<>();
        users.addAll(customers.findAll());
        users.addAll(suppliers.findAll());
        users.addAll(administrators.findAll());
        users.addAll(riders.findAll());
        return users;
    }

    public User findUserById(int userId) {
        for (User u : allUsers()) {
            if (u.getId() == userId) {
                return u;
            }
        }
        return null;
    }

    /** E-mail addresses must be unique across customers, suppliers, administrators and riders. */
    public boolean isEmailTaken(String email, int excludeUserId) {
        for (User u : allUsers()) {
            if (!email.isBlank() && u.getId() != excludeUserId && u.getEmail().equalsIgnoreCase(email)) {
                return true;
            }
        }
        return false;
    }
}
