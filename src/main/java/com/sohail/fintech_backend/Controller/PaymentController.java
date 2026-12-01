package com.sohail.fintech_backend.Controller;

import com.razorpay.PaymentLink;
import com.razorpay.RazorpayClient;
import com.razorpay.Utils;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.sohail.fintech_backend.Entity.PaymentRecord;
import com.sohail.fintech_backend.Repository.PaymentRepository;
import com.sohail.fintech_backend.Service.EmailService;

@RestController
@RequestMapping("/api/payment")
public class PaymentController {

    @Value("${razorpay.key.id}")
    private String keyId;

    @Value("${razorpay.key.secret}")
    private String keySecret;

    @Value("${razorpay.webhook.secret}")
    private String webhookSecret;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private EmailService emailService;

    // 1. POSTMAN CALLS THIS: Saves your inputs to DB + Creates RuPay Link
    @PostMapping("/create-link")
    public ResponseEntity<String> createPaymentLink(@RequestBody PaymentRecord request) throws Exception {

        // Step A: Save username, password, emailId, amount into your Database right away
        request.setStatus("PENDING");
        PaymentRecord savedRecord = paymentRepository.save(request);

        // Step B: Call Razorpay to create the payment link
        RazorpayClient client = new RazorpayClient(keyId, keySecret);

        JSONObject linkRequest = new JSONObject();
        linkRequest.put("amount", savedRecord.getAmount() * 100); // paise
        linkRequest.put("currency", "INR");
        linkRequest.put("description", "Payment by " + savedRecord.getUsername());

        JSONObject customer = new JSONObject();
        customer.put("name", savedRecord.getUsername());
        customer.put("email", savedRecord.getEmailId());
        linkRequest.put("customer", customer);

        // Pass our Database Row ID inside 'notes' so Razorpay sends it back in the webhook!
        // Notice we do NOT send the password to Razorpay.
        JSONObject notes = new JSONObject();
        notes.put("dbRecordId", savedRecord.getId().toString());
        linkRequest.put("notes", notes);

        PaymentLink paymentLink = client.paymentLink.create(linkRequest);

        // Step C: Update the DB row with Razorpay's Link ID
        savedRecord.setRazorpayLinkId(paymentLink.get("id"));
        paymentRepository.save(savedRecord);

        // Step D: Return the payment URL to Postman
        JSONObject response = new JSONObject();
        response.put("dbId", savedRecord.getId());
        response.put("status", savedRecord.getStatus());
        response.put("paymentUrl", paymentLink.get("short_url").toString());

        return ResponseEntity.ok(response.toString());
    }

    // 2. RAZORPAY CALLS THIS: Updates DB (SUCCESS or FAILED) + Sends Email
    @PostMapping("/webhook")
    public ResponseEntity<String> handleWebhook(
            @RequestBody String payload,
            @RequestHeader("X-Razorpay-Signature") String signature) {
        try {
            if (!Utils.verifyWebhookSignature(payload, signature, webhookSecret)) {
                return ResponseEntity.badRequest().body("Invalid signature");
            }

            JSONObject json = new JSONObject(payload);
            String event = json.getString("event");
            JSONObject paymentEntity = json.getJSONObject("payload")
                    .getJSONObject("payment")
                    .getJSONObject("entity");

            // Retrieve our Database Row ID that we stored in 'notes'
            String dbRecordIdStr = paymentEntity.getJSONObject("notes").getString("dbRecordId");
            Long dbRecordId = Long.parseLong(dbRecordIdStr);

            // Find the exact row in your database
            PaymentRecord record = paymentRepository.findById(dbRecordId)
                    .orElseThrow(() -> new RuntimeException("Record not found"));

            String paymentId = paymentEntity.getString("id");
            record.setRazorpayPaymentId(paymentId);

            if ("payment.captured".equals(event)) {
                // 1. Update DB to SUCCESS
                record.setStatus("SUCCESS");
                record.setFailureReason(null);
                paymentRepository.save(record);

                // 2. Send Success Email
                emailService.sendStatusEmail(
                        record.getEmailId(),
                        "Payment Successful - Hi " + record.getUsername(),
                        "Your RuPay payment of INR " + record.getAmount() + " succeeded. Payment ID: " + paymentId
                );

            } else if ("payment.failed".equals(event)) {
                // 1. Update DB to FAILED
                String reason = paymentEntity.optString("error_description", "Payment declined");
                record.setStatus("FAILED");
                record.setFailureReason(reason);
                paymentRepository.save(record);

                // 2. STILL Send Failure Email!
                emailService.sendStatusEmail(
                        record.getEmailId(),
                        "Payment Failed - Hi " + record.getUsername(),
                        "Your payment of INR " + record.getAmount() + " failed. Reason: " + reason
                );
            }

            return ResponseEntity.ok("Database updated and email sent");
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body("Error: " + e.getMessage());
        }
    }
}
