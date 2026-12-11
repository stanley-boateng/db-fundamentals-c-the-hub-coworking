# The Hub Coworking: Data Model

This contains the conceptual and logical ERDs, the rules the diagrams cannot show, how the
model covers the history and audit needs the brief implies, the design rationale, the
improvement beyond the brief and the ambiguity log.

## Conceptual ERD

```mermaid
erDiagram
    COMPANY |o--o{ MEMBER : employs
    MEMBER ||--o{ MEMBERSHIP : "holds over time"
    PLAN ||--o{ MEMBERSHIP : "is held as"
    PLAN ||--o{ PLAN_PRICE : "is priced by"
    MEMBER ||--o{ BOOKING : makes
    RESOURCE ||--o{ BOOKING : "is booked in"
    MEMBERSHIP ||--o{ INVOICE : "is billed under"
    STAFF ||--o{ CHANGE_RECORD : makes
    MEMBER |o--o{ NOTE : has
    COMPANY |o--o{ NOTE : has
```

| Entity | One row is |
|---|---|
| Company | an organisation members work for |
| Member | a person who holds memberships and makes bookings |
| Plan | a kind of membership: FLEX, RESIDENT, STUDIO, and the coming VIRTUAL |
| Plan price | a plan's fee, included room hours and extra-hour rate, from a start date |
| Membership | one member on one plan for a period of dates |
| Resource | one bookable room or desk |
| Booking | one member using one resource for one hour |
| Invoice | one monthly bill raised under one membership |
| Staff | a person who changes data |
| Change record | one change to a booking, price or membership: who, when, old and new values |
| Note | one free-form note about a member or a company |

## Logical ERD

```mermaid
erDiagram
    COMPANY |o--o{ MEMBER : employs
    MEMBER ||--o{ MEMBERSHIP : "holds over time"
    PLAN ||--o{ MEMBERSHIP : "is held as"
    PLAN ||--o{ PLAN_PRICE : "is priced by"
    MEMBER ||--o{ BOOKING : makes
    RESOURCE ||--o{ BOOKING : "is booked in"
    MEMBERSHIP ||--o{ INVOICE : "is billed under"
    STAFF ||--o{ CHANGE_RECORD : makes
    MEMBER |o--o{ NOTE : has
    COMPANY |o--o{ NOTE : has

    COMPANY {
        int company_id PK
        text name UK
    }
    MEMBER {
        int member_id PK
        int company_id FK "nullable"
        text full_name
        citext email UK
    }
    PLAN {
        int plan_id PK
        text code UK "FLEX RESIDENT STUDIO VIRTUAL"
        text kind "PHYSICAL or VIRTUAL"
    }
    PLAN_PRICE {
        int plan_price_id PK
        int plan_id FK "UK with valid_from"
        date valid_from "UK with plan_id"
        numeric monthly_fee_ghs
        int included_room_hours
        numeric extra_room_hour_ghs
    }
    MEMBERSHIP {
        int membership_id PK
        int member_id FK
        int plan_id FK
        date valid_from
        date valid_to "null means current"
    }
    RESOURCE {
        int resource_id PK
        text name UK
        text resource_type "ROOM or DESK"
    }
    BOOKING {
        int booking_id PK
        int member_id FK
        int resource_id FK "UK with hour_starting"
        timestamp hour_starting "UK with resource_id"
    }
    INVOICE {
        int invoice_id PK
        text invoice_no UK
        int membership_id FK
        date billing_month "first day of month"
        date issued_on
        numeric amount_ghs
        text status "ISSUED or PAID"
    }
    STAFF {
        int staff_id PK
        text full_name
    }
    CHANGE_RECORD {
        int change_id PK
        text table_name
        int row_id
        text action "INSERT UPDATE DELETE"
        jsonb old_values
        jsonb new_values
        int changed_by FK
        timestamptz changed_at
    }
    NOTE {
        int note_id PK
        int member_id FK "exactly one of member or company"
        int company_id FK "exactly one of member or company"
        jsonb body
        timestamptz created_at
    }
```

## Rules the diagrams cannot show

