ALTER TABLE shipment DROP CONSTRAINT shipment_weight_check;
ALTER TABLE shipment ADD CONSTRAINT shipment_weight_check CHECK (weight >= 0);
