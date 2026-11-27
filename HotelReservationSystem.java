import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;

public class HotelReservationSystem {

    private static final Scanner input = new Scanner(System.in);
    private static final Path DATA_FILE = Paths.get("hotel_reservations.txt");

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd-MM-uuuu")
                    .withResolverStyle(ResolverStyle.STRICT);

    private static final String[] CATEGORIES = {"Standard", "Deluxe", "Suite"};
    private static final double[] PRICES = {5000.0, 8000.0, 12000.0};
    private static final String[][] ROOMS = {
            {"101", "102", "103"},
            {"201", "202", "203"},
            {"301", "302", "303"}
    };

    private static ArrayList<Booking> bookings = new ArrayList<>();

    static class Booking {
        String id, customer, phone, room, category, status;
        LocalDate checkIn, checkOut;
        double total, advance, extra;

        Booking(String id, String customer, String phone, String room,
                String category, LocalDate checkIn, LocalDate checkOut,
                double total, double advance, double extra, String status) {
            this.id = id;
            this.customer = customer;
            this.phone = phone;
            this.room = room;
            this.category = category;
            this.checkIn = checkIn;
            this.checkOut = checkOut;
            this.total = total;
            this.advance = advance;
            this.extra = extra;
            this.status = status;
        }

        double paid() {
            return advance + extra;
        }

        double remaining() {
            return Math.max(0.0, total - paid());
        }

        String paymentStatus() {
            if (remaining() < 0.001) return "PAID";
            if (paid() > 0) return "PARTIAL";
            return "PENDING";
        }
    }

    // ---------------- INPUT VALIDATION ----------------

    private static String readText(String message) {
        while (true) {
            System.out.print(message);
            String value = input.nextLine().trim();
            if (!value.isEmpty()) return value;
            System.out.println("This field cannot be empty.");
        }
    }

