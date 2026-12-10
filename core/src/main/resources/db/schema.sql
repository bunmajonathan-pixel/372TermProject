-- LittleSteps Daycare Connect: on-device SQLite schema.
-- Tables 1-23 follow the course ERD (er-diagram/littlesteps-erd.sql) one-to-one,
-- translated from PostgreSQL to SQLite types. Columns marked "-- ext:" were added
-- because the working app needs state the conceptual ERD leaves implicit.
-- Tables after the "Operational extensions" line support the demo app itself.
-- Dates are ISO text (YYYY-MM-DD), timestamps are ISO local text (YYYY-MM-DDTHH:MM:SS).

PRAGMA foreign_keys = ON;

CREATE TABLE family (
  family_id              INTEGER PRIMARY KEY,
  family_name            TEXT NOT NULL,
  billing_email          TEXT,
  account_status         TEXT NOT NULL DEFAULT 'Active'
);

CREATE TABLE classroom (
  classroom_id           INTEGER PRIMARY KEY,
  room_name              TEXT NOT NULL,
  age_group              TEXT,
  max_capacity           INTEGER,
  staff_child_ratio      TEXT NOT NULL            -- state limit, e.g. 1:6
);

CREATE TABLE staff (
  staff_id               INTEGER PRIMARY KEY,
  classroom_id           INTEGER REFERENCES classroom(classroom_id),
  first_name             TEXT NOT NULL,
  last_name              TEXT NOT NULL,
  role                   TEXT NOT NULL,           -- Teacher, Director, Administrator, Float
  initials               TEXT,
  title_name             TEXT                     -- ext: how families address them (Ms. Rivera)
);

CREATE TABLE guardian (
  guardian_id            INTEGER PRIMARY KEY,
  family_id              INTEGER NOT NULL REFERENCES family(family_id),
  first_name             TEXT NOT NULL,
  last_name              TEXT NOT NULL,
  phone                  TEXT,
  email                  TEXT,
  checkin_pin            TEXT,
  preferred_channel      TEXT DEFAULT 'Push',
  quiet_hours            TEXT,
  relationship           TEXT,                    -- ext: Mother, Father, Guardian
  pickup_allowed         INTEGER NOT NULL DEFAULT 1, -- ext: parent can remove a co-parent from their pick-up list
  id_verified            INTEGER NOT NULL DEFAULT 1, -- ext
  custody_restriction    TEXT                     -- ext: court order note; non-null = may never pick up
);

CREATE TABLE contact (
  contact_id             INTEGER PRIMARY KEY,
  family_id              INTEGER NOT NULL REFERENCES family(family_id),
  full_name              TEXT NOT NULL,
  relationship           TEXT,
  phone                  TEXT,
  photo_url              TEXT,
  is_emergency_contact   INTEGER NOT NULL DEFAULT 0,
  can_pick_up            INTEGER NOT NULL DEFAULT 0,
  id_verified            INTEGER NOT NULL DEFAULT 0,  -- photo ID checked on first pick-up
  one_time_date          TEXT                     -- null = standing authorization
);

CREATE TABLE child (
  child_id               INTEGER PRIMARY KEY,
  family_id              INTEGER NOT NULL REFERENCES family(family_id),
  classroom_id           INTEGER NOT NULL REFERENCES classroom(classroom_id),
  first_name             TEXT NOT NULL,
  last_name              TEXT NOT NULL,
  date_of_birth          TEXT,
  enrollment_date        TEXT,
  medical_notes          TEXT,                    -- ext
  avatar_color           TEXT                     -- ext: UI colour
);

CREATE TABLE allergy (
  allergy_id             INTEGER PRIMARY KEY,
  child_id               INTEGER NOT NULL REFERENCES child(child_id),
  allergen               TEXT NOT NULL,
  severity               TEXT
);

