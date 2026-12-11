# The Hub Coworking: database and data-access layer

Database Fundamentals applied lab. A PostgreSQL schema that makes a double-booked room or
desk impossible, seed data cleaned from the CSV exports, SQL answers to the business
questions, and a Java JDBC data-access layer for members and bookings.

## What is here

| Path | Contents |
|---|---|
| `MODEL.md` | ERDs, rules the diagrams cannot show, design rationale, the improvement, ambiguity log |
| `sql/01_schema.sql` | Tables, constraints, the audit trigger and the `billing_statement` view |
| `sql/02_seed.sql` | Loads `data/*.csv` with `\copy`, cleans it and applies the ambiguity-log decisions |
| `sql/03_checks.sql` | PASS/FAIL checks of the seed data and every rule; rolls back, so it changes nothing |
| `sql/04_answers.sql` | Answers to the questions in `BUSINESS_QUESTIONS.md`, each with a note |
| `java/` | Maven project: repositories, runnable demo, integration tests |
| `data/`, `BUSINESS_QUESTIONS.md` | The starter exports and questions, unchanged |

## Requirements

- PostgreSQL 17 or later, with the `citext` and `btree_gist` extensions (included in the
  standard installers and the official Docker image).
- JDK 21 or later and Maven 3.9 or later.
- `psql`, `createdb` and `dropdb` on the PATH. On Windows they are in
  `C:\Program Files\PostgreSQL\<version>\bin`.

PostgreSQL can also run in Docker:

```bash
docker run --name labdb -e POSTGRES_PASSWORD=lab -p 5432:5432 -d postgres:17
```

## 1. Build the database

Run these from the repository root: the seed reads `data/*.csv` by relative path.

```bash
createdb -U postgres The_Hub_Coworking
psql -U postgres -d The_Hub_Coworking -1 -f sql/01_schema.sql
psql -U postgres -d The_Hub_Coworking -1 -f sql/02_seed.sql
```

`-1` runs each file as one transaction, so a failure leaves nothing half-built. To start
again, run `dropdb -U postgres The_Hub_Coworking` and repeat the three commands.

## 2. Check it

```bash
psql -U postgres -d The_Hub_Coworking -f sql/03_checks.sql
```

Every line should say `PASS`. Run it on a freshly seeded database: one check counts the
audit rows the seed writes, and the Java demo adds more.

## 3. Answer the business questions

```bash
psql -U postgres -d The_Hub_Coworking -f sql/04_answers.sql
```

The improvement beyond the brief, a billing statement that sets what each membership owes
beside what was invoiced, is explained in `MODEL.md`. To see January and February:

```bash
psql -U postgres -d The_Hub_Coworking -c "SELECT * FROM billing_statement WHERE billing_month < '2025-03-01' ORDER BY billing_month, member_id"
```

## 4. Java data-access layer

Connection details come from environment variables and never appear in code.

| Variable | Used by | Value |
|---|---|---|
| `HUB_DB_URL` | demo | `jdbc:postgresql://localhost:5432/The_Hub_Coworking` |
| `HUB_TEST_DB_URL` | tests | `jdbc:postgresql://localhost:5432/hub_coworking_test` |
| `HUB_DB_USER` | both | `postgres` |
| `HUB_DB_PASSWORD` | both | your password |

Set them in the terminal you run Maven from. PowerShell: `$env:HUB_DB_USER = "postgres"`;
bash: `export HUB_DB_USER=postgres`.

### Tests

Most tests are integration tests against a running PostgreSQL. They use a separate
database, rebuilt from `sql/01_schema.sql` before every test, and refuse to wipe any
database whose name does not end in `_test`. Without `HUB_TEST_DB_URL` they are skipped,
so `mvn test` still runs the unit tests, but `verify` then fails its coverage check: it
requires 100% line and branch coverage of everything except the demo.

```bash
createdb -U postgres hub_coworking_test
mvn -f java/pom.xml verify
```

The coverage report is written to `java/target/site/jacoco/index.html`.

### Demo

Needs the seeded database from step 1.

```bash
mvn -q -f java/pom.xml compile exec:java
```

It creates, reads, updates and deletes a member and a booking, then has its demo member book
the hour export booking #45 wanted (Room A, 2025-02-20 11:00). The schema refuses it and the
layer reports it as `DoubleBookingException`. It stops if the staff member or a room it looks
up by name is missing or not unique. It removes its own rows, but the audit rows it causes stay in
`change_record`: reseed before running the checks again.

### How the layer is built

- `StaffConnectionSource` opens connections with `hub.staff_id` set, so the audit trigger
  records which staff member made each booking, plan price or membership change. Member
  changes are not audited.
- `JdbcMemberRepository` and `JdbcBookingRepository` implement full create, read, update
  and delete with parameterised statements and try-with-resources only.
- `JdbcIdLookup` finds a staff member's or resource's ID by name, refusing a staff name
  that more than one person has. The demo uses it; the demo itself only wires objects.
- Failures surface as `DataAccessException`, or as the subtypes `RecordNotFoundException`
  and `DoubleBookingException` that callers can act on.

### Design decisions

- **Unchecked exceptions.** Callers cannot recover from most database failures, so they are
  not forced to catch them. The two outcomes a caller can act on have their own subtypes.
  A taken email and a refused member delete (the member has bookings) stay plain
  `DataAccessException` on purpose: nothing in this project reacts to them, and the brief's
  rule to report is double booking. A sign-up screen would be the reason to add
  `DuplicateEmailException`, mapped from constraint `member_email_unique` the way
  `DoubleBookingException` is mapped.
- **No logging framework.** The layer reports failures by exception, keeping the original
  cause and naming the operation and record ID, never personal data. Only the demo prints.
- **Tests against a real database.** The rules worth testing live in the schema (unique
  keys, foreign keys, the audit trigger), so a fake database would prove nothing. Failure
  paths are tested with fakes and need no database.
- **No connection pool.** `hub.staff_id` is set for the whole session; a pool would hand
  the next caller a connection still carrying the previous staff ID.
- **Four-space indentation,** the Maven and IntelliJ default, used throughout.
