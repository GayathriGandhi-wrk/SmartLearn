-- ============================================================================
-- AI-Powered Student Performance Prediction & Personalized Learning System
-- DELTA SEED - Social Sciences departments
--
-- Adds the social-science programmes to an ALREADY SEEDED database:
--   category 16 : Social Sciences
--   subjects 153-166  (departments matched to register.html)
--   topics   679-734
--
-- Safe to run more than once (idempotent).
--
-- Usage:
--   mysql -u root -p student_performance_db < database/seed_social_sciences.sql
--
-- NOTE: topics are created without questions. Until question data is authored,
-- these subjects show 0 questions. "My Subjects" lists them by the student's
-- department through DepartmentCatalog (see spring-service util package).
-- ============================================================================

USE student_performance_db;

-- ============================ CATEGORIES ====================================
INSERT INTO categories (category_id, category_name) VALUES
(16, 'Social Sciences')
ON DUPLICATE KEY UPDATE category_name = VALUES(category_name);

-- ============================ SUBJECTS =====================================
INSERT INTO subjects (subject_id, category_id, subject_code, subject_name, department, credit_hours, description) VALUES
-- Psychology
(153, 16, 'PSY101', 'Introduction to Psychology',        'Psychology', 3.0, 'Foundations of behaviour, learning, memory, emotion and personality.'),
(154, 16, 'PSY102', 'Developmental & Social Psychology', 'Psychology', 3.0, 'Human development across the lifespan, social cognition and group behaviour.'),
-- Sociology
(155, 16, 'SOC101', 'Introduction to Sociology',         'Sociology', 3.0, 'Society, culture, socialisation, groups and social structure.'),
(156, 16, 'SOC102', 'Social Change & Institutions',      'Sociology', 3.0, 'Social institutions, stratification, movements and social change.'),
-- Political Science
(157, 16, 'POL101', 'Introduction to Political Science', 'Political Science', 3.0, 'State, government, sovereignty, democracy and political concepts.'),
(158, 16, 'POL102', 'Comparative Politics & Government', 'Political Science', 3.0, 'Political systems, constitutions, parties and comparative analysis.'),
-- Anthropology
(159, 16, 'ANT101', 'Introduction to Anthropology',      'Anthropology', 3.0, 'Scope of anthropology, culture, ethnography and human origins.'),
(160, 16, 'ANT102', 'Cultural & Biological Anthropology','Anthropology', 3.0, 'Cultural diversity, evolution, primatology and human variation.'),
-- International Relations
(161, 16, 'INR101', 'Introduction to International Relations','International Relations', 3.0, 'Actors, theories, power and the international system.'),
(162, 16, 'INR102', 'Diplomacy & Global Politics',       'International Relations', 3.0, 'Diplomacy, international organisations, conflict and cooperation.'),
-- Geography
(163, 16, 'GRY101', 'Physical Geography',                'Geography', 3.0, 'Earth systems, landforms, climate, soils and biogeography.'),
(164, 16, 'GRY102', 'Human & Economic Geography',        'Geography', 3.0, 'Population, settlement, resources, industry and regional development.'),
-- Criminology
(165, 16, 'CRM101', 'Introduction to Criminology',       'Criminology', 3.0, 'Crime, theories of offending, measurement and victimology.'),
(166, 16, 'CRM102', 'Criminal Justice & Penology',       'Criminology', 3.0, 'Policing, courts, corrections, punishment and rehabilitation.')
ON DUPLICATE KEY UPDATE
  category_id  = VALUES(category_id),
  subject_name = VALUES(subject_name),
  department   = VALUES(department),
  credit_hours = VALUES(credit_hours),
  description  = VALUES(description),
  is_active    = 1;

