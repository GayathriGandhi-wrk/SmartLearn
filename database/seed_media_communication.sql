-- ============================================================================
-- AI-Powered Student Performance Prediction & Personalized Learning System
-- DELTA SEED - Media & Communication departments
--
-- Adds the media programmes to an ALREADY SEEDED database:
--   category 17 : Media & Communication
--   subjects 167-178  (departments matched to register.html)
--   topics   735-782
--
-- Safe to run more than once (idempotent).
--
-- Usage:
--   mysql -u root -p student_performance_db < database/seed_media_communication.sql
--
-- NOTE: topics are created without questions. Until question data is authored,
-- these subjects show 0 questions. "My Subjects" lists them by the student's
-- department through DepartmentCatalog (see spring-service util package).
-- ============================================================================

USE student_performance_db;

-- ============================ CATEGORIES ====================================
INSERT INTO categories (category_id, category_name) VALUES
(17, 'Media & Communication')
ON DUPLICATE KEY UPDATE category_name = VALUES(category_name);

-- ============================ SUBJECTS =====================================
INSERT INTO subjects (subject_id, category_id, subject_code, subject_name, department, credit_hours, description) VALUES
-- Journalism
(167, 17, 'JRN101', 'Introduction to Journalism',      'Journalism', 3.0, 'News values, journalism principles, media roles and the press.'),
(168, 17, 'JRN102', 'News Reporting & Editing',        'Journalism', 3.0, 'Reporting, interviewing, writing, editing and newsroom practice.'),
-- Mass Communication
(169, 17, 'MCM101', 'Introduction to Mass Communication','Mass Communication', 3.0, 'Models, functions and effects of mass communication.'),
(170, 17, 'MCM102', 'Media Law & Ethics',              'Mass Communication', 3.0, 'Media regulation, freedom of expression and ethical practice.'),
-- Film Production
(171, 17, 'FLM101', 'Film Production Fundamentals',    'Film Production', 3.0, 'Pre-production, production and post-production workflow.'),
(172, 17, 'FLM102', 'Cinematography & Editing',        'Film Production', 3.0, 'Camera, lighting, composition and non-linear editing.'),
-- Animation
(173, 17, 'ANM101', 'Introduction to Animation',       'Animation', 3.0, 'Principles of animation, storyboarding and motion.'),
(174, 17, 'ANM102', '2D & 3D Animation Techniques',    'Animation', 3.0, '2D drawing techniques, 3D modelling, rigging and rendering.'),
-- Digital Media
(175, 17, 'DGM101', 'Digital Media Fundamentals',      'Digital Media', 3.0, 'Digital platforms, multimedia content and interactivity.'),
(176, 17, 'DGM102', 'Social Media & Content Creation', 'Digital Media', 3.0, 'Social platforms, audience engagement and content strategy.'),
-- Public Relations
(177, 17, 'PUR101', 'Introduction to Public Relations','Public Relations', 3.0, 'PR concepts, publics, image building and media relations.'),
(178, 17, 'PUR102', 'PR Campaigns & Corporate Communication','Public Relations', 3.0, 'Planning PR campaigns, crisis communication and corporate messaging.')
ON DUPLICATE KEY UPDATE
  category_id  = VALUES(category_id),
  subject_name = VALUES(subject_name),
  department   = VALUES(department),
  credit_hours = VALUES(credit_hours),
  description  = VALUES(description),
  is_active    = 1;

