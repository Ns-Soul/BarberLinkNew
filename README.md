# BarberLink

BarberLink is an Android app for booking a barbershop appointment. Customers secure their booking with a 50% deposit paid through an M-Pesa-style prompt. The shop administrator sees the day's appointments and manages them from the same app.

The project was built for **IST 4900 A – Information Systems Project**, United States International University – Africa, Fall 2026.

---

## Features

### Customer
- Register, sign in and reset a password (email and password)
- Browse a gallery of 10 haircut styles, each priced from KSh 1,000
- Add grooming rituals (head wash, massage, beard sculpt, manicure, pedicure)
- Add a lounge drink after confirming you are 18 or older
- Pick a date (today plus the next 13 days) and a free time between 08:00 and 18:00
- See the total, the hours needed, the 50% deposit and the balance before paying
- Pay the deposit through a simulated M-Pesa prompt with a 4-digit PIN
- Get a receipt with a payment reference
- View upcoming and past bookings, and cancel an upcoming one (the deposit is non-refundable)

### Administrator
- See a day-by-day schedule (7 days back, today and 6 days ahead)
- See the number of bookings and total deposits for each day
- See each customer's style, extras, deposit, balance and phone number
- Mark a visit as complete
- Cancel a booking: its time is released and a refund is flagged

### Booking safety
Every booking is saved in a single **Cloud Firestore transaction**. The transaction checks the day's booked hours and saves the booking in one step, so two customers can never book the same hour.

---

## Tech stack

| Area | Tool |
|---|---|
| Language | Java 11, XML layouts |
| IDE / build | Android Studio, Gradle 9.8.2, Android Gradle Plugin 9.4.1 |
| UI | AndroidX AppCompat, Material Components 1.14.0, ConstraintLayout |
| Authentication | Firebase Authentication (Email/Password) |
| Database | Cloud Firestore with Security Rules |
| Firebase BoM | 34.17.0 |
| Min / target SDK | 24 (Android 7.0) / 37 |

---

## Project structure

```
app/src/main/java/com/example/barberlinknew/
  AuthActivity.java            Sign-in, registration, password reset, role routing
  CustomerHomeActivity.java    Haircut gallery
  StyleAdapter.java            Gallery list adapter
  EnhanceActivity.java         Rituals and drinks (18+ check)
  BookingActivity.java         Date, time, deposit, M-Pesa prompt, booking transaction
  ConfirmationActivity.java    Receipt
  MyBookingsActivity.java      Customer bookings and cancellation
  AdminDashboardActivity.java  Admin schedule, complete and cancel
  HaircutStyle.java            Style catalogue, KSh 1,000 minimum price, deposit
  Extras.java                  Rituals and drinks with prices and durations
app/src/main/res/              Layouts, colours, themes and style photographs
```

### Firestore collections

| Collection | Holds |
|---|---|
| `users/{uid}` | name, phone, email, role (`customer` or `admin`) |
| `bookings/{id}` | customer, style, extras, date, hours, total, deposit, balance, payment reference, status |
| `availability/{yyyy-MM-dd}` | the list of hours already booked on that date |

---

## Getting started

### Requirements
- Android Studio (current release)
- An Android phone with Android 7.0+ and USB debugging on, or an emulator
- Internet connection

### Run the app
1. Clone the repository:
   ```
   git clone https://github.com/Ns-Soul/BarberLinkNew.git
   ```
2. Open the folder in Android Studio and let Gradle sync.
3. Connect a phone or start an emulator, then press **Run**.

### Use your own Firebase project (optional)
1. Create a project in the [Firebase console](https://console.firebase.google.com) and add an Android app with the package name `com.example.barberlinknew`.
2. Download `google-services.json` and place it in the `app/` folder.
3. Enable **Authentication › Sign-in method › Email/Password**.
4. Create a **Firestore Database** and publish Security Rules for the `users`, `bookings` and `availability` collections.
5. Create the composite index the admin schedule needs. In **Firestore › Indexes › Manual**, choose **Create index** and enter:
    - Collection: `bookings`
    - Fields: `date` Ascending, `startHour` Ascending
    - Query scope: Collection

### Create an administrator
The app never creates administrators itself.
1. Register a normal account in the app.
2. In the Firebase console, open **Firestore › users** and find that account's document.
3. Change the `role` field from `customer` to `admin`.
4. Sign out and sign in again. The admin schedule opens.

---

## Business rules

| Rule | Value |
|---|---|
| Lowest haircut price | KSh 1,000 |
| Deposit | 50% of the total; the balance is paid at the shop |
| Opening hours | 08:00 – 18:00; every visit must end by 18:00 |
| Visit length | 60 minutes plus ritual minutes, booked in whole hours |
| Booking window | Today and the next 13 days |

---

## Limitations

- **M-Pesa payment is simulated.** No money moves. Live payment will use Safaricom's Daraja STK Push through a secure server.
- **Slots are whole hours.** Adding any ritual reserves a second hour. Half-hour slots are planned.
- **The catalogue is set in code.** Changing styles or prices needs an app update.
- **There are no booking reminders or push notifications yet.**

---

## Author

**Gachomo Paul Travis**
BSc Information Systems and Technology, USIU-Africa
GitHub: [Ns-Soul](https://github.com/Ns-Soul)

Course: IST 4900 A – Information Systems Project, Fall 2026
Instructor: Dr. Justus Nyamweya Nyagwencha