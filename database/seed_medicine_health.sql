-- ============================================================================
-- AI-Powered Student Performance Prediction & Personalized Learning System
-- DELTA SEED - Medicine & Health Sciences departments
--
-- Adds the eight health-science programmes to an ALREADY SEEDED database:
--   category 13 : Medicine & Health Sciences
--   subjects 107-122  (departments matched to register.html)
--   topics   495-558
--
-- Safe to run more than once (idempotent).
--
-- Usage:
--   mysql -u root -p student_performance_db < database/seed_medicine_health.sql
--
-- NOTE: topics are created without questions. Until question data is authored,
-- these subjects show 0 questions. "My Subjects" lists them by the student's
-- department through DepartmentCatalog (see spring-service util package).
-- ============================================================================

USE student_performance_db;

-- ============================ CATEGORIES ====================================
INSERT INTO categories (category_id, category_name) VALUES
(13, 'Medicine & Health Sciences')
ON DUPLICATE KEY UPDATE category_name = VALUES(category_name);

-- ============================ SUBJECTS =====================================
INSERT INTO subjects (subject_id, category_id, subject_code, subject_name, department, credit_hours, description) VALUES
-- Medicine
(107, 13, 'MED101', 'Human Anatomy',                        'Medicine', 4.0, 'Gross and microscopic anatomy of the human body: tissues, skeletal, muscular, nervous and organ systems.'),
(108, 13, 'MED102', 'Medical Physiology & Clinical Diagnosis','Medicine', 4.0, 'Organ-system physiology, homeostasis, clinical examination and diagnostic reasoning.'),
-- Nursing
(109, 13, 'NUR101', 'Fundamentals of Nursing',              'Nursing', 4.0, 'Nursing principles, patient care, hygiene, vital signs, medication and documentation.'),
(110, 13, 'NUR102', 'Community Health Nursing',             'Nursing', 3.0, 'Family and community care, maternal and child health, immunisation and health education.'),
-- Pharmacy
(111, 13, 'PHA101', 'Pharmaceutics & Pharmacology',         'Pharmacy', 4.0, 'Dosage forms, drug delivery, pharmacokinetics, pharmacodynamics and drug action.'),
(112, 13, 'PHA102', 'Pharmaceutical Chemistry & Pharmacognosy','Pharmacy', 4.0, 'Drug chemistry, natural products, medicinal plants, analysis and quality control.'),
-- Dentistry
(113, 13, 'DEN101', 'Dental Anatomy & Oral Histology',      'Dentistry', 4.0, 'Tooth morphology, oral tissues, occlusion and dental anatomy.'),
(114, 13, 'DEN102', 'Oral Pathology & Dental Surgery',      'Dentistry', 4.0, 'Oral diseases, caries, periodontal pathology, extraction and dental surgical procedures.'),
-- Physiotherapy
(115, 13, 'PHT101', 'Kinesiology & Biomechanics',           'Physiotherapy', 3.0, 'Joint motion, muscle function, gait analysis and biomechanical principles.'),
(116, 13, 'PHT102', 'Physiotherapy Techniques & Rehabilitation','Physiotherapy', 4.0, 'Therapeutic exercises, electrotherapy, manual therapy and rehabilitation protocols.'),
-- Nutrition
(117, 13, 'NUT101', 'Human Nutrition & Dietetics',          'Nutrition', 3.0, 'Macronutrients, micronutrients, digestion, energy balance and balanced diets.'),
(118, 13, 'NUT102', 'Clinical Nutrition & Food Science',    'Nutrition', 3.0, 'Therapeutic diets, food safety, food processing, dietary assessment and counselling.'),
-- Public Health
(119, 13, 'PBH101', 'Public Health & Epidemiology',         'Public Health', 4.0, 'Disease distribution, study designs, outbreak investigation, screening and biostatistics.'),
(120, 13, 'PBH102', 'Health Policy & Environmental Health', 'Public Health', 3.0, 'Health systems, policy, sanitation, occupational and environmental health.'),
-- Medical Laboratory Science
(121, 13, 'MLS101', 'Clinical Biochemistry & Haematology',  'Medical Laboratory Science', 4.0, 'Blood composition, cell counts, coagulation and clinical chemistry investigations.'),
(122, 13, 'MLS102', 'Medical Microbiology & Pathology',     'Medical Laboratory Science', 4.0, 'Pathogens, culture, serology, histopathology and laboratory diagnosis.')
ON DUPLICATE KEY UPDATE
  category_id  = VALUES(category_id),
  subject_name = VALUES(subject_name),
  department   = VALUES(department),
  credit_hours = VALUES(credit_hours),
  description  = VALUES(description),
  is_active    = 1;

