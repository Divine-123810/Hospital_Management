# Hospital Management System

This is the backend of a hospital: a REST API that lets patients, doctors, nurses, receptionists and administrators work together, each with exactly the access their job needs.

A patient can sign up (or log in with Google), book an appointment and later read their own medical history. A receptionist registers walk-in patients and keeps the doctors' calendars in order. A doctor sees their own patients, writes consultations, diagnoses and prescriptions. A nurse records vital signs for the patients of their department. The administrator runs the whole thing: staff accounts, roles, departments, reports and the audit trail.

It is built with Spring Boot 4, Spring Security, JWT, Google OAuth2, PostgreSQL and Flyway, and every endpoint is documented in Swagger.

---

## Getting it running

**What you need:** JDK 21 or newer (the JDK 27 that comes with IntelliJ works), PostgreSQL, and IntelliJ IDEA or Maven.

**1. Create the database.** Open pgAdmin and run:

```sql
CREATE DATABASE hospital_management;
```

You don't create any tables yourself. When the application starts, Flyway builds all of them from the scripts in `src/main/resources/db/migration`.

**2. Check the settings.** Open `src/main/resources/application.properties`. The database URL, user and password are at the top. Every value can also be set as an environment variable (in IntelliJ: *Run > Edit Configurations > Environment variables*). That's the better place for passwords and secrets:

- `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`: your PostgreSQL connection
- `JWT_SECRET`: the key that signs login tokens, at least 32 characters
- `ADMIN_EMAIL`, `ADMIN_PASSWORD`: the first administrator, created automatically on the first start (default `admin@hospital.local` / `Admin@12345`)
- `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`: only needed for "Login with Google"
- `PASSWORD_RESET_EXPOSE_TOKEN`: leave `true` while developing, set it to `false` before anyone else uses the system (see *Forgot password* below)

**3. Open it in IntelliJ.** Open the folder, let Maven download everything, then make sure *Settings > Build > Compiler > Annotation Processors > Enable annotation processing* is ticked. Lombok and MapStruct need it. Run **Maven > clean** once and then **Build > Rebuild Project**.

**4. Start it.** Run `HealthCareManagementApplication`. When the log says *Started HealthCareManagementApplication*, open:

> http://localhost:8080/swagger-ui.html

---

## Your first five minutes in Swagger

1. Open **POST /api/auth/login** and log in as `admin@hospital.local` / `Admin@12345`.
2. Copy the `accessToken` from the answer, click **Authorize** at the top right, paste it and confirm. Swagger now sends it with every request, even after a page reload.
3. Create a department, register a doctor (**POST /api/doctors**), give the doctor working hours (**PUT /api/doctors/{id}/availability**), and create a receptionist and a nurse (**POST /api/users/staff**).
4. Log in as the receptionist, register a patient, and book an appointment inside the doctor's working hours.
5. Log in as different people and try things. Every endpoint in Swagger says who may call it, and lists every status code it can answer with and what that code means for that endpoint.

If you prefer Postman, import `docs/postman/Hospital-Management.postman_collection.json` and run the folders from top to bottom. It saves the tokens and ids for you as it goes.

---

## Who can do what

**Administrators** manage the people and the structure of the hospital. They create staff accounts, activate and deactivate them, change staff roles, unlock locked accounts, manage departments, register doctors, read every record, see the reports and search the audit trail.

**Receptionists** run the front desk. They register patients (each one gets a hospital number like `PAT-2026-000001`), search patients by that number, and book, approve, move and cancel appointments for anyone. They see patients' contact details, but never their medical records.

**Doctors** work with *their* patients: anyone who has them as primary doctor, or who has (or had) an appointment with them. They manage their own calendar and working hours, approve requests for themselves, record consultations with diagnoses and prescriptions, and see their own statistics.

**Nurses** work with the patients of *their department*: the patients whose doctor belongs to the same department. They read those patients' records and record or correct observations such as blood pressure or temperature.

