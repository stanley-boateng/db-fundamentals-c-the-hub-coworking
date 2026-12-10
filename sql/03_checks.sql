\set ON_ERROR_STOP on

BEGIN;

WITH check_staff AS (
    INSERT INTO staff (full_name) VALUES ('Check Staff') RETURNING staff_id
)
SELECT set_config('hub.staff_id', staff_id::text, true) FROM check_staff;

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

    SELECT * INTO recorded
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

ROLLBACK;