-- ============================ TOPICS =======================================
INSERT INTO topics (topic_id, subject_id, topic_name, difficulty_level, description, estimated_hours) VALUES
-- Subject 107: Human Anatomy
(495, 107, 'Tissues & Body Organization', 'BEGINNER', 'Epithelial, connective, muscular and nervous tissue and body cavities.', 2),
(496, 107, 'Skeletal & Muscular System', 'BEGINNER', 'Bones, joints, skeletal muscles and their actions.', 2),
(497, 107, 'Cardiovascular & Respiratory Anatomy', 'INTERMEDIATE', 'Heart, vessels, lungs and thoracic structures.', 3),
(498, 107, 'Nervous System & Special Senses', 'ADVANCED', 'Brain, spinal cord, cranial nerves, eye and ear.', 3),
-- Subject 108: Medical Physiology & Clinical Diagnosis
(499, 108, 'Cell Physiology & Homeostasis', 'BEGINNER', 'Membrane transport, body fluids and homeostatic control.', 2),
(500, 108, 'Cardiovascular & Respiratory Physiology', 'BEGINNER', 'Cardiac cycle, blood pressure, gas exchange and breathing.', 2),
(501, 108, 'Clinical Examination & History Taking', 'INTERMEDIATE', 'Approach to history, general and systemic examination.', 3),
(502, 108, 'Diagnostic Reasoning & Investigation', 'ADVANCED', 'Differential diagnosis, laboratory and imaging interpretation.', 3),
-- Subject 109: Fundamentals of Nursing
(503, 109, 'Nursing Process & Patient Care', 'BEGINNER', 'Assessment, planning, implementation and evaluation of care.', 2),
(504, 109, 'Vital Signs & Infection Control', 'BEGINNER', 'Temperature, pulse, BP, respiration and aseptic technique.', 2),
(505, 109, 'Medication Administration & Documentation', 'INTERMEDIATE', 'Routes, dosage calculation, records and reporting.', 3),
(506, 109, 'First Aid & Emergency Nursing', 'ADVANCED', 'Triage, CPR, wound care and emergency management.', 3),
-- Subject 110: Community Health Nursing
(507, 110, 'Family & Community Care', 'BEGINNER', 'Family health nursing and community assessment.', 2),
(508, 110, 'Maternal & Child Health', 'BEGINNER', 'Antenatal, postnatal, newborn and child care.', 2),
(509, 110, 'Immunisation & Communicable Diseases', 'INTERMEDIATE', 'Vaccination schedules and disease prevention.', 3),
(510, 110, 'Health Education & Promotion', 'ADVANCED', 'Community education, screening camps and outreach.', 3),
-- Subject 111: Pharmaceutics & Pharmacology
(511, 111, 'Dosage Forms & Drug Delivery', 'BEGINNER', 'Tablets, capsules, injections, creams and delivery routes.', 2),
(512, 111, 'Pharmacokinetics', 'BEGINNER', 'Absorption, distribution, metabolism and excretion.', 2),
(513, 111, 'Pharmacodynamics & Drug Action', 'INTERMEDIATE', 'Receptors, agonists, antagonists and dose response.', 3),
(514, 111, 'Adverse Effects & Drug Interactions', 'ADVANCED', 'Toxicity, interactions and rational drug use.', 3),
-- Subject 112: Pharmaceutical Chemistry & Pharmacognosy
(515, 112, 'Organic Pharmaceutical Chemistry', 'BEGINNER', 'Functional groups, synthesis and drug molecules.', 2),
(516, 112, 'Medicinal Plants & Natural Products', 'BEGINNER', 'Sources, active constituents and crude drugs.', 2),
(517, 112, 'Pharmaceutical Analysis', 'INTERMEDIATE', 'Titrimetry, spectroscopy and chromatographic assays.', 3),
(518, 112, 'Quality Control & Standardisation', 'ADVANCED', 'Monographs, purity, stability and pharmacopoeial standards.', 3),
-- Subject 113: Dental Anatomy & Oral Histology
(519, 113, 'Tooth Morphology', 'BEGINNER', 'Incisors, canines, premolars, molars and root anatomy.', 2),
(520, 113, 'Oral Tissues & Histology', 'BEGINNER', 'Enamel, dentine, pulp, cementum and periodontal tissue.', 2),
(521, 113, 'Occlusion & Dental Arches', 'INTERMEDIATE', 'Static and dynamic occlusion and jaw relationships.', 3),
(522, 113, 'Tooth Development & Eruption', 'ADVANCED', 'Odontogenesis, eruption sequence and anomalies.', 3),
-- Subject 114: Oral Pathology & Dental Surgery
(523, 114, 'Dental Caries & Pulp Disease', 'BEGINNER', 'Caries process, pulpitis and endodontic pathology.', 2),
(524, 114, 'Periodontal Diseases', 'BEGINNER', 'Gingivitis, periodontitis and periodontal assessment.', 2),
(525, 114, 'Oral Infections & Cysts', 'INTERMEDIATE', 'Abscess, cysts, ulcers and oral mucosal lesions.', 3),
(526, 114, 'Exodontia & Dental Surgery', 'ADVANCED', 'Extraction, impaction, flaps and post-operative care.', 3),
-- Subject 115: Kinesiology & Biomechanics
(527, 115, 'Joints & Movement', 'BEGINNER', 'Joint types, axes and planes of movement.', 2),
(528, 115, 'Muscle Function & Contraction', 'BEGINNER', 'Muscle actions, levers and types of contraction.', 2),
(529, 115, 'Gait & Posture Analysis', 'INTERMEDIATE', 'Normal gait cycle, posture and deviations.', 3),
(530, 115, 'Biomechanics of Exercise', 'ADVANCED', 'Forces, torque and mechanical analysis of movement.', 3),
-- Subject 116: Physiotherapy Techniques & Rehabilitation
(531, 116, 'Therapeutic Exercises', 'BEGINNER', 'Range of motion, strengthening and stretching exercises.', 2),
(532, 116, 'Electrotherapy & Modalities', 'BEGINNER', 'TENS, ultrasound, heat and cold therapy.', 2),
(533, 116, 'Manual Therapy & Mobilisation', 'INTERMEDIATE', 'Joint mobilisation, massage and soft tissue techniques.', 3),
(534, 116, 'Rehabilitation Protocols', 'ADVANCED', 'Post-operative, neuro and sports rehabilitation plans.', 3),
-- Subject 117: Human Nutrition & Dietetics
(535, 117, 'Macronutrients & Energy Balance', 'BEGINNER', 'Carbohydrates, proteins, fats and energy requirement.', 2),
(536, 117, 'Vitamins & Minerals', 'BEGINNER', 'Micronutrient functions, sources and deficiencies.', 2),
(537, 117, 'Digestion & Nutrient Absorption', 'INTERMEDIATE', 'Digestive process and bioavailability of nutrients.', 3),
(538, 117, 'Nutrition Across Life Stages', 'ADVANCED', 'Infancy, pregnancy, adulthood and ageing requirements.', 3),
-- Subject 118: Clinical Nutrition & Food Science
(539, 118, 'Therapeutic Diets', 'BEGINNER', 'Diets for diabetes, obesity, renal and cardiac conditions.', 2),
(540, 118, 'Food Safety & Preservation', 'BEGINNER', 'Food hygiene, spoilage, preservation and additives.', 2),
(541, 118, 'Food Processing & Analysis', 'INTERMEDIATE', 'Processing methods and nutritional composition.', 3),
(542, 118, 'Dietary Assessment & Counselling', 'ADVANCED', 'Assessment tools, menu planning and counselling.', 3),
-- Subject 119: Public Health & Epidemiology
(543, 119, 'Concepts of Health & Disease', 'BEGINNER', 'Health determinants, natural history and levels of prevention.', 2),
(544, 119, 'Epidemiological Study Designs', 'BEGINNER', 'Descriptive, cohort, case-control and trial designs.', 2),
(545, 119, 'Outbreak Investigation & Screening', 'INTERMEDIATE', 'Investigation steps, sensitivity and specificity.', 3),
(546, 119, 'Biostatistics in Public Health', 'ADVANCED', 'Rates, measures of association and data interpretation.', 3),
-- Subject 120: Health Policy & Environmental Health
(547, 120, 'Health Systems & Policy', 'BEGINNER', 'Health care delivery, policy and primary health care.', 2),
(548, 120, 'Environmental & Occupational Health', 'BEGINNER', 'Water, air, sanitation and workplace hazards.', 2),
(549, 120, 'Epidemiology of Non-communicable Diseases', 'INTERMEDIATE', 'Risk factors and prevention of chronic diseases.', 3),
(550, 120, 'Health Programmes & Management', 'ADVANCED', 'National health programmes, planning and evaluation.', 3),
-- Subject 121: Clinical Biochemistry & Haematology
(551, 121, 'Blood & Its Components', 'BEGINNER', 'Plasma, cells, haemoglobin and blood grouping.', 2),
(552, 121, 'Haematology & Coagulation', 'BEGINNER', 'Cell counts, anaemias and clotting tests.', 2),
(553, 121, 'Clinical Biochemistry Tests', 'INTERMEDIATE', 'Glucose, lipid, liver and renal function tests.', 3),
(554, 121, 'Quality Control in the Laboratory', 'ADVANCED', 'Calibration, accuracy, precision and reference ranges.', 3),
-- Subject 122: Medical Microbiology & Pathology
(555, 122, 'Microorganisms & Pathogenesis', 'BEGINNER', 'Bacteria, viruses, fungi, parasites and infection.', 2),
(556, 122, 'Culture & Serology Techniques', 'BEGINNER', 'Culture media, staining and antigen-antibody tests.', 2),
(557, 122, 'Histopathology & Cytology', 'INTERMEDIATE', 'Tissue processing, biopsy and cytological examination.', 3),
(558, 122, 'Laboratory Diagnosis & Antimicrobial Testing', 'ADVANCED', 'Identification, antibiotic sensitivity and reporting.', 3)
ON DUPLICATE KEY UPDATE
  difficulty_level = VALUES(difficulty_level),
  description      = VALUES(description),
  estimated_hours  = VALUES(estimated_hours);

-- ============================ VERIFICATION ==================================
SELECT category_id, category_name FROM categories WHERE category_id = 13;

SELECT department, COUNT(*) AS subjects
FROM subjects
WHERE department IN ('Medicine', 'Nursing', 'Pharmacy', 'Dentistry',
                     'Physiotherapy', 'Nutrition', 'Public Health', 'Medical Laboratory Science')
GROUP BY department;

SELECT s.department, COUNT(t.topic_id) AS topics
FROM subjects s
JOIN topics t ON t.subject_id = s.subject_id
WHERE s.department IN ('Medicine', 'Nursing', 'Pharmacy', 'Dentistry',
                       'Physiotherapy', 'Nutrition', 'Public Health', 'Medical Laboratory Science')
GROUP BY s.department;
