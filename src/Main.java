import ui.HotelReservationUI;

public class Main {
    public static void main(String[] args) {
        javax.swing.SwingUtilities.invokeLater(() -> {
            new HotelReservationUI().setVisible(true);
        });
    }
}
