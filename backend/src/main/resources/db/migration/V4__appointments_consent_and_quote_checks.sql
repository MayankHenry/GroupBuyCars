-- Customers explicitly choose whether the dealer may see their contact details.
ALTER TABLE appointments ADD COLUMN share_contact BOOLEAN NOT NULL DEFAULT FALSE;

-- A customer can hold only one live visit request per quotation.
CREATE UNIQUE INDEX uq_appointments_active
    ON appointments (quotation_id, user_id)
    WHERE status IN ('REQUESTED', 'CONFIRMED');

ALTER TABLE quotations ADD CONSTRAINT chk_quotation_total_positive CHECK (total_on_road > 0);
