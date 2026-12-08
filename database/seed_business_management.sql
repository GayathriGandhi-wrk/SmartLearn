-- ============================================================================
-- AI-Powered Student Performance Prediction & Personalized Learning System
-- DELTA SEED - Business & Management departments
--
-- Adds the business programmes to an ALREADY SEEDED database:
--   category 15 : Business & Management
--   subjects 137-152  (departments matched to register.html)
--   topics   615-678
--
-- Safe to run more than once (idempotent).
--
-- Usage:
--   mysql -u root -p student_performance_db < database/seed_business_management.sql
--
-- NOTE: topics are created without questions. Until question data is authored,
-- these subjects show 0 questions. "My Subjects" lists them by the student's
-- department through DepartmentCatalog (see spring-service util package).
-- ============================================================================

USE student_performance_db;

-- ============================ CATEGORIES ====================================
INSERT INTO categories (category_id, category_name) VALUES
(15, 'Business & Management')
ON DUPLICATE KEY UPDATE category_name = VALUES(category_name);

-- ============================ SUBJECTS =====================================
INSERT INTO subjects (subject_id, category_id, subject_code, subject_name, department, credit_hours, description) VALUES
-- Business Administration
(137, 15, 'BBA101', 'Principles of Management',            'Business Administration', 3.0, 'Management functions, planning, organising, leading and controlling in organisations.'),
(138, 15, 'BBA102', 'Business Environment & Strategy',      'Business Administration', 3.0, 'Internal and external environment, competitive analysis and strategic planning.'),
-- Accounting
(139, 15, 'ACC101', 'Financial Accounting & Reporting',     'Accounting', 4.0, 'Accounting cycle, financial statements, standards and reporting.'),
(140, 15, 'ACC102', 'Cost & Management Accounting',         'Accounting', 4.0, 'Costing methods, budgeting, variance analysis and managerial decisions.'),
-- Finance
(141, 15, 'FIN101', 'Financial Management',                 'Finance', 4.0, 'Time value of money, capital budgeting, leverage and working capital.'),
(142, 15, 'FIN102', 'Investment Analysis & Financial Markets','Finance', 3.0, 'Securities, risk and return, portfolio theory and market instruments.'),
-- Marketing
(143, 15, 'MKT101', 'Marketing Management',                 'Marketing', 3.0, 'Marketing mix, segmentation, targeting, positioning and promotion.'),
(144, 15, 'MKT102', 'Consumer Behaviour & Branding',        'Marketing', 3.0, 'Consumer decision making, brand equity and marketing communication.'),
-- Human Resources
(145, 15, 'HRM101', 'Human Resource Management',            'Human Resources', 3.0, 'Recruitment, training, performance appraisal and compensation.'),
(146, 15, 'HRM102', 'Organisational Behaviour & Industrial Relations','Human Resources', 3.0, 'Individual and group behaviour, motivation, leadership and labour relations.'),
-- Economics
(147, 15, 'ECO101', 'Microeconomics',                       'Economics', 4.0, 'Demand and supply, elasticity, market structures and consumer choice.'),
(148, 15, 'ECO102', 'Macroeconomics & Economic Policy',     'Economics', 4.0, 'National income, inflation, monetary and fiscal policy and growth.'),
-- Entrepreneurship
(149, 15, 'ENT101', 'Entrepreneurship Development',         'Entrepreneurship', 3.0, 'Entrepreneurial traits, opportunity recognition and venture creation.'),
(150, 15, 'ENT102', 'Innovation & Business Plan',           'Entrepreneurship', 3.0, 'Innovation, feasibility study, business modelling and funding.'),
-- Supply Chain Management
(151, 15, 'SCM101', 'Supply Chain Management',              'Supply Chain Management', 4.0, 'Supply chain strategy, procurement, inventory and distribution.'),
(152, 15, 'SCM102', 'Logistics & Operations Management',    'Supply Chain Management', 4.0, 'Logistics, transportation, warehouse, production and quality operations.')
ON DUPLICATE KEY UPDATE
  category_id  = VALUES(category_id),
  subject_name = VALUES(subject_name),
  department   = VALUES(department),
  credit_hours = VALUES(credit_hours),
  description  = VALUES(description),
  is_active    = 1;

