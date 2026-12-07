import java.util.Scanner;

class Show {
    static final int ROWS = 5, COLS = 8, PRICE = 150;
    String movie;
    private boolean[][] booked = new boolean[ROWS][COLS];

    Show(String movie) {
        this.movie = movie;
    }

    void printSeats() {
        System.out.println("\n" + movie + "  (O = free, X = booked)");
        System.out.print("  ");
        for (int c = 1; c <= COLS; c++) System.out.print(c + " ");
        System.out.println();
        for (int r = 0; r < ROWS; r++) {
            System.out.print((char) ('A' + r) + " ");
            for (int c = 0; c < COLS; c++) System.out.print(booked[r][c] ? "X " : "O ");
            System.out.println();
        }
    }

    // Returns false if the seat is already in the requested state
    boolean setSeat(int row, int col, boolean book) {
        if (booked[row][col] == book) return false;
        booked[row][col] = book;
        return true;
    }

    int collection() {
        int total = 0;
        for (boolean[] row : booked)
            for (boolean seat : row)
                if (seat) total += PRICE;
        return total;
    }
}

public class MovieTicketBooking {
    static Scanner sc = new Scanner(System.in);

    public static void main(String[] args) {
        Show[] shows = {new Show("Movie 1"), new Show("Movie 2"), new Show("Movie 3")};

        while (true) {
            System.out.println("\n1. View seats  2. Book  3. Cancel  4. Total collection  5. Exit");
            int choice = readInt("Choice: ", 1, 5);
            if (choice == 5) break;

            if (choice == 4) {
                for (Show s : shows) System.out.println(s.movie + ": Rs. " + s.collection());
                continue;
            }

            for (int i = 0; i < shows.length; i++) System.out.println((i + 1) + ". " + shows[i].movie);
            Show show = shows[readInt("Select movie: ", 1, shows.length) - 1];
            show.printSeats();
            if (choice == 1) continue;

            int row = readRow();
            int col = readInt("Seat number: ", 1, Show.COLS) - 1;
            boolean book = (choice == 2);

            if (!show.setSeat(row, col, book))
                System.out.println(book ? "Seat already booked." : "Seat is not booked.");
            else
                System.out.println(book ? "Booked! Pay Rs. " + Show.PRICE : "Booking cancelled.");
        }
    }

    static int readInt(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            try {
                int value = Integer.parseInt(sc.nextLine().trim());
                if (value >= min && value <= max) return value;
            } catch (NumberFormatException e) {
                // fall through to the message below
            }
            System.out.println("Enter a number from " + min + " to " + max + ".");
        }
    }

    static int readRow() {
        while (true) {
            System.out.print("Row (A-E): ");
            String input = sc.nextLine().trim().toUpperCase();
            if (input.length() == 1 && input.charAt(0) >= 'A' && input.charAt(0) < 'A' + Show.ROWS)
                return input.charAt(0) - 'A';
            System.out.println("Invalid row.");
        }
    }
}