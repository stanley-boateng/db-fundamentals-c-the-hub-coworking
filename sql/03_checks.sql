\set ON_ERROR_STOP on

BEGIN;

WITH check_staff AS (
    INSERT INTO staff (full_name) VALUES ('Check Staff') RETURNING staff_id
)
SELECT set_config('hub.staff_id', staff_id::text, true) FROM check_staff;

DO $$
DECLARE
    mismatches text;
BEGIN
    SELECT string_agg(format('%s: expected %s, found %s', name, expected, actual), '; ')
    INTO mismatches
    FROM (VALUES
        ('member', 8, (SELECT count(*) FROM member)),
        ('membership', 10, (SELECT count(*) FROM membership)),
        ('booking', 45, (SELECT count(*) FROM booking)),
        ('invoice', 16, (SELECT count(*) FROM invoice)),
        ('note', 5, (SELECT count(*) FROM note)),
        ('plan_price', 3, (SELECT count(*) FROM plan_price))
    ) AS seeded (name, expected, actual)
    WHERE expected <> actual;

    IF mismatches IS NOT NULL THEN
        RAISE EXCEPTION 'FAIL: seed row counts wrong: %', mismatches;
    END IF;
    RAISE NOTICE 'PASS: the seed loaded the expected number of rows';
END $$;

DO $$
DECLARE
    violated text;
BEGIN
    INSERT INTO booking (member_id, resource_id, hour_starting)
    SELECT m.member_id, r.resource_id, TIMESTAMP '2025-02-20 11:00'
    FROM member m, resource r
    WHERE m.email = 'zainab@sahelfoods.com' AND r.name = 'Room A';

    RAISE EXCEPTION 'FAIL: export booking #45 (the double booking) was accepted';
EXCEPTION WHEN unique_violation THEN
    GET STACKED DIAGNOSTICS violated = CONSTRAINT_NAME;
    IF violated <> 'booking_one_per_resource_hour' THEN
        RAISE EXCEPTION 'FAIL: refused by % instead of booking_one_per_resource_hour', violated;
    END IF;
    RAISE NOTICE 'PASS: export booking #45 (the double booking) is refused';
END $$;

DO $$
DECLARE
    holder text;
BEGIN
    SELECT m.email INTO holder
    FROM booking b
    JOIN member m ON m.member_id = b.member_id
    JOIN resource r ON r.resource_id = b.resource_id
    WHERE r.name = 'Room A' AND b.hour_starting = '2025-02-20 11:00';

    IF holder IS DISTINCT FROM 'nii@armahdigital.com' THEN
        RAISE EXCEPTION 'FAIL: Room A at 2025-02-20 11:00 is held by %, not Nii', holder;
    END IF;
    RAISE NOTICE 'PASS: Room A at 2025-02-20 11:00 stays with Nii (booking #44)';
END $$;

DO $$
DECLARE
    outside int;
BEGIN
    SELECT count(*) INTO outside
    FROM invoice i
    JOIN membership ms ON ms.membership_id = i.membership_id
    WHERE NOT daterange(ms.valid_from, ms.valid_to, '[)') @> i.issued_on;

    IF outside <> 0 THEN
        RAISE EXCEPTION 'FAIL: % invoices were issued outside their membership''s dates', outside;
    END IF;
    RAISE NOTICE 'PASS: every invoice was issued while its membership was in force';
END $$;

DO $$
DECLARE
    mismatched int;
BEGIN
    SELECT count(*) INTO mismatched
    FROM invoice i
    JOIN membership ms ON ms.membership_id = i.membership_id
    LEFT JOIN LATERAL (
        SELECT pp.monthly_fee_ghs
        FROM plan_price pp
        WHERE pp.plan_id = ms.plan_id AND pp.valid_from <= i.issued_on
        ORDER BY pp.valid_from DESC
        LIMIT 1
    ) price ON true
    WHERE i.amount_ghs IS DISTINCT FROM price.monthly_fee_ghs;

    IF mismatched <> 0 THEN
        RAISE EXCEPTION 'FAIL: % invoices differ from the price in force on their issue date',
            mismatched;
    END IF;
    RAISE NOTICE 'PASS: every invoice matches the price in force on its issue date';
END $$;

