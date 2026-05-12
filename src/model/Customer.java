package model;

public class Customer extends User {
    private String customerId;

    public Customer(String username, String password, String fullName, String customerId) {
        super(username, password, fullName, "CUSTOMER");
        this.customerId = customerId;
    }

    public String getCustomerId() { return customerId; }
}