**Patients** see only themselves. They manage their profile, request, move or cancel their own appointments, join a doctor's waiting list, read their own medical history, and can even see who looked at their record.

The important part is that this is checked **for every single record**, not only for the type of user. A patient who changes `/api/patients/5` into `/api/patients/6` in the address bar simply gets *403 Forbidden*. The same goes for a doctor trying to open a patient who isn't theirs, and for search results, which only ever contain what you are allowed to see.

---

## How logging in works

**Email and password.** You log in and get two tokens. The *access token* goes with every request and is valid for one hour. The *refresh token* lasts two weeks and is used for one thing only: getting a fresh pair of tokens from **POST /api/auth/refresh** when the hour is up, so nobody has to type their password again.

Each refresh token works exactly once. If an old one ever shows up again, the system assumes someone copied it and ends every session of that account, to be safe.

**Login with Google.** Open `http://localhost:8080/oauth2/authorization/google` in a browser (Google pages can't run inside Swagger). After you pick your Google account, the page shows the same two tokens as a normal login. Someone who has never been here before automatically becomes a patient. If an account with the same Google-verified email already exists, Google is simply linked to it, and the person keeps their role.

To make Google login work, create an OAuth client in the [Google Cloud Console](https://console.cloud.google.com/) (*APIs & Services > Credentials > OAuth client ID > Web application*), add `http://localhost:8080/login/oauth2/code/google` as the redirect address, and put the client id and secret in the settings.

**Logging out.** **POST /api/auth/logout** ends the current session immediately, so the token stops working the same second. **POST /api/auth/logout-all** ends the sessions on every device. Changing your password does that too: your other devices are logged out and you get fresh tokens.

**Too many wrong passwords.** After five wrong passwords in a row the account is locked for 15 minutes. Even the right password is refused during that time. An administrator can unlock it earlier.

**Forgot password.** **POST /api/auth/password-reset/request** creates a one-time code valid for 30 minutes. It gives the same answer whether or not the email exists, so nobody can use it to find out who has an account. A real hospital would email the code. This project has no mail server, so the code is written to the application log and, while `PASSWORD_RESET_EXPOSE_TOKEN` is `true`, also returned in the answer so you can test it. With the code, **POST /api/auth/password-reset/confirm** sets the new password, unlocks the account and ends all old sessions.

**Deactivated accounts** can't log in, and any token they still hold stops working at once.

---

## Appointments

A doctor can only be booked inside their weekly working hours, in 30-minute slots that start on the hour or half hour. The system makes sure neither the doctor nor the patient is ever double-booked. Even when two receptionists click "book" on the same slot at the same moment, only one of them gets it.

When a **patient** asks for an appointment, it waits as *REQUESTED* until a receptionist, an administrator or the doctor approves it. When **staff** book it, it is *APPROVED* straight away. From there it can be *REJECTED*, *CANCELLED*, moved to another time, or finished: it becomes *COMPLETED* when the doctor records the consultation, or *NO_SHOW* if the patient never came. A patient who moves their own appointment has to wait for approval again. Once an appointment is finished, cancelled or rejected, it can't change any more.

A few things happen on their own every 15 minutes (an administrator can also trigger them with **POST /api/automation/run**):
- Approved appointments that nobody showed up for are marked *NO_SHOW*.
- Requests that nobody approved before their time are cancelled.
- Old, expired tokens are cleaned up.

The front desk can also pull a **reminder list** of tomorrow's appointments, with phone numbers and emails, from **GET /api/appointments/reminders**.

### The waiting list

When a doctor is fully booked, a patient can join their waiting list, either for any day or for one particular day. As soon as an appointment of that doctor is cancelled, rejected or moved, the free slot is offered to the first patient in line who wants that day and is free at that time.

That patient has two hours to accept (or less, if the appointment is sooner). Accepting books the appointment immediately. Declining, or not answering, passes the slot on to the next patient, and nobody loses their place in the line.

---

## Medical records

Only doctors write medical records. When a doctor records a consultation, they can add diagnoses (with an optional ICD-10 code such as `I10`) and prescriptions in the same step. Everything is saved together, and the appointment becomes *COMPLETED*. If anything in it is wrong, nothing is saved at all, so a half-written record can't exist.

Doctors can also keep **private notes**. Other doctors and administrators can read them, but patients and nurses never see them.

Nothing medical is ever deleted. A diagnosis is marked *resolved* and a prescription *discontinued*. When a nurse corrects a blood pressure that was typed wrong, the correction is saved as a new value and the old one stays in the history, marked as replaced.

---

## The audit trail

Every change made through the API, every time someone opens a patient's data, and every refused attempt is written down: who did it, when, from which IP address, and what the answer was. Logins, failed logins, lock-outs, logouts and password resets are recorded too.

Administrators search all of it with **GET /api/audit-logs**. Patients can see who looked at their own record with **GET /api/patients/{id}/access-log**.

---

## Reports

Administrators get a dashboard for any period (**GET /api/reports/summary**):
- the number of patients, new patients and active doctors
- appointments broken down by status
- the no-show and cancellation rates
- the number of consultations

There is also a day-by-day view of appointments, ready to draw a chart from, and a list of the busiest departments. Each doctor has a personal dashboard with their own numbers and their five most frequent diagnoses.

By default a report covers the last 30 days. You can pick any period of up to a year with `from` and `to`.

---

## When something goes wrong

Every error comes back in the same shape: the time, the status code, a short explanation and the path that was called. Validation errors also list every field that was wrong and why. In Swagger, each endpoint lists the codes it can return with an explanation for that endpoint. In short:

- **400** means the request itself is wrong (missing field, bad format).
- **401** means you are not logged in, or your token is no good any more.
- **403** means you are logged in but this isn't yours to see or do.
- **404** means the thing you asked for doesn't exist.
- **409** means a clash: a duplicate, or a time slot that is already taken.
- **422** means the request is fine, but it breaks a hospital rule (outside working hours, an appointment that is already finished, and so on).

---

## Running the tests

```bash
mvn verify
```

The tests don't need PostgreSQL: they use an in-memory database built from the very same Flyway scripts. There are two kinds:
- **Unit tests** check the business rules one at a time: booking slots and conflicts, appointment statuses, roles and the last-admin rule, patient numbers, Google account linking, lock-outs and the report percentages.
- **Integration tests** play a whole day in the hospital through the real API with real tokens: setting everything up, booking, approving, the consultation, who can see what, refresh tokens and logout, lock-outs, password reset, the audit trail, the waiting list, the automation and the reports.

---

## A few things worth knowing

- **Don't edit a database migration once it has run**, not even to fix a comment. Flyway remembers a checksum of every script and refuses to start if one changed. To change the database, add a new file such as `V7__add_something.sql`. (That's also why the SQL files still have their comments while the Java code has none.)
- Hibernate is set to `validate`. It never changes your tables, it only checks that the code and the database agree, and stops with a clear message if they don't.
- Every table numbers its own rows automatically, so new records always get an id.
- Before sharing the project, take your database password out of `application.properties`, set it as `DATABASE_PASSWORD`, and set `PASSWORD_RESET_EXPOSE_TOKEN=false`.

### Common problems

- **"cannot find symbol getX()"** when building: annotation processing is switched off in IntelliJ (see step 3).
- **"Found more than one migration with version N"**: two scripts in `db/migration` start with the same number. Keep one, then run Maven *clean*.
- **"Migration checksum mismatch"**: a migration that already ran was edited. Undo the change. On a development machine you can also drop and recreate the `hospital_management` database.
- **Google says `redirect_uri_mismatch`**: the redirect address in the Google Console must be exactly `http://localhost:8080/login/oauth2/code/google`.
- **Every request returns 401 after logging in**: in Swagger's Authorize box, paste only the token itself, without the word `Bearer`.