DO $$
DECLARE
    january_plan text;
    february_plan text;
BEGIN
    SELECT p.code INTO january_plan
    FROM invoice i
    JOIN membership ms ON ms.membership_id = i.membership_id
    JOIN plan p ON p.plan_id = ms.plan_id
    WHERE i.invoice_no = 'INV-003';

    SELECT p.code INTO february_plan
    FROM invoice i
    JOIN membership ms ON ms.membership_id = i.membership_id
    JOIN plan p ON p.plan_id = ms.plan_id
    WHERE i.invoice_no = 'INV-004';

    IF january_plan IS DISTINCT FROM 'RESIDENT' OR february_plan IS DISTINCT FROM 'FLEX' THEN
        RAISE EXCEPTION 'FAIL: Zainab''s invoices are under % and %, expected RESIDENT and FLEX',
            january_plan, february_plan;
    END IF;
    RAISE NOTICE 'PASS: Zainab''s January invoice is under RESIDENT and February''s under FLEX';
END $$;

DO $$
DECLARE
    by_manager int;
    total int;
BEGIN
    SELECT count(*) INTO total FROM change_record;
    SELECT count(*) INTO by_manager
    FROM change_record cr
    JOIN staff s ON s.staff_id = cr.changed_by
    WHERE s.full_name = 'Hub Manager' AND cr.action = 'INSERT';

    IF total <> 58 OR by_manager <> 58 THEN
        RAISE EXCEPTION 'FAIL: expected 58 import records by Hub Manager, found % of %',
            by_manager, total;
    END IF;
    RAISE NOTICE 'PASS: the import is audited: 58 inserts recorded under Hub Manager';
END $$;

DO $$
DECLARE
    covered int;
    mismatches int;
BEGIN
    SELECT count(*), count(*) FILTER (WHERE difference_ghs <> 0)
    INTO covered, mismatches
    FROM billing_statement
    WHERE invoice_no IS NOT NULL;

    IF covered <> (SELECT count(*) FROM invoice) OR mismatches <> 0 THEN
        RAISE EXCEPTION 'FAIL: the billing statement covers % invoices with % differences',
            covered, mismatches;
    END IF;
    RAISE NOTICE 'PASS: the billing statement agrees with all % seeded invoices', covered;
END $$;

DO $$
DECLARE
    naa_february record;
BEGIN
    SELECT bs.room_hours_booked, bs.extra_room_hours, bs.amount_due_ghs INTO naa_february
    FROM billing_statement bs
    JOIN member m ON m.member_id = bs.member_id
    WHERE m.email = 'naa.dedei@example.com' AND bs.billing_month = '2025-02-01';

    IF NOT FOUND THEN
        RAISE EXCEPTION 'FAIL: no billing statement row for Naa in February';
    END IF;
    IF naa_february.room_hours_booked IS DISTINCT FROM 4::bigint
       OR naa_february.extra_room_hours IS DISTINCT FROM 0::bigint
       OR naa_february.amount_due_ghs IS DISTINCT FROM 300::numeric THEN
        RAISE EXCEPTION 'FAIL: Naa used exactly her 4 included hours but is due %',
            naa_february.amount_due_ghs;
    END IF;
    RAISE NOTICE 'PASS: using exactly the included room hours costs nothing extra (Naa, February)';
END $$;

DO $$
DECLARE
    check_member_id int;
    check_room_id int;
    violated text;
BEGIN
    INSERT INTO member (full_name, email)
    VALUES ('Check Member', 'check.member@example.com')
    RETURNING member_id INTO check_member_id;

    INSERT INTO resource (name, resource_type)
    VALUES ('Check Room', 'ROOM')
    RETURNING resource_id INTO check_room_id;

    INSERT INTO booking (member_id, resource_id, hour_starting)
    VALUES (check_member_id, check_room_id, '2025-02-20 11:00');

    INSERT INTO booking (member_id, resource_id, hour_starting)
    VALUES (check_member_id, check_room_id, '2025-02-20 11:00');

    RAISE EXCEPTION 'FAIL: a second booking for the same resource and hour was accepted';
