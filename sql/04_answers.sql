-- Q1: for every room, hours booked in February 2025 as a share of its available hours
-- (weekdays, 09:00 to 17:00), including rooms nobody booked.
WITH available_hour AS (
    SELECT hour_starting
    FROM generate_series(TIMESTAMP '2025-02-01 00:00', TIMESTAMP '2025-02-28 23:00',
                         INTERVAL '1 hour') AS hour_starting
    WHERE extract(isodow FROM hour_starting) BETWEEN 1 AND 5
      AND extract(hour FROM hour_starting) BETWEEN 9 AND 16
)
SELECT r.name AS room,
       count(b.booking_id) AS booked_hours,
       count(*) AS available_hours,
       round(100.0 * count(b.booking_id) / count(*), 2) AS utilisation_pct
FROM resource r
CROSS JOIN available_hour ah
LEFT JOIN booking b ON b.resource_id = r.resource_id AND b.hour_starting = ah.hour_starting
WHERE r.resource_type = 'ROOM'
GROUP BY r.name
ORDER BY r.name;

-- Q2: invoiced amounts per member for January and February 2025, listing every member.
SELECT m.full_name AS member,
       coalesce(sum(i.amount_ghs) FILTER (WHERE i.billing_month = DATE '2025-01-01'), 0)
           AS january_ghs,
       coalesce(sum(i.amount_ghs) FILTER (WHERE i.billing_month = DATE '2025-02-01'), 0)
           AS february_ghs,
       coalesce(sum(i.amount_ghs), 0) AS total_ghs
FROM member m
LEFT JOIN membership ms ON ms.member_id = m.member_id
LEFT JOIN invoice i ON i.membership_id = ms.membership_id
                   AND i.billing_month IN (DATE '2025-01-01', DATE '2025-02-01')
GROUP BY m.member_id, m.full_name
ORDER BY total_ghs DESC, member;

-- Q3: members who booked fewer room hours in February than their plan includes,
-- including members with no bookings at all.
-- The plan measured against is the one held on 2025-02-28 (today).
WITH february_room_hours AS (
    SELECT b.member_id, count(*) AS booked_hours
    FROM booking b
    JOIN resource r ON r.resource_id = b.resource_id
    WHERE r.resource_type = 'ROOM'
      AND b.hour_starting >= TIMESTAMP '2025-02-01' AND b.hour_starting < TIMESTAMP '2025-03-01'
    GROUP BY b.member_id
)
SELECT m.full_name AS member,
       p.code AS plan,
       price.included_room_hours,
       coalesce(f.booked_hours, 0) AS booked_room_hours,
       price.included_room_hours - coalesce(f.booked_hours, 0) AS unused_hours
FROM member m
JOIN membership ms ON ms.member_id = m.member_id
                  AND daterange(ms.valid_from, ms.valid_to, '[)') @> DATE '2025-02-28'
JOIN plan p ON p.plan_id = ms.plan_id
JOIN LATERAL (
    SELECT pp.included_room_hours
    FROM plan_price pp
    WHERE pp.plan_id = ms.plan_id AND pp.valid_from <= DATE '2025-02-28'
    ORDER BY pp.valid_from DESC
    LIMIT 1
) price ON true
LEFT JOIN february_room_hours f ON f.member_id = m.member_id
WHERE coalesce(f.booked_hours, 0) < price.included_room_hours
ORDER BY unused_hours DESC, member;

-- Q4: Zainab Musah's January and February invoices, each with the plan and price in force
-- when it was raised, showing that her plan change explains the difference.
-- Exported invoices have no issue date; it is assumed to be the last day of the month (I1).
SELECT i.invoice_no,
       i.billing_month,
       i.issued_on,
       i.amount_ghs,
       p.code AS plan_when_raised,
       ms.valid_from AS plan_from,
       ms.valid_to AS plan_to,
       price.monthly_fee_ghs AS plan_fee_ghs,
       i.amount_ghs - lag(i.amount_ghs) OVER (ORDER BY i.billing_month) AS change_ghs
FROM invoice i
JOIN membership ms ON ms.membership_id = i.membership_id
JOIN member m ON m.member_id = ms.member_id
JOIN plan p ON p.plan_id = ms.plan_id
JOIN LATERAL (
    SELECT pp.monthly_fee_ghs
    FROM plan_price pp
    WHERE pp.plan_id = ms.plan_id AND pp.valid_from <= i.issued_on
    ORDER BY pp.valid_from DESC
    LIMIT 1
) price ON true
WHERE m.email = 'zainab@sahelfoods.com'
  AND i.billing_month IN (DATE '2025-01-01', DATE '2025-02-01')
ORDER BY i.billing_month;

-- Q5: the plan a member was on, on a given date (here Bright Asare on 2025-01-10).
WITH asked AS (
    SELECT 'bright@voltalabs.com'::citext AS email, DATE '2025-01-10' AS on_date
)
SELECT m.full_name AS member, a.on_date, p.code AS plan, ms.valid_from, ms.valid_to
FROM asked a
JOIN member m ON m.email = a.email
LEFT JOIN membership ms ON ms.member_id = m.member_id
                       AND daterange(ms.valid_from, ms.valid_to, '[)') @> a.on_date
LEFT JOIN plan p ON p.plan_id = ms.plan_id;
