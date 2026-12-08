-- ============================================================================
-- AI-Powered Student Performance Prediction & Personalized Learning System
-- DELTA SEED - Natural Sciences & Mathematics departments
--
-- Adds the natural-science programmes to an ALREADY SEEDED database:
--   category 14 : Natural Sciences & Mathematics
--   subjects 123-136  (departments matched to register.html)
--   topics   559-614
--
-- Biology is not duplicated here: the existing BIO101-BIO105 subjects already
-- carry the 'Biology' department and are listed through the normal lookup.
--
-- Safe to run more than once (idempotent).
--
-- Usage:
--   mysql -u root -p student_performance_db < database/seed_natural_sciences.sql
--
-- NOTE: topics are created without questions. Until question data is authored,
-- these subjects show 0 questions. "My Subjects" lists them by the student's
-- department through DepartmentCatalog (see spring-service util package).
-- ============================================================================

USE student_performance_db;

-- ============================ CATEGORIES ====================================
INSERT INTO categories (category_id, category_name) VALUES
(14, 'Natural Sciences & Mathematics')
ON DUPLICATE KEY UPDATE category_name = VALUES(category_name);

-- ============================ SUBJECTS =====================================
INSERT INTO subjects (subject_id, category_id, subject_code, subject_name, department, credit_hours, description) VALUES
-- Physics
(123, 14, 'PHY201', 'Physics I: Mechanics & Waves',         'Physics', 4.0, 'Kinematics, Newtonian mechanics, work, energy, oscillations and wave motion.'),
(124, 14, 'PHY202', 'Physics II: Electricity, Magnetism & Modern Physics', 'Physics', 4.0, 'Electrostatics, circuits, magnetism, optics, relativity and quantum introduction.'),
-- Chemistry
(125, 14, 'CHM101', 'General & Physical Chemistry',         'Chemistry', 4.0, 'Atomic structure, bonding, states of matter, thermodynamics and kinetics.'),
(126, 14, 'CHM102', 'Organic & Inorganic Chemistry',        'Chemistry', 4.0, 'Hydrocarbons, functional groups, reactions, coordination and periodic trends.'),
-- Mathematics
(127, 14, 'MTH201', 'Calculus & Linear Algebra',            'Mathematics', 4.0, 'Limits, differentiation, integration, matrices, determinants and vector spaces.'),
(128, 14, 'MTH202', 'Differential Equations & Numerical Methods', 'Mathematics', 4.0, 'ODEs, PDEs, Laplace transforms, interpolation and numerical solutions.'),
-- Statistics
(129, 14, 'STA101', 'Probability & Statistics',             'Statistics', 4.0, 'Probability, random variables, distributions, sampling and estimation.'),
(130, 14, 'STA102', 'Statistical Inference & Data Analysis','Statistics', 4.0, 'Hypothesis testing, regression, ANOVA and statistical computing.'),
-- Astronomy
(131, 14, 'AST101', 'Introduction to Astronomy',            'Astronomy', 3.0, 'The solar system, stars, galaxies, telescopes and celestial coordinates.'),
(132, 14, 'AST102', 'Astrophysics & Cosmology',             'Astronomy', 3.0, 'Stellar structure, evolution, relativity, dark matter and the Big Bang.'),
-- Geology
(133, 14, 'GEO101', 'Physical Geology & Mineralogy',        'Geology', 4.0, 'Earth structure, rocks, minerals, plate tectonics and geological processes.'),
(134, 14, 'GEO102', 'Structural Geology & Petrology',       'Geology', 4.0, 'Folds, faults, rock deformation, igneous and metamorphic petrology.'),
-- Environmental Science
(135, 14, 'ENV101', 'Environmental Science Fundamentals',   'Environmental Science', 3.0, 'Ecosystems, natural resources, biodiversity and sustainability.'),
(136, 14, 'ENV102', 'Environmental Pollution & Management', 'Environmental Science', 3.0, 'Air, water and soil pollution, waste management and environmental policy.')
ON DUPLICATE KEY UPDATE
  category_id  = VALUES(category_id),
  subject_name = VALUES(subject_name),
  department   = VALUES(department),
  credit_hours = VALUES(credit_hours),
  description  = VALUES(description),
  is_active    = 1;

