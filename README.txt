CINESEAT MOVIE TICKET BOOKING

Files (keep all three in the same folder):
- MovieServer.java
- login.html
- signup.html
- index.html

Requirements: JDK 11 or newer.

Run in PowerShell from this folder:
  javac MovieServer.java
  java MovieServer

Then open:
  http://localhost:8082

Demo login:
  Username: admin
  Password: movie123

Movies:
- Movie 1: Regular ticket, Rs. 200
- Movie 2: IMAX ticket, Rs. 450

Seat layout: 8 rows (A-H) x 10 columns (1-10) = 80 seats per movie.
User accounts, bookings, and login sessions are stored in memory and reset when the server restarts. New users can select “Create an account” on the login page.
This is a classroom demonstration login, not production-grade authentication.
Change DEMO_USER and DEMO_PASSWORD in MovieServer.java if desired.
