package hotel.ui;

import hotel.data.DataStore;
import hotel.model.*;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;

public class DashboardFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    static final Color GREEN  = new Color(0xA5D6A7); // Unoccupied & Clean
    static final Color RED    = new Color(0xEF9A9A); // Occupied
    static final Color YELLOW = new Color(0xFFF59D); // Dirty/Needs Cleaning

    private final User user;
    private final DataStore store = DataStore.get();

    private final JTextField searchField = new JTextField(10);
    private final JComboBox<String> occupancyFilter =
            new JComboBox<>(new String[]{"All", "Occupied", "Unoccupied"});
    private final JComboBox<String> cleanlinessFilter =
            new JComboBox<>(new String[]{"All", "Clean", "Dirty"});
    private final JPanel grid = new JPanel(new GridLayout(0, 6, 10, 10));
    private final JLabel summaryLabel = new JLabel();

    public DashboardFrame(User user) {
        super("Hotel Management System - Room Dashboard");
        this.user = user;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));

        add(buildTopBar(), BorderLayout.NORTH);

        grid.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        JPanel gridWrapper = new JPanel(new BorderLayout());
        gridWrapper.add(grid, BorderLayout.NORTH);
        add(new JScrollPane(gridWrapper), BorderLayout.CENTER);

        add(buildBottomBar(), BorderLayout.SOUTH);

        registerListeners();
        refresh();

        setSize(1050, 600);
        setLocationRelativeTo(null);
    }

    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        bar.add(new JLabel("Search room no.:"));
        bar.add(searchField);
        bar.add(new JLabel("Occupancy:"));
        bar.add(occupancyFilter);
        bar.add(new JLabel("Cleanliness:"));
        bar.add(cleanlinessFilter);

        JButton reportButton = new JButton("Occupancy & Payment Report");
        reportButton.addActionListener(e -> new ReportDialog(this).setVisible(true));
        bar.add(reportButton);

        JButton logoutButton = new JButton("Logout");
        logoutButton.addActionListener(e -> {
            new LoginFrame().setVisible(true);
            dispose();
        });
        bar.add(logoutButton);
        return bar;
    }

    private JPanel buildBottomBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBorder(BorderFactory.createEmptyBorder(4, 12, 8, 12));

        JPanel legend = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        legend.add(legendBox(GREEN, "Unoccupied & Clean"));
        legend.add(legendBox(RED, "Occupied"));
        legend.add(legendBox(YELLOW, "Dirty / Needs Cleaning"));

        JLabel who = new JLabel("Logged in as: " + user.getFullName() + "   |   ");
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.add(who);
        right.add(summaryLabel);

        bar.add(legend, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private JLabel legendBox(Color color, String text) {
        JLabel l = new JLabel("  " + text + "  ");
        l.setOpaque(true);
        l.setBackground(color);
        l.setBorder(BorderFactory.createLineBorder(Color.DARK_GRAY));
        return l;
    }

    private void registerListeners() {
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e)  { refresh(); }
            @Override public void removeUpdate(DocumentEvent e)  { refresh(); }
            @Override public void changedUpdate(DocumentEvent e) { refresh(); }
        });
        ItemListener filterListener = new ItemListener() {
            @Override
            public void itemStateChanged(ItemEvent e) {
                if (e.getStateChange() == ItemEvent.SELECTED) refresh();
            }
        };
        occupancyFilter.addItemListener(filterListener);
        cleanlinessFilter.addItemListener(filterListener);
    }

    void refresh() {
        String query = searchField.getText().trim();
        String occ = (String) occupancyFilter.getSelectedItem();
        String clean = (String) cleanlinessFilter.getSelectedItem();

        grid.removeAll();
        int shown = 0;
        for (Room room : store.getRooms()) {
            if (!query.isEmpty() && !room.getRoomNumber().contains(query)) continue;
            if (!"All".equals(occ) && !room.getOccupancyStatus().toString().equals(occ)) continue;
            if (!"All".equals(clean) && !room.getCleanlinessStatus().toString().equals(clean)) continue;
            grid.add(createTile(room));
            shown++;
        }
        grid.revalidate();
        grid.repaint();
        updateSummary(shown);
    }

    private JButton createTile(final Room room) {
        JButton tile = new JButton("<html><div style='text-align:center'><b style='font-size:14px'>"
                + room.getRoomNumber() + "</b><br>" + room.getRoomType() + "<br>"
                + room.getOccupancyStatus() + " / " + room.getCleanlinessStatus() + "</div></html>");
        tile.setBackground(colorFor(room));
        tile.setOpaque(true);
        tile.setFocusPainted(false);
        tile.setBorder(BorderFactory.createLineBorder(Color.DARK_GRAY));
        tile.setPreferredSize(new Dimension(130, 80));
        tile.addActionListener(e -> {
            new RoomDetailDialog(this, room, user).setVisible(true);
            refresh(); // reflect any changes made in the dialog
        });
        return tile;
    }

    static Color colorFor(Room room) {
        if (room.getOccupancyStatus() == Occupancy.OCCUPIED) return RED;
        if (room.getCleanlinessStatus() == Cleanliness.DIRTY) return YELLOW;
        return GREEN;
    }

    private void updateSummary(int shown) {
        int occupied = 0, dirty = 0, total = store.getRooms().size();
        for (Room r : store.getRooms()) {
            if (r.getOccupancyStatus() == Occupancy.OCCUPIED) occupied++;
            if (r.getCleanlinessStatus() == Cleanliness.DIRTY) dirty++;
        }
        summaryLabel.setText("Showing " + shown + "/" + total + "  |  Occupied: " + occupied
                + "  |  Available: " + (total - occupied) + "  |  Dirty: " + dirty);
    }
}