-- ============================ TOPICS =======================================
INSERT INTO topics (topic_id, subject_id, topic_name, difficulty_level, description, estimated_hours) VALUES
-- Subject 137: Principles of Management
(615, 137, 'Nature & Functions of Management', 'BEGINNER', 'Management concepts, levels and managerial roles.', 2),
(616, 137, 'Planning & Decision Making', 'BEGINNER', 'Objectives, planning process and decision techniques.', 2),
(617, 137, 'Organising & Leadership', 'INTERMEDIATE', 'Organisation structure, authority and leadership styles.', 3),
(618, 137, 'Controlling & Coordination', 'ADVANCED', 'Control process, coordination and management by objectives.', 3),
-- Subject 138: Business Environment & Strategy
(619, 138, 'Business Environment', 'BEGINNER', 'Economic, social, political and legal environment.', 2),
(620, 138, 'Competitive Analysis', 'BEGINNER', 'Industry analysis, competitors and SWOT.', 2),
(621, 138, 'Strategic Planning', 'INTERMEDIATE', 'Vision, mission, objectives and strategy formulation.', 3),
(622, 138, 'Strategy Implementation & Evaluation', 'ADVANCED', 'Execution, control and strategic evaluation.', 3),
-- Subject 139: Financial Accounting & Reporting
(623, 139, 'Accounting Principles & Cycle', 'BEGINNER', 'Concepts, conventions, journal, ledger and trial balance.', 2),
(624, 139, 'Financial Statements', 'BEGINNER', 'Trading, profit and loss account and balance sheet.', 2),
(625, 139, 'Accounting Standards & Adjustments', 'INTERMEDIATE', 'Depreciation, provisions, reserves and standards.', 3),
(626, 139, 'Analysis & Reporting', 'ADVANCED', 'Ratio analysis, cash flow and interpretation of statements.', 3),
-- Subject 140: Cost & Management Accounting
(627, 140, 'Cost Concepts & Classification', 'BEGINNER', 'Elements of cost, cost sheet and classification.', 2),
(628, 140, 'Costing Methods', 'BEGINNER', 'Job, process, contract and standard costing.', 2),
(629, 140, 'Budgeting & Variance Analysis', 'INTERMEDIATE', 'Budgets, standard costs and variance interpretation.', 3),
(630, 140, 'Managerial Decision Making', 'ADVANCED', 'CVP analysis, relevant costing and make-or-buy decisions.', 3),
-- Subject 141: Financial Management
(631, 141, 'Time Value of Money', 'BEGINNER', 'Present and future value, annuities and discounting.', 2),
(632, 141, 'Sources of Finance & Leverage', 'BEGINNER', 'Equity, debt, capital structure and leverage.', 2),
(633, 141, 'Capital Budgeting', 'INTERMEDIATE', 'NPV, IRR, payback and investment appraisal.', 3),
(634, 141, 'Working Capital Management', 'ADVANCED', 'Cash, receivables and inventory management.', 3),
-- Subject 142: Investment Analysis & Financial Markets
(635, 142, 'Financial Markets & Instruments', 'BEGINNER', 'Money and capital markets, stocks and bonds.', 2),
(636, 142, 'Risk & Return', 'BEGINNER', 'Measuring risk, return and diversification.', 2),
(637, 142, 'Portfolio Theory & Valuation', 'INTERMEDIATE', 'CAPM, portfolio construction and security valuation.', 3),
(638, 142, 'Derivatives & Investment Strategies', 'ADVANCED', 'Options, futures and investment strategies.', 3),
-- Subject 143: Marketing Management
(639, 143, 'Marketing Concepts & Environment', 'BEGINNER', 'Marketing process, needs, markets and environment.', 2),
(640, 143, 'Segmentation, Targeting & Positioning', 'BEGINNER', 'STP framework and market targeting.', 2),
(641, 143, 'Marketing Mix & Promotion', 'INTERMEDIATE', 'Product, price, place, promotion and IMC.', 3),
(642, 143, 'Marketing Research & Strategy', 'ADVANCED', 'Research methods, analytics and marketing strategy.', 3),
-- Subject 144: Consumer Behaviour & Branding
(643, 144, 'Consumer Decision Making', 'BEGINNER', 'Buying process, roles and influences.', 2),
(644, 144, 'Factors Influencing Consumers', 'BEGINNER', 'Cultural, social, personal and psychological factors.', 2),
(645, 144, 'Brand Management', 'INTERMEDIATE', 'Brand equity, identity and positioning.', 3),
(646, 144, 'Integrated Marketing Communication', 'ADVANCED', 'Advertising, digital channels and brand campaigns.', 3),
-- Subject 145: Human Resource Management
(647, 145, 'HRM Functions & Planning', 'BEGINNER', 'HR roles, manpower planning and job analysis.', 2),
(648, 145, 'Recruitment & Selection', 'BEGINNER', 'Sourcing, screening, interviews and onboarding.', 2),
(649, 145, 'Training & Performance Appraisal', 'INTERMEDIATE', 'Training methods, appraisal and feedback.', 3),
(650, 145, 'Compensation & Employee Relations', 'ADVANCED', 'Pay structures, benefits and grievance handling.', 3),
-- Subject 146: Organisational Behaviour & Industrial Relations
(651, 146, 'Individual Behaviour & Motivation', 'BEGINNER', 'Personality, perception and motivation theories.', 2),
(652, 146, 'Group Dynamics & Leadership', 'BEGINNER', 'Teams, group behaviour and leadership styles.', 2),
(653, 146, 'Organisational Culture & Change', 'INTERMEDIATE', 'Culture, change management and development.', 3),
(654, 146, 'Industrial Relations & Labour Law', 'ADVANCED', 'Trade unions, disputes and labour legislation.', 3),
-- Subject 147: Microeconomics
(655, 147, 'Demand, Supply & Equilibrium', 'BEGINNER', 'Demand and supply curves, elasticity and market equilibrium.', 2),
(656, 147, 'Consumer & Producer Behaviour', 'BEGINNER', 'Utility, indifference curves and production.', 2),
(657, 147, 'Market Structures', 'INTERMEDIATE', 'Perfect competition, monopoly and oligopoly.', 3),
(658, 147, 'Pricing & Factor Markets', 'ADVANCED', 'Price discrimination, factor pricing and welfare.', 3),
-- Subject 148: Macroeconomics & Economic Policy
(659, 148, 'National Income & Aggregates', 'BEGINNER', 'GDP, GNP, national income accounting and measures.', 2),
(660, 148, 'Money, Banking & Inflation', 'BEGINNER', 'Money supply, central banking and price levels.', 2),
(661, 148, 'Monetary & Fiscal Policy', 'INTERMEDIATE', 'Policy instruments, budget and stabilisation.', 3),
(662, 148, 'Growth & Development', 'ADVANCED', 'Economic growth, development and business cycles.', 3),
-- Subject 149: Entrepreneurship Development
(663, 149, 'Entrepreneur & Entrepreneurship', 'BEGINNER', 'Entrepreneurial traits, types and role in economy.', 2),
(664, 149, 'Opportunity Identification', 'BEGINNER', 'Idea generation, market gaps and feasibility.', 2),
(665, 149, 'Starting a Venture', 'INTERMEDIATE', 'Business ownership, legal forms and setup.', 3),
(666, 149, 'Growth & Family Business', 'ADVANCED', 'Scaling, family business and succession.', 3),
-- Subject 150: Innovation & Business Plan
(667, 150, 'Creativity & Innovation', 'BEGINNER', 'Creative thinking, innovation types and process.', 2),
(668, 150, 'Feasibility & Market Study', 'BEGINNER', 'Technical, market and financial feasibility.', 2),
(669, 150, 'Business Model & Plan', 'INTERMEDIATE', 'Business models and writing a business plan.', 3),
(670, 150, 'Funding & Pitching', 'ADVANCED', 'Sources of finance, investors and pitching.', 3),
-- Subject 151: Supply Chain Management
(671, 151, 'Supply Chain Fundamentals', 'BEGINNER', 'Supply chain components, flows and drivers.', 2),
(672, 151, 'Procurement & Inventory', 'BEGINNER', 'Purchasing, suppliers, EOQ and inventory control.', 2),
(673, 151, 'Distribution & Logistics Network', 'INTERMEDIATE', 'Channels, network design and transportation.', 3),
(674, 151, 'Supply Chain Performance & Risk', 'ADVANCED', 'Metrics, coordination, bullwhip and risk management.', 3),
-- Subject 152: Logistics & Operations Management
(675, 152, 'Operations & Production Basics', 'BEGINNER', 'Operations function, productivity and processes.', 2),
(676, 152, 'Facilities & Layout Planning', 'BEGINNER', 'Plant location, layout types and capacity.', 2),
(677, 152, 'Inventory & Quality Management', 'INTERMEDIATE', 'Stock control, TQM and quality tools.', 3),
(678, 152, 'Logistics & Lean Operations', 'ADVANCED', 'Warehousing, transportation and lean systems.', 3)
ON DUPLICATE KEY UPDATE
  difficulty_level = VALUES(difficulty_level),
  description      = VALUES(description),
  estimated_hours  = VALUES(estimated_hours);

-- ============================ VERIFICATION ==================================
SELECT category_id, category_name FROM categories WHERE category_id = 15;

SELECT department, COUNT(*) AS subjects
FROM subjects
WHERE department IN ('Business Administration', 'Accounting', 'Finance', 'Marketing',
                     'Human Resources', 'Economics', 'Entrepreneurship', 'Supply Chain Management')
GROUP BY department;

SELECT s.department, COUNT(t.topic_id) AS topics
FROM subjects s
JOIN topics t ON t.subject_id = s.subject_id
WHERE s.department IN ('Business Administration', 'Accounting', 'Finance', 'Marketing',
                       'Human Resources', 'Economics', 'Entrepreneurship', 'Supply Chain Management')
GROUP BY s.department;
