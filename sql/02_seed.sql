-- Run once on a fresh schema with psql -1 (see README), so a failure leaves nothing behind.
-- The file holds no BEGIN or COMMIT of its own because those would end -1's transaction early.
\set ON_ERROR_STOP on

-- A2: the plan-change log names "Manager"; the import is recorded under that staff member.
-- The ID comes from the insert itself: staff names are not unique, so a lookup by name could
-- match someone else.
WITH import_staff AS (
    INSERT INTO staff (full_name) VALUES ('Hub Manager') RETURNING staff_id
)
SELECT set_config('hub.staff_id', staff_id::text, false) FROM import_staff;

CREATE TEMP TABLE staging_bookings (
    booking_id text, member_name text, company text, member_email text, current_plan text,
    resource text, resource_type text, hour_starting text, member_notes text
);
CREATE TEMP TABLE staging_invoices (
    invoice_no text, member_email text, month text, amount_ghs text, status text
);
CREATE TEMP TABLE staging_plans (
    plan text, monthly_fee_ghs text, included_room_hours text, extra_room_hour_ghs text
);
CREATE TEMP TABLE staging_plan_changes (
    member_email text, old_plan text, new_plan text, changed_on text, changed_by text
);

\copy staging_bookings FROM 'data/bookings.csv' WITH (FORMAT csv, HEADER true)
\copy staging_invoices FROM 'data/invoices.csv' WITH (FORMAT csv, HEADER true)
\copy staging_plans FROM 'data/plans.csv' WITH (FORMAT csv, HEADER true)
\copy staging_plan_changes FROM 'data/plan_changes.csv' WITH (FORMAT csv, HEADER true)

-- M2: "Freelance" describes how someone works, not an organisation.
INSERT INTO company (name)
SELECT DISTINCT company
FROM staging_bookings
WHERE company IS NOT NULL AND company <> 'Freelance';

-- M1: one member per email regardless of case; booking #46 (LINDA@..., no company) is Linda.
INSERT INTO member (full_name, email, company_id)
SELECT DISTINCT ON (lower(b.member_email)) b.member_name, lower(b.member_email), c.company_id
FROM staging_bookings b
LEFT JOIN company c ON c.name = b.company
ORDER BY lower(b.member_email), c.company_id NULLS LAST;

-- M3: Efua appears only on invoices; her name comes from her email and no company is on record.
INSERT INTO member (full_name, email) VALUES ('Efua', 'efua@greenghana.org');

INSERT INTO plan (code, kind)
SELECT plan, 'PHYSICAL'
FROM staging_plans;

-- P5: today's prices are the only ones known; assumed to apply from 2025-01-01.
INSERT INTO plan_price
    (plan_id, valid_from, monthly_fee_ghs, included_room_hours, extra_room_hour_ghs)
SELECT p.plan_id, DATE '2025-01-01', s.monthly_fee_ghs::numeric, s.included_room_hours::int,
       s.extra_room_hour_ghs::numeric
FROM staging_plans s
JOIN plan p ON p.code = s.plan;

-- P3, P4: the plan before each change, from 2025-01-01 up to the change date.
INSERT INTO membership (member_id, plan_id, valid_from, valid_to)
SELECT m.member_id, p.plan_id, DATE '2025-01-01', c.changed_on::date
FROM staging_plan_changes c
JOIN member m ON m.email = lower(c.member_email)
JOIN plan p ON p.code = c.old_plan;

-- P3: the plan after each change, from the change date, still current.
INSERT INTO membership (member_id, plan_id, valid_from)
SELECT m.member_id, p.plan_id, c.changed_on::date
FROM staging_plan_changes c
JOIN member m ON m.email = lower(c.member_email)
JOIN plan p ON p.code = c.new_plan;

-- P4: members who never changed plan have held their current plan since 2025-01-01.
INSERT INTO membership (member_id, plan_id, valid_from)
SELECT DISTINCT m.member_id, p.plan_id, DATE '2025-01-01'
FROM staging_bookings b
JOIN member m ON m.email = lower(b.member_email)
JOIN plan p ON p.code = b.current_plan
WHERE NOT EXISTS (
    SELECT 1 FROM staging_plan_changes c WHERE lower(c.member_email) = lower(b.member_email)
);

-- M3: Efua's plan follows from her 2,000 GHS invoices.
INSERT INTO membership (member_id, plan_id, valid_from)
SELECT m.member_id, p.plan_id, DATE '2025-01-01'
FROM member m
JOIN plan p ON p.code = 'STUDIO'
WHERE m.email = 'efua@greenghana.org';

-- B4: the rooms and desks in the export are the only ones known.
INSERT INTO resource (name, resource_type)
SELECT DISTINCT resource, resource_type
FROM staging_bookings;

-- B1: Room A, 2025-02-20 11:00 was booked twice; #44 (recorded first) stands, #45 is left out.
INSERT INTO booking (member_id, resource_id, hour_starting)
SELECT m.member_id, r.resource_id, b.hour_starting::timestamp
FROM staging_bookings b
JOIN member m ON m.email = lower(b.member_email)
JOIN resource r ON r.name = b.resource
WHERE b.booking_id <> '45';

-- I1: invoices carry no issue date; assumed raised on the last day of the billing month.
-- I2: each invoice belongs to the membership in force on its issue date.
INSERT INTO invoice (invoice_no, membership_id, billing_month, issued_on, amount_ghs, status)
SELECT i.invoice_no, ms.membership_id, i.billing_month, i.issued_on, i.amount_ghs::numeric,
       i.status
FROM (
    SELECT s.invoice_no, s.member_email, s.amount_ghs, s.status,
           (s.month || '-01')::date AS billing_month,
           ((s.month || '-01')::date + interval '1 month' - interval '1 day')::date AS issued_on
    FROM staging_invoices s
) i
JOIN member m ON m.email = lower(i.member_email)
JOIN membership ms ON ms.member_id = m.member_id
                  AND daterange(ms.valid_from, ms.valid_to, '[)') @> i.issued_on;

-- M4: notes describe the member, not each booking; stored once per member.
INSERT INTO note (member_id, body)
SELECT DISTINCT m.member_id, jsonb_build_object('text', b.member_notes)
FROM staging_bookings b
JOIN member m ON m.email = lower(b.member_email)
WHERE b.member_notes IS NOT NULL
  AND b.member_notes <> 'Invoice to the company, attention accounts';

-- M4: Linda's billing note is an arrangement with Owusu & Co, so it belongs to the company.
INSERT INTO note (company_id, body)
SELECT DISTINCT c.company_id, jsonb_build_object('text', b.member_notes)
FROM staging_bookings b
JOIN company c ON c.name = b.company
WHERE b.member_notes = 'Invoice to the company, attention accounts';
