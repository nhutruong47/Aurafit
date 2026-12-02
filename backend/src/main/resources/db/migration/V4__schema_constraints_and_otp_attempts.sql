-- V4: Move startup DDL constraint fixes into Flyway and add OTP brute-force counter

ALTER TABLE public.otp_verifications
    ADD COLUMN IF NOT EXISTS failed_attempts integer NOT NULL DEFAULT 0;

ALTER TABLE public.rental_orders
    DROP CONSTRAINT IF EXISTS rental_orders_status_check;

ALTER TABLE public.rental_orders
    DROP CONSTRAINT IF EXISTS rental_orders_status_check1;

ALTER TABLE public.costume_items
    DROP CONSTRAINT IF EXISTS costume_items_status_check;

ALTER TABLE public.costume_items
    ADD CONSTRAINT costume_items_status_check
    CHECK (status IN ('AVAILABLE', 'RESERVED', 'RENTED', 'MAINTENANCE', 'LOST', 'RETURNING'));
