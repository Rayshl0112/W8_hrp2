package hotel.model;

import java.time.LocalDateTime;

public class Payment {
    private final int paymentId;
    private final int bookingId;
    private final double amountPaid;
    private final String paymentMethod;
    private PaymentStatus paymentStatus;
    private final LocalDateTime paymentDate;

    public Payment(int paymentId, int bookingId, double amountPaid, String paymentMethod,
                   PaymentStatus paymentStatus, LocalDateTime paymentDate) {
        this.paymentId = paymentId;
        this.bookingId = bookingId;
        this.amountPaid = amountPaid;
        this.paymentMethod = paymentMethod;
        this.paymentStatus = paymentStatus;
        this.paymentDate = paymentDate;
    }

    public int getPaymentId() { return paymentId; }
    public int getBookingId() { return bookingId; }
    public double getAmountPaid() { return amountPaid; }
    public String getPaymentMethod() { return paymentMethod; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(PaymentStatus s) { this.paymentStatus = s; }
    public LocalDateTime getPaymentDate() { return paymentDate; }
}