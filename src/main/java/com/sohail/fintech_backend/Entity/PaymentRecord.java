package com.sohail.fintech_backend.Entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;




@Entity
@Table(name = "payment_r    ecords")
public class PaymentRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Your exact input fields from Postman
    private String username;
    private String password;
    private String emailId;
    private Integer amount;

    // Fields updated during payment & webhook
    private String razorpayLinkId;    // Links Razorpay's webhook back to this exact DB row
    private String razorpayPaymentId; // Transaction ID after payment
    private String status;            // PENDING -> SUCCESS or FAILED
    private String failureReason;     // Stores reason if failed

    // Getters and Setters (Generate in your IDE)
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getEmailId() { return emailId; }
    public void setEmailId(String emailId) { this.emailId = emailId; }

    public Integer getAmount() { return amount; }
    public void setAmount(Integer amount) { this.amount = amount; }

    public String getRazorpayLinkId() { return razorpayLinkId; }
    public void setRazorpayLinkId(String razorpayLinkId) { this.razorpayLinkId = razorpayLinkId; }

    public String getRazorpayPaymentId() { return razorpayPaymentId; }
    public void setRazorpayPaymentId(String razorpayPaymentId) { this.razorpayPaymentId = razorpayPaymentId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }
}