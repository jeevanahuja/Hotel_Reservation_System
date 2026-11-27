# Hotel Reservation System

A Java-based Hotel Reservation System developed as part of the **CodeAlpha Internship**.

## Project Overview

The Hotel Reservation System is a console-based application that helps manage hotel rooms and customer reservations. It allows users to book rooms, manage payments, check in and check out, and view reservation details.

## Features

- **Room Categories:** Standard, Deluxe, and Suite.
- **Room Availability:** Check available rooms.
- **Make Reservations:** Create new room bookings.
- **Cancel Reservations:** Cancel existing bookings.
- **Payment Management:** Handle advance payments, additional payments, and remaining balances.
- **Check-In and Check-Out:** Manage guest check-in and check-out.
- **Reservation Search:** Find bookings and view their details.
- **Reports:** Display reservation and payment information.
- **File Handling:** Save reservation data in a text file so records remain available after restarting the application.

## Technologies Used

- Java
- Object-Oriented Programming (OOP)
- File Handling
- Exception Handling
- Java Collections

## Project Structure

```text
HotelReservationSystem/
│
├── HotelReservationSystem.java
├── hotel_reservations.txt
└── README.md
```

**Note:** The `hotel_reservations.txt` file is created by the application when reservation data is saved.

## How to Run

1. Clone or download this repository.
2. Open the project in IntelliJ IDEA, Eclipse, or VS Code.
3. Make sure Java is installed.
4. Compile the Java file:

```bash
javac HotelReservationSystem.java
```

5. Run the application:

```bash
java HotelReservationSystem
```

## Data Storage

The application uses file handling to store reservation records in `hotel_reservations.txt`. Successful data changes are saved so that records can be loaded again when the application starts.

## Internship Task

**Program:** CodeAlpha Java Programming Internship

**Project:** Hotel Reservation System
