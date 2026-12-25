-- One dealer profile per GST number.
ALTER TABLE dealers ADD CONSTRAINT uq_dealers_gst UNIQUE (gst_number);
