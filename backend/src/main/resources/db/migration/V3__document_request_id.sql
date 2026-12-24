ALTER TABLE claim_document ADD COLUMN request_id VARCHAR(64);
ALTER TABLE claim_document ADD CONSTRAINT document_request_id_unique UNIQUE (request_id);