EXCEPTION WHEN unique_violation THEN
    GET STACKED DIAGNOSTICS violated = CONSTRAINT_NAME;
    IF violated <> 'booking_one_per_resource_hour' THEN
        RAISE EXCEPTION 'FAIL: refused by % instead of booking_one_per_resource_hour', violated;
    END IF;
    RAISE NOTICE 'PASS: a second booking for the same resource and hour is refused';
END $$;

DO $$
DECLARE
    check_member_id int;
    check_room_id int;
    violated text;
BEGIN
    INSERT INTO member (full_name, email)
    VALUES ('Check Member', 'check.member@example.com')
    RETURNING member_id INTO check_member_id;

    INSERT INTO resource (name, resource_type)
    VALUES ('Check Room', 'ROOM')
    RETURNING resource_id INTO check_room_id;

    INSERT INTO booking (member_id, resource_id, hour_starting)
    VALUES (check_member_id, check_room_id, '2025-02-20 11:30');

    RAISE EXCEPTION 'FAIL: a booking not on a whole hour was accepted';
EXCEPTION WHEN check_violation THEN
    GET STACKED DIAGNOSTICS violated = CONSTRAINT_NAME;
    IF violated <> 'booking_whole_hour' THEN
        RAISE EXCEPTION 'FAIL: refused by % instead of booking_whole_hour', violated;
    END IF;
    RAISE NOTICE 'PASS: a booking not on a whole hour is refused';
END $$;

DO $$
DECLARE
    check_plan_id int;
    violated text;
BEGIN
    INSERT INTO plan (code, kind)
    VALUES ('CHECKPLAN', 'PHYSICAL')
    RETURNING plan_id INTO check_plan_id;

    INSERT INTO plan_price
        (plan_id, valid_from, monthly_fee_ghs, included_room_hours, extra_room_hour_ghs)
    VALUES (check_plan_id, '2025-01-01', 300, 4, 60);

    INSERT INTO plan_price
        (plan_id, valid_from, monthly_fee_ghs, included_room_hours, extra_room_hour_ghs)
    VALUES (check_plan_id, '2025-01-01', 350, 4, 60);

    RAISE EXCEPTION 'FAIL: a second price for the same plan and start date was accepted';
EXCEPTION WHEN unique_violation THEN
    GET STACKED DIAGNOSTICS violated = CONSTRAINT_NAME;
    IF violated <> 'plan_price_one_per_start' THEN
        RAISE EXCEPTION 'FAIL: refused by % instead of plan_price_one_per_start', violated;
    END IF;
    RAISE NOTICE 'PASS: a second price for the same plan and start date is refused';
END $$;

DO $$
DECLARE
    check_member_id int;
    check_plan_id int;
    violated text;
BEGIN
    INSERT INTO member (full_name, email)
    VALUES ('Check Member', 'check.member@example.com')
    RETURNING member_id INTO check_member_id;

    INSERT INTO plan (code, kind)
    VALUES ('CHECKPLAN', 'PHYSICAL')
    RETURNING plan_id INTO check_plan_id;

    INSERT INTO membership (member_id, plan_id, valid_from, valid_to)
    VALUES (check_member_id, check_plan_id, '2025-01-01', '2025-02-01');

    INSERT INTO membership (member_id, plan_id, valid_from, valid_to)
    VALUES (check_member_id, check_plan_id, '2025-01-31', NULL);

    RAISE EXCEPTION 'FAIL: an overlapping membership was accepted';
EXCEPTION WHEN exclusion_violation THEN
    GET STACKED DIAGNOSTICS violated = CONSTRAINT_NAME;
    IF violated <> 'membership_no_overlap' THEN
        RAISE EXCEPTION 'FAIL: refused by % instead of membership_no_overlap', violated;
    END IF;
    RAISE NOTICE 'PASS: an overlapping membership is refused';
END $$;

DO $$
DECLARE
    check_member_id int;
    check_plan_id int;
    membership_count int;
