# The Hub Coworking: Data Model

This contains the conceptual and logical ERDs, the rules the diagrams cannot show, how the model covers the
history and audit needs the brief implies, and the ambiguity log.

## Conceptual ERD

```mermaid
erDiagram
    COMPANY |o--o{ MEMBER : employs
    MEMBER ||--o{ MEMBERSHIP : "holds over time"
    PLAN ||--o{ MEMBERSHIP : "is held as"
    PLAN ||--|{ PLAN_PRICE : "is priced by"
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
    PLAN ||--|{ PLAN_PRICE : "is priced by"
    MEMBER ||--o{ BOOKING : makes
    RESOURCE ||--o{ BOOKING : "is booked in"
    MEMBERSHIP ||--o{ INVOICE : "is billed under"
    STAFF ||--o{ CHANGE_RECORD : makes
    MEMBER |o--o{ NOTE : has
    COMPANY |o--o{ NOTE : has

    COMPANY {
        bigint company_id PK
        text name UK
    }
    MEMBER {
        bigint member_id PK
        bigint company_id FK "nullable"
        text full_name
        citext email UK
    }
    PLAN {
        bigint plan_id PK
        text code UK "FLEX RESIDENT STUDIO VIRTUAL"
        text kind "PHYSICAL or VIRTUAL"
    }
    PLAN_PRICE {
        bigint plan_id PK, FK
        date valid_from PK
        numeric monthly_fee_ghs
        int included_room_hours
        numeric extra_room_hour_ghs
    }
    MEMBERSHIP {
        bigint membership_id PK
        bigint member_id FK
        bigint plan_id FK
        date valid_from
        date valid_to "null means current"
    }
    RESOURCE {
        bigint resource_id PK
        text name UK
        text resource_type "ROOM or DESK"
    }
    BOOKING {
        bigint booking_id PK
        bigint member_id FK
        bigint resource_id FK "UK with hour_starting"
        timestamp hour_starting "UK with resource_id"
    }
    INVOICE {
        bigint invoice_id PK
        text invoice_no UK
        bigint membership_id FK
        date billing_month "first day of month"
        date issued_on
        numeric amount_ghs
        text status "ISSUED or PAID"
    }
    STAFF {
        bigint staff_id PK
        text full_name
    }
    CHANGE_RECORD {
        bigint change_id PK
        text table_name
        bigint row_id
        text action "INSERT UPDATE DELETE"
        jsonb old_values
        jsonb new_values
        bigint changed_by FK
        timestamptz changed_at
    }
    NOTE {
        bigint note_id PK
        bigint member_id FK "exactly one of member or company"
        bigint company_id FK "exactly one of member or company"
        jsonb body
        timestamptz created_at
    }
```

## Rules the diagrams cannot show

| Rule | How the database will enforce it |
|---|---|
| A room or desk is never booked twice for the same hour | Unique key on (resource, hour) in Booking |
| Bookings start on a whole hour | Check that the start time has no minutes or seconds |
| A member holds at most one membership on any date | Exclusion constraint: no overlapping date ranges for the same member |
| A note is about exactly one member or exactly one company | Check that exactly one of the two references is set |
| Money amounts are positive and plans include zero or more hours | Check constraints |
| Invoice and plan values come from fixed lists (ISSUED or PAID, ROOM or DESK, PHYSICAL or VIRTUAL) | Check constraints |

## History and audit

| What the business needs | Where the model handles it |
|---|---|
| Which plan a member was on, and when | Membership keeps every dated period; a plan change ends one period and starts the next |
| Explaining a past invoice after a price or plan change | Invoice points to its membership; Plan price keeps every dated price, so the price in force on the issue date can be found |
| Who changed a booking or a price, and when | Change record keeps old and new values, the staff member and the time, for bookings, plan prices and memberships |
| The virtual-office membership coming soon | A new Plan row of kind VIRTUAL, with no new tables |

## Ambiguity log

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