CREATE TABLE attendance (
  attendance_id          INTEGER PRIMARY KEY,
  child_id               INTEGER NOT NULL REFERENCES child(child_id),
  checkout_guardian_id   INTEGER REFERENCES guardian(guardian_id),
  checkout_contact_id    INTEGER REFERENCES contact(contact_id),
  attend_date            TEXT NOT NULL,
  checkin_time           TEXT,
  checkout_time          TEXT,
  wake_time              TEXT,                    -- morning log
  breakfast              TEXT,                    -- morning log
  morning_notes          TEXT,                    -- ext: morning log note for the teacher
  status                 TEXT NOT NULL DEFAULT 'Expected', -- ext: Expected, Pending, Present, CheckedOut
  confirmed_by_staff_id  INTEGER REFERENCES staff(staff_id), -- ext: teacher who confirmed arrival
  checkin_method         TEXT,                    -- ext: QR, PIN
  UNIQUE (child_id, attend_date)
);

CREATE TABLE activity_log (
  activity_id            INTEGER PRIMARY KEY,
  child_id               INTEGER NOT NULL REFERENCES child(child_id),
  staff_id               INTEGER NOT NULL REFERENCES staff(staff_id),
  activity_type          TEXT NOT NULL,           -- Nap, Diaper, Meal, Mood
  start_time             TEXT NOT NULL,
  end_time               TEXT,                    -- null while a nap is running
  details                TEXT
);