BEGIN
    INSERT INTO member (full_name, email)
    VALUES ('Back To Back', 'backtoback@example.com')
    RETURNING member_id INTO check_member_id;

    INSERT INTO plan (code, kind)
    VALUES ('BACKTOBACK', 'PHYSICAL')
    RETURNING plan_id INTO check_plan_id;

    INSERT INTO membership (member_id, plan_id, valid_from, valid_to)
    VALUES (check_member_id, check_plan_id, '2025-01-01', '2025-02-01');

    INSERT INTO membership (member_id, plan_id, valid_from, valid_to)
    VALUES (check_member_id, check_plan_id, '2025-02-01', NULL);

    SELECT count(*) INTO membership_count FROM membership WHERE member_id = check_member_id;
    IF membership_count <> 2 THEN
        RAISE EXCEPTION 'FAIL: expected 2 back-to-back memberships, found %', membership_count;
    END IF;
    RAISE NOTICE 'PASS: a membership may start on the day the previous one ends';
END $$;

DO $$
DECLARE
    check_member_id int;
    check_plan_id int;
    violated text;
BEGIN
    INSERT INTO member (full_name, email)
    VALUES ('Check Member', 'check.member@example.com')
    RETURNING member_id INTO check_member_id;

    INSERT INTO plan (code, kind)
    VALUES ('CHECKPLAN', 'PHYSICAL')
    RETURNING plan_id INTO check_plan_id;

    INSERT INTO membership (member_id, plan_id, valid_from, valid_to)
    VALUES (check_member_id, check_plan_id, '2025-02-01', '2025-01-01');

    RAISE EXCEPTION 'FAIL: a membership ending before it starts was accepted';
EXCEPTION WHEN check_violation THEN
    GET STACKED DIAGNOSTICS violated = CONSTRAINT_NAME;
    IF violated <> 'membership_valid_period' THEN
        RAISE EXCEPTION 'FAIL: refused by % instead of membership_valid_period', violated;
    END IF;
    RAISE NOTICE 'PASS: a membership ending before it starts is refused';
END $$;

DO $$
DECLARE
    check_member_id int;
    check_company_id int;
    violated text;
BEGIN
    INSERT INTO company (name)
    VALUES ('Check Company')
    RETURNING company_id INTO check_company_id;

    INSERT INTO member (full_name, email)
    VALUES ('Check Member', 'check.member@example.com')
    RETURNING member_id INTO check_member_id;

    INSERT INTO note (member_id, company_id, body)
    VALUES (check_member_id, check_company_id, '{"text": "both subjects"}');

    RAISE EXCEPTION 'FAIL: a note about both a member and a company was accepted';
EXCEPTION WHEN check_violation THEN
    GET STACKED DIAGNOSTICS violated = CONSTRAINT_NAME;
    IF violated <> 'note_one_subject' THEN
        RAISE EXCEPTION 'FAIL: refused by % instead of note_one_subject', violated;
    END IF;
    RAISE NOTICE 'PASS: a note about both a member and a company is refused';
END $$;

DO $$
DECLARE
    violated text;
BEGIN
    INSERT INTO note (member_id, company_id, body)
    VALUES (NULL, NULL, '{"text": "no subject"}');

    RAISE EXCEPTION 'FAIL: a note about nobody was accepted';
EXCEPTION WHEN check_violation THEN
    GET STACKED DIAGNOSTICS violated = CONSTRAINT_NAME;
    IF violated <> 'note_one_subject' THEN
        RAISE EXCEPTION 'FAIL: refused by % instead of note_one_subject', violated;
    END IF;
    RAISE NOTICE 'PASS: a note about nobody is refused';
END $$;

DO $$
DECLARE
    violated text;
BEGIN
    INSERT INTO member (full_name, email)
    VALUES ('Case Check', 'case.check@example.com');

    INSERT INTO member (full_name, email)
    VALUES ('Case Check', 'CASE.CHECK@example.com');

    RAISE EXCEPTION 'FAIL: an email differing only in case was accepted';
EXCEPTION WHEN unique_violation THEN
    GET STACKED DIAGNOSTICS violated = CONSTRAINT_NAME;
    IF violated <> 'member_email_unique' THEN
        RAISE EXCEPTION 'FAIL: refused by % instead of member_email_unique', violated;
    END IF;
    RAISE NOTICE 'PASS: an email differing only in case is refused';
END $$;

DO $$
DECLARE
    check_member_id int;
    check_plan_id int;
    check_membership_id int;
    violated text;
