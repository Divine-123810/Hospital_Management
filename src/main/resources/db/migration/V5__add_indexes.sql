-- V5: indexes for the lookups the API runs most. (Unique constraints already index their columns.)

CREATE INDEX idx_users_role ON users (role);
CREATE INDEX idx_users_department ON users (department_id);
CREATE INDEX idx_doctors_department ON doctors (department_id);
CREATE INDEX idx_availability_doctor_day ON doctor_availability (doctor_id, day_of_week);
CREATE INDEX idx_patients_primary_doctor ON patients (primary_doctor_id);
CREATE INDEX idx_patients_name ON patients (patient_name);
-- conflict checks and calendars: "this doctor / patient around this time"
CREATE INDEX idx_appointments_doctor_time ON appointments (doctor_id, start_time);
CREATE INDEX idx_appointments_patient_time ON appointments (patient_id, start_time);
CREATE INDEX idx_appointments_status ON appointments (status);
CREATE INDEX idx_consultations_patient_date ON consultations (patient_id, consultation_date);
CREATE INDEX idx_consultations_doctor ON consultations (doctor_id);
CREATE INDEX idx_diagnoses_consultation ON diagnoses (consultation_id);
CREATE INDEX idx_prescriptions_consultation ON prescriptions (consultation_id);
CREATE INDEX idx_observations_patient_time ON observations (patient_id, recorded_at);
