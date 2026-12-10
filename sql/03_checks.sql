BEGIN;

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

    INSERT INTO plan_price (plan_id, valid_from, monthly_fee_ghs, included_room_hours, extra_room_hour_ghs)
    VALUES (check_plan_id, '2025-01-01', 300, 4, 60);

    INSERT INTO plan_price (plan_id, valid_from, monthly_fee_ghs, included_room_hours, extra_room_hour_ghs)
    VALUES (check_plan_id, '2025-01-01', 350, 4, 60);

    RAISE EXCEPTION 'FAIL: a second price for the same plan and start date was accepted';
EXCEPTION WHEN unique_violation THEN
    GET STACKED DIAGNOSTICS violated = CONSTRAINT_NAME;
    IF violated <> 'plan_price_one_per_start' THEN
        RAISE EXCEPTION 'FAIL: refused by % instead of plan_price_one_per_start', violated;
    END IF;
    RAISE NOTICE 'PASS: a second price for the same plan and start date is refused';
END $$;

ROLLBACK;