BEGIN
    INSERT INTO member (full_name, email)
    VALUES ('Check Member', 'check.member@example.com')
    RETURNING member_id INTO check_member_id;

    INSERT INTO plan (code, kind)
    VALUES ('CHECKPLAN', 'PHYSICAL')
    RETURNING plan_id INTO check_plan_id;

    INSERT INTO membership (member_id, plan_id, valid_from)
    VALUES (check_member_id, check_plan_id, '2025-01-01')
    RETURNING membership_id INTO check_membership_id;

    INSERT INTO invoice (invoice_no, membership_id, billing_month, issued_on, amount_ghs, status)
    VALUES ('CHECK-001', check_membership_id, '2025-01-15', '2025-01-31', 300, 'ISSUED');

    RAISE EXCEPTION 'FAIL: an invoice month not on the first was accepted';
EXCEPTION WHEN check_violation THEN
    GET STACKED DIAGNOSTICS violated = CONSTRAINT_NAME;
    IF violated <> 'invoice_first_of_month' THEN
        RAISE EXCEPTION 'FAIL: refused by % instead of invoice_first_of_month', violated;
    END IF;
    RAISE NOTICE 'PASS: an invoice month not on the first is refused';
END $$;

DO $$
DECLARE
    check_member_id int;
    check_plan_id int;
    check_membership_id int;
    violated text;
BEGIN
    INSERT INTO member (full_name, email)
    VALUES ('Check Member', 'check.member@example.com')
    RETURNING member_id INTO check_member_id;

    INSERT INTO plan (code, kind)
    VALUES ('CHECKPLAN', 'PHYSICAL')
    RETURNING plan_id INTO check_plan_id;

    INSERT INTO membership (member_id, plan_id, valid_from)
    VALUES (check_member_id, check_plan_id, '2025-01-01')
    RETURNING membership_id INTO check_membership_id;

    INSERT INTO invoice (invoice_no, membership_id, billing_month, issued_on, amount_ghs, status)
    VALUES ('CHECK-001', check_membership_id, '2025-01-01', '2025-01-31', 300, 'ISSUED');

    INSERT INTO invoice (invoice_no, membership_id, billing_month, issued_on, amount_ghs, status)
    VALUES ('CHECK-002', check_membership_id, '2025-01-01', '2025-01-31', 300, 'ISSUED');

    RAISE EXCEPTION 'FAIL: a second invoice for the same membership and month was accepted';
EXCEPTION WHEN unique_violation THEN
    GET STACKED DIAGNOSTICS violated = CONSTRAINT_NAME;
    IF violated <> 'invoice_one_per_membership_month' THEN
        RAISE EXCEPTION 'FAIL: refused by % instead of invoice_one_per_membership_month', violated;
    END IF;
    RAISE NOTICE 'PASS: a second invoice for the same membership and month is refused';
END $$;

DO $$
DECLARE
    check_member_id int;
    check_room_id int;
BEGIN
    PERFORM set_config('hub.staff_id', '', true);

    INSERT INTO member (full_name, email)
    VALUES ('Check Member', 'check.member@example.com')
    RETURNING member_id INTO check_member_id;

    INSERT INTO resource (name, resource_type)
    VALUES ('Check Room', 'ROOM')
    RETURNING resource_id INTO check_room_id;

    INSERT INTO booking (member_id, resource_id, hour_starting)
    VALUES (check_member_id, check_room_id, '2025-02-20 11:00');

    RAISE EXCEPTION 'FAIL: a booking with no staff member was accepted';
EXCEPTION WHEN SQLSTATE 'HB001' THEN
    RAISE NOTICE 'PASS: a change with no staff member is refused';
END $$;

DO $$
DECLARE
    check_member_id int;
    check_room_id int;
    check_booking_id int;
    expected_staff_id int := current_setting('hub.staff_id')::int;
    recorded record;