-- ============================ TOPICS =======================================
INSERT INTO topics (topic_id, subject_id, topic_name, difficulty_level, description, estimated_hours) VALUES
-- Subject 167: Introduction to Journalism
(735, 167, 'Nature & Principles of Journalism', 'BEGINNER', 'Role of journalism, principles and press freedom.', 2),
(736, 167, 'News Values & Sources', 'BEGINNER', 'News determinants, sourcing and verification.', 2),
(737, 167, 'Types of Journalism', 'INTERMEDIATE', 'Print, broadcast, online and investigative journalism.', 3),
(738, 167, 'Journalism & Society', 'ADVANCED', 'Media influence, democracy and public interest.', 3),
-- Subject 168: News Reporting & Editing
(739, 168, 'News Writing & Structure', 'BEGINNER', 'Leads, inverted pyramid and news style.', 2),
(740, 168, 'Reporting & Interviewing', 'BEGINNER', 'Beat reporting, interview techniques and notes.', 2),
(741, 168, 'Editing & Headlines', 'INTERMEDIATE', 'Copy editing, headlines and layout.', 3),
(742, 168, 'Specialised & Digital Reporting', 'ADVANCED', 'Feature, data and multimedia reporting.', 3),
-- Subject 169: Introduction to Mass Communication
(743, 169, 'Communication Process & Models', 'BEGINNER', 'Elements of communication and classic models.', 2),
(744, 169, 'Functions & Effects of Mass Media', 'BEGINNER', 'Information, education, entertainment and effects.', 2),
(745, 169, 'Media Types & Audiences', 'INTERMEDIATE', 'Print, broadcast, new media and audience analysis.', 3),
(746, 169, 'Theories of Mass Communication', 'ADVANCED', 'Agenda setting, cultivation and uses and gratifications.', 3),
-- Subject 170: Media Law & Ethics
(747, 170, 'Media Law & Regulation', 'BEGINNER', 'Defamation, privacy, copyright and regulation.', 2),
(748, 170, 'Freedom of Expression', 'BEGINNER', 'Press freedom, censorship and right to information.', 2),
(749, 170, 'Media Ethics', 'INTERMEDIATE', 'Ethical codes, objectivity and fairness.', 3),
(750, 170, 'Contemporary Legal & Ethical Issues', 'ADVANCED', 'Digital rights, fake news and media accountability.', 3),
-- Subject 171: Film Production Fundamentals
(751, 171, 'Pre-Production', 'BEGINNER', 'Scripting, budgeting, casting and scheduling.', 2),
(752, 171, 'Production & Sets', 'BEGINNER', 'Shooting, direction and production design.', 2),
(753, 171, 'Post-Production', 'INTERMEDIATE', 'Editing, sound design and colour grading.', 3),
(754, 171, 'Film Genres & Analysis', 'ADVANCED', 'Genres, narrative and film criticism.', 3),
-- Subject 172: Cinematography & Editing
(755, 172, 'Camera & Lenses', 'BEGINNER', 'Camera operation, lenses and exposure.', 2),
(756, 172, 'Lighting & Composition', 'BEGINNER', 'Lighting setups, framing and visual composition.', 2),
(757, 172, 'Non-Linear Editing', 'INTERMEDIATE', 'Editing software, cuts, transitions and timeline.', 3),
(758, 172, 'Visual Storytelling & Effects', 'ADVANCED', 'Montage, colour and visual effects.', 3),
-- Subject 173: Introduction to Animation
(759, 173, 'History & Principles of Animation', 'BEGINNER', 'Animation history and the twelve principles.', 2),
(760, 173, 'Storyboarding & Character Design', 'BEGINNER', 'Storyboards, characters and visual development.', 2),
(761, 173, 'Motion & Timing', 'INTERMEDIATE', 'Timing, spacing and movement mechanics.', 3),
(762, 173, 'Animation Pipeline', 'ADVANCED', 'Workflow from concept to final render.', 3),
-- Subject 174: 2D & 3D Animation Techniques
(763, 174, '2D Animation Techniques', 'BEGINNER', 'Frame-by-frame, tweening and vector animation.', 2),
(764, 174, '3D Modelling Basics', 'BEGINNER', 'Modelling, texturing and scene setup.', 2),
(765, 174, 'Rigging & Character Animation', 'INTERMEDIATE', 'Skeletons, rigging and character motion.', 3),
(766, 174, 'Rendering & Compositing', 'ADVANCED', 'Rendering, lighting and compositing passes.', 3),
-- Subject 175: Digital Media Fundamentals
(767, 175, 'Digital Media Landscape', 'BEGINNER', 'Platforms, technology and digital convergence.', 2),
(768, 175, 'Multimedia Content', 'BEGINNER', 'Text, audio, images and video integration.', 2),
(769, 175, 'Interactivity & User Experience', 'INTERMEDIATE', 'Interactive media and user-centred design.', 3),
(770, 175, 'Digital Media Production', 'ADVANCED', 'Authoring, distribution and analytics.', 3),
-- Subject 176: Social Media & Content Creation
(771, 176, 'Social Media Platforms', 'BEGINNER', 'Platform features, audiences and trends.', 2),
(772, 176, 'Content Creation & Storytelling', 'BEGINNER', 'Content formats, copywriting and visual narrative.', 2),
(773, 176, 'Audience Engagement & Analytics', 'INTERMEDIATE', 'Community management and metrics.', 3),
(774, 176, 'Digital Campaigns & Branding', 'ADVANCED', 'Campaign planning, influencer and brand strategy.', 3),
-- Subject 177: Introduction to Public Relations
(775, 177, 'PR Concepts & Function', 'BEGINNER', 'Role of PR, publics and public opinion.', 2),
(776, 177, 'Media Relations & Publicity', 'BEGINNER', 'Press releases, media kits and publicity.', 2),
(777, 177, 'Image & Reputation Management', 'INTERMEDIATE', 'Corporate image, identity and reputation.', 3),
(778, 177, 'PR Tools & Practice', 'ADVANCED', 'Event, digital and internal communication tools.', 3),
-- Subject 178: PR Campaigns & Corporate Communication
(779, 178, 'Campaign Planning', 'BEGINNER', 'Objectives, research and PR planning.', 2),
(780, 178, 'Crisis Communication', 'BEGINNER', 'Crisis types, response and reputation repair.', 2),
(781, 178, 'Corporate & Internal Communication', 'INTERMEDIATE', 'Corporate messaging and employee communication.', 3),
(782, 178, 'Measuring PR Effectiveness', 'ADVANCED', 'Evaluation, metrics and reporting impact.', 3)
ON DUPLICATE KEY UPDATE
  difficulty_level = VALUES(difficulty_level),
  description      = VALUES(description),
  estimated_hours  = VALUES(estimated_hours);

-- ============================ VERIFICATION ==================================
SELECT category_id, category_name FROM categories WHERE category_id = 17;

SELECT department, COUNT(*) AS subjects
FROM subjects
WHERE department IN ('Journalism', 'Mass Communication', 'Film Production',
                     'Animation', 'Digital Media', 'Public Relations')
GROUP BY department;

SELECT s.department, COUNT(t.topic_id) AS topics
FROM subjects s
JOIN topics t ON t.subject_id = s.subject_id
WHERE s.department IN ('Journalism', 'Mass Communication', 'Film Production',
                       'Animation', 'Digital Media', 'Public Relations')
GROUP BY s.department;