CREATE TABLE supply_flag (
  flag_id                INTEGER PRIMARY KEY,
  child_id               INTEGER NOT NULL REFERENCES child(child_id),
  item                   TEXT NOT NULL,
  flag_type              TEXT NOT NULL,           -- Bring, Take home
  flag_date              TEXT NOT NULL,
  resolved               INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE media (
  media_id               INTEGER PRIMARY KEY,
  staff_id               INTEGER NOT NULL REFERENCES staff(staff_id),
  media_type             TEXT NOT NULL,           -- Photo, Video
  file_url               TEXT,
  captured_at            TEXT NOT NULL,
  caption                TEXT
);

CREATE TABLE media_tag (
  media_id               INTEGER NOT NULL REFERENCES media(media_id),
  child_id               INTEGER NOT NULL REFERENCES child(child_id),
  PRIMARY KEY (media_id, child_id)
);

CREATE TABLE consent (
  consent_id             INTEGER PRIMARY KEY,
  child_id               INTEGER NOT NULL REFERENCES child(child_id),
  guardian_id            INTEGER NOT NULL REFERENCES guardian(guardian_id),
  consent_type           TEXT NOT NULL,           -- Medication, Media
  signed_date            TEXT NOT NULL,
  expiry_date            TEXT,                    -- must be renewed after this date
  status                 TEXT NOT NULL,           -- Active, Withdrawn
  signature_name         TEXT                     -- ext: typed e-signature
);

CREATE TABLE medication (
  medication_id          INTEGER PRIMARY KEY,
  consent_id             INTEGER NOT NULL REFERENCES consent(consent_id),
  medicine_name          TEXT NOT NULL,
  dose                   TEXT NOT NULL,
  times_to_give          TEXT NOT NULL,           -- comma separated, e.g. 9:00 AM,3:00 PM
  reason                 TEXT NOT NULL,
  end_date               TEXT,
  status                 TEXT NOT NULL DEFAULT 'Handover', -- ext: Handover, Accepted, Returned
  checked_by_staff_id    INTEGER REFERENCES staff(staff_id) -- ext: teacher who compared the label
);

CREATE TABLE medication_dose (
  dose_id                INTEGER PRIMARY KEY,
  medication_id          INTEGER NOT NULL REFERENCES medication(medication_id),
  staff_id               INTEGER NOT NULL REFERENCES staff(staff_id),
  given_time             TEXT NOT NULL,
  amount_given           TEXT NOT NULL,
  scheduled_slot         TEXT,                    -- ext: which scheduled time this dose covers
  initials               TEXT,                    -- ext
  is_correction          INTEGER NOT NULL DEFAULT 0 -- ext: earlier entries are kept for audit
);

CREATE TABLE incident_report (
  incident_id            INTEGER PRIMARY KEY,
  child_id               INTEGER NOT NULL REFERENCES child(child_id),
  staff_id               INTEGER NOT NULL REFERENCES staff(staff_id),
  signed_by_guardian_id  INTEGER REFERENCES guardian(guardian_id),
  incident_time          TEXT NOT NULL,
  location               TEXT NOT NULL,
  description            TEXT NOT NULL,
  treatment              TEXT NOT NULL,
  witnesses              TEXT NOT NULL,
  photo_url              TEXT,
  severity               TEXT NOT NULL,           -- Minor, Serious
  signed_at              TEXT,
  sent_at                TEXT,                    -- ext: when parents were notified
  signature_name         TEXT                     -- ext
);

CREATE TABLE announcement (
  announcement_id        INTEGER PRIMARY KEY,
  staff_id               INTEGER NOT NULL REFERENCES staff(staff_id),
  classroom_id           INTEGER REFERENCES classroom(classroom_id), -- null = all families
  category               TEXT NOT NULL,           -- News, Closure, Menu
  title                  TEXT NOT NULL,
  body                   TEXT,
  effective_date         TEXT,                    -- closure day blocks check-in
  publish_at             TEXT NOT NULL,
  effective_end_date     TEXT,                    -- ext: last day of a multi-day closure
  tags                   TEXT                     -- ext: menu allergens, comma separated
);

CREATE TABLE event (
  event_id               INTEGER PRIMARY KEY,
  classroom_id           INTEGER REFERENCES classroom(classroom_id),
  event_name             TEXT NOT NULL,
  recurrence_rule        TEXT,
  items_to_bring         TEXT,
  reminder_offset        TEXT
);

CREATE TABLE snack_duty (
  snack_duty_id          INTEGER PRIMARY KEY,
  family_id              INTEGER NOT NULL REFERENCES family(family_id),
  classroom_id           INTEGER NOT NULL REFERENCES classroom(classroom_id),
  duty_date              TEXT NOT NULL,
  snack_item             TEXT NOT NULL,
  UNIQUE (classroom_id, duty_date)                -- one family per classroom date
);

CREATE TABLE invoice (
  invoice_id             INTEGER PRIMARY KEY,
  family_id              INTEGER NOT NULL REFERENCES family(family_id),
  billing_month          TEXT NOT NULL,
  due_date               TEXT NOT NULL,
  grace_end_date         TEXT NOT NULL,
  amount_due             REAL NOT NULL,
  late_fee               REAL NOT NULL DEFAULT 0,
  status                 TEXT NOT NULL,           -- Open, Paid, Overdue
  UNIQUE (family_id, billing_month)
);

CREATE TABLE payment (
  payment_id             INTEGER PRIMARY KEY,
  invoice_id             INTEGER NOT NULL REFERENCES invoice(invoice_id),
  payment_date           TEXT NOT NULL,
  amount                 REAL NOT NULL,
  method                 TEXT NOT NULL,
  receipt_number         TEXT NOT NULL
);

CREATE TABLE payment_plan (
  plan_id                INTEGER PRIMARY KEY,
  family_id              INTEGER NOT NULL REFERENCES family(family_id),
  start_date             TEXT,
  end_date               TEXT,
  installment_amount     REAL,
  status                 TEXT
);

CREATE TABLE reminder (
  reminder_id            INTEGER PRIMARY KEY,
  guardian_id            INTEGER NOT NULL REFERENCES guardian(guardian_id),
  event_id               INTEGER REFERENCES event(event_id),
  reminder_type          TEXT NOT NULL,           -- Event, Blanket, Snack, Tuition, Supply
  message                TEXT NOT NULL,
  scheduled_for          TEXT NOT NULL,
  channel                TEXT NOT NULL DEFAULT 'Push',
  status                 TEXT NOT NULL DEFAULT 'Scheduled' -- Scheduled, Sent, Skipped
);

-- ===================== Operational extensions (not in the conceptual ERD) =====================

-- Demo log-ins. Each account points at a guardian or a staff member.
CREATE TABLE app_user (
  user_id                INTEGER PRIMARY KEY,
  role                   TEXT NOT NULL,           -- Parent, Teacher, Director
  guardian_id            INTEGER REFERENCES guardian(guardian_id),
  staff_id               INTEGER REFERENCES staff(staff_id),
  display_name           TEXT NOT NULL,
  access_scope           TEXT NOT NULL,
  active                 INTEGER NOT NULL DEFAULT 1
);

-- Staff clock-in per room and day; drives the live ratio check.
CREATE TABLE staff_shift (
  shift_id               INTEGER PRIMARY KEY,
  staff_id               INTEGER REFERENCES staff(staff_id),
  classroom_id           INTEGER NOT NULL REFERENCES classroom(classroom_id),
  shift_date             TEXT NOT NULL,
  clock_in               TEXT NOT NULL,
  clock_out              TEXT,
  label                  TEXT                     -- name shown for a float teacher
);

-- Director safety alerts: over ratio, serious injury, refused pick-up.
CREATE TABLE safety_alert (
  alert_id               INTEGER PRIMARY KEY,
  kind                   TEXT NOT NULL,           -- ratio, injury, pickup
  level                  TEXT NOT NULL,           -- urgent, warn
  classroom_id           INTEGER REFERENCES classroom(classroom_id),
  child_id               INTEGER REFERENCES child(child_id),
  incident_id            INTEGER REFERENCES incident_report(incident_id),
  title                  TEXT NOT NULL,
  body                   TEXT NOT NULL,
  report_summary         TEXT,
  raised_at              TEXT NOT NULL,
  call_result            TEXT,                    -- Reached, No answer
  call_at                TEXT,
  emergency_contact_reached INTEGER NOT NULL DEFAULT 0,
  parents_called         INTEGER NOT NULL DEFAULT 0,
  state_report_filed     TEXT,
  resolved_at            TEXT,
  resolution_note        TEXT
);

-- A pick-up in progress (state machine: Requested -> VerifyId -> Requested -> Done; or Refused/Blocked).
CREATE TABLE pickup_request (
  request_id             INTEGER PRIMARY KEY,
  child_id               INTEGER NOT NULL REFERENCES child(child_id),
  guardian_id            INTEGER REFERENCES guardian(guardian_id),
  contact_id             INTEGER REFERENCES contact(contact_id),
  person_name            TEXT NOT NULL,
  person_relationship    TEXT,
  stage                  TEXT NOT NULL,           -- Requested, VerifyId, Done, Refused, Blocked, Cancelled
  reason                 TEXT,
  verify_method          TEXT,
  requested_at           TEXT NOT NULL,
  closed_at              TEXT
);

-- Push notifications produced by the service layer (the Android shell shows them).
CREATE TABLE notification (
  notification_id        INTEGER PRIMARY KEY,
  recipient_role         TEXT NOT NULL,           -- Parent, Teacher, Director
  guardian_id            INTEGER REFERENCES guardian(guardian_id),
  category               TEXT NOT NULL,           -- incident, pickup, dose, media, news, reminder, checkin, billing, alert
  title                  TEXT NOT NULL,
  body                   TEXT NOT NULL,
  is_safety              INTEGER NOT NULL DEFAULT 0,
  created_at             TEXT NOT NULL,
  delivered              INTEGER NOT NULL DEFAULT 0,
  suppressed_reason      TEXT
);

CREATE TABLE notification_pref (
  guardian_id            INTEGER NOT NULL REFERENCES guardian(guardian_id),
  category               TEXT NOT NULL,
  enabled                INTEGER NOT NULL,
  PRIMARY KEY (guardian_id, category)
);

CREATE TABLE app_setting (
  setting_key            TEXT PRIMARY KEY,
  setting_value          TEXT
);

CREATE INDEX ix_attendance_date ON attendance(attend_date);
CREATE INDEX ix_activity_child ON activity_log(child_id, start_time);
CREATE INDEX ix_incident_child ON incident_report(child_id);
CREATE INDEX ix_notification_delivered ON notification(delivered);