BEGIN
    INSERT INTO member (full_name, email)
    VALUES ('Audit Check', 'audit.check@example.com')
    RETURNING member_id INTO check_member_id;

    INSERT INTO resource (name, resource_type)
    VALUES ('Audit Room', 'ROOM')
    RETURNING resource_id INTO check_room_id;

    INSERT INTO booking (member_id, resource_id, hour_starting)
    VALUES (check_member_id, check_room_id, '2025-02-20 11:00')
    RETURNING booking_id INTO check_booking_id;

    UPDATE booking SET hour_starting = '2025-02-20 12:00' WHERE booking_id = check_booking_id;

    SELECT changed_by, old_values, new_values INTO recorded
    FROM change_record
    WHERE table_name = 'booking' AND row_id = check_booking_id AND action = 'UPDATE';

    IF NOT FOUND THEN
        RAISE EXCEPTION 'FAIL: the booking change was not recorded';
    END IF;
    IF recorded.changed_by IS DISTINCT FROM expected_staff_id
       OR recorded.old_values ->> 'hour_starting' IS DISTINCT FROM '2025-02-20T11:00:00'
       OR recorded.new_values ->> 'hour_starting' IS DISTINCT FROM '2025-02-20T12:00:00' THEN
        RAISE EXCEPTION 'FAIL: the booking change was recorded with the wrong staff or hours';
    END IF;
    RAISE NOTICE 'PASS: a booking change is recorded with who made it and the old and new values';
END $$;

DO $$
DECLARE
    check_member_id int;
    check_plan_id int;
    check_membership_id int;
    violated text;
BEGIN
    INSERT INTO member (full_name, email)
    VALUES ('Check Member', 'check.member@example.com')
    RETURNING member_id INTO check_member_id;

    INSERT INTO plan (code, kind)
    VALUES ('CHECKPLAN', 'PHYSICAL')
    RETURNING plan_id INTO check_plan_id;

    INSERT INTO membership (member_id, plan_id, valid_from)
    VALUES (check_member_id, check_plan_id, '2025-01-01')
    RETURNING membership_id INTO check_membership_id;

    INSERT INTO invoice (invoice_no, membership_id, billing_month, issued_on, amount_ghs, status)
    VALUES ('CHECK-001', check_membership_id, '2025-02-01', '2025-01-31', 300, 'ISSUED');

    RAISE EXCEPTION 'FAIL: an invoice issued before its billing month was accepted';
EXCEPTION WHEN check_violation THEN
    GET STACKED DIAGNOSTICS violated = CONSTRAINT_NAME;
    IF violated <> 'invoice_issued_after_month_start' THEN
        RAISE EXCEPTION 'FAIL: refused by % instead of invoice_issued_after_month_start', violated;
    END IF;
    RAISE NOTICE 'PASS: an invoice issued before its billing month is refused';
END $$;

DO $$
DECLARE
    check_member_id int;
    march record;
BEGIN
    INSERT INTO member (full_name, email)
    VALUES ('Overage Check', 'overage.check@example.com')
    RETURNING member_id INTO check_member_id;

    INSERT INTO membership (member_id, plan_id, valid_from)
    SELECT check_member_id, plan_id, '2025-03-01'
    FROM plan
    WHERE code = 'FLEX';

    -- Six room hours on FLEX: 4 included, 2 extra at 60 GHS.
    INSERT INTO booking (member_id, resource_id, hour_starting)
    SELECT check_member_id, r.resource_id, hour_starting
    FROM resource r
    CROSS JOIN generate_series(TIMESTAMP '2025-03-03 09:00', TIMESTAMP '2025-03-03 14:00',
                               INTERVAL '1 hour') AS hour_starting
    WHERE r.name = 'Room B';

    SELECT room_hours_booked, extra_room_hours, extra_charge_ghs, amount_due_ghs INTO march
    FROM billing_statement
    WHERE member_id = check_member_id AND billing_month = '2025-03-01';

    IF NOT FOUND THEN
        RAISE EXCEPTION 'FAIL: no billing statement row for the March membership';
    END IF;
    IF march.room_hours_booked IS DISTINCT FROM 6::bigint
       OR march.extra_room_hours IS DISTINCT FROM 2::bigint
       OR march.extra_charge_ghs IS DISTINCT FROM 120::numeric
       OR march.amount_due_ghs IS DISTINCT FROM 420::numeric THEN
        RAISE EXCEPTION 'FAIL: 6 FLEX room hours should be due 420, statement shows %',
            march.amount_due_ghs;
    END IF;
    RAISE NOTICE 'PASS: room hours above the included ones are charged (6 on FLEX: 300 + 2 x 60)';
END $$;

ROLLBACK;