| Rule | How the database will enforce it |
|---|---|
| A room or desk is never booked twice for the same hour | Unique key on (resource, hour) in Booking |
| Bookings start on a whole hour | Check that the start time has no minutes or seconds |
| A plan has at most one price starting on any date | Unique key on (plan, start date) in Plan price |
| A member holds at most one membership on any date | Exclusion constraint: no overlapping date ranges for the same member |
| A membership ends after it starts | Check that the end date, when set, is later than the start date |
| A member's email is unique, whatever its letter case | Unique key on a case-insensitive email column |
| A note is about exactly one member or exactly one company | Check that exactly one of the two references is set |
| An invoice's billing month is written as the first day of the month | Check that the date equals the start of its month |
| An invoice is never issued before the month it bills has started | Check that the issue date is on or after the billing month |
| A membership is billed at most once per month | Unique key on (membership, billing month) in Invoice |
| Fees and invoice amounts are positive; included hours and the extra-hour rate are zero or more | Check constraints |
| Every change to a booking, price or membership names the staff member who made it | Audit trigger refuses the change when no staff member is set |
| Invoice and plan values come from fixed lists (ISSUED or PAID, ROOM or DESK, PHYSICAL or VIRTUAL) | Check constraints |

## History and audit

| What the business needs | Where the model handles it |
|---|---|
| Which plan a member was on, and when | Membership keeps every dated period; a plan change ends one period and starts the next |
| Explaining a past invoice after a price or plan change | Invoice points to its membership; Plan price keeps every dated price, so the price in force on the issue date can be found |
| Who changed a booking or a price, and when | Change record keeps old and new values, the staff member and the time, for bookings, plan prices and memberships |
| The virtual-office membership coming soon | A new Plan row of kind VIRTUAL, with no new tables |

## Design rationale

### Modelling and normalisation decisions

**Splitting the exports.** Each CSV row is one booked hour that repeats the member, company,
plan and notes. That shape caused the problems in the data: one member under two spellings
of an email (M1), notes copied onto every booking (M4), a plan column that shows only the
current plan so the history behind past invoices is lost, and nothing to stop two bookings of
Room A at 11:00 on 20 February (B1). The schema stores each fact once, in third normal form:
every non-key column depends on the key, the whole key and nothing but the key. A resource's
type depends on the resource, not the booking, so it lives in Resource; a plan's fee depends
on the plan and the date, not on any member, so it lives in Plan price.

**History as dated rows.** Memberships and prices are never overwritten. A plan change ends
one membership period and starts the next (P3); a price change adds a row with a new start
date. Any past date then has exactly one answer, which is what reconstructing an invoice and
"which plan on this date" need. The database guarantees the "exactly one": an exclusion
constraint stops a member's periods from overlapping, and a unique key stops two prices for
one plan starting on the same day.

**One row per booked hour (B2).** This turns the double-booking rule into a plain unique key
on resource and hour. The database enforces it even when two staff book at the same instant,
which a check-then-insert in application code cannot guarantee.

**Rules in the database, not the application.** Every rule the business stated is a
constraint (see "Rules the diagrams cannot show"). The Java layer turns refusals into clear
exceptions but never re-checks the rules itself.

**Referential actions follow the history.** Anything that explains a past invoice or booking
is `RESTRICT`: a member, plan, membership, resource or staff member with history cannot be
deleted. Notes are `CASCADE`: a note means nothing without its subject, and removing a
person's data should remove their notes too.

**Stored, not derived: invoice amounts (I3).** The amount is a fact about what was billed.
Recalculating it from current prices would rewrite history and hide the differences a
dispute is about.

**One audit table, filled by a trigger.** Change record keeps old and new values as `jsonb`
for bookings, plan prices and memberships. One table means one place to look, and auditing
another table later takes one new trigger. The trigger refuses any change made without a
staff member set, so a careless client cannot skip the trail. The limit: the trail is only as
trustworthy as database permissions, because anyone allowed to write to Change record could
alter it.

**Keys.** Integer surrogate keys (K1), with natural values such as plan codes and emails kept
unique so people can still find rows by them (P7).

**Indexes.** Primary keys and unique constraints bring their own indexes, which cover lookups
by ID, email, plan code and resource hour. They also cover the foreign keys that lead them
(`booking.resource_id`, `plan_price.plan_id`, `invoice.membership_id`, and
`membership.member_id` through its exclusion constraint). PostgreSQL does not index other
foreign keys, so six indexes are added by hand:

- `booking (member_id)`: revenue per member, and the check that blocks deleting a member with
  bookings.
- `member (company_id)` and `membership (plan_id)`: the checks that block deleting a company
  with members or a plan that members have held.
- `note (member_id)` and `note (company_id)`: the cascade when a member or company is removed.
- `change_record (table_name, row_id)`: a row's audit history, the lookup a dispute starts
  from.

### The virtual-office membership

