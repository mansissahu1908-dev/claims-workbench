-- Fictional demo data. Dates are relative to first start so that "stale" claims exist.
INSERT INTO adjuster (name) VALUES ('Asha Tan'), ('Ben Wong'), ('Citra Lim');

INSERT INTO claimant (name, email, phone) VALUES
 ('Daniel Koh', 'daniel.koh@example.com', '+65 0000 0001'),
 ('Emily Chan', 'emily.chan@example.com', '+852 0000 0002'),
 ('Farid Rahman', 'farid.rahman@example.com', '+60 0000 0003'),
 ('Grace Miller', 'grace.miller@example.com', '+61 0000 0004'),
 ('Hana Sari', 'hana.sari@example.com', '+62 0000 0005'),
 ('Kiet Suwan', 'kiet.suwan@example.com', '+66 0000 0006');

INSERT INTO policy (policy_number, type, market, holder_id, start_date, end_date) VALUES
 ('POL-SG-1001', 'MOTOR',    'SG', 1, DATE '2026-01-01', DATE '2027-12-31'),
 ('POL-HK-1002', 'PROPERTY', 'HK', 2, DATE '2026-01-01', DATE '2027-12-31'),
 ('POL-MY-1003', 'MOTOR',    'MY', 3, DATE '2026-01-01', DATE '2027-12-31'),
 ('POL-AU-1004', 'PROPERTY', 'AU', 4, DATE '2026-01-01', DATE '2027-12-31'),
 ('POL-ID-1005', 'MOTOR',    'ID', 5, DATE '2026-01-01', DATE '2027-12-31'),
 ('POL-TH-1006', 'PROPERTY', 'TH', 6, DATE '2026-01-01', DATE '2027-12-31'),
 ('POL-SG-1007', 'PROPERTY', 'SG', 1, DATE '2026-01-01', DATE '2027-12-31');

INSERT INTO claim (claim_number, policy_id, assignee_id, status, priority, loss_date, reported_at,
                   description, currency, reserve_amount, paid_amount, updated_at) VALUES
 ('CLM-0001', 1, 1, 'NEW',           'HIGH',   CURRENT_DATE - 2,  DATEADD('DAY', -1, CURRENT_TIMESTAMP),  'Rear-end collision at a junction.',       'SGD', 0,     0,    DATEADD('DAY', -1, CURRENT_TIMESTAMP)),
 ('CLM-0002', 2, 1, 'UNDER_REVIEW',  'MEDIUM', CURRENT_DATE - 20, DATEADD('DAY', -18, CURRENT_TIMESTAMP), 'Water damage from a burst pipe.',          'HKD', 42000, 0,    DATEADD('DAY', -12, CURRENT_TIMESTAMP)),
 ('CLM-0003', 3, 1, 'APPROVED',      'HIGH',   CURRENT_DATE - 30, DATEADD('DAY', -28, CURRENT_TIMESTAMP), 'Front bumper and headlight damage.',      'MYR', 8500,  2000, DATEADD('DAY', -2, CURRENT_TIMESTAMP)),
 ('CLM-0004', 4, 1, 'AWAITING_INFO', 'LOW',    CURRENT_DATE - 45, DATEADD('DAY', -40, CURRENT_TIMESTAMP), 'Storm damage to roof tiles.',              'AUD', 6200,  0,    DATEADD('DAY', -15, CURRENT_TIMESTAMP)),
 ('CLM-0005', 7, 1, 'UNDER_REVIEW',  'HIGH',   CURRENT_DATE - 6,  DATEADD('DAY', -5, CURRENT_TIMESTAMP),  'Kitchen fire, smoke damage.',              'SGD', 25000, 0,    DATEADD('DAY', -1, CURRENT_TIMESTAMP)),
 ('CLM-0006', 5, 2, 'NEW',           'MEDIUM', CURRENT_DATE - 3,  DATEADD('DAY', -2, CURRENT_TIMESTAMP),  'Side mirror and door scratched.',          'IDR', 0,     0,    DATEADD('DAY', -2, CURRENT_TIMESTAMP)),
 ('CLM-0007', 6, 2, 'UNDER_REVIEW',  'HIGH',   CURRENT_DATE - 14, DATEADD('DAY', -13, CURRENT_TIMESTAMP), 'Flood damage to ground floor.',            'THB', 310000, 0,   DATEADD('DAY', -9, CURRENT_TIMESTAMP)),
 ('CLM-0008', 1, 3, 'CLOSED',        'LOW',    CURRENT_DATE - 90, DATEADD('DAY', -88, CURRENT_TIMESTAMP), 'Windscreen crack.',                        'SGD', 450,   450,  DATEADD('DAY', -60, CURRENT_TIMESTAMP));

INSERT INTO claim_event (claim_id, type, detail, actor_id, occurred_at)
SELECT id, 'REPORTED', 'Claim registered', NULL, reported_at FROM claim;

INSERT INTO payment (claim_id, amount, reference, request_id, created_at) VALUES
 (3, 2000, 'Interim payment', 'seed-payment-1', DATEADD('DAY', -2, CURRENT_TIMESTAMP)),
 (8, 450, 'Glass repair invoice', 'seed-payment-2', DATEADD('DAY', -60, CURRENT_TIMESTAMP));

INSERT INTO repairer (name, market, email) VALUES
 ('Lion City Auto', 'SG', 'jobs@lioncity.example'),
 ('Offline Motors (demo failure)', 'SG', 'jobs@unreliable.example'),
 ('Harbour Restoration', 'HK', 'jobs@harbour.example'),
 ('Klang Body Works', 'MY', 'jobs@klang.example'),
 ('Southern Roofing', 'AU', 'jobs@southern.example'),
 ('Jakarta Auto Care', 'ID', 'jobs@jakarta.example'),
 ('Chao Phraya Builders', 'TH', 'jobs@chaophraya.example');