-- ============================ TOPICS =======================================
INSERT INTO topics (topic_id, subject_id, topic_name, difficulty_level, description, estimated_hours) VALUES
-- Subject 123: Physics I
(559, 123, 'Kinematics & Newton''s Laws', 'BEGINNER', 'Motion in one and two dimensions and Newtonian mechanics.', 2),
(560, 123, 'Work, Energy & Momentum', 'BEGINNER', 'Work-energy theorem, conservation laws and collisions.', 2),
(561, 123, 'Rotational Motion & Gravitation', 'INTERMEDIATE', 'Torque, angular momentum, orbits and Kepler''s laws.', 3),
(562, 123, 'Oscillations & Waves', 'ADVANCED', 'Simple harmonic motion, superposition and wave properties.', 3),
-- Subject 124: Physics II
(563, 124, 'Electrostatics & Capacitors', 'BEGINNER', 'Electric charge, field, potential and capacitance.', 2),
(564, 124, 'Current Electricity & Circuits', 'BEGINNER', 'Ohm''s law, Kirchhoff''s laws and circuit analysis.', 2),
(565, 124, 'Magnetism & Electromagnetic Induction', 'INTERMEDIATE', 'Magnetic fields, Faraday''s law and inductance.', 3),
(566, 124, 'Optics, Relativity & Quantum Introduction', 'ADVANCED', 'Interference, diffraction, special relativity and quanta.', 3),
-- Subject 125: General & Physical Chemistry
(567, 125, 'Atomic Structure & Periodicity', 'BEGINNER', 'Atomic models, orbitals and periodic trends.', 2),
(568, 125, 'Chemical Bonding', 'BEGINNER', 'Ionic, covalent, metallic bonding and molecular shapes.', 2),
(569, 125, 'Thermodynamics & Kinetics', 'INTERMEDIATE', 'Enthalpy, entropy, Gibbs energy and reaction rates.', 3),
(570, 125, 'Equilibrium & Electrochemistry', 'ADVANCED', 'Acid-base and ionic equilibria, cells and electrolysis.', 3),
-- Subject 126: Organic & Inorganic Chemistry
(571, 126, 'Hydrocarbons & Functional Groups', 'BEGINNER', 'Alkanes, alkenes, alkynes and common functional groups.', 2),
(572, 126, 'Organic Reactions & Mechanisms', 'BEGINNER', 'Substitution, addition, elimination and reaction mechanisms.', 2),
(573, 126, 'Coordination & Transition Chemistry', 'INTERMEDIATE', 'Complexes, ligands, transition metals and bonding.', 3),
(574, 126, 'Spectroscopy & Characterisation', 'ADVANCED', 'UV, IR, NMR and mass spectrometry of compounds.', 3),
-- Subject 127: Calculus & Linear Algebra
(575, 127, 'Limits, Continuity & Differentiation', 'BEGINNER', 'Limits, derivatives and applications.', 2),
(576, 127, 'Integration & Applications', 'BEGINNER', 'Definite and indefinite integrals and their uses.', 2),
(577, 127, 'Matrices & Determinants', 'INTERMEDIATE', 'Matrix operations, determinants, rank and systems.', 3),
(578, 127, 'Vector Spaces & Eigenvalues', 'ADVANCED', 'Basis, linear transformations, eigenvalues and diagonalisation.', 3),
-- Subject 128: Differential Equations & Numerical Methods
(579, 128, 'First Order ODEs', 'BEGINNER', 'Separable, linear and exact first-order equations.', 2),
(580, 128, 'Second Order & Laplace Transforms', 'BEGINNER', 'Constant-coefficient equations and transform methods.', 2),
(581, 128, 'Partial Differential Equations', 'INTERMEDIATE', 'Heat, wave and Laplace equations and separation of variables.', 3),
(582, 128, 'Numerical Methods', 'ADVANCED', 'Interpolation, numerical integration and solving ODEs numerically.', 3),
-- Subject 129: Probability & Statistics
(583, 129, 'Probability & Random Variables', 'BEGINNER', 'Probability rules, conditional probability and random variables.', 2),
(584, 129, 'Probability Distributions', 'BEGINNER', 'Binomial, Poisson, normal and exponential distributions.', 2),
(585, 129, 'Sampling & Estimation', 'INTERMEDIATE', 'Sampling methods, point and interval estimation.', 3),
(586, 129, 'Correlation & Regression', 'ADVANCED', 'Linear correlation, regression and model fit.', 3),
-- Subject 130: Statistical Inference & Data Analysis
(587, 130, 'Hypothesis Testing', 'BEGINNER', 'Null and alternative hypotheses, errors and p-values.', 2),
(588, 130, 'Tests of Significance', 'BEGINNER', 'z, t, chi-square and F tests.', 2),
(589, 130, 'Analysis of Variance (ANOVA)', 'INTERMEDIATE', 'One-way and two-way ANOVA and multiple comparisons.', 3),
(590, 130, 'Statistical Computing & Data Analysis', 'ADVANCED', 'Using software for descriptive and inferential analysis.', 3),
-- Subject 131: Introduction to Astronomy
(591, 131, 'The Night Sky & Celestial Sphere', 'BEGINNER', 'Constellations, coordinates and motions of the sky.', 2),
(592, 131, 'The Solar System', 'BEGINNER', 'Planets, moons, asteroids, comets and the Sun.', 2),
(593, 131, 'Stars & Stellar Evolution', 'INTERMEDIATE', 'Star formation, classification, life cycle and remnants.', 3),
(594, 131, 'Galaxies & Observational Tools', 'ADVANCED', 'Galaxy types, telescopes and observational techniques.', 3),
-- Subject 132: Astrophysics & Cosmology
(595, 132, 'Stellar Structure & Nucleosynthesis', 'BEGINNER', 'Energy generation, stellar interiors and element formation.', 2),
(596, 132, 'Relativity & Gravity', 'BEGINNER', 'Special and general relativity and gravitational effects.', 2),
(597, 132, 'Galactic & Extragalactic Astrophysics', 'INTERMEDIATE', 'Galaxy dynamics, quasars and active galaxies.', 3),
(598, 132, 'Cosmology & the Big Bang', 'ADVANCED', 'Expansion, dark matter, dark energy and cosmic microwave background.', 3),
-- Subject 133: Physical Geology & Mineralogy
(599, 133, 'Earth Structure & Plate Tectonics', 'BEGINNER', 'Interior of the Earth, plates and tectonic processes.', 2),
(600, 133, 'Minerals & Their Properties', 'BEGINNER', 'Mineral classes, crystallography and identification.', 2),
(601, 133, 'Rocks & the Rock Cycle', 'INTERMEDIATE', 'Igneous, sedimentary and metamorphic rocks.', 3),
(602, 133, 'Geological Processes & Landforms', 'ADVANCED', 'Weathering, erosion, volcanism and landform evolution.', 3),
-- Subject 134: Structural Geology & Petrology
(603, 134, 'Stress, Strain & Rock Deformation', 'BEGINNER', 'Stress types, strain and deformation mechanisms.', 2),
(604, 134, 'Folds & Faults', 'BEGINNER', 'Fold types, fault classification and field recognition.', 2),
(605, 134, 'Igneous Petrology', 'INTERMEDIATE', 'Magma, crystallisation and classification of igneous rocks.', 3),
(606, 134, 'Metamorphic Petrology', 'ADVANCED', 'Metamorphic facies, textures and processes.', 3),
-- Subject 135: Environmental Science Fundamentals
(607, 135, 'Ecosystems & Biomes', 'BEGINNER', 'Ecosystem structure, energy flow and major biomes.', 2),
(608, 135, 'Natural Resources & Biodiversity', 'BEGINNER', 'Renewable and non-renewable resources and conservation.', 2),
(609, 135, 'Sustainable Development', 'INTERMEDIATE', 'Sustainability, resource use and environmental balance.', 3),
(610, 135, 'Climate & Environmental Systems', 'ADVANCED', 'Climate change, feedbacks and global cycles.', 3),
-- Subject 136: Environmental Pollution & Management
(611, 136, 'Air & Water Pollution', 'BEGINNER', 'Sources, effects and control of air and water pollution.', 2),
(612, 136, 'Soil Pollution & Solid Waste', 'BEGINNER', 'Soil contamination and solid waste management.', 2),
(613, 136, 'Waste Treatment & Recycling', 'INTERMEDIATE', 'Treatment methods, recycling and resource recovery.', 3),
(614, 136, 'Environmental Policy & Impact Assessment', 'ADVANCED', 'Environmental laws, EIA and management strategies.', 3)
ON DUPLICATE KEY UPDATE
  difficulty_level = VALUES(difficulty_level),
  description      = VALUES(description),
  estimated_hours  = VALUES(estimated_hours);

-- ============================ VERIFICATION ==================================
SELECT category_id, category_name FROM categories WHERE category_id = 14;

SELECT department, COUNT(*) AS subjects
FROM subjects
WHERE department IN ('Physics', 'Chemistry', 'Mathematics', 'Statistics',
                     'Astronomy', 'Geology', 'Environmental Science')
GROUP BY department;

SELECT s.department, COUNT(t.topic_id) AS topics
FROM subjects s
JOIN topics t ON t.subject_id = s.subject_id
WHERE s.department IN ('Physics', 'Chemistry', 'Mathematics', 'Statistics',
                       'Astronomy', 'Geology', 'Environmental Science')
GROUP BY s.department;