A virtual office has a business address and mail handling but no desk. Adding it takes
inserts only, with no change to any table:

1. A Plan row with code `VIRTUAL` and kind `VIRTUAL`; the kind column exists for this.
2. A Plan price row from its launch date, with its fee and included room hours.
3. Members take it through Membership like any other plan. Invoicing, revenue per member,
   invoice reconstruction and "which plan on this date" work unchanged, because they all
   reach the plan through Membership and Plan price.

What the business may need later is additive too, new objects beside the existing ones:

- **Business address:** it is the Hub's own address, the same for every virtual member, so
  there is nothing to store per member.
- **Mail handling records** (letters received, forwarded): a new Mail item table that
  references Membership, the same way Booking references Member.
- **No desk:** a trigger on Booking that refuses a desk booking for a member whose membership
  on that date is of kind `VIRTUAL`. Meeting rooms stay bookable.

### Where the free-form notes live

**Recommendation: keep them in PostgreSQL, in the Note table, with the body as `jsonb`.**

- **They vary in shape.** `jsonb` stores any shape (plain text, a list of preferences, an
  arrangement with dates) without schema changes. That flexibility is the main thing a
  document store would offer, and PostgreSQL already has it.
- **They belong to a member or a company.** Here a foreign key guarantees the subject exists,
  a check guarantees exactly one subject, and deleting a member removes their notes in the
  same transaction. Across two databases nothing guarantees this: a deleted member would
  leave orphaned notes, which is a privacy risk.
- **They are read next to member data.** A note such as "needs a quiet room for client calls"
  is useful at booking time; here that is one query with a join, not two systems.
- **They are small and few.** A second database is another system to run, secure, back up and
  keep in step, with nothing gained at this scale. If notes grow, a GIN index makes the
  `jsonb` searchable.

This would change if notes became large documents, such as attachments or long histories, or
needed full-text search at scale. The bodies could then move to a document store keyed by
`note_id`, with the Note table kept as the link to the member or company.

The Java layer's own design decisions (unchecked exceptions, no logging framework, tests
against a real database) are recorded in the README.

## Improvement beyond the brief: the billing statement

The view `billing_statement` (end of `sql/01_schema.sql`) works out what every membership
owes for every month and sets it beside what was actually invoiced.

| Column | Comes from |
|---|---|
| Plan, billing month | The membership in force on the last day of the month (I1, I2) |
| Fee, included room hours, extra-hour rate | The plan price in force on that day |
| Room hours booked | The member's room bookings that month; desks do not count (P6) |
| Extra hours, extra charge | Hours above the included ones, times the extra-hour rate (I6) |
| Amount due | Fee plus extra charge |
| Invoice, amount invoiced, difference | The invoice for that membership and month, if one has been raised |

**Why the business needs it.** The plan price is a price list; a bill applies it to one
member's month, and that takes three facts: which plan they held, which version of its price
applied, and how many room hours they used. Nobody at the Hub puts those together today. Every
plan has an extra-hour rate, yet no invoice has ever charged one, so the first member who goes
over their included hours would not be charged for it unless someone works it out by hand.
The statement does that every month for every member:

- **Before billing**, a month with no invoice yet shows the amount to bill and why.
- **After billing**, a difference other than zero is a billing error or a missed extra-hour
  charge, found before the member finds it.
- **In a dispute**, every row is the question 4 reconstruction, for any member and month.

**Why it is a view and stores nothing.** The invoice stays the record of what was billed (I3),
and the statement recalculates what should have been billed from the same history, so the two
can be compared. Raising invoices from it is left to staff: when and how to bill is a business
process, not a database rule.

**How it is proven.** `sql/03_checks.sql` confirms that the statement agrees with all 16
seeded invoices, that using exactly the included hours costs nothing extra (Naa in February:
4 of 4), and that a FLEX member who books 6 room hours is due 300 + 2 × 60 = 420 GHS.

## Ambiguity log

### Keys

| # | What was unclear | Decision | Why |
|---|---|---|---|
| K1 | How large must the keys be? | int, not bigint | About 10,000 bookings a year (5 resources, 8 hours, 260 weekdays); int's limit of about 2.1 billion lasts far beyond any need, keeps keys and indexes small, and maps to Java int |
| K2 | How is a plan price identified? | Its own ID, with plan and start date kept unique | Every audited row then has a single int ID for the change record; the unique key still allows only one price per plan per start date |

### Bookings