    private static int readInt(String message, int min, int max) {
        while (true) {
            try {
                System.out.print(message);
                int value = Integer.parseInt(input.nextLine().trim());
                if (value >= min && value <= max) return value;
                System.out.println("Enter a number from " + min + " to " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("Invalid number. Please try again.");
            }
        }
    }

    private static double readMoney(String message, double max) {
        while (true) {
            try {
                System.out.print(message);
                double value = Double.parseDouble(input.nextLine().trim());
                if (Double.isFinite(value) && value >= 0 && value <= max) {
                    return value;
                }
                System.out.printf("Enter an amount between Rs. 0.00 and Rs. %,.2f.%n", max);
            } catch (NumberFormatException e) {
                System.out.println("Invalid amount. Enter numbers only.");
            }
        }
    }

    private static LocalDate readDate(String message, LocalDate minimum) {
        while (true) {
            try {
                System.out.print(message);
                LocalDate value = LocalDate.parse(input.nextLine().trim(), DATE_FORMAT);
                if (!value.isBefore(minimum)) return value;
                System.out.println("Date must be " + DATE_FORMAT.format(minimum) + " or later.");
            } catch (DateTimeParseException e) {
                System.out.println("Use DD-MM-YYYY, for example 27-11-2026.");
            }
        }
    }

    private static String readPhone() {
        while (true) {
            String phone = readText("Customer phone: ");
            if (phone.matches("[0-9+() -]{7,20}") && phone.matches(".*[0-9].*")) {
                return phone;
            }
            System.out.println("Enter a valid phone number.");
        }
    }

    private static boolean confirm(String message) {
        while (true) {
            String answer = readText(message + " (yes/no): ");
            if (answer.equalsIgnoreCase("yes") || answer.equalsIgnoreCase("y")) return true;
            if (answer.equalsIgnoreCase("no") || answer.equalsIgnoreCase("n")) return false;
            System.out.println("Please enter yes or no.");
        }
    }

    // ---------------- ONE TXT FILE STORAGE ----------------
    // Every save appends one complete snapshot to this same TXT file.
    // The last complete snapshot is loaded when the program starts.
    // No .dat, .bak, .tmp, or separate database files are created.

    private static String clean(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String restore(String value) {
        return new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
    }

    private static String bookingLine(Booking b) {
        return "BOOKING|" + clean(b.id) + "|" + clean(b.customer) + "|"
                + clean(b.phone) + "|" + clean(b.room) + "|" + clean(b.category)
                + "|" + b.checkIn + "|" + b.checkOut + "|" + b.total
                + "|" + b.advance + "|" + b.extra + "|" + clean(b.status);
    }

    private static Booking parseBooking(String line) throws Exception {
        String[] f = line.split("\\|", -1);
        if (f.length != 12 || !f[0].equals("BOOKING")) {
            throw new IOException("Invalid booking row.");
        }

        String id = restore(f[1]);
        String customer = restore(f[2]);
        String phone = restore(f[3]);
        String room = restore(f[4]);
        String category = restore(f[5]);
        LocalDate in = LocalDate.parse(f[6]);
        LocalDate out = LocalDate.parse(f[7]);
        double total = Double.parseDouble(f[8]);
        double advance = Double.parseDouble(f[9]);
        double extra = Double.parseDouble(f[10]);
        String status = restore(f[11]);

        if (id.isEmpty() || customer.isEmpty() || phone.isEmpty()
                || !out.isAfter(in)
                || !Double.isFinite(total) || total <= 0
                || !Double.isFinite(advance) || advance < 0
                || !Double.isFinite(extra) || extra < 0
                || advance + extra > total + 0.001
                || !isKnownRoom(room, category)
                || !(status.equals("RESERVED") || status.equals("CHECKED IN")
                || status.equals("CHECKED OUT") || status.equals("CANCELLED"))) {
            throw new IOException("Booking data is invalid.");
        }

        return new Booking(id, customer, phone, room, category,
                in, out, total, advance, extra, status);
    }

    private static boolean isKnownRoom(String room, String category) {
        for (int i = 0; i < CATEGORIES.length; i++) {
            if (CATEGORIES[i].equals(category)) {
                for (String knownRoom : ROOMS[i]) {
                    if (knownRoom.equals(room)) return true;
                }
            }
        }
        return false;
    }

    private static String roomStatus(String room, LocalDate day) {
        for (Booking b : bookings) {
            if (b.room.equals(room)
                    && (b.status.equals("RESERVED") || b.status.equals("CHECKED IN"))
                    && !day.isBefore(b.checkIn) && day.isBefore(b.checkOut)) {
                return b.status.equals("CHECKED IN") ? "OCCUPIED" : "RESERVED";
            }
        }
        return "AVAILABLE";
    }

    private static String nextBooking(String room, LocalDate today) {
        LocalDate nextDate = null;
        for (Booking b : bookings) {
            if (b.room.equals(room)
                    && (b.status.equals("RESERVED") || b.status.equals("CHECKED IN"))
                    && !b.checkIn.isBefore(today)
                    && (nextDate == null || b.checkIn.isBefore(nextDate))) {
                nextDate = b.checkIn;
            }
        }
        return nextDate == null ? "-" : DATE_FORMAT.format(nextDate);
    }

    private static void saveData() throws IOException {
        boolean newFile = !Files.exists(DATA_FILE) || Files.size(DATA_FILE) == 0;

        try (BufferedWriter writer = Files.newBufferedWriter(
                DATA_FILE, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {

            if (newFile) {
                writer.write("HOTEL RESERVATION SYSTEM - CUSTOMER BOOKINGS AND ROOM STATUS");
                writer.newLine();
            }

            writer.write("BEGIN|" + bookings.size());
            writer.newLine();

            for (Booking b : bookings) {
                writer.write(bookingLine(b));
                writer.newLine();
            }

            writer.write("ROOM_AVAILABILITY|" + LocalDate.now());
            writer.newLine();

            for (int i = 0; i < ROOMS.length; i++) {
                for (String room : ROOMS[i]) {
                    writer.write("ROOM|" + room + "|" + CATEGORIES[i] + "|"
                            + roomStatus(room, LocalDate.now()) + "|"
                            + nextBooking(room, LocalDate.now()));
                    writer.newLine();
                }
            }

            writer.write("END|" + bookings.size());
            writer.newLine();
            writer.flush();
        }
    }

    private static void loadData() {
        if (!Files.exists(DATA_FILE)) {
            bookings = new ArrayList<>();
            try {
                saveData();
                System.out.println("Created hotel_reservations.txt.");
            } catch (IOException e) {
                System.out.println("Cannot create TXT file: " + e.getMessage());
            }
            return;
        }

        ArrayList<Booking> latestComplete = null;
        ArrayList<Booking> current = null;
        int expected = -1;
        boolean invalid = false;
        boolean roomSectionFound = false;

        try (BufferedReader reader = Files.newBufferedReader(DATA_FILE, StandardCharsets.UTF_8)) {
            String line;

            while ((line = reader.readLine()) != null) {
                if (line.startsWith("BEGIN|")) {
                    try {
                        expected = Integer.parseInt(line.substring(6));
                        if (expected < 0) throw new NumberFormatException();
                        current = new ArrayList<>();
                        invalid = false;
                        roomSectionFound = false;
                    } catch (NumberFormatException e) {
                        current = null;
                        expected = -1;
                        invalid = true;
                    }
                } else if (line.startsWith("BOOKING|")) {
                    if (current != null && !invalid && !roomSectionFound) {
                        try {
                            current.add(parseBooking(line));
                        } catch (Exception e) {
                            invalid = true;
                        }
                    }
                } else if (line.startsWith("ROOM_AVAILABILITY|")) {
                    roomSectionFound = true;
                } else if (line.startsWith("END|")) {
                    if (current != null && !invalid && roomSectionFound) {
                        try {
                            int endCount = Integer.parseInt(line.substring(4));
                            if (endCount == expected && current.size() == expected) {
                                latestComplete = current;
                            }
                        } catch (NumberFormatException ignored) {
                            // Ignore incomplete snapshot.
                        }
                    }
                    current = null;
                    expected = -1;
                    invalid = false;
                }
            }
        } catch (IOException e) {
            System.out.println("Error reading TXT file: " + e.getMessage());
        }

        bookings = latestComplete == null ? new ArrayList<>() : latestComplete;
        System.out.println("Loaded " + bookings.size()
                + " customer reservation(s) from hotel_reservations.txt.");
    }

    private static boolean saveOrUndo(String operation, Runnable undo) {
        try {
            saveData();
            System.out.println(operation + " saved successfully in hotel_reservations.txt.");
            return true;
        } catch (IOException e) {
            undo.run();
            System.out.println("File I/O error: " + e.getMessage());
            System.out.println("The operation was rolled back because saving failed.");
            return false;
        }
    }

    // ---------------- ROOM SEARCH ----------------

    private static void showCategories() {
        System.out.println("\nROOM CATEGORIES");
        System.out.printf("%-5s %-15s %18s%n", "No.", "Category", "Price Per Night");
        System.out.println("------------------------------------------");
        for (int i = 0; i < CATEGORIES.length; i++) {
            System.out.printf("%-5d %-15s Rs. %,14.2f%n",
                    i + 1, CATEGORIES[i], PRICES[i]);
        }
    }

    private static boolean isAvailable(String room, LocalDate in, LocalDate out) {
        for (Booking b : bookings) {
            if (b.room.equals(room)
                    && (b.status.equals("RESERVED") || b.status.equals("CHECKED IN"))
                    && in.isBefore(b.checkOut) && out.isAfter(b.checkIn)) {
                return false;
            }
        }
        return true;
    }

    private static void searchAndBook() {
        System.out.println("\nSEARCH AND BOOK ROOM");
        showCategories();

        int categoryIndex = readInt("Select category: ", 1, 3) - 1;
        LocalDate in = readDate("Check-in date (DD-MM-YYYY): ", LocalDate.now());
        LocalDate out = readDate("Check-out date (DD-MM-YYYY): ", in.plusDays(1));

        ArrayList<String> freeRooms = new ArrayList<>();
        for (String room : ROOMS[categoryIndex]) {
            if (isAvailable(room, in, out)) freeRooms.add(room);
        }

        if (freeRooms.isEmpty()) {
            System.out.println("No rooms are available for these dates.");
            return;
        }

        System.out.println("\nAVAILABLE ROOMS");
        for (int i = 0; i < freeRooms.size(); i++) {
            System.out.println((i + 1) + ". Room " + freeRooms.get(i));
        }

        String room = freeRooms.get(readInt("Choose room: ", 1, freeRooms.size()) - 1);
        String customer = readText("Customer name: ");
        String phone = readPhone();

        long nights = ChronoUnit.DAYS.between(in, out);
        double total = nights * PRICES[categoryIndex];

        System.out.printf("%nNumber of nights: %d%nTotal amount: Rs. %,.2f%n", nights, total);
        double advance = readMoney("Advance payment (0 if not paid): ", total);

        if (!confirm("Confirm reservation")) {
            System.out.println("Reservation was not created.");
            return;
        }

        String id = "HTL" + UUID.randomUUID().toString()
                .substring(0, 8).toUpperCase();

        Booking b = new Booking(id, customer, phone, room,
                CATEGORIES[categoryIndex], in, out, total, advance, 0, "RESERVED");

        bookings.add(b);
        if (saveOrUndo("Reservation", () -> bookings.remove(b))) {
            System.out.println("\nRESERVATION CONFIRMED");
            printBooking(b);
            printRoomAvailability(in);
        }
    }

    // ---------------- PAYMENTS ----------------

    private static void managePayment() {
        Booking b = findBooking(readText("Enter booking ID: "));
        if (b == null) {
            System.out.println("Booking not found.");
            return;
        }
        if (b.status.equals("CANCELLED") || b.status.equals("CHECKED OUT")) {
            System.out.println("Payment cannot be added to this booking.");
            return;
        }

        printPaymentTable(b);
        if (b.remaining() <= 0.001) {
            System.out.println("This booking is fully paid.");
            return;
        }

        double amount = readMoney("Enter additional payment: ", b.remaining());
        if (amount == 0) {
            System.out.println("No payment was added.");
            return;
        }

        double oldExtra = b.extra;
        b.extra += amount;
        if (saveOrUndo("Payment", () -> b.extra = oldExtra)) printPaymentTable(b);
    }

    // ---------------- CHECK-IN AND CHECK-OUT ----------------

    private static void manageStay() {
        Booking b = findBooking(readText("Enter booking ID: "));
        if (b == null) {
            System.out.println("Booking not found.");
            return;
        }

        printBooking(b);
        if (b.status.equals("CANCELLED") || b.status.equals("CHECKED OUT")) {
            System.out.println("This booking is not active.");
            return;
        }

        System.out.println("1. Check-in");
        System.out.println("2. Check-out");
        int choice = readInt("Choose option: ", 1, 2);
        String oldStatus = b.status;

        if (choice == 1) {
            LocalDate today = LocalDate.now();
            if (!oldStatus.equals("RESERVED")) {
                System.out.println("Guest is already checked in.");
                return;
            }
            if (today.isBefore(b.checkIn) || !today.isBefore(b.checkOut)) {
                System.out.println("Check-in is allowed only during the reserved dates.");
                return;
            }
            b.status = "CHECKED IN";
        } else {
            if (!oldStatus.equals("CHECKED IN")) {
                System.out.println("Guest must check in before checkout.");
                return;
            }
            if (b.remaining() > 0.001) {
                System.out.printf("Please collect Rs. %,.2f before checkout.%n", b.remaining());
                return;
            }
            b.status = "CHECKED OUT";
        }

        if (saveOrUndo("Stay status", () -> b.status = oldStatus)) {
            System.out.println("Updated status: " + b.status);
        }
    }

    // ---------------- CANCELLATION ----------------

    private static void cancelReservation() {
        Booking b = findBooking(readText("Enter booking ID: "));
        if (b == null) {
            System.out.println("Booking not found.");
            return;
        }
        if (b.status.equals("CANCELLED")) {
            System.out.println("This reservation is already cancelled.");
            return;
        }
        if (b.status.equals("CHECKED IN") || b.status.equals("CHECKED OUT")) {
            System.out.println("Checked-in or completed reservations cannot be cancelled.");
            return;
        }

        printBooking(b);
        if (!confirm("Are you sure you want to cancel")) {
            System.out.println("Cancellation stopped.");
            return;
        }

        String oldStatus = b.status;
        b.status = "CANCELLED";

        if (saveOrUndo("Cancellation", () -> b.status = oldStatus)) {
            System.out.println("Reservation cancelled successfully.");
            if (b.paid() > 0) {
                System.out.printf("Amount received: Rs. %,.2f%n", b.paid());
                System.out.println("Any refund must be processed separately.");
            }
        }
    }

    // ---------------- REPORTS ----------------

    private static Booking findBooking(String id) {
        for (Booking b : bookings) {
            if (b.id.equalsIgnoreCase(id)) return b;
        }
        return null;
    }

    private static void printBooking(Booking b) {
        System.out.println("\nRESERVATION DETAILS");
        System.out.println("------------------------------------------------");
        System.out.printf("%-22s : %s%n", "Booking ID", b.id);
        System.out.printf("%-22s : %s%n", "Customer", b.customer);
        System.out.printf("%-22s : %s%n", "Phone", b.phone);
        System.out.printf("%-22s : %s%n", "Room", b.room);
        System.out.printf("%-22s : %s%n", "Category", b.category);
        System.out.printf("%-22s : %s%n", "Check-in", DATE_FORMAT.format(b.checkIn));
        System.out.printf("%-22s : %s%n", "Check-out", DATE_FORMAT.format(b.checkOut));
        System.out.printf("%-22s : %d%n", "Nights",
                ChronoUnit.DAYS.between(b.checkIn, b.checkOut));
        System.out.printf("%-22s : Rs. %,.2f%n", "Total", b.total);
        System.out.printf("%-22s : Rs. %,.2f%n", "Advance paid", b.advance);
        System.out.printf("%-22s : Rs. %,.2f%n", "Additional paid", b.extra);
        System.out.printf("%-22s : Rs. %,.2f%n", "Remaining", b.remaining());
        System.out.printf("%-22s : %s%n", "Payment status", b.paymentStatus());
        System.out.printf("%-22s : %s%n", "Reservation status", b.status);
        System.out.println("------------------------------------------------");
    }

    private static void printPaymentTable(Booking b) {
        System.out.println("\nPAYMENT DETAILS");
        System.out.printf("%-24s %18s%n", "Description", "Amount (Rs.)");
        System.out.println("-------------------------------------------");
        System.out.printf("%-24s %,18.2f%n", "Total charges", b.total);
        System.out.printf("%-24s %,18.2f%n", "Advance payment", b.advance);
        System.out.printf("%-24s %,18.2f%n", "Additional payment", b.extra);
        System.out.printf("%-24s %,18.2f%n", "Total paid", b.paid());
        System.out.printf("%-24s %,18.2f%n", "Remaining balance", b.remaining());
        System.out.println("Payment status: " + b.paymentStatus());
    }

    private static void viewOneReservation() {
        Booking b = findBooking(readText("Enter booking ID: "));
        if (b == null) System.out.println("Booking not found.");
        else printBooking(b);
    }

    private static void allReservationsReport() {
        System.out.println("\nALL CUSTOMER RESERVATIONS");
        if (bookings.isEmpty()) {
            System.out.println("No reservations found.");
            return;
        }

        System.out.printf("%-13s %-14s %-7s %-10s %11s %11s %11s %-13s%n",
                "Booking ID", "Customer", "Room", "Category",
                "Total", "Paid", "Remaining", "Status");
        System.out.println("-----------------------------------------------------------------------------------------------");

        int reserved = 0, checkedIn = 0, checkedOut = 0, cancelled = 0;
        double total = 0, paid = 0, balance = 0;

        for (Booking b : bookings) {
            System.out.printf("%-13s %-14.14s %-7s %-10s %11.2f %11.2f %11.2f %-13s%n",
                    b.id, b.customer, b.room, b.category, b.total,
                    b.paid(), b.remaining(), b.status);

            if (b.status.equals("RESERVED")) reserved++;
            else if (b.status.equals("CHECKED IN")) checkedIn++;
            else if (b.status.equals("CHECKED OUT")) checkedOut++;
            else if (b.status.equals("CANCELLED")) cancelled++;

            if (!b.status.equals("CANCELLED")) {
                total += b.total;
                paid += b.paid();
                balance += b.remaining();
            }
        }

        System.out.println("-----------------------------------------------------------------------------------------------");
        System.out.println("Total reservations: " + bookings.size());
        System.out.println("Reserved: " + reserved + " | Checked in: " + checkedIn
                + " | Checked out: " + checkedOut + " | Cancelled: " + cancelled);
        System.out.printf("Booking value: Rs. %,.2f | Received: Rs. %,.2f | Balance: Rs. %,.2f%n",
                total, paid, balance);
    }

    private static void printRoomAvailability(LocalDate day) {
        System.out.println("\nROOM AVAILABILITY FOR " + DATE_FORMAT.format(day));
        System.out.printf("%-10s %-15s %-15s %-18s%n",
                "Room", "Category", "Status", "Next Booking");
        System.out.println("----------------------------------------------------------");

        for (int i = 0; i < ROOMS.length; i++) {
            for (String room : ROOMS[i]) {
                System.out.printf("%-10s %-15s %-15s %-18s%n",
                        room, CATEGORIES[i], roomStatus(room, day),
                        nextBooking(room, day));
            }
        }
    }

    private static void roomAvailabilityMenu() {
        LocalDate day = readDate("Check availability for date (DD-MM-YYYY): ", LocalDate.now());
        printRoomAvailability(day);
    }

    private static void allReports() {
        allReservationsReport();
        printRoomAvailability(LocalDate.now());
    }

    // ---------------- MAIN MENU ----------------

    private static void showMenu() {
        System.out.println("\n========== HOTEL RESERVATION SYSTEM ==========");
        System.out.println("1. View Room Categories");
        System.out.println("2. Search and Book Room");
        System.out.println("3. Payment Management");
        System.out.println("4. Check-in / Check-out");
        System.out.println("5. Cancel Reservation");
        System.out.println("6. View One Reservation");
        System.out.println("7. All Reservations and Room Report");
        System.out.println("8. Room Availability for a Date");
        System.out.println("9. Exit");
        System.out.println("==============================================");
    }

    public static void main(String[] args) {
        loadData();

        while (true) {
            try {
                showMenu();
                int choice = readInt("Enter your choice: ", 1, 9);

                switch (choice) {
                    case 1:
                        showCategories();
                        break;
                    case 2:
                        searchAndBook();
                        break;
                    case 3:
                        managePayment();
                        break;
                    case 4:
                        manageStay();
                        break;
                    case 5:
                        cancelReservation();
                        break;
                    case 6:
                        viewOneReservation();
                        break;
                    case 7:
                        allReports();
                        break;
                    case 8:
                        roomAvailabilityMenu();
                        break;
                    case 9:
                        System.out.println("All successful changes were saved in hotel_reservations.txt.");
                        System.out.println("Thank you for using the Hotel Reservation System.");
                        return;
                    default:
                        System.out.println("Invalid option.");
                }
            } catch (NoSuchElementException e) {
                System.out.println("\\nInput was closed. All previously saved records remain in the TXT file.");
                return;
            } catch (Exception e) {
                System.out.println("\\nAn error occurred while performing this operation: "
                        + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
                System.out.println("The program is returning to the main menu.");
            }
        }
    }
}
