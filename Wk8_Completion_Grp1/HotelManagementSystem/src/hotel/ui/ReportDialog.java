package hotel.ui;

import hotel.data.DataStore;
import hotel.model.*;

import javax.swing.*;
import java.awt.*;

public class ReportDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    public ReportDialog(Frame owner) {
        super(owner, "Occupancy & Payment Report", true);
        DataStore store = DataStore.get();

        int total = store.getRooms().size(), occupied = 0, clean = 0, dirty = 0;
        StringBuilder rooms = new StringBuilder();
        for (Room r : store.getRooms()) {
            if (r.getOccupancyStatus() == Occupancy.OCCUPIED) occupied++;
            if (r.getCleanlinessStatus() == Cleanliness.CLEAN) clean++; else dirty++;
            rooms.append(String.format("  Room %-5s %-10s %-11s %-6s%n", r.getRoomNumber(), r.getRoomType(),
                    r.getOccupancyStatus(), r.getCleanlinessStatus()));
        }

        StringBuilder sb = new StringBuilder();
        sb.append("OCCUPANCY SUMMARY\n");
        sb.append(String.format("  Total rooms : %d%n  Occupied    : %d%n  Available   : %d%n", total, occupied, total - occupied));
        sb.append(String.format("  Clean       : %d%n  Dirty       : %d%n%n", clean, dirty));
        sb.append("ROOM STATUS\n").append(rooms).append("\n");

        sb.append("PAYMENT RECORDS\n");
        double collected = 0;
        if (store.getPayments().isEmpty()) sb.append("  (none)\n");
        for (Payment p : store.getPayments()) {
            sb.append(String.format("  Pay #%-3d Booking #%-3d PHP %,10.2f  %-14s %-9s%n", p.getPaymentId(),
                    p.getBookingId(), p.getAmountPaid(), p.getPaymentMethod(), p.getPaymentStatus()));
            if (p.getPaymentStatus() == PaymentStatus.PAID) collected += p.getAmountPaid();
        }
        sb.append(String.format("%n  Total collected (Paid): PHP %,.2f%n", collected));

        JTextArea area = new JTextArea(sb.toString());
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        area.setCaretPosition(0);

        JButton close = new JButton("Close");
        close.addActionListener(e -> dispose());
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        south.add(close);

        setLayout(new BorderLayout());
        add(new JScrollPane(area), BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);
        setSize(560, 560);
        setLocationRelativeTo(owner);
    }
}