| # | What was unclear | Decision | Why |
|---|---|---|---|
| B1 | Room A, 2025-02-20 11:00 is booked twice (#44 Nii, #45 Zainab). Which booking stands? | Keep #44, reject #45 | #44 has the lower ID, so it was probably recorded first; first come, first served is the fairest rule |
| B2 | Is a booking one hour, or a time range? | One row per hour | The brief says rooms are booked in whole hours, and the data is already one row per hour |
| B3 | Can bookings fall outside weekdays 09:00 to 17:00? | Not restricted | The brief uses those hours only to measure room use, not as a booking rule |
| B4 | Which rooms and desks exist? | Room A, Room B, Desk 1 to 3; new ones are added to Resource | They are the only ones in the data; room use starts from Resource, so an unbooked room still appears |

### Plans and memberships

| # | What was unclear | Decision | Why |
|---|---|---|---|
| P1 | Can a member hold two plans at once? | No; a member's memberships never overlap | One plan explains each invoice, and the data never shows two at once |
| P2 | Can a member hold a virtual office and a physical plan together? | No, for now; a combined offer would be a new plan | Keeps one plan per invoice; to revisit if the Hub sells them together |
| P3 | On which day does a plan change take effect? | On the change date: the old plan ends and the new one starts that day | No gap and no overlap, so exactly one plan applies on every date |
| P4 | When did each member's first plan start? | 1 January 2025 | It is the earliest date in the data (the January invoices) |
| P5 | Since when have today's prices applied? | 1 January 2025; no earlier price history is known | Same reason as P4 |
| P6 | Do desk hours count towards included room hours? | No, only room hours | The plan column is named included room hours, and Naa booked 11 hours in total but was billed only the 300 GHS fee |
| P7 | How is a plan identified? | A numeric ID as key, plus a unique text code (FLEX, RESIDENT, ...) | The ID is the key; the code keeps queries and disputes readable |

### Invoices

| # | What was unclear | Decision | Why |
|---|---|---|---|
| I1 | When was each invoice raised? The data has no date | Add an issue date; for existing invoices assume the last day of the billing month | Reconstructing an invoice needs the plan in force when it was raised |
| I2 | Bright moved to STUDIO on 15 January but was billed the full STUDIO fee for January | Billing uses the plan held on the issue date, with no partial-month adjustment | Matches what was actually billed and is consistent with I1 |
| I3 | Store the amount, or calculate it from the price? | Store it | It is what was billed; a difference from the plan price is evidence in a dispute |
| I4 | Which invoice statuses exist? | ISSUED and PAID only | They are the only ones in use |
| I5 | Can a membership be invoiced twice for the same month? | No; one invoice per membership per month | A second bill for the same month would charge the member twice; corrections would need a credit note, which the brief does not ask for |
| I6 | Are room hours above the included ones charged? No invoice shows an extra charge | Yes: each extra room hour costs the plan's extra-hour rate, added to the month's bill | Every plan has an extra-hour rate; no invoice shows one only because no member has gone over yet (Naa is the closest, at exactly 4 of 4) |

### Members and companies

| # | What was unclear | Decision | Why |
|---|---|---|---|
| M1 | Booking #46 has LINDA@owusuco.com and no company | Same member as linda@owusuco.com; email is unique regardless of case | Same name; the difference is a typing inconsistency |
| M2 | Is "Freelance" a company? | No; freelancers have no company | It describes how they work, not an organisation |
| M3 | Efua appears only on invoices | Member "Efua", no company, on STUDIO | Her invoices need a member and membership; the plan follows from the 2,000 GHS fee |
| M4 | Notes repeat on every booking | Notes belong to a member or a company, never a booking | They describe the person or the business; Linda's billing note belongs to Owusu & Co |

### Audit

| # | What was unclear | Decision | Why |
|---|---|---|---|
| A1 | What should be audited? | Bookings, plan prices and memberships | The brief names bookings and prices; a membership change also explains an invoice |
| A2 | The plan-change log says "Manager", a role rather than a person | Record the manager as a Staff member | Each change must point to a real person |
| A3 | What does Staff store? | ID and name only | The brief only needs to know who made a change |
| A4 | Which time zone? | Booking hours in local time; change times with time zone | Ghana is UTC+0 without daylight saving, but audit times should be unambiguous |
| A5 | Can the audit trail itself be altered? | Yes, by anyone with write access to the database; the trigger guarantees every change is recorded, not that records stay untouched | Protecting it needs database roles and permissions, which the brief does not cover; the design rationale states this limit |