-- ============================ TOPICS =======================================
INSERT INTO topics (topic_id, subject_id, topic_name, difficulty_level, description, estimated_hours) VALUES
-- Subject 153: Introduction to Psychology
(679, 153, 'Foundations & Methods of Psychology', 'BEGINNER', 'Branches, perspectives and research methods.', 2),
(680, 153, 'Learning, Memory & Cognition', 'BEGINNER', 'Conditioning, memory systems and thinking.', 2),
(681, 153, 'Emotion, Motivation & Personality', 'INTERMEDIATE', 'Theories of emotion, motivation and personality.', 3),
(682, 153, 'Psychological Disorders & Therapy', 'ADVANCED', 'Overview of disorders and treatment approaches.', 3),
-- Subject 154: Developmental & Social Psychology
(683, 154, 'Lifespan Development', 'BEGINNER', 'Physical, cognitive and social development stages.', 2),
(684, 154, 'Social Cognition & Attitudes', 'BEGINNER', 'Attribution, attitudes and persuasion.', 2),
(685, 154, 'Group Behaviour & Influence', 'INTERMEDIATE', 'Conformity, obedience and group dynamics.', 3),
(686, 154, 'Applied Social Psychology', 'ADVANCED', 'Prejudice, relationships and social applications.', 3),
-- Subject 155: Introduction to Sociology
(687, 155, 'Society, Culture & Socialisation', 'BEGINNER', 'Culture, norms, values and socialisation.', 2),
(688, 155, 'Social Groups & Institutions', 'BEGINNER', 'Family, education, religion and economy.', 2),
(689, 155, 'Social Stratification', 'INTERMEDIATE', 'Class, caste, gender and inequality.', 3),
(690, 155, 'Sociological Perspectives', 'ADVANCED', 'Functionalist, conflict and interactionist theories.', 3),
-- Subject 156: Social Change & Institutions
(691, 156, 'Theories of Social Change', 'BEGINNER', 'Evolution, cyclical and conflict theories of change.', 2),
(692, 156, 'Social Movements & Collective Behaviour', 'BEGINNER', 'Types of movements and collective action.', 2),
(693, 156, 'Urbanisation & Modernisation', 'INTERMEDIATE', 'Urban society, modernisation and development.', 3),
(694, 156, 'Globalisation & Society', 'ADVANCED', 'Global social change, migration and identity.', 3),
-- Subject 157: Introduction to Political Science
(695, 157, 'Basic Concepts of Politics', 'BEGINNER', 'State, power, authority, legitimacy and sovereignty.', 2),
(696, 157, 'Democracy & Political Ideologies', 'BEGINNER', 'Democracy, liberalism, socialism and nationalism.', 2),
(697, 157, 'Constitutions & Political Institutions', 'INTERMEDIATE', 'Legislatures, executives and judiciaries.', 3),
(698, 157, 'Political Participation', 'ADVANCED', 'Parties, elections, interest groups and public opinion.', 3),
-- Subject 158: Comparative Politics & Government
(699, 158, 'Comparative Method & Systems', 'BEGINNER', 'Approaches and types of political systems.', 2),
(700, 158, 'Forms of Government', 'BEGINNER', 'Presidential, parliamentary and federal systems.', 2),
(701, 158, 'Political Parties & Party Systems', 'INTERMEDIATE', 'Party systems, coalitions and representation.', 3),
(702, 158, 'Public Policy & Administration', 'ADVANCED', 'Policy process, bureaucracy and governance.', 3),
-- Subject 159: Introduction to Anthropology
(703, 159, 'Scope & Branches of Anthropology', 'BEGINNER', 'Four-field approach and anthropological methods.', 2),
(704, 159, 'Culture & Society', 'BEGINNER', 'Culture, ethnocentrism and cultural relativism.', 2),
(705, 159, 'Ethnography & Fieldwork', 'INTERMEDIATE', 'Participant observation and ethnographic methods.', 3),
(706, 159, 'Human Origins & Evolution', 'ADVANCED', 'Hominin evolution and evolutionary theory.', 3),
-- Subject 160: Cultural & Biological Anthropology
(707, 160, 'Cultural Diversity & Beliefs', 'BEGINNER', 'Rituals, kinship, religion and symbolism.', 2),
(708, 160, 'Language & Communication', 'BEGINNER', 'Language, linguistics and communication in culture.', 2),
(709, 160, 'Biological Variation & Genetics', 'INTERMEDIATE', 'Human variation, genetics and adaptation.', 3),
(710, 160, 'Primatology & Human Adaptation', 'ADVANCED', 'Primates, ecology and biocultural adaptation.', 3),
-- Subject 161: Introduction to International Relations
(711, 161, 'Nature & Actors of IR', 'BEGINNER', 'States, non-state actors and levels of analysis.', 2),
(712, 161, 'Theories of International Relations', 'BEGINNER', 'Realism, liberalism and constructivism.', 2),
(713, 161, 'Power, Security & Conflict', 'INTERMEDIATE', 'Balance of power, security and conflict.', 3),
(714, 161, 'International Political Economy', 'ADVANCED', 'Trade, finance and global economic relations.', 3),
-- Subject 162: Diplomacy & Global Politics
(715, 162, 'Diplomacy & Foreign Policy', 'BEGINNER', 'Diplomatic practice and foreign policy making.', 2),
(716, 162, 'International Organisations', 'BEGINNER', 'UN, regional bodies and global governance.', 2),
(717, 162, 'Conflict Resolution & Cooperation', 'INTERMEDIATE', 'Mediation, peacekeeping and cooperation.', 3),
(718, 162, 'Contemporary Global Issues', 'ADVANCED', 'Terrorism, human rights and global challenges.', 3),
-- Subject 163: Physical Geography
(719, 163, 'Earth Systems & Structure', 'BEGINNER', 'Lithosphere, atmosphere, hydrosphere and biosphere.', 2),
(720, 163, 'Landforms & Geomorphology', 'BEGINNER', 'Tectonic, fluvial, glacial and coastal landforms.', 2),
(721, 163, 'Climate & Weather Systems', 'INTERMEDIATE', 'Climate zones, weather patterns and climate change.', 3),
(722, 163, 'Soils & Biogeography', 'ADVANCED', 'Soil formation, ecosystems and vegetation distribution.', 3),
-- Subject 164: Human & Economic Geography
(723, 164, 'Population & Migration', 'BEGINNER', 'Population distribution, growth and migration.', 2),
(724, 164, 'Settlement & Urban Geography', 'BEGINNER', 'Rural and urban settlements and urbanisation.', 2),
(725, 164, 'Resources & Industrial Location', 'INTERMEDIATE', 'Resource distribution and industrial location factors.', 3),
(726, 164, 'Regional Development & Globalisation', 'ADVANCED', 'Regional disparities, development and trade.', 3),
-- Subject 165: Introduction to Criminology
(727, 165, 'Crime & Criminal Behaviour', 'BEGINNER', 'Nature of crime, types and measurement.', 2),
(728, 165, 'Theories of Crime', 'BEGINNER', 'Classical, biological, psychological and sociological theories.', 2),
(729, 165, 'Victimology & Crime Prevention', 'INTERMEDIATE', 'Victims, prevention and social control.', 3),
(730, 165, 'Contemporary Criminology', 'ADVANCED', 'Cybercrime, white-collar and organised crime.', 3),
-- Subject 166: Criminal Justice & Penology
(731, 166, 'Criminal Justice System', 'BEGINNER', 'Components and processes of the justice system.', 2),
(732, 166, 'Policing & Investigation', 'BEGINNER', 'Policing models, investigation and law enforcement.', 2),
(733, 166, 'Courts & Adjudication', 'INTERMEDIATE', 'Court structure, trial process and sentencing.', 3),
(734, 166, 'Punishment & Rehabilitation', 'ADVANCED', 'Prisons, corrections, penology and reform.', 3)
ON DUPLICATE KEY UPDATE
  difficulty_level = VALUES(difficulty_level),
  description      = VALUES(description),
  estimated_hours  = VALUES(estimated_hours);

-- ============================ VERIFICATION ==================================
SELECT category_id, category_name FROM categories WHERE category_id = 16;

SELECT department, COUNT(*) AS subjects
FROM subjects
WHERE department IN ('Psychology', 'Sociology', 'Political Science', 'Anthropology',
                     'International Relations', 'Geography', 'Criminology')
GROUP BY department;

SELECT s.department, COUNT(t.topic_id) AS topics
FROM subjects s
JOIN topics t ON t.subject_id = s.subject_id
WHERE s.department IN ('Psychology', 'Sociology', 'Political Science', 'Anthropology',
                       'International Relations', 'Geography', 'Criminology')
GROUP BY s.department;
